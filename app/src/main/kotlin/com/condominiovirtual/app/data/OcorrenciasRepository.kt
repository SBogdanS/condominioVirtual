package com.condominiovirtual.app.data

import android.util.Log
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import java.util.Date
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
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
  val reactions: Map<String, String> = emptyMap(),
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

  fun canResidentEdit(resident: ResidentProfile): Boolean =
    resident.code.isNotBlank() && residentCode == resident.code && status != "resolvida"

  fun canResidentDelete(resident: ResidentProfile): Boolean =
    resident.code.isNotBlank() && residentCode == resident.code && status == "resolvida"

  fun canAdminDelete(resident: ResidentProfile, nowMs: Long = System.currentTimeMillis()): Boolean {
    if (!resident.isAdmin || status != "resolvida" || resolvedAt == null) return false
    return (nowMs - resolvedAt.time) >= ADMIN_DELETE_AFTER_MS
  }

  fun daysUntilAdminCanDelete(nowMs: Long = System.currentTimeMillis()): Int {
    if (status != "resolvida" || resolvedAt == null) return -1
    val remainingMs = ADMIN_DELETE_AFTER_MS - (nowMs - resolvedAt.time)
    if (remainingMs <= 0L) return 0
    return ((remainingMs + DAY_MS - 1L) / DAY_MS).toInt()
  }

  fun myReaction(code: String): String? {
    if (code.isBlank()) return null
    return reactions[code]
  }

  fun reactionCounts(): Map<String, Int> {
    val counts = LinkedHashMap<String, Int>()
    for (emoji in AVISO_REACTION_EMOJIS) {
      counts[emoji] = 0
    }
    for (emoji in reactions.values) {
      if (emoji in counts) {
        counts[emoji] = (counts[emoji] ?: 0) + 1
      }
    }
    return counts
  }

  companion object {
    const val DAY_MS: Long = 24L * 60L * 60L * 1000L
    const val ADMIN_DELETE_AFTER_DAYS: Long = 7L
    const val ADMIN_DELETE_AFTER_MS: Long = ADMIN_DELETE_AFTER_DAYS * DAY_MS
    val VALID_CATEGORIES = setOf("elevador", "iluminacao", "limpeza", "garagem", "agua", "ruido", "outro")
    val VALID_LOCATIONS = setOf("entrada", "escadas", "garagem", "andar", "exterior", "outro")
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

  suspend fun updateOcorrenciaByResident(
    id: String,
    category: String,
    location: String,
    description: String,
    urgent: Boolean,
  ): Result<Unit>

  suspend fun deleteOcorrencia(
    id: String,
    hasPhoto: Boolean,
  ): Result<Unit>

  suspend fun toggleReaction(
    ocorrenciaId: String,
    residentCode: String,
    emoji: String,
    currentEmoji: String?,
  ): Result<Unit>
}

