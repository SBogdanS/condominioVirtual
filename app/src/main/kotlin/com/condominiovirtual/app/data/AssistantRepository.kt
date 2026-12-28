package com.condominiovirtual.app.data

import android.util.Log
import com.condominiovirtual.app.DEFAULT_ASSISTANT_MODEL
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.content
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

interface AssistantRepository {
  suspend fun loadKnowledgeBaseAndModelName(): String
  suspend fun generateAssistantResponse(
    history: List<ChatMessage>,
    userPrompt: String,
  ): Result<String>
}

class FirebaseAssistantRepository : AssistantRepository {
  private val firestore: FirebaseFirestore get() = FirebaseFirestore.getInstance()
  private var cachedSystemInstruction: String? = null
  private var cachedModelName: String? = null

  override suspend fun loadKnowledgeBaseAndModelName(): String {
    return try {
      val configDoc = firestore.collection("config").document("app").get().await()
      val modelName = configDoc.getString("assistantModel")?.takeIf { it.isNotBlank() }
        ?: DEFAULT_ASSISTANT_MODEL
      cachedModelName = modelName

      val snapshot = firestore.collection("knowledge").get().await()
      val docs = snapshot.documents.mapNotNull { doc ->
        val title = doc.getString("title") ?: ""
        val text = doc.getString("text") ?: ""
        val order = doc.getLong("order") ?: 0L
        if (title.isBlank() && text.isBlank()) null
        else KnowledgeDocument(id = doc.id, title = title, text = text, order = order)
      }.sortedBy { it.order }

      val instruction = SystemInstructionBuilder.buildSystemInstruction(docs)
      cachedSystemInstruction = instruction
      modelName
    } catch (e: Exception) {
      Log.e("FirebaseAssistantRepo", "Failed to load knowledge base", e)
      cachedModelName = DEFAULT_ASSISTANT_MODEL
      cachedSystemInstruction = SystemInstructionBuilder.buildSystemInstruction(emptyList())
      DEFAULT_ASSISTANT_MODEL
    }
  }

  override suspend fun generateAssistantResponse(
    history: List<ChatMessage>,
    userPrompt: String,
  ): Result<String> {
    val modelName = cachedModelName ?: loadKnowledgeBaseAndModelName()
    val systemInstruction = cachedSystemInstruction
      ?: SystemInstructionBuilder.buildSystemInstruction(emptyList())

    val prompt = userPrompt.trim()
    if (prompt.isBlank()) {
      return Result.failure(IllegalArgumentException("Prompt vazio."))
    }

    return try {
      val generativeModel = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
        modelName = modelName,
        systemInstruction = content { text(systemInstruction) },
      )

      val recentHistory = history.takeLast(10)
      var historyContent = recentHistory.map { msg ->
        content(role = if (msg.sender == MessageSender.RESIDENT) "user" else "model") {
          text(msg.text)
        }
      }

      // Gemini requires chat history to start with a "user" message
      while (historyContent.isNotEmpty() && historyContent.first().role == "model") {
        historyContent = historyContent.drop(1)
      }

      val chat = generativeModel.startChat(history = historyContent)
      val response = chat.sendMessage(prompt)
      val replyText = response.text?.trim()

      if (!replyText.isNullOrBlank()) {
        Result.success(replyText)
      } else {
        Result.success("Não tenho essa informação. Contacte a administração.")
      }
    } catch (e: Exception) {
      Log.e("FirebaseAssistantRepo", "Gemini API error: ${e.message}", e)
      val msg = e.message?.lowercase() ?: ""
      val errorText = when {
        msg.contains("network") || msg.contains("unavailable") || msg.contains("connect") ->
          "Sem ligação. Tente novamente."
        msg.contains("429") || msg.contains("quota") || msg.contains("resource_exhausted") || msg.contains("rate") ->
          "O assistente está ocupado. Tente mais tarde."
        else ->
          "Não foi possível obter resposta. Tente novamente."
      }
      Result.failure(Exception(errorText))
    }
  }
}

class FakeAssistantRepository(
  var mockReply: String = "Resposta de teste do assistente.",
  var shouldFailNetwork: Boolean = false,
  var shouldFailQuota: Boolean = false,
  var shouldFailGeneric: Boolean = false,
  var mockModelName: String = DEFAULT_ASSISTANT_MODEL,
  var mockDocuments: List<KnowledgeDocument> = emptyList(),
) : AssistantRepository {

  override suspend fun loadKnowledgeBaseAndModelName(): String {
    return mockModelName
  }

  override suspend fun generateAssistantResponse(
    history: List<ChatMessage>,
    userPrompt: String,
  ): Result<String> {
    if (shouldFailNetwork) {
      return Result.failure(Exception("Sem ligação. Tente novamente."))
    }
    if (shouldFailQuota) {
      return Result.failure(Exception("O assistente está ocupado. Tente mais tarde."))
    }
    if (shouldFailGeneric) {
      return Result.failure(Exception("Não foi possível obter resposta. Tente novamente."))
    }

    if (mockDocuments.isEmpty() && !mockReply.contains("base de conhecimento")) {
      return Result.success("A minha base de conhecimento ainda não está preenchida. Contacte a administração.")
    }

    return Result.success(mockReply)
  }
}
