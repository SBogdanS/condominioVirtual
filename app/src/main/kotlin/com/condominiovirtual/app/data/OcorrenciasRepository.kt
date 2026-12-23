package com.condominiovirtual.app.data

import android.util.Log
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import java.util.Date
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

data class Ocorrencia(
  val id: String = "",
  val category: String = "",
  val location: String = "",
  val description: String = "",
  val urgent: Boolean = false,
  val hasPhoto: Boolean = false,
  val status: String = "recebida",
  val residentCode: String = "",
  val residentName: String = "",
  val apartment: String = "",
  val createdAt: Date? = null,
  val updatedAt: Date? = null,
  val resolvedAt: Date? = null,
  val adminNote: String = "",
) {
  val categoryDisplayName: String
    get() = when (category) {
      "elevador" -> "Elevador"
      "iluminacao" -> "Iluminação"
      "limpeza" -> "Limpeza"
      "garagem" -> "Garagem e portão"
      "agua" -> "Água e fugas"
      "ruido" -> "Ruído"
      else -> "Outro"
    }

  val locationDisplayName: String
    get() = when (location) {
      "entrada" -> "Entrada"
      "escadas" -> "Escadas"
      "garagem" -> "Garagem"
      "andar" -> "Andar / corredor"
      "exterior" -> "Exterior"
      else -> "Outro"
    }

  val statusDisplayName: String
    get() = when (status) {
      "em_curso" -> "Em curso"
      "resolvida" -> "Resolvida"
      else -> "Recebida"
    }
}

sealed interface OcorrenciasFeedState {
  data object Loading : OcorrenciasFeedState
  data class Success(val ocorrencias: List<Ocorrencia>) : OcorrenciasFeedState
  data class Error(val message: String) : OcorrenciasFeedState
}

interface OcorrenciasRepository {
  fun getOcorrenciasForResident(apartment: String): Flow<OcorrenciasFeedState>
  fun getOcorrenciasForAdmin(): Flow<OcorrenciasFeedState>
  fun getOcorrenciaById(id: String): Flow<Ocorrencia?>
  suspend fun getOcorrenciaFoto(id: String): Result<String?>
  suspend fun createOcorrencia(
    category: String,
    location: String,
    description: String,
    urgent: Boolean,
    photoBase64: String?,
    residentCode: String,
    residentName: String,
    apartment: String,
  ): Result<Unit>

  suspend fun updateOcorrenciaStatus(
    id: String,
    newStatus: String,
    adminNote: String,
    currentStatus: String,
  ): Result<Unit>
}

class FirestoreOcorrenciasRepository : OcorrenciasRepository {
  private val firestore: FirebaseFirestore get() = FirebaseFirestore.getInstance()

  override fun getOcorrenciasForResident(apartment: String): Flow<OcorrenciasFeedState> = callbackFlow {
    trySend(OcorrenciasFeedState.Loading)

    val query = firestore.collection("ocorrencias")
      .whereEqualTo("apartment", apartment)

    val listener = query.addSnapshotListener { snapshot, error ->
      if (error != null) {
        Log.e("FirestoreOcorrencias", "Failed to load resident ocorrencias: ${error.code}", error)
        trySend(OcorrenciasFeedState.Error(formatFeedError(error)))
        return@addSnapshotListener
      }

      if (snapshot != null) {
        val list = snapshot.documents.mapNotNull { doc ->
          parseOcorrencia(doc.id, doc.data ?: emptyMap())
        }.sortedByDescending { it.createdAt }

        trySend(OcorrenciasFeedState.Success(list))
      }
    }

    awaitClose { listener.remove() }
  }

  override fun getOcorrenciasForAdmin(): Flow<OcorrenciasFeedState> = callbackFlow {
    trySend(OcorrenciasFeedState.Loading)

    val query = firestore.collection("ocorrencias")
      .orderBy("createdAt", Query.Direction.DESCENDING)
      .limit(100)

    val listener = query.addSnapshotListener { snapshot, error ->
      if (error != null) {
        Log.e("FirestoreOcorrencias", "Failed to load admin ocorrencias: ${error.code}", error)
        trySend(OcorrenciasFeedState.Error(formatFeedError(error)))
        return@addSnapshotListener
      }

      if (snapshot != null) {
        val list = snapshot.documents.mapNotNull { doc ->
          parseOcorrencia(doc.id, doc.data ?: emptyMap())
        }
        trySend(OcorrenciasFeedState.Success(list))
      }
    }

    awaitClose { listener.remove() }
  }

