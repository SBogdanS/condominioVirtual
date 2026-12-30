package com.condominiovirtual.app.ui.admin

import com.condominiovirtual.app.data.AvisosFeedState
import com.condominiovirtual.app.data.FakeAdminAgentRepository
import com.condominiovirtual.app.data.FakeAdminRepository
import com.condominiovirtual.app.data.FakeAvisosRepository
import com.condominiovirtual.app.data.InMemoryChatCacheStore
import com.condominiovirtual.app.data.MessageSender
import com.condominiovirtual.app.data.ProposedAction
import com.condominiovirtual.app.data.ResidentProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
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
class AdminChatViewModelTest {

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
  fun nonAdmin_cannotSendMessageOrExecuteActions() = runTest {
    val nonAdmin = ResidentProfile(name = "Maria", apartment = "1.º Dto", role = "resident")
    val adminRepo = FakeAdminRepository()
    val agentRepo = FakeAdminAgentRepository(
      mockProposedAction = ProposedAction.AddResident("Teste", "1.º"),
    )
    val avisosRepo = FakeAvisosRepository()

    val viewModel = AdminChatViewModel(
      adminProfile = nonAdmin,
      adminRepository = adminRepo,
      adminAgentRepository = agentRepo,
      avisosRepository = avisosRepo,
    )

    viewModel.onDraftChange("Adicionar morador Silva")
    viewModel.sendMessage()
    viewModel.confirmAction("msg-id", ProposedAction.AddResident("Teste", "1.º"))
    viewModel.cancelAction("msg-id", "addResident")
    advanceUntilIdle()

    assertEquals(1, viewModel.uiState.value.messages.size)
    assertEquals(0, adminRepo.logs.size)
  }

  @Test
  fun sendMessage_passesPreviousHistoryWithoutDuplicatingPrompt() = runTest {
    val admin = ResidentProfile(name = "Admin", apartment = "1.º Dto", role = "admin")
    val adminRepo = FakeAdminRepository()
    val agentRepo = FakeAdminAgentRepository(mockReply = "Ação preparada.")
    val avisosRepo = FakeAvisosRepository()

    val viewModel = AdminChatViewModel(
      adminProfile = admin,
      adminRepository = adminRepo,
      adminAgentRepository = agentRepo,
      avisosRepository = avisosRepo,
    )

    viewModel.onDraftChange("Adicionar João ao 2.º Esq")
    viewModel.sendMessage()
    advanceUntilIdle()

    assertEquals(3, viewModel.uiState.value.messages.size)
    assertEquals(MessageSender.RESIDENT, viewModel.uiState.value.messages[1].sender)
    assertEquals(MessageSender.ASSISTANT, viewModel.uiState.value.messages[2].sender)
  }

  @Test
  fun sendMessage_whenAgentFailsOrReturnsUnknownFunction_showsErrorMessage() = runTest {
    val admin = ResidentProfile(name = "Admin", apartment = "1.º Dto", role = "admin")
    val adminRepo = FakeAdminRepository()
    val agentRepo = FakeAdminAgentRepository(shouldFail = true)
    val avisosRepo = FakeAvisosRepository()

    val viewModel = AdminChatViewModel(
      adminProfile = admin,
      adminRepository = adminRepo,
      adminAgentRepository = agentRepo,
      avisosRepository = avisosRepo,
    )

    viewModel.onDraftChange("Apagar tudo")
    viewModel.sendMessage()
    advanceUntilIdle()

    val lastMsg = viewModel.uiState.value.messages.last()
    assertEquals("Não foi possível preparar essa ação. Tente reformular.", lastMsg.text)
    assertNull(lastMsg.proposedAction)
  }

  @Test
  fun confirmAction_addResident_createsResidentAndShowsCode() = runTest {
    val admin = ResidentProfile(name = "Admin", apartment = "1.º Dto", role = "admin")
    val adminRepo = FakeAdminRepository()
    val agentRepo = FakeAdminAgentRepository()
    val avisosRepo = FakeAvisosRepository()

    val viewModel = AdminChatViewModel(
      adminProfile = admin,
      adminRepository = adminRepo,
      adminAgentRepository = agentRepo,
      avisosRepository = avisosRepo,
    )

    val action = ProposedAction.AddResident(name = "Maria Silva", apartment = "2.º Esq.")
    viewModel.confirmAction("msg-id", action)
    advanceUntilIdle()

    assertNotNull(viewModel.uiState.value.newCreatedCode)
    assertTrue(viewModel.uiState.value.newCreatedCode!!.startsWith("FAKE"))
    assertEquals(1, adminRepo.logs.size)
    assertEquals("addResident", adminRepo.logs.first().first)
  }

