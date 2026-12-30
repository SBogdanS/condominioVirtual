package com.condominiovirtual.app.data

import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

interface ConfigRepository {
  suspend fun getWhatsappGroupUrl(): Result<String?>
  suspend fun getPrivacyPolicy(): Result<String?>
}

class FirestoreConfigRepository(
  private val onAccessDenied: suspend () -> Unit = { CondominioRepository.authRepository.handleAccessDenied() },
) : ConfigRepository {
  private val firestore: FirebaseFirestore get() = FirebaseFirestore.getInstance()

  override suspend fun getWhatsappGroupUrl(): Result<String?> {
    return try {
      val documentSnapshot = firestore.collection("config").document("app").get().await()
      if (documentSnapshot.exists()) {
        Result.success(documentSnapshot.getString("whatsappGroupUrl"))
      } else {
        Result.success(null)
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (AuthMessages.isPermissionDenied(e)) {
        onAccessDenied()
      }
      Result.failure(e)
    }
  }

  override suspend fun getPrivacyPolicy(): Result<String?> {
    return try {
      val documentSnapshot = firestore.collection("config").document("privacy").get().await()
      if (documentSnapshot.exists()) {
        Result.success(documentSnapshot.getString("text"))
      } else {
        Result.success(null)
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }
}

class FakeConfigRepository(
  var urlResult: Result<String?> = Result.success("https://chat.whatsapp.com/EXAMPLE"),
  var privacyResult: Result<String?> = Result.success(null),
) : ConfigRepository {
  override suspend fun getWhatsappGroupUrl(): Result<String?> {
    return urlResult
  }

  override suspend fun getPrivacyPolicy(): Result<String?> {
    return privacyResult
  }
}