  override fun getOcorrenciaById(id: String): Flow<Ocorrencia?> = callbackFlow {
    val listener = firestore.collection("ocorrencias").document(id)
      .addSnapshotListener { snapshot, _ ->
        if (snapshot != null && snapshot.exists()) {
          trySend(parseOcorrencia(snapshot.id, snapshot.data ?: emptyMap()))
        } else {
          trySend(null)
        }
      }
    awaitClose { listener.remove() }
  }

  override suspend fun getOcorrenciaFoto(id: String): Result<String?> {
    return try {
      val documentSnapshot = firestore.collection("ocorrenciasFotos").document(id).get().await()
      if (documentSnapshot.exists()) {
        Result.success(documentSnapshot.getString("data"))
      } else {
        Result.success(null)
      }
    } catch (_: Exception) {
      Result.failure(Exception("Não foi possível carregar a foto."))
    }
  }

  override suspend fun createOcorrencia(
    category: String,
    location: String,
    description: String,
    urgent: Boolean,
    photoBase64: String?,
    residentCode: String,
    residentName: String,
    apartment: String,
  ): Result<Unit> {
    return try {
      val docId = firestore.collection("ocorrencias").document().id
      val batch = firestore.batch()

      val ocorrenciaRef = firestore.collection("ocorrencias").document(docId)
      val ocorrenciaData = hashMapOf(
        "category" to category,
        "location" to location,
        "description" to description.trim(),
        "urgent" to urgent,
        "hasPhoto" to (!photoBase64.isNullOrEmpty()),
        "status" to "recebida",
        "residentCode" to residentCode,
        "residentName" to residentName,
        "apartment" to apartment,
        "createdAt" to FieldValue.serverTimestamp(),
      )
      batch.set(ocorrenciaRef, ocorrenciaData)

      if (!photoBase64.isNullOrEmpty()) {
        val fotoRef = firestore.collection("ocorrenciasFotos").document(docId)
        val fotoData = hashMapOf(
          "data" to photoBase64,
          "residentCode" to residentCode,
          "apartment" to apartment,
          "createdAt" to FieldValue.serverTimestamp(),
        )
        batch.set(fotoRef, fotoData)
      }

      batch.commit().await()
      Result.success(Unit)
    } catch (_: Exception) {
      Result.failure(Exception("Não foi possível enviar a ocorrência. Tente novamente."))
    }
  }