  @Test
  fun confirmAction_resetResidentCode_resetsCodeAndShowsNewCode() = runTest {
    val admin = ResidentProfile(name = "Admin", apartment = "0.º", role = "admin", code = "ADMIN1")
    val resident1 = ResidentProfile(name = "João Silva", apartment = "3.º Direito", code = "OLDCODE1", active = true)
    val adminRepo = FakeAdminRepository(initialResidents = listOf(resident1))
    val agentRepo = FakeAdminAgentRepository()
    val avisosRepo = FakeAvisosRepository()

    val viewModel = AdminChatViewModel(
      adminProfile = admin,
      adminRepository = adminRepo,
      adminAgentRepository = agentRepo,
      avisosRepository = avisosRepo,
    )

    viewModel.confirmAction("m1", ProposedAction.ResetResidentCode("João Silva", "3.º Direito"))
    advanceUntilIdle()

    assertNotNull(viewModel.uiState.value.newCreatedCode)
    assertTrue(viewModel.uiState.value.newCreatedCode!!.startsWith("NEWFAKE"))
    assertTrue(adminRepo.residents.none { it.code == "OLDCODE1" })
  }

  @Test
  fun confirmAction_unbindDevice_handlesOkAmbiguousNotFoundAndAdminGuard() = runTest {
    val admin = ResidentProfile(name = "Admin", apartment = "0.º", role = "admin", code = "ADMIN1", bound = true)
    val r1 = ResidentProfile(name = "Maria Silva", apartment = "2.º Esq.", code = "CODE1", active = true, bound = true)
    val r2 = ResidentProfile(name = "Maria Santos", apartment = "2.º Esq.", code = "CODE2", active = true, bound = true)
    val adminRepo = FakeAdminRepository(
      initialResidents = listOf(admin, r1, r2),
      initialBoundCodes = setOf("ADMIN1", "CODE1", "CODE2"),
    )
    val viewModel = AdminChatViewModel(
      adminProfile = admin,
      adminRepository = adminRepo,
      adminAgentRepository = FakeAdminAgentRepository(),
      avisosRepository = FakeAvisosRepository(),
    )

    // Ambiguous
    viewModel.confirmAction("u1", ProposedAction.UnbindDevice("Maria", "2.º Esq."))
    advanceUntilIdle()
    assertNotNull(viewModel.uiState.value.ambiguousNotice)
    assertTrue("CODE1" in adminRepo.boundCodes)
    viewModel.dismissAmbiguousNotice()

    // Not found
    viewModel.confirmAction("u2", ProposedAction.UnbindDevice("Inexistente", "9.º"))
    advanceUntilIdle()
    assertEquals("Morador não encontrado.", viewModel.uiState.value.ambiguousNotice)
    viewModel.dismissAmbiguousNotice()

    // Blocked for admin
    viewModel.confirmAction("u3", ProposedAction.UnbindDevice("Admin", "0.º"))
    advanceUntilIdle()
    assertEquals("Não é possível libertar o telemóvel de administradores.", viewModel.uiState.value.ambiguousNotice)
    assertTrue("ADMIN1" in adminRepo.boundCodes)
    viewModel.dismissAmbiguousNotice()

    // Success for resident
    viewModel.confirmAction("u4", ProposedAction.UnbindDevice("Maria Silva", "2.º Esq."))
    advanceUntilIdle()
    assertNull(viewModel.uiState.value.ambiguousNotice)
    assertFalse("CODE1" in adminRepo.boundCodes)
    assertEquals("unbindDevice", adminRepo.logs.last().first)
  }

