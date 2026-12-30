package com.condominiovirtual.app.data

import android.util.Log
import com.condominiovirtual.app.DEFAULT_ASSISTANT_MODEL
import com.condominiovirtual.app.FALLBACK_ASSISTANT_MODEL
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout

interface AssistantRepository {
  suspend fun loadKnowledgeBaseAndModelName(): String
  suspend fun generateAssistantResponse(
    history: List<ChatMessage>,
    userPrompt: String,
  ): Result<String>
}

class FirebaseAssistantRepository(
  private val onAccessDenied: suspend () -> Unit = { CondominioRepository.authRepository.handleAccessDenied() },
) : AssistantRepository {
  private val firestore: FirebaseFirestore get() = FirebaseFirestore.getInstance()
  private var cachedSystemInstruction: String? = null
  private var cachedModelName: String? = null

  private companion object {
    const val TAG = "FirebaseAssistantRepo"
    const val PRIMARY_TIMEOUT_MS = 25_000L
    const val FALLBACK_TIMEOUT_MS = 35_000L
    val RETIRED_MODEL_PREFIXES = listOf(
      "gemini-1.0",
      "gemini-1.5",
      "gemini-2.0",
      "gemini-2.5",
      "gemini-pro",
    )
    val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
    val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
    val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
      "unavailable",
      "overloaded",
      "high demand",
      "resource exhausted",
      "resource_exhausted",
      "quota",
      "rate limit",
      "too many requests",
      "deadline exceeded",
    )
  }

  private fun resolveModelName(rawModelName: String?): String {
    val candidate = rawModelName?.trim().orEmpty()
    if (candidate.isBlank()) return DEFAULT_ASSISTANT_MODEL
    val lower = candidate.lowercase()
    return if (RETIRED_MODEL_PREFIXES.any { lower.startsWith(it) }) {
      Log.w(TAG, "Ignoring retired model '$candidate' from config/app; using $DEFAULT_ASSISTANT_MODEL")
      DEFAULT_ASSISTANT_MODEL
    } else {
      candidate
    }
  }

  private fun thinkingLevelForModel(modelName: String): ThinkingLevel =
    if (modelName.lowercase().startsWith("gemini-3.5-flash-lite")) {
      ThinkingLevel.MINIMAL
    } else {
      ThinkingLevel.LOW
    }

  private fun createModel(modelName: String, systemInstruction: String): GenerativeModel =
    Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
      modelName = modelName,
      systemInstruction = content { text(systemInstruction) },
      generationConfig = generationConfig {
        thinkingConfig = thinkingConfig {
          thinkingLevel = thinkingLevelForModel(modelName)
        }
      },
    )

  private fun isTransientAiFailure(e: Exception): Boolean {
    if (e is RequestTimeoutException || e is QuotaExceededException) {
      return true
    }
    if (e is ServerException) {
      val message = e.message.orEmpty().lowercase()
      if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
        return false
      }
      return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
        TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
    }
    return false
  }

  override suspend fun loadKnowledgeBaseAndModelName(): String {
    var whatsappUrl = ""
    val modelName = try {
      val configDoc = firestore.collection("config").document("app").get().await()
      whatsappUrl = configDoc.getString("whatsappGroupUrl") ?: ""
      resolveModelName(configDoc.getString("assistantModel"))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (AuthMessages.isPermissionDenied(e)) onAccessDenied()
      Log.w(TAG, "Failed to load config/app", e)
      DEFAULT_ASSISTANT_MODEL
    }
    cachedModelName = modelName

    val docs = try {
      val snapshot = firestore.collection("knowledge").get().await()
      snapshot.documents.mapNotNull { doc ->
        val title = doc.getString("title") ?: ""
        val text = doc.getString("text") ?: ""
        val order = doc.getLong("order") ?: 0L
        if (title.isBlank() && text.isBlank()) null
        else KnowledgeDocument(id = doc.id, title = title, text = text, order = order)
      }.sortedBy { it.order }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (AuthMessages.isPermissionDenied(e)) onAccessDenied()
      Log.e(TAG, "Failed to load knowledge base", e)
      emptyList()
    }

    val avisos = try {
      val snapshot = firestore.collection("avisos")
        .orderBy("createdAt", Query.Direction.DESCENDING)
        .limit(20)
        .get()
        .await()
      snapshot.documents.map { doc ->
        Aviso(
          id = doc.id,
          title = doc.getString("title") ?: "",
          body = doc.getString("body") ?: "",
          authorName = doc.getString("authorName") ?: "",
          createdAt = doc.getTimestamp("createdAt")?.toDate(),
        )
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (AuthMessages.isPermissionDenied(e)) onAccessDenied()
      Log.w(TAG, "Failed to load avisos for resident assistant", e)
      emptyList()
    }

    val ocorrencias = try {
      val snapshot = firestore.collection("ocorrencias")
        .orderBy("createdAt", Query.Direction.DESCENDING)
        .limit(30)
        .get()
        .await()
      snapshot.documents.map { doc ->
        Ocorrencia(
          id = doc.id,
          category = doc.getString("category") ?: "",
          location = doc.getString("location") ?: "",
          description = doc.getString("description") ?: "",
          urgent = doc.getBoolean("urgent") ?: false,
          status = doc.getString("status") ?: "recebida",
          adminNote = doc.getString("adminNote") ?: "",
          createdAt = doc.getTimestamp("createdAt")?.toDate(),
        )
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (AuthMessages.isPermissionDenied(e)) onAccessDenied()
      Log.w(TAG, "Failed to load ocorrencias for resident assistant", e)
      emptyList()
    }

    cachedSystemInstruction = SystemInstructionBuilder.buildSystemInstruction(
      documents = docs,
      avisos = avisos,
      ocorrencias = ocorrencias,
      whatsappGroupUrl = whatsappUrl,
    )
    return modelName
  }

  override suspend fun generateAssistantResponse(
    history: List<ChatMessage>,
    userPrompt: String,
  ): Result<String> {
    val modelName = resolveModelName(cachedModelName ?: loadKnowledgeBaseAndModelName())
    val systemInstruction = cachedSystemInstruction
      ?: SystemInstructionBuilder.buildSystemInstruction(emptyList())

    val prompt = userPrompt.trim()
    if (prompt.isBlank()) {
      return Result.failure(IllegalArgumentException("Prompt vazio."))
    }

    // Gemini startChat requires history to begin with a 'user' message.
    val recentHistory = history.takeLast(10).dropWhile { it.sender != MessageSender.RESIDENT }
    val historyContent = recentHistory.map { msg ->
      content(role = if (msg.sender == MessageSender.RESIDENT) "user" else "model") {
        text(msg.text)
      }
    }

    suspend fun sendWithModel(targetModel: String): String? {
      val chat = createModel(targetModel, systemInstruction).startChat(history = historyContent)
      return chat.sendMessage(prompt).text?.trim()
    }

    return try {
      val replyText = try {
        withTimeout(PRIMARY_TIMEOUT_MS) { sendWithModel(modelName) }
      } catch (e: TimeoutCancellationException) {
        currentCoroutineContext().ensureActive()
        if (modelName == FALLBACK_ASSISTANT_MODEL) throw e
        Log.w(TAG, "Primary model '$modelName' timed out; falling back to '$FALLBACK_ASSISTANT_MODEL'", e)
        withTimeout(FALLBACK_TIMEOUT_MS) { sendWithModel(FALLBACK_ASSISTANT_MODEL) }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        if (modelName == FALLBACK_ASSISTANT_MODEL || !isTransientAiFailure(e)) throw e
        Log.w(TAG, "Primary model '$modelName' hit transient error; falling back to '$FALLBACK_ASSISTANT_MODEL'", e)
        withTimeout(FALLBACK_TIMEOUT_MS) { sendWithModel(FALLBACK_ASSISTANT_MODEL) }
      }

      if (!replyText.isNullOrBlank()) {
        Result.success(replyText)
      } else {
        Result.success("Não tenho essa informação. Contacte a administração.")
      }
    } catch (e: TimeoutCancellationException) {
      Log.e(TAG, "Gemini API timed out", e)
      Result.failure(Exception("O pedido demorou demasiado tempo. Tente novamente."))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(TAG, "Gemini API error: ${e.message}", e)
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
