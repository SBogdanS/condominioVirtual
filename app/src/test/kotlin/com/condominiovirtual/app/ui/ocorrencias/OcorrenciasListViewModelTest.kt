package com.condominiovirtual.app.ui.ocorrencias

import com.condominiovirtual.app.data.FakeOcorrenciasRepository
import com.condominiovirtual.app.data.Ocorrencia
import com.condominiovirtual.app.data.OcorrenciasFeedState
import com.condominiovirtual.app.data.ResidentProfile
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OcorrenciasListViewModelTest {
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
  fun resident_loadsOnlyTheirApartmentOcorrencias() = runTest {
    val o1 = Ocorrencia(id = "1", apartment = "Apt 1", category = "elevador", createdAt = Date())
    val o2 = Ocorrencia(id = "2", apartment = "Apt 2", category = "limpeza", createdAt = Date())
    val repository = FakeOcorrenciasRepository(initialOcorrencias = listOf(o1, o2))
    val viewModel = OcorrenciasListViewModel(repository)

    viewModel.initFeed(ResidentProfile("Ana", "Apt 1"))
    advanceUntilIdle()

    val state = viewModel.uiState.value.feedState
    assertTrue(state is OcorrenciasFeedState.Success)
    val list = (state as OcorrenciasFeedState.Success).ocorrencias
    assertEquals(1, list.size)
    assertEquals("Apt 1", list.first().apartment)
  }

  @Test
  fun admin_loadsAllOcorrencias() = runTest {
    val o1 = Ocorrencia(id = "1", apartment = "Apt 1", createdAt = Date())
    val o2 = Ocorrencia(id = "2", apartment = "Apt 2", createdAt = Date())
    val repository = FakeOcorrenciasRepository(initialOcorrencias = listOf(o1, o2))
    val viewModel = OcorrenciasListViewModel(repository)

    viewModel.initFeed(ResidentProfile("Admin", "Apt 0", role = "admin"))
    advanceUntilIdle()

    val state = viewModel.uiState.value.feedState
    assertTrue(state is OcorrenciasFeedState.Success)
    assertEquals(2, (state as OcorrenciasFeedState.Success).ocorrencias.size)
  }

  @Test
  fun feed_handlesError() = runTest {
    val repository = FakeOcorrenciasRepository(shouldFailFeed = true)
    val viewModel = OcorrenciasListViewModel(repository)

    viewModel.initFeed(ResidentProfile("Ana", "Apt 1"))
    advanceUntilIdle()

    val state = viewModel.uiState.value.feedState
    assertTrue(state is OcorrenciasFeedState.Error)
    assertEquals("Não foi possível carregar as ocorrências.", (state as OcorrenciasFeedState.Error).message)
  }

  @Test
  fun adminFilter_changesSelectedFilter() {
    val viewModel = OcorrenciasListViewModel(FakeOcorrenciasRepository())
    assertEquals("Todas", viewModel.uiState.value.selectedStatusFilter)

    viewModel.onStatusFilterChange("Resolvidas")
    assertEquals("Resolvidas", viewModel.uiState.value.selectedStatusFilter)
  }
}