  @Test
  fun confirmAction_deleteResident_handlesOkAmbiguousNotFoundAndAdminGuard() = runTest {
    val admin = ResidentProfile(name = "Admin", apartment = "0.º", role = "admin", code = "ADMIN1", bound = true)
    val r1 = ResidentProfile(name = "Maria Silva", apartment = "2.º Esq.", code = "CODE1", active = true, bound = true)
    val r2 = ResidentProfile(name = "Maria Santos", apartment = "2.º Esq.", code = "CODE2", active = true, bound = true)
    val adminRepo = FakeAdminRepository(
      initialResidents = listOf(admin, r1, r2),
      initialBoundCodes = setOf("ADMIN1", "CODE1", "CODE2"),
    )
    val viewModel = AdminChatViewModel(
      adminProfile = admin,
      adminRepository = adminRepo,
      adminAgentRepository = FakeAdminAgentRepository(),
      avisosRepository = FakeAvisosRepository(),
    )

    // Ambiguous
    viewModel.confirmAction("d1", ProposedAction.DeleteResident("Maria", "2.º Esq."))
    advanceUntilIdle()
    assertNotNull(viewModel.uiState.value.ambiguousNotice)
    assertTrue(adminRepo.residents.any { it.code == "CODE1" })
    viewModel.dismissAmbiguousNotice()

    // Not found
    viewModel.confirmAction("d2", ProposedAction.DeleteResident("Inexistente", "9.º"))
    advanceUntilIdle()
    assertEquals("Morador não encontrado.", viewModel.uiState.value.ambiguousNotice)
    viewModel.dismissAmbiguousNotice()

    // Blocked for admin
    viewModel.confirmAction("d3", ProposedAction.DeleteResident("Admin", "0.º"))
    advanceUntilIdle()
    assertEquals("Não é possível eliminar contas de administradores.", viewModel.uiState.value.ambiguousNotice)
    assertTrue(adminRepo.residents.any { it.code == "ADMIN1" })
    viewModel.dismissAmbiguousNotice()

    // Success for resident
    viewModel.confirmAction("d4", ProposedAction.DeleteResident("Maria Silva", "2.º Esq."))
    advanceUntilIdle()
    assertNull(viewModel.uiState.value.ambiguousNotice)
    assertTrue(adminRepo.residents.none { it.code == "CODE1" })
    assertFalse("CODE1" in adminRepo.boundCodes)
    assertEquals("deleteResident", adminRepo.logs.last().first)
  }

  @Test
  fun confirmAction_setResidentActive_updatesActiveAndHandlesNotFoundAndAmbiguous() = runTest {
    val admin = ResidentProfile(name = "Admin", apartment = "0.º", role = "admin", code = "ADMIN1")
    val resident1 = ResidentProfile(name = "João Silva", apartment = "3.º Direito", code = "CODE1", active = true)
    val resident2 = ResidentProfile(name = "João Santos", apartment = "3.º Direito", code = "CODE2", active = true)
    val adminRepo = FakeAdminRepository(initialResidents = listOf(resident1, resident2))
    val agentRepo = FakeAdminAgentRepository()
    val avisosRepo = FakeAvisosRepository()

    val viewModel = AdminChatViewModel(
      adminProfile = admin,
      adminRepository = adminRepo,
      adminAgentRepository = agentRepo,
      avisosRepository = avisosRepo,
    )

    // Ambiguous
    viewModel.confirmAction("m1", ProposedAction.SetResidentActive("João", "3.º Direito", active = false))
    advanceUntilIdle()
    val ambiguousText = viewModel.uiState.value.ambiguousNotice
    assertNotNull(ambiguousText)
    viewModel.dismissAmbiguousNotice()

    // Unique match
    viewModel.confirmAction("m2", ProposedAction.SetResidentActive("João Silva", "3.º Direito", active = false))
    advanceUntilIdle()
    assertNull(viewModel.uiState.value.ambiguousNotice)
    assertFalse(adminRepo.residents.first { it.code == "CODE1" }.active)

    // Not found
    viewModel.confirmAction("m3", ProposedAction.SetResidentActive("Desconhecido", "9.º", active = true))
    advanceUntilIdle()
    assertEquals("Morador não encontrado.", viewModel.uiState.value.ambiguousNotice)
  }

  @Test
  fun confirmAction_saveKnowledgeAndWhatsapp_updateRepositories() = runTest {
    val admin = ResidentProfile(name = "Admin", apartment = "0.º", role = "admin")
    val adminRepo = FakeAdminRepository()
    val agentRepo = FakeAdminAgentRepository()
    val avisosRepo = FakeAvisosRepository()

    val viewModel = AdminChatViewModel(
      adminProfile = admin,
      adminRepository = adminRepo,
      adminAgentRepository = agentRepo,
      avisosRepository = avisosRepo,
    )

    viewModel.confirmAction("k1", ProposedAction.SaveKnowledge("Silêncio", "Das 23h às 7h."))
    advanceUntilIdle()
    assertEquals("Das 23h às 7h.", adminRepo.knowledgeBase["Silêncio"])

    viewModel.confirmAction("w1", ProposedAction.SetWhatsappUrl("https://chat.whatsapp.com/XYZ987"))
    advanceUntilIdle()
    assertEquals("https://chat.whatsapp.com/XYZ987", adminRepo.whatsappUrl)
  }

