package com.condominiovirtual.app.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.condominiovirtual.app.data.AdminAgentRepository
import com.condominiovirtual.app.data.AdminChatMessage
import com.condominiovirtual.app.data.AdminRepository
import com.condominiovirtual.app.data.AvisosRepository
import com.condominiovirtual.app.data.ChatCacheStore
import com.condominiovirtual.app.data.CondominioRepository
import com.condominiovirtual.app.data.InMemoryChatCacheStore
import com.condominiovirtual.app.data.MessageSender
import com.condominiovirtual.app.data.ProposedAction
import com.condominiovirtual.app.data.ResidentProfile
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AdminChatUiState(
  val messages: List<AdminChatMessage> = listOf(
    AdminChatMessage(
      id = "admin-msg-1",
      sender = MessageSender.ASSISTANT,
      text = "Olá, administrador! Em que posso ajudar na gestão do condomínio hoje?",
      timestamp = "10:00",
    ),
  ),
  val draftMessage: String = "",
  val isAgentTyping: Boolean = false,
  val rateLimitError: String? = null,
  val newCreatedCode: String? = null,
  val ambiguousNotice: String? = null,
)

class AdminChatViewModel(
  private val adminProfile: ResidentProfile = CondominioRepository.defaultResident.copy(role = "admin"),
  private val adminRepository: AdminRepository = CondominioRepository.adminRepository,
  private val adminAgentRepository: AdminAgentRepository = CondominioRepository.adminAgentRepository,
  private val avisosRepository: AvisosRepository = CondominioRepository.avisosRepository,
  private val chatCacheStore: ChatCacheStore = InMemoryChatCacheStore(),
) : ViewModel() {

  private val cacheKey: String = adminProfile.code.ifBlank { adminProfile.name.ifBlank { "admin" } }

  private val _uiState = MutableStateFlow(
    AdminChatUiState(
      messages = chatCacheStore.loadAdminMessages(cacheKey).ifEmpty {
        AdminChatUiState().messages
      },
    ),
  )
  val uiState: StateFlow<AdminChatUiState> = _uiState.asStateFlow()

  private var lastMessageTimestampMs: Long = 0L

  fun onDraftChange(newText: String) {
    val capped = newText.take(1000)
    _uiState.update { it.copy(draftMessage = capped, rateLimitError = null) }
  }

  fun sendMessage() {
    if (!adminProfile.isAdmin) return
    val state = _uiState.value
    if (state.isAgentTyping) return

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

    val residentMsg = AdminChatMessage(
      id = UUID.randomUUID().toString(),
      sender = MessageSender.RESIDENT,
      text = trimmed,
      timestamp = CondominioRepository.currentTimeFormatted(),
      createdAtMs = now,
    )

    val previousHistory = state.messages
    val withResident = previousHistory + residentMsg
    _uiState.update {
      it.copy(
        messages = withResident,
        draftMessage = "",
        isAgentTyping = true,
        rateLimitError = null,
      )
    }
    chatCacheStore.saveAdminMessages(cacheKey, withResident, now)

    viewModelScope.launch {
      val result = adminAgentRepository.processAdminMessage(previousHistory, trimmed)
      result.fold(
        onSuccess = { replyMsg ->
          _uiState.update {
            val updated = it.messages + replyMsg
            chatCacheStore.saveAdminMessages(cacheKey, updated)
            it.copy(
              messages = updated,
              isAgentTyping = false,
            )
          }
        },
        onFailure = {
          val errorMsg = AdminChatMessage(
            id = UUID.randomUUID().toString(),
            sender = MessageSender.ASSISTANT,
            text = "Não foi possível preparar essa ação. Tente reformular.",
            timestamp = CondominioRepository.currentTimeFormatted(),
          )
          _uiState.update {
            val updated = it.messages + errorMsg
            chatCacheStore.saveAdminMessages(cacheKey, updated)
            it.copy(
              messages = updated,
              isAgentTyping = false,
            )
          }
        },
      )
    }
  }

  fun confirmAction(messageId: String, action: ProposedAction) {
    if (!adminProfile.isAdmin) return
    if (_uiState.value.isAgentTyping) return
    val callId = _uiState.value.messages.find { it.id == messageId }?.functionCallId
    _uiState.update { it.copy(isAgentTyping = true) }

    viewModelScope.launch {
      when (action) {
        is ProposedAction.AddResident -> {
          val result = adminRepository.createResident(action.name, action.apartment)
          result.fold(
            onSuccess = { code ->
              markActionCompleted(messageId, "Confirmado")
              _uiState.update { it.copy(newCreatedCode = code) }
              sendAgentResult(action.functionName, "ok", callId)
              _uiState.update { it.copy(isAgentTyping = false) }
            },
            onFailure = { e ->
              markActionCompleted(messageId, "Erro")
              sendAgentResult(action.functionName, "error", callId, e.message)
              _uiState.update { it.copy(isAgentTyping = false) }
            },
          )
        }
        is ProposedAction.SetResidentActive -> {
          val searchResult = adminRepository.findResidents(action.name, action.apartment)
          searchResult.fold(
            onSuccess = { matches ->
              if (matches.isEmpty()) {
                markActionCompleted(messageId, "Não encontrado")
                _uiState.update { it.copy(ambiguousNotice = "Morador não encontrado.") }
                sendAgentResult(action.functionName, "not_found", callId)
                _uiState.update { it.copy(isAgentTyping = false) }
              } else if (matches.size > 1) {
                val candidatesList = matches.joinToString("\n") { "• ${it.name} — ${it.apartment}" }
                val notice = "Encontrados ${matches.size} moradores com este nome/apartamento:\n$candidatesList\n\nPor favor seja mais específico."
                markActionCompleted(messageId, "Ambíguo")
                _uiState.update { it.copy(ambiguousNotice = notice) }
                sendAgentResult(action.functionName, "ambiguous", callId)
                _uiState.update { it.copy(isAgentTyping = false) }
              } else {
                val target = matches.first()
                val updateResult = adminRepository.setResidentActive(target.code, action.active)
                updateResult.fold(
                  onSuccess = {
                    markActionCompleted(messageId, "Confirmado")
                    sendAgentResult(action.functionName, "ok", callId)
                    _uiState.update { it.copy(isAgentTyping = false) }
                  },
                  onFailure = { e ->
                    markActionCompleted(messageId, "Erro")
                    sendAgentResult(action.functionName, "error", callId, e.message)
                    _uiState.update { it.copy(isAgentTyping = false) }
                  },
                )
              }
            },
            onFailure = { e ->
              markActionCompleted(messageId, "Erro")
              sendAgentResult(action.functionName, "error", callId, e.message)
              _uiState.update { it.copy(isAgentTyping = false) }
            },
          )
        }
        is ProposedAction.SaveKnowledge -> {
          val result = adminRepository.saveKnowledge(action.title, action.text)
          result.fold(
            onSuccess = {
              markActionCompleted(messageId, "Confirmado")
              sendAgentResult(action.functionName, "ok", callId)
              _uiState.update { it.copy(isAgentTyping = false) }
            },
            onFailure = { e ->
              markActionCompleted(messageId, "Erro")
              sendAgentResult(action.functionName, "error", callId, e.message)
              _uiState.update { it.copy(isAgentTyping = false) }
            },
          )
        }
        is ProposedAction.SetWhatsappUrl -> {
          val result = adminRepository.setWhatsappUrl(action.url)
          result.fold(
            onSuccess = {
              markActionCompleted(messageId, "Confirmado")
              sendAgentResult(action.functionName, "ok", callId)
              _uiState.update { it.copy(isAgentTyping = false) }
            },
            onFailure = { e ->
              markActionCompleted(messageId, "Erro")
              sendAgentResult(action.functionName, "error", callId, e.message)
              _uiState.update { it.copy(isAgentTyping = false) }
            },
          )
        }
        is ProposedAction.PublishAviso -> {
          val result = avisosRepository.publishAviso(
            title = action.title,
            body = action.body,
            authorName = adminProfile.name,
            authorCode = adminProfile.code,
            authorApartment = adminProfile.apartment,
          )
          result.fold(
            onSuccess = {
              adminRepository.writeLog("publishAviso", "Publicado aviso: ${action.title}")
              markActionCompleted(messageId, "Confirmado")
              sendAgentResult(action.functionName, "ok", callId)
              _uiState.update { it.copy(isAgentTyping = false) }
            },
            onFailure = { e ->
              markActionCompleted(messageId, "Erro")
              sendAgentResult(action.functionName, "error", callId, e.message)
              _uiState.update { it.copy(isAgentTyping = false) }
            },
          )
        }
      }
    }
  }

  fun cancelAction(messageId: String, functionName: String) {
    if (!adminProfile.isAdmin) return
    if (_uiState.value.isAgentTyping) return
    val callId = _uiState.value.messages.find { it.id == messageId }?.functionCallId
    markActionCompleted(messageId, "Cancelado")
    _uiState.update { it.copy(isAgentTyping = true) }
    viewModelScope.launch {
      sendAgentResult(functionName, "cancelled", callId)
      _uiState.update { it.copy(isAgentTyping = false) }
    }
  }

  fun dismissCodeDialog() {
    _uiState.update { it.copy(newCreatedCode = null) }
  }

  fun dismissAmbiguousNotice() {
    _uiState.update { it.copy(ambiguousNotice = null) }
  }

  private fun markActionCompleted(messageId: String, resultText: String) {
    _uiState.update { state ->
      val updated = state.messages.map { msg ->
        if (msg.id == messageId) {
          msg.copy(actionCompleted = true, actionResultText = resultText)
        } else {
          msg
        }
      }
      chatCacheStore.saveAdminMessages(cacheKey, updated)
      state.copy(messages = updated)
    }
  }

  private suspend fun sendAgentResult(
    functionName: String,
    status: String,
    functionCallId: String? = null,
    detail: String? = null,
  ) {
    val result = adminAgentRepository.sendFunctionResult(
      history = _uiState.value.messages,
      functionName = functionName,
      status = status,
      functionCallId = functionCallId,
      detail = detail,
    )
    result.onSuccess { reply ->
      _uiState.update { state ->
        val updated = state.messages + reply
        chatCacheStore.saveAdminMessages(cacheKey, updated)
        state.copy(messages = updated)
      }
    }
  }
}
