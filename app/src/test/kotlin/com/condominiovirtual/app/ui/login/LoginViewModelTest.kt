package com.condominiovirtual.app.ui.login

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LoginViewModelTest {
  @Test
  fun onPhoneChange_filtersNonDigitsAndCapsLength() {
    val viewModel = LoginViewModel()
    viewModel.onPhoneChange("912-345 67890123")
    assertEquals("912345678901", viewModel.uiState.value.phoneDigits)
  }

  @Test
  fun onSendCodeClick_requiresAtLeastNineDigits() {
    val viewModel = LoginViewModel()
    viewModel.onPhoneChange("91234")
    viewModel.onSendCodeClick()

    assertFalse(viewModel.uiState.value.isCodeSent)
    assertNotNull(viewModel.uiState.value.phoneError)
  }

  @Test
  fun onSendCodeClick_withValidPhone_marksCodeSent() {
    val viewModel = LoginViewModel()
    viewModel.onPhoneChange("912345678")
    viewModel.onSendCodeClick()

    assertTrue(viewModel.uiState.value.isCodeSent)
    assertNull(viewModel.uiState.value.phoneError)
  }

  @Test
  fun onLoginClick_requiresSixDigitCode() {
    val viewModel = LoginViewModel()
    var loggedIn = false

    viewModel.onSmsCodeChange("123")
    viewModel.onLoginClick { loggedIn = true }

    assertFalse(loggedIn)
    assertNotNull(viewModel.uiState.value.codeError)

    viewModel.onSmsCodeChange("123456")
    viewModel.onLoginClick { loggedIn = true }

    assertTrue(loggedIn)
    assertNull(viewModel.uiState.value.codeError)
  }
}
