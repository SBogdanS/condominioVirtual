package com.condominiovirtual.app.ui.login

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class LoginUiState(
  val phoneDigits: String = "",
  val smsCodeDigits: String = "",
  val isCodeSent: Boolean = false,
  val phoneError: String? = null,
  val codeError: String? = null,
)

class LoginViewModel : ViewModel() {
  private val _uiState = MutableStateFlow(LoginUiState())
  val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

  fun onPhoneChange(input: String) {
    val digits = input.filter { it.isDigit() }.take(12)
    _uiState.update {
      it.copy(
        phoneDigits = digits,
        phoneError = null,
      )
    }
  }

  fun onSmsCodeChange(input: String) {
    val digits = input.filter { it.isDigit() }.take(6)
    _uiState.update {
      it.copy(
        smsCodeDigits = digits,
        codeError = null,
      )
    }
  }

  fun onSendCodeClick() {
    val currentDigits = _uiState.value.phoneDigits
    if (currentDigits.length < 9) {
      _uiState.update {
        it.copy(
          phoneError = "Introduza o número de telemóvel (mínimo 9 dígitos).",
        )
      }
      return
    }
    _uiState.update {
      it.copy(
        isCodeSent = true,
        phoneError = null,
      )
    }
  }

  fun onLoginClick(onSuccess: () -> Unit) {
    val currentCode = _uiState.value.smsCodeDigits
    if (currentCode.length != 6) {
      _uiState.update {
        it.copy(
          codeError = "Introduza o código de 6 dígitos recebido por SMS.",
        )
      }
      return
    }
    _uiState.update { it.copy(codeError = null) }
    onSuccess()
  }
}
