package com.condominiovirtual.app.data

import com.condominiovirtual.app.DEFAULT_ASSISTANT_MODEL
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdminAgentRepositoryTest {

  @Test
  fun buildAdminSystemInstruction_includesRequiredRules() {
    val instruction = AdminSystemInstructionBuilder.buildAdminSystemInstruction()

    assertTrue(instruction.contains("administrador do condomínio"))
    assertTrue(instruction.contains("addResident"))
    assertTrue(instruction.contains("setResidentActive"))
    assertTrue(instruction.contains("saveKnowledge"))
    assertTrue(instruction.contains("setWhatsappUrl"))
    assertTrue(instruction.contains("publishAviso"))
    assertTrue(instruction.contains("ok"))
    assertTrue(instruction.contains("português europeu"))
  }

  @Test
  fun resolveModelName_ignoresRetiredModelsAndFallsBackToDefault() {
    assertEquals(DEFAULT_ASSISTANT_MODEL, FirebaseAdminAgentRepository.resolveModelName(null))
    assertEquals(DEFAULT_ASSISTANT_MODEL, FirebaseAdminAgentRepository.resolveModelName(""))
    assertEquals(DEFAULT_ASSISTANT_MODEL, FirebaseAdminAgentRepository.resolveModelName("gemini-1.5-flash"))
    assertEquals(DEFAULT_ASSISTANT_MODEL, FirebaseAdminAgentRepository.resolveModelName("gemini-2.0-flash"))
    assertEquals(DEFAULT_ASSISTANT_MODEL, FirebaseAdminAgentRepository.resolveModelName("gemini-2.5-pro"))
    assertEquals("gemini-3.5-flash-lite", FirebaseAdminAgentRepository.resolveModelName("gemini-3.5-flash-lite"))
    assertEquals("gemini-4-hydrogen", FirebaseAdminAgentRepository.resolveModelName("gemini-4-hydrogen"))
  }

  @Test
  fun parseFunctionCall_parsesAllActionsAndUnescapesJsonPrimitives() {
    val addResident = FirebaseAdminAgentRepository.parseFunctionCall(
      "addResident",
      mapOf(
        "name" to JsonPrimitive("Maria \"Ana\" Silva"),
        "apartment" to JsonPrimitive("3.º Direito"),
      ),
    )
    assertEquals(ProposedAction.AddResident("Maria \"Ana\" Silva", "3.º Direito"), addResident)

    val setResidentActive = FirebaseAdminAgentRepository.parseFunctionCall(
      "setResidentActive",
      mapOf(
        "name" to JsonPrimitive("João"),
        "apartment" to JsonPrimitive("1.º Esq."),
        "active" to JsonPrimitive(false),
      ),
    )
    assertEquals(ProposedAction.SetResidentActive("João", "1.º Esq.", false), setResidentActive)

    val saveKnowledge = FirebaseAdminAgentRepository.parseFunctionCall(
      "saveKnowledge",
      mapOf(
        "title" to JsonPrimitive("Horário de Silêncio"),
        "text" to JsonPrimitive("Linha 1\nLinha 2"),
      ),
    )
    assertEquals(ProposedAction.SaveKnowledge("Horário de Silêncio", "Linha 1\nLinha 2"), saveKnowledge)

    val setWhatsapp = FirebaseAdminAgentRepository.parseFunctionCall(
      "setWhatsappUrl",
      mapOf("url" to JsonPrimitive("https://chat.whatsapp.com/ABC123")),
    )
    assertEquals(ProposedAction.SetWhatsappUrl("https://chat.whatsapp.com/ABC123"), setWhatsapp)

    val publishAviso = FirebaseAdminAgentRepository.parseFunctionCall(
      "publishAviso",
      mapOf(
        "title" to JsonPrimitive("Corte de Água"),
        "body" to JsonPrimitive("Amanhã das 09:00 às 12:00."),
      ),
    )
    assertEquals(ProposedAction.PublishAviso("Corte de Água", "Amanhã das 09:00 às 12:00."), publishAviso)
  }

  @Test
  fun parseFunctionCall_rejectsMissingInvalidLengthOrUnknownFunction() {
    assertNull(
      FirebaseAdminAgentRepository.parseFunctionCall(
        "addResident",
        mapOf("name" to JsonPrimitive("Maria"), "apartment" to JsonNull),
      ),
    )
    assertNull(
      FirebaseAdminAgentRepository.parseFunctionCall(
        "addResident",
        mapOf("name" to JsonPrimitive("A".repeat(81)), "apartment" to JsonPrimitive("1.º")),
      ),
    )
    assertNull(
      FirebaseAdminAgentRepository.parseFunctionCall(
        "addResident",
        mapOf("name" to JsonPrimitive("Maria"), "apartment" to JsonPrimitive("B".repeat(41))),
      ),
    )
    assertNull(
      FirebaseAdminAgentRepository.parseFunctionCall(
        "setResidentActive",
        mapOf("name" to JsonPrimitive("Maria"), "apartment" to JsonPrimitive("1.º")),
      ),
    )
    assertNull(
      FirebaseAdminAgentRepository.parseFunctionCall(
        "saveKnowledge",
        mapOf("title" to JsonPrimitive("T".repeat(121)), "text" to JsonPrimitive("Texto")),
      ),
    )
    assertNull(
      FirebaseAdminAgentRepository.parseFunctionCall(
        "saveKnowledge",
        mapOf("title" to JsonPrimitive("Título"), "text" to JsonPrimitive("K".repeat(20001))),
      ),
    )
    assertNull(
      FirebaseAdminAgentRepository.parseFunctionCall(
        "publishAviso",
        mapOf("title" to JsonPrimitive("Título"), "body" to JsonPrimitive("B".repeat(2001))),
      ),
    )
    assertNull(
      FirebaseAdminAgentRepository.parseFunctionCall(
        "setWhatsappUrl",
        mapOf("url" to JsonPrimitive("https://chat.whatsapp.com/")),
      ),
    )
    assertNull(
      FirebaseAdminAgentRepository.parseFunctionCall(
        "setWhatsappUrl",
        mapOf("url" to JsonPrimitive("https://evil.example/chat")),
      ),
    )
    assertNull(
      FirebaseAdminAgentRepository.parseFunctionCall("deleteEverything", emptyMap()),
    )
  }
}
