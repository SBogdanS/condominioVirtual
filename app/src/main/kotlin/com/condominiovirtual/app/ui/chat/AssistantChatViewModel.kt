package com.condominiovirtual.app.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.condominiovirtual.app.data.AssistantRepository
import com.condominiovirtual.app.data.ChatMessage
import com.condominiovirtual.app.data.CondominioRepository
import com.condominiovirtual.app.data.MessageSender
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
) : ViewModel() {
  private val _uiState = MutableStateFlow(AssistantChatUiState())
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
    )

    val currentHistory = state.messages
    _uiState.update {
      it.copy(
        messages = currentHistory + residentMessage,
        draftMessage = "",
        isAssistantTyping = true,
        rateLimitError = null,
      )
    }

    viewModelScope.launch {
      val result = assistantRepository.generateAssistantResponse(currentHistory, trimmed)
      val replyText = result.fold(
        onSuccess = { it },
        onFailure = { it.message ?: "Não foi possível obter resposta. Tente novamente." },
      )

      val assistantMessage = ChatMessage(
        id = UUID.randomUUID().toString(),
        sender = MessageSender.ASSISTANT,
        text = replyText,
        timestamp = CondominioRepository.currentTimeFormatted(),
      )

      _uiState.update {
        it.copy(
          messages = it.messages + assistantMessage,
          isAssistantTyping = false,
        )
      }
    }
  }
}