  override suspend fun updateOcorrenciaStatus(
    id: String,
    newStatus: String,
    adminNote: String,
    currentStatus: String,
  ): Result<Unit> {
    return try {
      val updates = hashMapOf<String, Any>(
        "status" to newStatus,
        "adminNote" to adminNote.trim(),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      if (newStatus == "resolvida") {
        updates["resolvedAt"] = FieldValue.serverTimestamp()
      } else if (currentStatus == "resolvida" && newStatus != "resolvida") {
        updates["resolvedAt"] = FieldValue.delete()
      }

      firestore.collection("ocorrencias").document(id).update(updates).await()
      Result.success(Unit)
    } catch (_: Exception) {
      Result.failure(Exception("Não foi possível atualizar a ocorrência."))
    }
  }

  private fun parseOcorrencia(id: String, map: Map<String, Any>): Ocorrencia {
    return Ocorrencia(
      id = id,
      category = map["category"] as? String ?: "",
      location = map["location"] as? String ?: "",
      description = map["description"] as? String ?: "",
      urgent = map["urgent"] as? Boolean ?: false,
      hasPhoto = map["hasPhoto"] as? Boolean ?: false,
      status = map["status"] as? String ?: "recebida",
      residentCode = map["residentCode"] as? String ?: "",
      residentName = map["residentName"] as? String ?: "",
      apartment = map["apartment"] as? String ?: "",
      createdAt = (map["createdAt"] as? Timestamp)?.toDate(),
      updatedAt = (map["updatedAt"] as? Timestamp)?.toDate(),
      resolvedAt = (map["resolvedAt"] as? Timestamp)?.toDate(),
      adminNote = map["adminNote"] as? String ?: "",
    )
  }

  private fun formatFeedError(error: FirebaseFirestoreException): String = when (error.code) {
    FirebaseFirestoreException.Code.PERMISSION_DENIED ->
      "Não foi possível carregar as ocorrências (PERMISSION_DENIED). Verifique as regras do Firestore."
    FirebaseFirestoreException.Code.UNAVAILABLE ->
      "Não foi possível carregar as ocorrências (UNAVAILABLE). Verifique a ligação à internet."
    FirebaseFirestoreException.Code.FAILED_PRECONDITION ->
      "Não foi possível carregar as ocorrências (FAILED_PRECONDITION)."
    else ->
      "Não foi possível carregar as ocorrências (${error.code})."
  }
}

class FakeOcorrenciasRepository(
  initialOcorrencias: List<Ocorrencia> = emptyList(),
  initialFotos: Map<String, String> = emptyMap(),
  var shouldFailCreate: Boolean = false,
  var shouldFailUpdate: Boolean = false,
  var shouldFailFeed: Boolean = false,
) : OcorrenciasRepository {
  private val _ocorrencias = MutableStateFlow(initialOcorrencias)
  private val _fotos = HashMap(initialFotos)

  override fun getOcorrenciasForResident(apartment: String): Flow<OcorrenciasFeedState> = callbackFlow {
    if (shouldFailFeed) {
      trySend(OcorrenciasFeedState.Error("Não foi possível carregar as ocorrências."))
    } else {
      val filtered = _ocorrencias.value
        .filter { it.apartment == apartment }
        .sortedByDescending { it.createdAt }
      trySend(OcorrenciasFeedState.Success(filtered))
    }
    awaitClose {}
  }

  override fun getOcorrenciasForAdmin(): Flow<OcorrenciasFeedState> = callbackFlow {
    if (shouldFailFeed) {
      trySend(OcorrenciasFeedState.Error("Não foi possível carregar as ocorrências."))
    } else {
      val sorted = _ocorrencias.value.sortedByDescending { it.createdAt }
      trySend(OcorrenciasFeedState.Success(sorted))
    }
    awaitClose {}
  }

  override fun getOcorrenciaById(id: String): Flow<Ocorrencia?> = callbackFlow {
    val found = _ocorrencias.value.find { it.id == id }
    trySend(found)
    awaitClose {}
  }

  override suspend fun getOcorrenciaFoto(id: String): Result<String?> {
    return Result.success(_fotos[id])
  }

  override suspend fun createOcorrencia(
    category: String,
    location: String,
    description: String,
    urgent: Boolean,
    photoBase64: String?,
    residentCode: String,
    residentName: String,
    apartment: String,
  ): Result<Unit> {
    if (shouldFailCreate) {
      return Result.failure(Exception("Não foi possível enviar a ocorrência. Tente novamente."))
    }

    val id = "fake-${System.currentTimeMillis()}"
    val newOcorrencia = Ocorrencia(
      id = id,
      category = category,
      location = location,
      description = description.trim(),
      urgent = urgent,
      hasPhoto = !photoBase64.isNullOrEmpty(),
      status = "recebida",
      residentCode = residentCode,
      residentName = residentName,
      apartment = apartment,
      createdAt = Date(),
    )
    if (!photoBase64.isNullOrEmpty()) {
      _fotos[id] = photoBase64
    }
    _ocorrencias.value = listOf(newOcorrencia) + _ocorrencias.value
    return Result.success(Unit)
  }

  override suspend fun updateOcorrenciaStatus(
    id: String,
    newStatus: String,
    adminNote: String,
    currentStatus: String,
  ): Result<Unit> {
    if (shouldFailUpdate) {
      return Result.failure(Exception("Não foi possível atualizar a ocorrência."))
    }

    _ocorrencias.value = _ocorrencias.value.map { item ->
      if (item.id == id) {
        item.copy(
          status = newStatus,
          adminNote = adminNote.trim(),
          updatedAt = Date(),
          resolvedAt = if (newStatus == "resolvida") Date() else null,
        )
      } else {
        item
      }
    }
    return Result.success(Unit)
  }
}