class FirestoreOcorrenciasRepository(
  private val onAccessDenied: suspend () -> Unit = { CondominioRepository.authRepository.handleAccessDenied() },
) : OcorrenciasRepository {
  private val firestore: FirebaseFirestore get() = FirebaseFirestore.getInstance()

  override fun getOcorrenciasForResident(apartment: String): Flow<OcorrenciasFeedState> = callbackFlow {
    trySend(OcorrenciasFeedState.Loading)

    val query = firestore.collection("ocorrencias")
      .orderBy("createdAt", Query.Direction.DESCENDING)
      .limit(100)

    val listener = query.addSnapshotListener { snapshot, error ->
      if (error != null) {
        Log.e("FirestoreOcorrencias", "Failed to load resident ocorrencias: ${error.code}", error)
        if (error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
          launch { onAccessDenied() }
        }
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

  override fun getOcorrenciasForAdmin(): Flow<OcorrenciasFeedState> = callbackFlow {
    trySend(OcorrenciasFeedState.Loading)

    val query = firestore.collection("ocorrencias")
      .orderBy("createdAt", Query.Direction.DESCENDING)
      .limit(100)

    val listener = query.addSnapshotListener { snapshot, error ->
      if (error != null) {
        Log.e("FirestoreOcorrencias", "Failed to load admin ocorrencias: ${error.code}", error)
        if (error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
          launch { onAccessDenied() }
        }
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
      .addSnapshotListener { snapshot, error ->
        if (error != null) {
          if (error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
            launch { onAccessDenied() }
          }
          return@addSnapshotListener
        }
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
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (AuthMessages.isPermissionDenied(e)) onAccessDenied()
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
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (AuthMessages.isPermissionDenied(e)) onAccessDenied()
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
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (AuthMessages.isPermissionDenied(e)) onAccessDenied()
      Result.failure(Exception("Não foi possível atualizar a ocorrência."))
    }
  }

  override suspend fun updateOcorrenciaByResident(
    id: String,
    category: String,
    location: String,
    description: String,
    urgent: Boolean,
  ): Result<Unit> {
    val trimmedDescription = description.trim()
    if (category !in Ocorrencia.VALID_CATEGORIES) {
      return Result.failure(IllegalArgumentException("Categoria inválida."))
    }
    if (location !in Ocorrencia.VALID_LOCATIONS) {
      return Result.failure(IllegalArgumentException("Local inválido."))
    }
    if (trimmedDescription.length > 1000) {
      return Result.failure(IllegalArgumentException("Descrição demasiado longa."))
    }

    return try {
      val updates = hashMapOf<String, Any>(
        "category" to category,
        "location" to location,
        "description" to trimmedDescription,
        "urgent" to urgent,
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      firestore.collection("ocorrencias").document(id).update(updates).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (AuthMessages.isPermissionDenied(e)) onAccessDenied()
      Log.e("FirestoreOcorrencias", "Failed to edit ocorrencia $id", e)
      val message = if (e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
        "Sem permissão para editar esta ocorrência (PERMISSION_DENIED)."
      } else {
        "Não foi possível guardar as alterações."
      }
      Result.failure(Exception(message))
    }
  }

  override suspend fun deleteOcorrencia(
    id: String,
    hasPhoto: Boolean,
  ): Result<Unit> {
    return try {
      val batch = firestore.batch()
      batch.delete(firestore.collection("ocorrencias").document(id))
      if (hasPhoto) {
        batch.delete(firestore.collection("ocorrenciasFotos").document(id))
      }
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (AuthMessages.isPermissionDenied(e)) onAccessDenied()
      Log.e("FirestoreOcorrencias", "Failed to delete ocorrencia $id", e)
      val message = if (e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
        "Sem permissão para eliminar esta ocorrência (PERMISSION_DENIED)."
      } else {
        "Não foi possível eliminar a ocorrência."
      }
      Result.failure(Exception(message))
    }
  }

  override suspend fun toggleReaction(
    ocorrenciaId: String,
    residentCode: String,
    emoji: String,
    currentEmoji: String?,
  ): Result<Unit> {
    val code = residentCode.trim()
    if (ocorrenciaId.isBlank() || code.isBlank() || emoji !in AVISO_REACTION_EMOJIS) {
      return Result.failure(IllegalArgumentException("Reação inválida."))
    }

    return try {
      val docRef = firestore.collection("ocorrencias").document(ocorrenciaId)
      if (currentEmoji == emoji) {
        docRef.update(FieldPath.of("reactions", code), FieldValue.delete()).await()
      } else {
        docRef.set(mapOf("reactions" to mapOf(code to emoji)), SetOptions.merge()).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (AuthMessages.isPermissionDenied(e)) onAccessDenied()
      Log.e("FirestoreOcorrencias", "Failed to toggle reaction on ocorrencia $ocorrenciaId", e)
      Result.failure(e)
    }
  }

  private fun parseOcorrencia(id: String, map: Map<String, Any>): Ocorrencia {
    val rawReactions = map["reactions"] as? Map<*, *>
    val reactionsMap = buildMap<String, String> {
      rawReactions?.forEach { (key, value) ->
        val code = key as? String ?: return@forEach
        val emoji = value as? String ?: return@forEach
        if (emoji in AVISO_REACTION_EMOJIS) {
          put(code, emoji)
        }
      }
    }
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
      reactions = reactionsMap,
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
      val sorted = _ocorrencias.value.sortedByDescending { it.createdAt }
      trySend(OcorrenciasFeedState.Success(sorted))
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
    _ocorrencias.collect { list ->
      trySend(list.find { it.id == id })
    }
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

  override suspend fun updateOcorrenciaByResident(
    id: String,
    category: String,
    location: String,
    description: String,
    urgent: Boolean,
  ): Result<Unit> {
    if (shouldFailUpdate) {
      return Result.failure(Exception("Não foi possível guardar as alterações."))
    }
    _ocorrencias.value = _ocorrencias.value.map { item ->
      if (item.id == id) {
        item.copy(
          category = category,
          location = location,
          description = description.trim(),
          urgent = urgent,
          updatedAt = Date(),
        )
      } else {
        item
      }
    }
    return Result.success(Unit)
  }

  override suspend fun deleteOcorrencia(
    id: String,
    hasPhoto: Boolean,
  ): Result<Unit> {
    if (shouldFailUpdate) {
      return Result.failure(Exception("Não foi possível eliminar a ocorrência."))
    }
    _ocorrencias.value = _ocorrencias.value.filterNot { it.id == id }
    if (hasPhoto) {
      _fotos.remove(id)
    }
    return Result.success(Unit)
  }

  override suspend fun toggleReaction(
    ocorrenciaId: String,
    residentCode: String,
    emoji: String,
    currentEmoji: String?,
  ): Result<Unit> {
    val code = residentCode.trim()
    if (code.isBlank() || emoji !in AVISO_REACTION_EMOJIS) {
      return Result.failure(IllegalArgumentException("Reação inválida."))
    }
    _ocorrencias.value = _ocorrencias.value.map { item ->
      if (item.id == ocorrenciaId) {
        val updated = item.reactions.toMutableMap()
        if (currentEmoji == emoji) {
          updated.remove(code)
        } else {
          updated[code] = emoji
        }
        item.copy(reactions = updated)
      } else {
        item
      }
    }
    return Result.success(Unit)
  }
}
