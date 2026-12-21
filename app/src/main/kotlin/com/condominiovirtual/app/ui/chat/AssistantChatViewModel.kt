package com.condominiovirtual.app.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.condominiovirtual.app.data.ChatMessage
import com.condominiovirtual.app.data.CondominioRepository
import com.condominiovirtual.app.data.MessageSender
import java.util.UUID
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AssistantChatUiState(
  val messages: List<ChatMessage> = CondominioRepository.initialChatMessages(),
  val draftMessage: String = "",
  val isAssistantTyping: Boolean = false,
)

class AssistantChatViewModel : ViewModel() {
  private val _uiState = MutableStateFlow(AssistantChatUiState())
  val uiState: StateFlow<AssistantChatUiState> = _uiState.asStateFlow()

  fun onDraftChange(newText: String) {
    _uiState.update { it.copy(draftMessage = newText) }
  }

  fun sendMessage() {
    val trimmed = _uiState.value.draftMessage.trim()
    if (trimmed.isEmpty()) return

    val residentMessage = ChatMessage(
      id = UUID.randomUUID().toString(),
      sender = MessageSender.RESIDENT,
      text = trimmed,
      timestamp = CondominioRepository.currentTimeFormatted(),
    )

    _uiState.update { state ->
      state.copy(
        messages = state.messages + residentMessage,
        draftMessage = "",
        isAssistantTyping = true,
      )
    }

    viewModelScope.launch {
      delay(450L)
      val replyText = CondominioRepository.generateAssistantReply(trimmed)
      val assistantMessage = ChatMessage(
        id = UUID.randomUUID().toString(),
        sender = MessageSender.ASSISTANT,
        text = replyText,
        timestamp = CondominioRepository.currentTimeFormatted(),
      )
      _uiState.update { state ->
        state.copy(
          messages = state.messages + assistantMessage,
          isAssistantTyping = false,
        )
      }
    }
  }
}
