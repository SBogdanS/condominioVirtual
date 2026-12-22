package com.condominiovirtual.app.ui.avisos

import com.condominiovirtual.app.data.Aviso
import com.condominiovirtual.app.data.AvisosFeedState
import com.condominiovirtual.app.data.FakeAvisosRepository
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AvisosViewModelTest {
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
  fun feed_loadsAvisosList() = runTest {
    val sampleAviso = Aviso(
      id = "1",
      title = "Aviso importante",
      body = "Corpo do aviso",
      authorName = "Admin",
      createdAt = Date(),
    )
    val repository = FakeAvisosRepository(initialAvisos = listOf(sampleAviso))
    val viewModel = AvisosViewModel(repository)

    advanceUntilIdle()

    val state = viewModel.uiState.value.feedState
    assertTrue(state is AvisosFeedState.Success)
    assertEquals(1, (state as AvisosFeedState.Success).avisos.size)
    assertEquals("Aviso importante", state.avisos.first().title)
  }

  @Test
  fun feed_handlesEmptyList() = runTest {
    val repository = FakeAvisosRepository(initialAvisos = emptyList())
    val viewModel = AvisosViewModel(repository)

    advanceUntilIdle()

    val state = viewModel.uiState.value.feedState
    assertTrue(state is AvisosFeedState.Success)
    assertTrue((state as AvisosFeedState.Success).avisos.isEmpty())
  }

  @Test
  fun feed_handlesError() = runTest {
    val repository = FakeAvisosRepository(shouldFailFeed = true)
    val viewModel = AvisosViewModel(repository)

    advanceUntilIdle()

    val state = viewModel.uiState.value.feedState
    assertTrue(state is AvisosFeedState.Error)
    assertEquals("Não foi possível carregar os avisos.", (state as AvisosFeedState.Error).message)
  }

  @Test
  fun publishAviso_success_resetsDraftAndClosesDialog() = runTest {
    val repository = FakeAvisosRepository()
    val viewModel = AvisosViewModel(repository)

    viewModel.onOpenPublishDialog()
    viewModel.onDraftTitleChange(" Novo Título ")
    viewModel.onDraftBodyChange(" Corpo da Mensagem ")

    var published = false
    viewModel.publishAviso("Administração") { published = true }
    advanceUntilIdle()

    assertTrue(published)
    assertFalse(viewModel.uiState.value.showPublishDialog)
    assertEquals("", viewModel.uiState.value.draftTitle)
    assertEquals("", viewModel.uiState.value.draftBody)
    assertNull(viewModel.uiState.value.publishError)
  }

  @Test
  fun publishAviso_failure_showsError() = runTest {
    val repository = FakeAvisosRepository(shouldFailPublish = true)
    val viewModel = AvisosViewModel(repository)

    viewModel.onOpenPublishDialog()
    viewModel.onDraftTitleChange("Título")
    viewModel.onDraftBodyChange("Corpo")

    var published = false
    viewModel.publishAviso("Administração") { published = true }
    advanceUntilIdle()

    assertFalse(published)
    assertNotNull(viewModel.uiState.value.publishError)
    assertEquals("Não foi possível publicar o aviso. Tente novamente.", viewModel.uiState.value.publishError)
  }

  @Test
  fun residentProfile_adminCheck_determinesAdminRole() {
    val resident = ResidentProfile("Ana", "Apt 1", role = "resident")
    val admin = ResidentProfile("Carlos", "Apt 2", role = "admin")

    assertFalse(resident.isAdmin)
    assertTrue(admin.isAdmin)
  }
}
