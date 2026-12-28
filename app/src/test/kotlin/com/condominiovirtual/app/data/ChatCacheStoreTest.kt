package com.condominiovirtual.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatCacheStoreTest {

  @Test
  fun inMemoryStore_prunesMessagesOlderThan30DaysAndIsolatesUsers() {
    val store = InMemoryChatCacheStore()
    val now = 100L * 24L * 60L * 60L * 1000L
    val twentyNineDaysAgo = now - (29L * 24L * 60L * 60L * 1000L)
    val thirtyOneDaysAgo = now - (31L * 24L * 60L * 60L * 1000L)

    val assistantMsgs = listOf(
      ChatMessage("old", MessageSender.RESIDENT, "Antiga", "10:00", createdAtMs = thirtyOneDaysAgo),
      ChatMessage("fresh", MessageSender.ASSISTANT, "Recente", "10:01", createdAtMs = twentyNineDaysAgo),
    )
    store.saveAssistantMessages("USER1", assistantMsgs, nowMs = now)

    val loadedUser1 = store.loadAssistantMessages("USER1", nowMs = now)
    assertEquals(1, loadedUser1.size)
    assertEquals("fresh", loadedUser1.first().id)
    assertTrue(store.loadAssistantMessages("USER2", nowMs = now).isEmpty())

    val adminMsgs = listOf(
      AdminChatMessage("a-old", MessageSender.RESIDENT, "Velha", "09:00", createdAtMs = thirtyOneDaysAgo),
      AdminChatMessage(
        id = "a-fresh",
        sender = MessageSender.ASSISTANT,
        text = "Nova",
        timestamp = "09:01",
        proposedAction = ProposedAction.SetWhatsappUrl("https://chat.whatsapp.com/ABC"),
        actionCompleted = true,
        actionResultText = "Confirmado",
        createdAtMs = twentyNineDaysAgo,
      ),
    )
    store.saveAdminMessages("ADMIN1", adminMsgs, nowMs = now)

    val loadedAdmin = store.loadAdminMessages("ADMIN1", nowMs = now)
    assertEquals(1, loadedAdmin.size)
    assertEquals("a-fresh", loadedAdmin.first().id)
    assertTrue(loadedAdmin.first().actionCompleted)
    assertEquals("Confirmado", loadedAdmin.first().actionResultText)
    assertTrue(store.loadAdminMessages("ADMIN2", nowMs = now).isEmpty())
  }
}
