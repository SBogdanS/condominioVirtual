package com.condominiovirtual.app.ui.login

import com.condominiovirtual.app.data.FakeAuthRepository
import com.condominiovirtual.app.data.ResidentProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelTest {
  private val testDispatcher = StandardTestDispatcher()
  private val fakeRepository = FakeAuthRepository(
    validResidents = mapOf(
      "K7M2QP" to ResidentProfile("Ana", "Apartamento 3.º Direito")
    )
  )

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun onInvitationCodeChange_formatsUppercaseAndRemovesWhitespace() {
    val viewModel = LoginViewModel(fakeRepository)
    viewModel.onInvitationCodeChange(" k7m 2qp ")
    assertEquals("K7M2QP", viewModel.uiState.value.invitationCode)
  }

  @Test
  fun onLoginClick_withEmptyCode_showsError() = runTest {
    val viewModel = LoginViewModel(fakeRepository)
    var loggedIn = false

    viewModel.onLoginClick { loggedIn = true }

    assertFalse(loggedIn)
    assertNotNull(viewModel.uiState.value.codeError)
    assertEquals("Introduza o código de convite.", viewModel.uiState.value.codeError)
  }

  @Test
  fun onLoginClick_withInvalidCode_showsError() = runTest {
    val viewModel = LoginViewModel(fakeRepository)
    var loggedIn = false

    viewModel.onInvitationCodeChange("WRONG123")
    viewModel.onLoginClick { loggedIn = true }
    advanceUntilIdle()

    assertFalse(loggedIn)
    assertNotNull(viewModel.uiState.value.codeError)
    assertEquals("Código inválido. Contacte a administração.", viewModel.uiState.value.codeError)
  }

  @Test
  fun onLoginClick_withValidCode_succeeds() = runTest {
    val viewModel = LoginViewModel(fakeRepository)
    var loggedIn = false

    viewModel.onInvitationCodeChange("K7M2QP")
    viewModel.onLoginClick { loggedIn = true }
    advanceUntilIdle()

    assertTrue(loggedIn)
    assertNull(viewModel.uiState.value.codeError)
  }
}
