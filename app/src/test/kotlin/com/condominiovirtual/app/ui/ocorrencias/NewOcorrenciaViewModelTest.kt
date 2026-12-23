package com.condominiovirtual.app.ui.ocorrencias

import com.condominiovirtual.app.data.FakeOcorrenciasRepository
import com.condominiovirtual.app.data.Ocorrencia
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
class NewOcorrenciaViewModelTest {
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
  fun selection_updatesCategoryAndLocation() {
    val viewModel = NewOcorrenciaViewModel(FakeOcorrenciasRepository())
    viewModel.onCategorySelect("elevador")
    viewModel.onLocationSelect("entrada")

    assertEquals("elevador", viewModel.uiState.value.selectedCategory)
    assertEquals("entrada", viewModel.uiState.value.selectedLocation)
  }

  @Test
  fun submit_withoutCategoryOrLocation_doesNothing() = runTest {
    val repository = FakeOcorrenciasRepository()
    val viewModel = NewOcorrenciaViewModel(repository)
    var successCalled = false

    viewModel.submitOcorrencia(ResidentProfile("Ana", "Apt 1")) { successCalled = true }
    advanceUntilIdle()

    assertFalse(successCalled)
  }

  @Test
  fun submit_withValidInputs_createsOcorrencia() = runTest {
    val repository = FakeOcorrenciasRepository()
    val viewModel = NewOcorrenciaViewModel(repository)
    var successCalled = false

    viewModel.onCategorySelect("elevador")
    viewModel.onLocationSelect("entrada")
    viewModel.onDescriptionChange("Elevador preso.")
    viewModel.onUrgentToggle(true)

    viewModel.submitOcorrencia(ResidentProfile("Ana", "Apt 1", code = "K7M2QP")) { successCalled = true }
    advanceUntilIdle()

    assertTrue(successCalled)
    assertNull(viewModel.uiState.value.submitError)
  }

  @Test
  fun submit_failure_showsError() = runTest {
    val repository = FakeOcorrenciasRepository(shouldFailCreate = true)
    val viewModel = NewOcorrenciaViewModel(repository)
    var successCalled = false

    viewModel.onCategorySelect("elevador")
    viewModel.onLocationSelect("entrada")

    viewModel.submitOcorrencia(ResidentProfile("Ana", "Apt 1")) { successCalled = true }
    advanceUntilIdle()

    assertFalse(successCalled)
    assertNotNull(viewModel.uiState.value.submitError)
    assertEquals("Não foi possível enviar a ocorrência. Tente novamente.", viewModel.uiState.value.submitError)
  }

  @Test
  fun duplicateDetection_detectsOpenMatchingOcorrencia() = runTest {
    val existing = Ocorrencia(
      id = "dup-1",
      category = "elevador",
      location = "entrada",
      status = "recebida",
    )
    val repository = FakeOcorrenciasRepository(initialOcorrencias = listOf(existing))
    val viewModel = NewOcorrenciaViewModel(repository)

    val resident = ResidentProfile("Ana", "Apt 1", code = "K7M2QP")
    viewModel.initFeed(resident)
    advanceUntilIdle()

    viewModel.onCategorySelect("elevador")
    viewModel.onLocationSelect("entrada")

    assertNotNull(viewModel.uiState.value.duplicateOcorrencia)
    assertEquals("dup-1", viewModel.uiState.value.duplicateOcorrencia?.id)
  }
}
