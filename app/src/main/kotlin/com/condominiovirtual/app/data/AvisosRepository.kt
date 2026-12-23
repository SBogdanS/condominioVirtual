package com.condominiovirtual.app.data

import android.util.Log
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

data class Aviso(
  val id: String = "",
  val title: String = "",
  val body: String = "",
  val authorName: String = "",
  val createdAt: Date? = null,
)

sealed interface AvisosFeedState {
  data object Loading : AvisosFeedState
  data class Success(val avisos: List<Aviso>) : AvisosFeedState
  data class Error(val message: String) : AvisosFeedState
}

interface AvisosRepository {
  fun getAvisosFeed(): Flow<AvisosFeedState>
  suspend fun publishAviso(title: String, body: String, authorName: String): Result<Unit>
}

class FirestoreAvisosRepository : AvisosRepository {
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
          FirebaseFirestoreException.Code.PERMISSION_DENIED ->
            "Não foi possível carregar os avisos (PERMISSION_DENIED). Verifique as regras do Firestore."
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
          Aviso(
            id = doc.id,
            title = title,
            body = body,
            authorName = authorName,
            createdAt = createdAt,
          )
        }
        trySend(AvisosFeedState.Success(list))
      }
    }

    awaitClose { listener.remove() }
  }

  override suspend fun publishAviso(title: String, body: String, authorName: String): Result<Unit> {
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
      firestore.collection("avisos").add(data).await()
      Result.success(Unit)
    } catch (_: Exception) {
      Result.failure(Exception("Não foi possível publicar o aviso. Tente novamente."))
    }
  }
}

class FakeAvisosRepository(
  initialAvisos: List<Aviso> = emptyList(),
  var shouldFailPublish: Boolean = false,
  var shouldFailFeed: Boolean = false,
) : AvisosRepository {
  private val _avisos = MutableStateFlow(initialAvisos)

  override fun getAvisosFeed(): Flow<AvisosFeedState> = callbackFlow {
    if (shouldFailFeed) {
      trySend(AvisosFeedState.Error("Não foi possível carregar os avisos."))
    } else {
      trySend(AvisosFeedState.Success(_avisos.value))
    }
    awaitClose {}
  }

  override suspend fun publishAviso(title: String, body: String, authorName: String): Result<Unit> {
    if (shouldFailPublish) {
      return Result.failure(Exception("Não foi possível publicar o aviso. Tente novamente."))
    }
    val newAviso = Aviso(
      id = "fake-${System.currentTimeMillis()}",
      title = title.trim(),
      body = body.trim(),
      authorName = authorName,
      createdAt = Date(),
    )
    _avisos.value = listOf(newAviso) + _avisos.value
    return Result.success(Unit)
  }
}
