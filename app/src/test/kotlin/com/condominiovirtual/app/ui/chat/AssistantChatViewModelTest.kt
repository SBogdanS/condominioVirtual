package com.condominiovirtual.app.ui.chat

import com.condominiovirtual.app.data.MessageSender
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
  fun initialState_containsDefaultConversation() {
    val viewModel = AssistantChatViewModel()
    assertEquals(5, viewModel.uiState.value.messages.size)
    assertEquals(MessageSender.ASSISTANT, viewModel.uiState.value.messages.first().sender)
  }

  @Test
  fun sendMessage_appendsResidentMessageAndGeneratesAssistantReply() = runTest {
    val viewModel = AssistantChatViewModel()
    viewModel.onDraftChange("   ")
    viewModel.sendMessage()
    assertEquals(5, viewModel.uiState.value.messages.size)

    viewModel.onDraftChange("Qual é o horário do silêncio?")
    viewModel.sendMessage()

    assertEquals(6, viewModel.uiState.value.messages.size)
    assertEquals(MessageSender.RESIDENT, viewModel.uiState.value.messages.last().sender)
    assertEquals("", viewModel.uiState.value.draftMessage)
    assertTrue(viewModel.uiState.value.isAssistantTyping)

    advanceTimeBy(500L)

    assertEquals(7, viewModel.uiState.value.messages.size)
    val reply = viewModel.uiState.value.messages.last()
    assertEquals(MessageSender.ASSISTANT, reply.sender)
    assertTrue(reply.text.contains("23:00"))
    assertFalse(viewModel.uiState.value.isAssistantTyping)
  }
}
