package com.condominiovirtual.app.ui.ocorrencias

import com.condominiovirtual.app.data.FakeOcorrenciasRepository
import com.condominiovirtual.app.data.Ocorrencia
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

  @Test
  fun residentEdit_onlyAllowedForOwnerWhenNotResolved() = runTest {
    val owner = ResidentProfile("Maria", "2.º Esq.", role = "resident", code = "OWNER1")
    val other = ResidentProfile("João", "3.º Dto.", role = "resident", code = "OTHER1")
    val sample = Ocorrencia(
      id = "o1",
      category = "luz",
      location = "escadas",
      description = "Lâmpada fundida",
      urgent = false,
      status = "em_curso",
      residentCode = "OWNER1",
    )
    val repository = FakeOcorrenciasRepository(initialOcorrencias = listOf(sample))
    val viewModel = OcorrenciaDetailViewModel(repository)
    viewModel.initDetail("o1")
    advanceUntilIdle()

    assertTrue(sample.canResidentEdit(owner))
    assertFalse(sample.canResidentEdit(other))
    assertFalse(sample.copy(status = "resolvida").canResidentEdit(owner))

    viewModel.onOpenEditDialog()
    viewModel.onEditCategorySelect("iluminacao")
    viewModel.onEditLocationSelect("andar")
    viewModel.onEditDescriptionChange("Duas lâmpadas fundidas no 2.º andar")
    viewModel.onEditUrgentToggle(true)

    var saved = false
    viewModel.saveResidentEdit(owner) { saved = true }
    advanceUntilIdle()

    assertTrue(saved)
    val updated = viewModel.uiState.value.ocorrencia!!
    assertEquals("iluminacao", updated.category)
    assertEquals("andar", updated.location)
    assertEquals("Duas lâmpadas fundidas no 2.º andar", updated.description)
    assertTrue(updated.urgent)
  }

  @Test
  fun deletePermissions_ownerWhenResolved_adminAfterSevenDays() = runTest {
    val owner = ResidentProfile("Maria", "2.º Esq.", role = "resident", code = "OWNER1")
    val other = ResidentProfile("João", "3.º Dto.", role = "resident", code = "OTHER1")
    val admin = ResidentProfile("Carlos", "R/C", role = "admin", code = "ADMIN1")
    val now = 100L * Ocorrencia.DAY_MS

    val unresolved = Ocorrencia(id = "o1", status = "em_curso", residentCode = "OWNER1")
    assertFalse(unresolved.canResidentDelete(owner))
    assertFalse(unresolved.canAdminDelete(admin, now))

    val resolved3DaysAgo = Ocorrencia(
      id = "o2",
      status = "resolvida",
      residentCode = "OWNER1",
      resolvedAt = Date(now - 3L * Ocorrencia.DAY_MS),
    )
    assertTrue(resolved3DaysAgo.canResidentDelete(owner))
    assertFalse(resolved3DaysAgo.canResidentDelete(other))
    assertFalse(resolved3DaysAgo.canAdminDelete(admin, now))
    assertEquals(4, resolved3DaysAgo.daysUntilAdminCanDelete(now))

    val resolved8DaysAgo = resolved3DaysAgo.copy(
      id = "o3",
      hasPhoto = true,
      resolvedAt = Date(now - 8L * Ocorrencia.DAY_MS),
    )
    assertTrue(resolved8DaysAgo.canAdminDelete(admin, now))
    assertEquals(0, resolved8DaysAgo.daysUntilAdminCanDelete(now))

    val repository = FakeOcorrenciasRepository(
      initialOcorrencias = listOf(resolved3DaysAgo, resolved8DaysAgo),
      initialFotos = mapOf("o3" to "base64data"),
    )
    val viewModel = OcorrenciaDetailViewModel(repository)
    viewModel.initDetail("o3")
    advanceUntilIdle()

    var deleted = false
    viewModel.deleteOcorrencia(admin, nowMs = now) { deleted = true }
    advanceUntilIdle()

    assertTrue(deleted)
    assertNull(viewModel.uiState.value.ocorrencia)
    assertNull(repository.getOcorrenciaFoto("o3").getOrThrow())
  }

  @Test
  fun toggleReaction_addsSwitchesAndRemoves() = runTest {
    val sample = Ocorrencia(id = "o1", category = "elevador", status = "recebida")
    val repository = FakeOcorrenciasRepository(initialOcorrencias = listOf(sample))
    val viewModel = OcorrenciaDetailViewModel(repository)
    viewModel.initDetail("o1")
    advanceUntilIdle()

    val resident = ResidentProfile("João", "1.º Dto", role = "resident", code = "RES2")

    // Add 👍
    viewModel.toggleReaction(resident, "👍")
    advanceUntilIdle()
    var current = viewModel.uiState.value.ocorrencia!!
    assertEquals("👍", current.myReaction("RES2"))
    assertEquals(1, current.reactionCounts()["👍"])

    // Switch to 👀
    viewModel.toggleReaction(resident, "👀")
    advanceUntilIdle()
    current = viewModel.uiState.value.ocorrencia!!
    assertEquals("👀", current.myReaction("RES2"))
    assertEquals(0, current.reactionCounts()["👍"])
    assertEquals(1, current.reactionCounts()["👀"])

    // Remove 👀
    viewModel.toggleReaction(resident, "👀")
    advanceUntilIdle()
    current = viewModel.uiState.value.ocorrencia!!
    assertNull(current.myReaction("RES2"))
    assertEquals(0, current.reactionCounts()["👀"])
  }
}
