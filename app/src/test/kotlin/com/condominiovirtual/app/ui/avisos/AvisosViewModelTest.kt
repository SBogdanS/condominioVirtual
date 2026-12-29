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

  @Test
  fun clickAndMarkAllRead_updateReadStatusAndOpenReadersOnlyForAdmin() = runTest {
    val aviso1 = Aviso(id = "a1", title = "Aviso 1", body = "Corpo 1", authorName = "Admin", createdAt = Date())
    val aviso2 = Aviso(id = "a2", title = "Aviso 2", body = "Corpo 2", authorName = "Admin", createdAt = Date())
    val repository = FakeAvisosRepository(initialAvisos = listOf(aviso1, aviso2))
    val viewModel = AvisosViewModel(repository)
    advanceUntilIdle()

    val resident = ResidentProfile("Maria", "2.º Esq.", role = "resident", code = "RES1")
    val admin = ResidentProfile("Carlos", "R/C", role = "admin", code = "ADM1")

    // Resident taps aviso1 -> marks as read, does NOT open readers dialog
    viewModel.onAvisoClick(aviso1, resident)
    advanceUntilIdle()
    val afterResidentClick = (viewModel.uiState.value.feedState as AvisosFeedState.Success).avisos
    assertTrue(afterResidentClick.first { it.id == "a1" }.isReadBy("RES1"))
    assertFalse(afterResidentClick.first { it.id == "a2" }.isReadBy("RES1"))
    assertNull(viewModel.uiState.value.selectedAvisoForReaders)

    // Admin taps aviso1 -> marks as read for admin AND opens readers dialog showing Maria + Carlos
    viewModel.onAvisoClick(afterResidentClick.first { it.id == "a1" }, admin)
    advanceUntilIdle()
    val dialogAviso = viewModel.uiState.value.selectedAvisoForReaders
    assertNotNull(dialogAviso)
    assertEquals(2, dialogAviso!!.readBy.size)
    assertTrue(dialogAviso.readBy.containsKey("RES1"))
    assertTrue(dialogAviso.readBy.containsKey("ADM1"))

    viewModel.onDismissReadersDialog()
    assertNull(viewModel.uiState.value.selectedAvisoForReaders)

    // Resident marks all remaining as read
    viewModel.markAllAsRead(resident)
    advanceUntilIdle()
    val afterMarkAll = (viewModel.uiState.value.feedState as AvisosFeedState.Success).avisos
    assertTrue(afterMarkAll.all { it.isReadBy("RES1") })
  }

  @Test
  fun toggleReaction_addsSwitchesRemovesAndMarksRead() = runTest {
    val aviso = Aviso(id = "a1", title = "Aviso", body = "Corpo", authorName = "Admin", createdAt = Date())
    val repository = FakeAvisosRepository(initialAvisos = listOf(aviso))
    val viewModel = AvisosViewModel(repository)
    advanceUntilIdle()

    val resident = ResidentProfile("João", "1.º Dto", role = "resident", code = "RES2")

    // Add 👍
    viewModel.toggleReaction(aviso, resident, "👍")
    advanceUntilIdle()
    var current = (viewModel.uiState.value.feedState as AvisosFeedState.Success).avisos.first()
    assertTrue(current.isReadBy("RES2"))
    assertEquals("👍", current.myReaction("RES2"))
    assertEquals(1, current.reactionCounts()["👍"])

    // Switch to ❤️
    viewModel.toggleReaction(current, resident, "❤️")
    advanceUntilIdle()
    current = (viewModel.uiState.value.feedState as AvisosFeedState.Success).avisos.first()
    assertEquals("❤️", current.myReaction("RES2"))
    assertEquals(0, current.reactionCounts()["👍"])
    assertEquals(1, current.reactionCounts()["❤️"])

    // Toggle off ❤️
    viewModel.toggleReaction(current, resident, "❤️")
    advanceUntilIdle()
    current = (viewModel.uiState.value.feedState as AvisosFeedState.Success).avisos.first()
    assertNull(current.myReaction("RES2"))
    assertEquals(0, current.reactionCounts()["❤️"])
  }

  @Test
  fun deleteAviso_adminDeletesAndClosesReadersDialog() = runTest {
    val aviso = Aviso(id = "a1", title = "Aviso 1", body = "Corpo 1", authorName = "Admin", createdAt = Date())
    val repository = FakeAvisosRepository(initialAvisos = listOf(aviso))
    val viewModel = AvisosViewModel(repository)
    advanceUntilIdle()

    val admin = ResidentProfile("Carlos", "R/C", role = "admin", code = "ADM1")
    viewModel.onAvisoClick(aviso, admin)
    advanceUntilIdle()
    assertNotNull(viewModel.uiState.value.selectedAvisoForReaders)

    viewModel.onRequestDeleteAviso("a1")
    assertEquals("a1", viewModel.uiState.value.avisoPendingDelete?.id)

    viewModel.confirmDeleteAviso(admin)
    advanceUntilIdle()

    val remaining = (viewModel.uiState.value.feedState as AvisosFeedState.Success).avisos
    assertTrue(remaining.isEmpty())
    assertNull(viewModel.uiState.value.avisoToDeleteId)
    assertNull(viewModel.uiState.value.selectedAvisoForReaders)
    assertNull(viewModel.uiState.value.deleteError)
  }

  @Test
  fun deleteAviso_nonAdminBlocked_andFailureShowsError() = runTest {
    val aviso = Aviso(id = "a1", title = "Aviso 1", body = "Corpo 1", authorName = "Admin", createdAt = Date())
    val repository = FakeAvisosRepository(initialAvisos = listOf(aviso), shouldFailDelete = true)
    val viewModel = AvisosViewModel(repository)
    advanceUntilIdle()

    val resident = ResidentProfile("Maria", "2.º Esq.", role = "resident", code = "RES1")
    val admin = ResidentProfile("Carlos", "R/C", role = "admin", code = "ADM1")

    viewModel.onRequestDeleteAviso("a1")
    viewModel.confirmDeleteAviso(resident)
    advanceUntilIdle()
    assertEquals(1, (viewModel.uiState.value.feedState as AvisosFeedState.Success).avisos.size)
    assertNull(viewModel.uiState.value.deleteError)

    viewModel.confirmDeleteAviso(admin)
    advanceUntilIdle()
    assertEquals(1, (viewModel.uiState.value.feedState as AvisosFeedState.Success).avisos.size)
    assertNotNull(viewModel.uiState.value.deleteError)
  }
}
