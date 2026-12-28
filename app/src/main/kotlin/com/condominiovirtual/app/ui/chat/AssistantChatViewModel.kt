package com.condominiovirtual.app.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.condominiovirtual.app.data.AssistantRepository
import com.condominiovirtual.app.data.ChatCacheStore
import com.condominiovirtual.app.data.ChatMessage
import com.condominiovirtual.app.data.CondominioRepository
import com.condominiovirtual.app.data.InMemoryChatCacheStore
import com.condominiovirtual.app.data.MessageSender
import com.condominiovirtual.app.data.ResidentProfile
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AssistantChatUiState(
  val messages: List<ChatMessage> = CondominioRepository.initialChatMessages(),
  val draftMessage: String = "",
  val isAssistantTyping: Boolean = false,
  val rateLimitError: String? = null,
)

class AssistantChatViewModel(
  private val assistantRepository: AssistantRepository = CondominioRepository.assistantRepository,
  private val resident: ResidentProfile = CondominioRepository.defaultResident,
  private val chatCacheStore: ChatCacheStore = InMemoryChatCacheStore(),
) : ViewModel() {
  private val cacheKey: String = resident.code.ifBlank { resident.name.ifBlank { "default" } }

  private val _uiState = MutableStateFlow(
    AssistantChatUiState(
      messages = chatCacheStore.loadAssistantMessages(cacheKey).ifEmpty {
        CondominioRepository.initialChatMessages(resident.name)
      },
    ),
  )
  val uiState: StateFlow<AssistantChatUiState> = _uiState.asStateFlow()

  private var lastMessageTimestampMs: Long = 0L

  init {
    viewModelScope.launch {
      assistantRepository.loadKnowledgeBaseAndModelName()
    }
  }

  fun onDraftChange(newText: String) {
    val capped = newText.take(500)
    _uiState.update { it.copy(draftMessage = capped, rateLimitError = null) }
  }

  fun sendMessage() {
    val state = _uiState.value
    if (state.isAssistantTyping) return

    val trimmed = state.draftMessage.trim()
    if (trimmed.isEmpty()) return

    val now = System.currentTimeMillis()
    if (now - lastMessageTimestampMs < 3000L) {
      _uiState.update {
        it.copy(rateLimitError = "Aguarde 3 segundos entre mensagens.")
      }
      return
    }
    lastMessageTimestampMs = now

    val residentMessage = ChatMessage(
      id = UUID.randomUUID().toString(),
      sender = MessageSender.RESIDENT,
      text = trimmed,
      timestamp = CondominioRepository.currentTimeFormatted(),
      createdAtMs = now,
    )

    val currentHistory = state.messages
    val withResident = currentHistory + residentMessage
    _uiState.update {
      it.copy(
        messages = withResident,
        draftMessage = "",
        isAssistantTyping = true,
        rateLimitError = null,
      )
    }
    chatCacheStore.saveAssistantMessages(cacheKey, withResident, now)

    viewModelScope.launch {
      val result = assistantRepository.generateAssistantResponse(currentHistory, trimmed)
      val replyText = result.fold(
        onSuccess = { it },
        onFailure = { it.message ?: "Não foi possível obter resposta. Tente novamente." },
      )

      val replyNow = System.currentTimeMillis()
      val assistantMessage = ChatMessage(
        id = UUID.randomUUID().toString(),
        sender = MessageSender.ASSISTANT,
        text = replyText,
        timestamp = CondominioRepository.currentTimeFormatted(),
        createdAtMs = replyNow,
      )

      _uiState.update {
        val updated = it.messages + assistantMessage
        chatCacheStore.saveAssistantMessages(cacheKey, updated, replyNow)
        it.copy(
          messages = updated,
          isAssistantTyping = false,
        )
      }
    }
  }
}
