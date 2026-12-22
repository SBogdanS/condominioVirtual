package com.condominiovirtual.app.ui.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.condominiovirtual.app.data.AuthRepository
import com.condominiovirtual.app.data.CondominioRepository
import com.condominiovirtual.app.data.LoginResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LoginUiState(
  val invitationCode: String = "",
  val isLoading: Boolean = false,
  val codeError: String? = null,
)

class LoginViewModel(
  private val authRepository: AuthRepository = CondominioRepository.authRepository,
) : ViewModel() {
  private val _uiState = MutableStateFlow(LoginUiState())
  val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

  fun onInvitationCodeChange(input: String) {
    val formatted = input.uppercase().filter { !it.isWhitespace() }
    _uiState.update {
      it.copy(
        invitationCode = formatted,
        codeError = null,
      )
    }
  }

  fun onLoginClick(onSuccess: () -> Unit) {
    val code = _uiState.value.invitationCode
    if (code.isBlank()) {
      _uiState.update {
        it.copy(codeError = "Introduza o código de convite.")
      }
      return
    }

    _uiState.update {
      it.copy(
        isLoading = true,
        codeError = null,
      )
    }

    viewModelScope.launch {
      when (val result = authRepository.loginWithInvitationCode(code)) {
        is LoginResult.Success -> {
          _uiState.update { it.copy(isLoading = false) }
          onSuccess()
        }
        is LoginResult.Error -> {
          _uiState.update {
            it.copy(
              isLoading = false,
              codeError = result.message,
            )
          }
        }
      }
    }
  }
}
