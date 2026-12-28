package com.condominiovirtual.app.ui.chat

import com.condominiovirtual.app.data.FakeAssistantRepository
import com.condominiovirtual.app.data.KnowledgeDocument
import com.condominiovirtual.app.data.MessageSender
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AssistantChatViewModelTest {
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
  fun initialState_containsWelcomeGreeting() {
    val repository = FakeAssistantRepository()
    val viewModel = AssistantChatViewModel(
      assistantRepository = repository,
      resident = com.condominiovirtual.app.data.ResidentProfile(name = "João", apartment = "2.º Esq."),
    )
    assertEquals(1, viewModel.uiState.value.messages.size)
    val greeting = viewModel.uiState.value.messages.first()
    assertEquals(MessageSender.ASSISTANT, greeting.sender)
    assertTrue(greeting.text.contains("João"))
  }

  @Test
  fun sendMessage_appendsResidentMessageAndGeneratesAssistantReply() = runTest {
    val repository = FakeAssistantRepository(
      mockReply = "Os contentores devem ser colocados às 20h.",
      mockDocuments = listOf(KnowledgeDocument(id = "1", title = "Lixo", text = "Lixo às 20h", order = 1)),
    )
    val viewModel = AssistantChatViewModel(repository)
    advanceUntilIdle()

    viewModel.onDraftChange("   ")
    viewModel.sendMessage()
    assertEquals(1, viewModel.uiState.value.messages.size)

    viewModel.onDraftChange("A que horas é o lixo?")
    viewModel.sendMessage()

    assertEquals(2, viewModel.uiState.value.messages.size)
    assertEquals(MessageSender.RESIDENT, viewModel.uiState.value.messages.last().sender)
    assertEquals("", viewModel.uiState.value.draftMessage)

    advanceUntilIdle()

    assertEquals(3, viewModel.uiState.value.messages.size)
    val reply = viewModel.uiState.value.messages.last()
    assertEquals(MessageSender.ASSISTANT, reply.sender)
    assertEquals("Os contentores devem ser colocados às 20h.", reply.text)
    assertFalse(viewModel.uiState.value.isAssistantTyping)
  }

  @Test
  fun sendMessage_networkError_showsNetworkErrorMessage() = runTest {
    val repository = FakeAssistantRepository(shouldFailNetwork = true)
    val viewModel = AssistantChatViewModel(repository)
    advanceUntilIdle()

    viewModel.onDraftChange("Olá")
    viewModel.sendMessage()
    advanceUntilIdle()

    val lastMsg = viewModel.uiState.value.messages.last()
    assertEquals(MessageSender.ASSISTANT, lastMsg.sender)
    assertEquals("Sem ligação. Tente novamente.", lastMsg.text)
  }

  @Test
  fun sendMessage_quotaExceeded_showsQuotaErrorMessage() = runTest {
    val repository = FakeAssistantRepository(shouldFailQuota = true)
    val viewModel = AssistantChatViewModel(repository)
    advanceUntilIdle()

    viewModel.onDraftChange("Olá")
    viewModel.sendMessage()
    advanceUntilIdle()

    val lastMsg = viewModel.uiState.value.messages.last()
    assertEquals(MessageSender.ASSISTANT, lastMsg.sender)
    assertEquals("O assistente está ocupado. Tente mais tarde.", lastMsg.text)
  }

  @Test
  fun draftMessage_capsAt500Chars() {
    val repository = FakeAssistantRepository()
    val viewModel = AssistantChatViewModel(repository)

    val longInput = "A".repeat(600)
    viewModel.onDraftChange(longInput)

    assertEquals(500, viewModel.uiState.value.draftMessage.length)
  }

  @Test
  fun sendMessage_rateLimit_enforces3SecondPause() = runTest {
    val repository = FakeAssistantRepository(
      mockDocuments = listOf(KnowledgeDocument(id = "1", title = "T", text = "C", order = 1)),
    )
    val viewModel = AssistantChatViewModel(repository)
    advanceUntilIdle()

    viewModel.onDraftChange("Primeira pergunta")
    viewModel.sendMessage()
    advanceUntilIdle()

    // Immediate second send
    viewModel.onDraftChange("Segunda pergunta imediata")
    viewModel.sendMessage()

    assertNotNull(viewModel.uiState.value.rateLimitError)
    assertEquals("Aguarde 3 segundos entre mensagens.", viewModel.uiState.value.rateLimitError)
  }
}
