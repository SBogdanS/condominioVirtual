package com.condominiovirtual.app.ui.privacy

import com.condominiovirtual.app.data.FakeConfigRepository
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PrivacyViewModelTest {
  private val testDispatcher = StandardTestDispatcher()

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun loadPolicy_withConfiguredText_updatesStateWithText() = runTest {
    val repo = FakeConfigRepository(
      privacyResult = Result.success("  Política oficial do Condomínio Virtual.  "),
    )
    val viewModel = PrivacyViewModel(repo)
    advanceUntilIdle()

    val state = viewModel.uiState.value
    assertFalse(state.isLoading)
    assertFalse(state.loadFailed)
    assertEquals("Política oficial do Condomínio Virtual.", state.policyText)
  }

  @Test
  fun loadPolicy_whenBlankOrNull_setsPolicyTextNull() = runTest {
    val repo = FakeConfigRepository(
      privacyResult = Result.success("   "),
    )
    val viewModel = PrivacyViewModel(repo)
    advanceUntilIdle()

    val state = viewModel.uiState.value
    assertFalse(state.isLoading)
    assertFalse(state.loadFailed)
    assertNull(state.policyText)
  }

  @Test
  fun loadPolicy_whenRepositoryFails_setsLoadFailedTrue() = runTest {
    val repo = FakeConfigRepository(
      privacyResult = Result.failure(Exception("Sem ligação")),
    )
    val viewModel = PrivacyViewModel(repo)
    advanceUntilIdle()

    val state = viewModel.uiState.value
    assertFalse(state.isLoading)
    assertTrue(state.loadFailed)
    assertNull(state.policyText)
  }
}
