package com.condominiovirtual.app.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.condominiovirtual.app.data.AdminAgentException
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
    )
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

  private val cacheKey: String = adminProfile.code.ifBlank { adminProfile.name.ifBlank { "admin_default" } }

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
    val updatedMessages = previousHistory + residentMsg
    _uiState.update {
      it.copy(
        messages = updatedMessages,
        draftMessage = "",
        isAgentTyping = true,
        rateLimitError = null,
      )
    }
    chatCacheStore.saveAdminMessages(cacheKey, updatedMessages, now)

    viewModelScope.launch {
      val result = adminAgentRepository.processAdminMessage(previousHistory, trimmed)
      result.fold(
        onSuccess = { replyMsg ->
          _uiState.update {
            val withReply = it.messages + replyMsg
            chatCacheStore.saveAdminMessages(cacheKey, withReply)
            it.copy(
              messages = withReply,
              isAgentTyping = false,
            )
          }
        },
        onFailure = { e ->
          val errorText = if (e is AdminAgentException) {
            e.userMessage
          } else {
            "Não foi possível preparar essa ação. Tente reformular."
          }
          val errorMsg = AdminChatMessage(
            id = UUID.randomUUID().toString(),
            sender = MessageSender.ASSISTANT,
            text = errorText,
            timestamp = CondominioRepository.currentTimeFormatted(),
          )
          _uiState.update {
            val withError = it.messages + errorMsg
            chatCacheStore.saveAdminMessages(cacheKey, withError)
            it.copy(
              messages = withError,
              isAgentTyping = false,
            )
          }
        },
      )
    }
  }

  fun confirmAction(messageId: String, action: ProposedAction) {
    if (!adminProfile.isAdmin) return
    markActionCompleted(messageId, "Confirmado")
    _uiState.update { it.copy(isAgentTyping = true) }

    viewModelScope.launch {
      when (action) {
        is ProposedAction.AddResident -> {
          val result = adminRepository.createResident(action.name, action.apartment)
          result.fold(
            onSuccess = { code ->
              _uiState.update { it.copy(newCreatedCode = code, isAgentTyping = false) }
              sendAgentResult("addResident", "ok")
            },
            onFailure = { e ->
              _uiState.update { it.copy(isAgentTyping = false) }
              sendAgentResult("addResident", "error")
            },
          )
        }
        is ProposedAction.SetResidentActive -> {
          val searchResult = adminRepository.findResidents(action.name, action.apartment)
          val matches = searchResult.getOrDefault(emptyList())
          if (matches.isEmpty()) {
            _uiState.update { it.copy(isAgentTyping = false, ambiguousNotice = "Morador não encontrado.") }
            sendAgentResult("setResidentActive", "not_found")
          } else if (matches.size > 1) {
            val notice = "Encontrados ${matches.size} moradores com este nome/apartamento. Seja mais específico."
            _uiState.update { it.copy(isAgentTyping = false, ambiguousNotice = notice) }
            sendAgentResult("setResidentActive", "ambiguous")
          } else {
            val target = matches.first()
            val updateResult = adminRepository.setResidentActive(target.code, action.active)
            updateResult.fold(
              onSuccess = {
                _uiState.update { it.copy(isAgentTyping = false) }
                sendAgentResult("setResidentActive", "ok")
              },
              onFailure = {
                _uiState.update { it.copy(isAgentTyping = false) }
                sendAgentResult("setResidentActive", "error")
              },
            )
          }
        }
        is ProposedAction.ResetResidentCode -> {
          val searchResult = adminRepository.findResidents(action.name, action.apartment)
          val matches = searchResult.getOrDefault(emptyList())
          if (matches.isEmpty()) {
            _uiState.update { it.copy(isAgentTyping = false, ambiguousNotice = "Morador não encontrado.") }
            sendAgentResult("resetResidentCode", "not_found")
          } else if (matches.size > 1) {
            val notice = "Encontrados ${matches.size} moradores com este nome/apartamento. Seja mais específico."
            _uiState.update { it.copy(isAgentTyping = false, ambiguousNotice = notice) }
            sendAgentResult("resetResidentCode", "ambiguous")
          } else {
            val target = matches.first()
            val resetResult = adminRepository.resetResidentCode(target.code, action.name, action.apartment)
            resetResult.fold(
              onSuccess = { newCode ->
                _uiState.update { it.copy(newCreatedCode = newCode, isAgentTyping = false) }
                sendAgentResult("resetResidentCode", "ok")
              },
              onFailure = {
                _uiState.update { it.copy(isAgentTyping = false) }
                sendAgentResult("resetResidentCode", "error")
              },
            )
          }
        }
        is ProposedAction.UnbindDevice -> {
          val searchResult = adminRepository.findResidents(action.name, action.apartment)
          val matches = searchResult.getOrDefault(emptyList())
          if (matches.isEmpty()) {
            _uiState.update { it.copy(isAgentTyping = false, ambiguousNotice = "Morador não encontrado.") }
            sendAgentResult("unbindDevice", "not_found")
          } else if (matches.size > 1) {
            val notice = "Encontrados ${matches.size} moradores com este nome/apartamento. Seja mais específico."
            _uiState.update { it.copy(isAgentTyping = false, ambiguousNotice = notice) }
            sendAgentResult("unbindDevice", "ambiguous")
          } else {
            val target = matches.first()
            if (target.isAdmin) {
              _uiState.update {
                it.copy(
                  isAgentTyping = false,
                  ambiguousNotice = "Não é possível libertar o telemóvel de administradores.",
                )
              }
              sendAgentResult("unbindDevice", "error")
            } else {
              val unbindResult = adminRepository.unbindDevice(target.code)
              unbindResult.fold(
                onSuccess = {
                  _uiState.update { it.copy(isAgentTyping = false) }
                  sendAgentResult("unbindDevice", "ok")
                },
                onFailure = { error ->
                  _uiState.update {
                    it.copy(
                      isAgentTyping = false,
                      ambiguousNotice = error.message,
                    )
                  }
                  sendAgentResult("unbindDevice", "error")
                },
              )
            }
          }
        }
        is ProposedAction.DeleteResident -> {
          val searchResult = adminRepository.findResidents(action.name, action.apartment)
          val matches = searchResult.getOrDefault(emptyList())
          if (matches.isEmpty()) {
            _uiState.update { it.copy(isAgentTyping = false, ambiguousNotice = "Morador não encontrado.") }
            sendAgentResult("deleteResident", "not_found")
          } else if (matches.size > 1) {
            val notice = "Encontrados ${matches.size} moradores com este nome/apartamento. Seja mais específico."
            _uiState.update { it.copy(isAgentTyping = false, ambiguousNotice = notice) }
            sendAgentResult("deleteResident", "ambiguous")
          } else {
            val target = matches.first()
            if (target.isAdmin) {
              _uiState.update {
                it.copy(
                  isAgentTyping = false,
                  ambiguousNotice = "Não é possível eliminar contas de administradores.",
                )
              }
              sendAgentResult("deleteResident", "error")
            } else {
              val deleteResult = adminRepository.deleteResident(target.code, target.name, target.apartment)
              deleteResult.fold(
                onSuccess = {
                  _uiState.update { it.copy(isAgentTyping = false) }
                  sendAgentResult("deleteResident", "ok")
                },
                onFailure = { error ->
                  _uiState.update {
                    it.copy(
                      isAgentTyping = false,
                      ambiguousNotice = error.message,
                    )
                  }
                  sendAgentResult("deleteResident", "error")
                },
              )
            }
          }
        }
        is ProposedAction.SaveKnowledge -> {
          val result = adminRepository.saveKnowledge(action.title, action.text)
          _uiState.update { it.copy(isAgentTyping = false) }
          val status = if (result.isSuccess) "ok" else "error"
          sendAgentResult("saveKnowledge", status)
        }
        is ProposedAction.SetWhatsappUrl -> {
          val result = adminRepository.setWhatsappUrl(action.url)
          _uiState.update { it.copy(isAgentTyping = false) }
          val status = if (result.isSuccess) "ok" else "error"
          sendAgentResult("setWhatsappUrl", status)
        }
        is ProposedAction.PublishAviso -> {
          val result = avisosRepository.publishAviso(
            title = action.title,
            body = action.body,
            authorName = adminProfile.name,
            authorCode = adminProfile.code,
            authorApartment = adminProfile.apartment,
          )
          if (result.isSuccess) {
            adminRepository.writeLog("publishAviso", "Publicado aviso: ${action.title}")
          }
          _uiState.update { it.copy(isAgentTyping = false) }
          val status = if (result.isSuccess) "ok" else "error"
          sendAgentResult("publishAviso", status)
        }
      }
    }
  }

  fun cancelAction(messageId: String, functionName: String) {
    if (!adminProfile.isAdmin) return
    markActionCompleted(messageId, "Cancelado")
    viewModelScope.launch {
      sendAgentResult(functionName, "cancelled")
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

  private suspend fun sendAgentResult(functionName: String, status: String) {
    val result = adminAgentRepository.sendFunctionResult(_uiState.value.messages, functionName, status)
    result.onSuccess { reply ->
      _uiState.update { state ->
        val updated = state.messages + reply
        chatCacheStore.saveAdminMessages(cacheKey, updated)
        state.copy(messages = updated)
      }
    }
  }
}