  @Test
  fun confirmAction_publishAvisoAndFailure_updatesStateCorrectly() = runTest {
    val admin = ResidentProfile(name = "Carlos", apartment = "R/C", role = "admin")
    val adminRepo = FakeAdminRepository()
    val agentRepo = FakeAdminAgentRepository(
      mockProposedAction = ProposedAction.PublishAviso("Elevador", "Manutenção amanhã."),
    )
    val avisosRepo = FakeAvisosRepository()

    val viewModel = AdminChatViewModel(
      adminProfile = admin,
      adminRepository = adminRepo,
      adminAgentRepository = agentRepo,
      avisosRepository = avisosRepo,
    )

    viewModel.onDraftChange("Publica aviso do elevador")
    viewModel.sendMessage()
    advanceUntilIdle()

    val proposedMsg = viewModel.uiState.value.messages.last()
    val action = proposedMsg.proposedAction!!

    // Failure case
    avisosRepo.shouldFailPublish = true
    viewModel.confirmAction(proposedMsg.id, action)
    advanceUntilIdle()
    val failedMsg = viewModel.uiState.value.messages.first { it.id == proposedMsg.id }
    assertEquals("Confirmado", failedMsg.actionResultText)

    // Success case on another message
    avisosRepo.shouldFailPublish = false
    viewModel.confirmAction("other-msg", action)
    advanceUntilIdle()
    val feed = avisosRepo.getAvisosFeed().first() as AvisosFeedState.Success
    assertEquals(1, feed.avisos.size)
    assertEquals("Carlos", feed.avisos.first().authorName)
    assertEquals("publishAviso", adminRepo.logs.last().first)
  }

  @Test
  fun publishAviso_withAdminCode_marksAuthorAsReadAndPersistsCache() = runTest {
    val admin = ResidentProfile(name = "Carlos", apartment = "R/C", role = "admin", code = "ADM01")
    val adminRepo = FakeAdminRepository()
    val agentRepo = FakeAdminAgentRepository(mockReply = "Pronto!")
    val avisosRepo = FakeAvisosRepository()
    val cache = InMemoryChatCacheStore()

    val viewModel = AdminChatViewModel(
      adminProfile = admin,
      adminRepository = adminRepo,
      adminAgentRepository = agentRepo,
      avisosRepository = avisosRepo,
      chatCacheStore = cache,
    )

    viewModel.onDraftChange("Olá")
    viewModel.sendMessage()
    advanceUntilIdle()

    viewModel.confirmAction("msg-aviso", ProposedAction.PublishAviso("Elevador", "Manutenção amanhã."))
    advanceUntilIdle()

    val feed = avisosRepo.getAvisosFeed().first() as AvisosFeedState.Success
    assertTrue(feed.avisos.first().isReadBy("ADM01"))

    val restoredVm = AdminChatViewModel(
      adminProfile = admin,
      adminRepository = adminRepo,
      adminAgentRepository = agentRepo,
      avisosRepository = avisosRepo,
      chatCacheStore = cache,
    )
    assertEquals(viewModel.uiState.value.messages.size, restoredVm.uiState.value.messages.size)
  }

  @Test
  fun cancelAction_sendsCancelledStatusToAgent() = runTest {
    val admin = ResidentProfile(name = "Admin", apartment = "1.º Dto", role = "admin")
    val adminRepo = FakeAdminRepository()
    val agentRepo = FakeAdminAgentRepository()
    val avisosRepo = FakeAvisosRepository()

    val viewModel = AdminChatViewModel(
      adminProfile = admin,
      adminRepository = adminRepo,
      adminAgentRepository = agentRepo,
      avisosRepository = avisosRepo,
    )

    viewModel.cancelAction("msg-id", "addResident")
    advanceUntilIdle()

    val lastMsg = viewModel.uiState.value.messages.last()
    assertTrue(lastMsg.text.contains("cancelada"))
    assertEquals(0, adminRepo.logs.size)
  }

  @Test
  fun draftMessage_capsAt1000Chars() {
    val admin = ResidentProfile(name = "Admin", apartment = "1.º Dto", role = "admin")
    val viewModel = AdminChatViewModel(adminProfile = admin)

    viewModel.onDraftChange("A".repeat(1200))
    assertEquals(1000, viewModel.uiState.value.draftMessage.length)
  }
}
