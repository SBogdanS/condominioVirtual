package com.condominiovirtual.app.data

import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

interface ConfigRepository {
  suspend fun getWhatsappGroupUrl(): Result<String?>
}

class FirestoreConfigRepository : ConfigRepository {
  private val firestore: FirebaseFirestore get() = FirebaseFirestore.getInstance()

  override suspend fun getWhatsappGroupUrl(): Result<String?> {
    return try {
      val documentSnapshot = firestore.collection("config").document("app").get().await()
      if (documentSnapshot.exists()) {
        Result.success(documentSnapshot.getString("whatsappGroupUrl"))
      } else {
        Result.success(null)
      }
    } catch (e: Exception) {
      Result.failure(e)
    }
  }
}

class FakeConfigRepository(
  var urlResult: Result<String?> = Result.success("https://chat.whatsapp.com/EXAMPLE"),
) : ConfigRepository {
  override suspend fun getWhatsappGroupUrl(): Result<String?> {
    return urlResult
  }
}
