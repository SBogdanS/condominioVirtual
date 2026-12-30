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

val AVISO_REACTION_EMOJIS: List<String> = listOf("👍", "❤️", "👌", "🙏", "👀")

data class AvisoReadReceipt(
  val residentCode: String = "",
  val name: String = "",
  val apartment: String = "",
  val readAt: Date? = null,
)

data class Aviso(
  val id: String = "",
  val title: String = "",
  val body: String = "",
  val authorName: String = "",
  val createdAt: Date? = null,
  val readBy: Map<String, AvisoReadReceipt> = emptyMap(),
  val reactions: Map<String, String> = emptyMap(),
) {
  fun isReadBy(residentCode: String): Boolean {
    if (residentCode.isBlank()) return true
    return readBy.containsKey(residentCode)
  }

  fun myReaction(residentCode: String): String? {
    if (residentCode.isBlank()) return null
    return reactions[residentCode]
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

  fun readersSorted(): List<AvisoReadReceipt> =
    readBy.values.sortedWith(
      compareByDescending<AvisoReadReceipt> { it.readAt?.time ?: 0L }
        .thenBy { it.name.lowercase() },
    )
}

sealed interface AvisosFeedState {
  data object Loading : AvisosFeedState
  data class Success(val avisos: List<Aviso>) : AvisosFeedState
  data class Error(val message: String) : AvisosFeedState
}

interface AvisosRepository {
  fun getAvisosFeed(): Flow<AvisosFeedState>
  suspend fun publishAviso(
    title: String,
    body: String,
    authorName: String,
    authorCode: String = "",
    authorApartment: String = "",
  ): Result<Unit>

  suspend fun markAvisoAsRead(avisoId: String, resident: ResidentProfile): Result<Unit>
  suspend fun toggleReaction(
    avisoId: String,
    residentCode: String,
    emoji: String,
    currentEmoji: String?,
  ): Result<Unit>

  suspend fun deleteAviso(avisoId: String): Result<Unit>
}

class FirestoreAvisosRepository(
  private val onAccessDenied: suspend () -> Unit = { CondominioRepository.authRepository.handleAccessDenied() },
) : AvisosRepository {
  private val firestore: FirebaseFirestore get() = FirebaseFirestore.getInstance()

  override fun getAvisosFeed(): Flow<AvisosFeedState> = callbackFlow {
    trySend(AvisosFeedState.Loading)

    val query = firestore.collection("avisos")
      .orderBy("createdAt", Query.Direction.DESCENDING)
      .limit(50)

    val listener = query.addSnapshotListener { snapshot, error ->
      if (error != null) {
        Log.e("FirestoreAvisosRepo", "Failed to load avisos: ${error.code}", error)
        val message = when (error.code) {
          FirebaseFirestoreException.Code.PERMISSION_DENIED -> {
            launch { onAccessDenied() }
            "Não foi possível carregar os avisos (PERMISSION_DENIED). Verifique as regras do Firestore."
          }
          FirebaseFirestoreException.Code.UNAVAILABLE ->
            "Não foi possível carregar os avisos (UNAVAILABLE). Verifique a ligação à internet."
          FirebaseFirestoreException.Code.FAILED_PRECONDITION ->
            "Não foi possível carregar os avisos (FAILED_PRECONDITION)."
          else ->
            "Não foi possível carregar os avisos (${error.code})."
        }
        trySend(AvisosFeedState.Error(message))
        return@addSnapshotListener
      }

      if (snapshot != null) {
        val list = snapshot.documents.mapNotNull { doc ->
          val title = doc.getString("title") ?: ""
          val body = doc.getString("body") ?: ""
          val authorName = doc.getString("authorName") ?: ""
          val createdAt = doc.getTimestamp("createdAt")?.toDate()
          val rawReadBy = doc.get("readBy") as? Map<*, *>
          val readByMap = buildMap<String, AvisoReadReceipt> {
            rawReadBy?.forEach { (key, value) ->
              val code = key as? String ?: return@forEach
              val entry = value as? Map<*, *> ?: return@forEach
              val readAtDate = when (val ts = entry["readAt"]) {
                is Timestamp -> ts.toDate()
                is Date -> ts
                else -> null
              }
              put(
                code,
                AvisoReadReceipt(
                  residentCode = code,
                  name = entry["name"] as? String ?: code,
                  apartment = entry["apartment"] as? String ?: "",
                  readAt = readAtDate,
                ),
              )
            }
          }
          val rawReactions = doc.get("reactions") as? Map<*, *>
          val reactionsMap = buildMap<String, String> {
            rawReactions?.forEach { (key, value) ->
              val code = key as? String ?: return@forEach
              val emoji = value as? String ?: return@forEach
              if (emoji in AVISO_REACTION_EMOJIS) {
                put(code, emoji)
              }
            }
          }
          Aviso(
            id = doc.id,
            title = title,
            body = body,
            authorName = authorName,
            createdAt = createdAt,
            readBy = readByMap,
            reactions = reactionsMap,
          )
        }
        trySend(AvisosFeedState.Success(list))
      }
    }

    awaitClose { listener.remove() }
  }

  override suspend fun publishAviso(
    title: String,
    body: String,
    authorName: String,
    authorCode: String,
    authorApartment: String,
  ): Result<Unit> {
    val trimmedTitle = title.trim()
    val trimmedBody = body.trim()

    if (trimmedTitle.isEmpty() || trimmedTitle.length > 120) {
      return Result.failure(IllegalArgumentException("Título inválido."))
    }
    if (trimmedBody.isEmpty() || trimmedBody.length > 2000) {
      return Result.failure(IllegalArgumentException("Mensagem inválida."))
    }

    return try {
      val data = hashMapOf(
        "title" to trimmedTitle,
        "body" to trimmedBody,
        "authorName" to authorName,
        "createdAt" to FieldValue.serverTimestamp(),
      )
      val ref = firestore.collection("avisos").add(data).await()
      if (authorCode.isNotBlank()) {
        // Best effort: mark the author as having read their own announcement.
        markAvisoAsRead(
          avisoId = ref.id,
          resident = ResidentProfile(
            name = authorName,
            apartment = authorApartment,
            role = "admin",
            code = authorCode,
          ),
        )
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (AuthMessages.isPermissionDenied(e)) onAccessDenied()
      Log.e("FirestoreAvisosRepo", "Failed to publish aviso", e)
      Result.failure(Exception("Não foi possível publicar o aviso. Tente novamente."))
    }
  }

  override suspend fun markAvisoAsRead(avisoId: String, resident: ResidentProfile): Result<Unit> {
    val code = resident.code.trim()
    if (avisoId.isBlank() || code.isBlank()) return Result.success(Unit)

    return try {
      val entry = mapOf(
        "name" to resident.name.trim().ifBlank { code },
        "apartment" to resident.apartment.trim(),
        "readAt" to FieldValue.serverTimestamp(),
      )
      firestore.collection("avisos").document(avisoId)
        .set(mapOf("readBy" to mapOf(code to entry)), SetOptions.merge())
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (AuthMessages.isPermissionDenied(e)) onAccessDenied()
      Log.e("FirestoreAvisosRepo", "Failed to mark aviso read: $avisoId", e)
      Result.failure(e)
    }
  }

  override suspend fun toggleReaction(
    avisoId: String,
    residentCode: String,
    emoji: String,
    currentEmoji: String?,
  ): Result<Unit> {
    val code = residentCode.trim()
    if (avisoId.isBlank() || code.isBlank() || emoji !in AVISO_REACTION_EMOJIS) {
      return Result.failure(IllegalArgumentException("Reação inválida."))
    }

    return try {
      val docRef = firestore.collection("avisos").document(avisoId)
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
      Log.e("FirestoreAvisosRepo", "Failed to toggle reaction on aviso: $avisoId", e)
      Result.failure(e)
    }
  }

  override suspend fun deleteAviso(avisoId: String): Result<Unit> {
    if (avisoId.isBlank()) return Result.failure(IllegalArgumentException("Aviso inválido."))
    return try {
      firestore.collection("avisos").document(avisoId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (AuthMessages.isPermissionDenied(e)) onAccessDenied()
      Log.e("FirestoreAvisosRepo", "Failed to delete aviso: $avisoId", e)
      val message = if (e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
        "Sem permissão para eliminar este aviso (PERMISSION_DENIED). Atualize as regras do Firestore."
      } else {
        "Não foi possível eliminar o aviso. Tente novamente."
      }
      Result.failure(Exception(message))
    }
  }
}

class FakeAvisosRepository(
  initialAvisos: List<Aviso> = emptyList(),
  var shouldFailPublish: Boolean = false,
  var shouldFailFeed: Boolean = false,
  var shouldFailDelete: Boolean = false,
) : AvisosRepository {
  private val _avisos = MutableStateFlow(initialAvisos)

  override fun getAvisosFeed(): Flow<AvisosFeedState> = callbackFlow {
    if (shouldFailFeed) {
      trySend(AvisosFeedState.Error("Não foi possível carregar os avisos."))
    } else {
      _avisos.collect { list ->
        trySend(AvisosFeedState.Success(list))
      }
    }
    awaitClose {}
  }

  override suspend fun publishAviso(
    title: String,
    body: String,
    authorName: String,
    authorCode: String,
    authorApartment: String,
  ): Result<Unit> {
    if (shouldFailPublish) {
      return Result.failure(Exception("Não foi possível publicar o aviso. Tente novamente."))
    }
    val initialReads = if (authorCode.isNotBlank()) {
      mapOf(
        authorCode to AvisoReadReceipt(
          residentCode = authorCode,
          name = authorName,
          apartment = authorApartment,
          readAt = Date(),
        ),
      )
    } else {
      emptyMap()
    }
    val newAviso = Aviso(
      id = "fake-${System.currentTimeMillis()}",
      title = title.trim(),
      body = body.trim(),
      authorName = authorName,
      createdAt = Date(),
      readBy = initialReads,
    )
    _avisos.value = listOf(newAviso) + _avisos.value
    return Result.success(Unit)
  }

  override suspend fun markAvisoAsRead(avisoId: String, resident: ResidentProfile): Result<Unit> {
    val code = resident.code.trim()
    if (code.isBlank()) return Result.success(Unit)
    _avisos.value = _avisos.value.map { aviso ->
      if (aviso.id == avisoId) {
        val updatedReads = aviso.readBy.toMutableMap()
        updatedReads[code] = AvisoReadReceipt(
          residentCode = code,
          name = resident.name,
          apartment = resident.apartment,
          readAt = Date(),
        )
        aviso.copy(readBy = updatedReads)
      } else {
        aviso
      }
    }
    return Result.success(Unit)
  }

  override suspend fun toggleReaction(
    avisoId: String,
    residentCode: String,
    emoji: String,
    currentEmoji: String?,
  ): Result<Unit> {
    val code = residentCode.trim()
    if (code.isBlank() || emoji !in AVISO_REACTION_EMOJIS) {
      return Result.failure(IllegalArgumentException("Reação inválida."))
    }
    _avisos.value = _avisos.value.map { aviso ->
      if (aviso.id == avisoId) {
        val updatedReactions = aviso.reactions.toMutableMap()
        if (currentEmoji == emoji) {
          updatedReactions.remove(code)
        } else {
          updatedReactions[code] = emoji
        }
        aviso.copy(reactions = updatedReactions)
      } else {
        aviso
      }
    }
    return Result.success(Unit)
  }

  override suspend fun deleteAviso(avisoId: String): Result<Unit> {
    if (shouldFailDelete) {
      return Result.failure(Exception("Não foi possível eliminar o aviso. Tente novamente."))
    }
    _avisos.value = _avisos.value.filterNot { it.id == avisoId }
    return Result.success(Unit)
  }
}
