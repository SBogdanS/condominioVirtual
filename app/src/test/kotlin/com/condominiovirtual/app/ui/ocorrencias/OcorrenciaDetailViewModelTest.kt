package com.condominiovirtual.app.ui.ocorrencias

import com.condominiovirtual.app.data.FakeOcorrenciasRepository
import com.condominiovirtual.app.data.Ocorrencia
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OcorrenciaDetailViewModelTest {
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
  fun initDetail_loadsOcorrencia() = runTest {
    val sample = Ocorrencia(id = "item1", category = "elevador", adminNote = "Técnico a caminho")
    val repository = FakeOcorrenciasRepository(initialOcorrencias = listOf(sample))
    val viewModel = OcorrenciaDetailViewModel(repository)

    viewModel.initDetail("item1")
    advanceUntilIdle()

    assertEquals("item1", viewModel.uiState.value.ocorrencia?.id)
    assertEquals("Técnico a caminho", viewModel.uiState.value.adminNoteDraft)
  }

  @Test
  fun updateStatus_success_updatesState() = runTest {
    val sample = Ocorrencia(id = "item1", status = "recebida")
    val repository = FakeOcorrenciasRepository(initialOcorrencias = listOf(sample))
    val viewModel = OcorrenciaDetailViewModel(repository)

    viewModel.initDetail("item1")
    advanceUntilIdle()

    viewModel.onStatusSelect("em_curso")
    viewModel.onAdminNoteChange("Nova nota")

    var successCalled = false
    viewModel.updateStatus { successCalled = true }
    advanceUntilIdle()

    assertTrue(successCalled)
    assertEquals("em_curso", viewModel.uiState.value.selectedStatusDraft)
    assertNull(viewModel.uiState.value.updateError)
  }

  @Test
  fun updateStatus_failure_showsError() = runTest {
    val sample = Ocorrencia(id = "item1", status = "recebida")
    val repository = FakeOcorrenciasRepository(
      initialOcorrencias = listOf(sample),
      shouldFailUpdate = true,
    )
    val viewModel = OcorrenciaDetailViewModel(repository)

    viewModel.initDetail("item1")
    advanceUntilIdle()

    viewModel.onStatusSelect("resolvida")
    viewModel.updateStatus()
    advanceUntilIdle()

    assertNotNull(viewModel.uiState.value.updateError)
    assertEquals("Não foi possível atualizar a ocorrência.", viewModel.uiState.value.updateError)
  }
}
