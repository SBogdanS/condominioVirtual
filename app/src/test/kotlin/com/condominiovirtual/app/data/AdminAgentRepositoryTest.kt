package com.condominiovirtual.app.data

import com.condominiovirtual.app.DEFAULT_ASSISTANT_MODEL
import java.util.Date
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdminAgentRepositoryTest {

  @Test
  fun buildAdminSystemInstruction_includesRequiredRules() {
    val instruction = AdminSystemInstructionBuilder.buildAdminSystemInstruction()

    assertTrue(instruction.contains("administrador do condomínio"))
    assertTrue(instruction.contains("listResidents"))
    assertTrue(instruction.contains("listKnowledge"))
    assertTrue(instruction.contains("listAvisos"))
    assertTrue(instruction.contains("listOcorrencias"))
    assertTrue(instruction.contains("getConfig"))
    assertTrue(instruction.contains("listAdminLog"))
    assertTrue(instruction.contains("addResident"))
    assertTrue(instruction.contains("setResidentActive"))
    assertTrue(instruction.contains("saveKnowledge"))
    assertTrue(instruction.contains("setWhatsappUrl"))
    assertTrue(instruction.contains("publishAviso"))
    assertTrue(instruction.contains("ok"))
    assertTrue(instruction.contains("português europeu"))
  }

  @Test
  fun executeReadOnlyTool_returnsDataWithoutInvitationCodesAndHandlesErrors() = runTest {
    val fakeReader = FakeAdminDatabaseReader(
      residents = listOf(
        ResidentProfile("Maria Silva", "2.º Esq.", role = "resident", code = "SECRET1", active = true),
        ResidentProfile("João Costa", "3.º Dto.", role = "resident", code = "SECRET2", active = false),
      ),
      knowledge = listOf(
        KnowledgeDocument(id = "k1", title = "Horário do Lixo", text = "Das 20h às 22h.", order = 1),
      ),
      avisos = listOf(
        Aviso(id = "a1", title = "Elevador", body = "Manutenção amanhã.", authorName = "Admin", createdAt = Date()),
      ),
      ocorrencias = listOf(
        Ocorrencia(
          id = "o1",
          category = "agua",
          location = "garagem",
          description = "Fuga perto do lugar 4",
          urgent = true,
          status = "em_curso",
          residentCode = "SECRET1",
          residentName = "Maria Silva",
          apartment = "2.º Esq.",
          adminNote = "Canalizador contactado.",
          createdAt = Date(),
        ),
      ),
      config = AdminConfigSnapshot(
        whatsappGroupUrl = "https://chat.whatsapp.com/ABC123",
        assistantModel = "gemini-4-hydrogen",
      ),
      adminLog = listOf(
        AdminLogEntry(id = "l1", action = "addResident", summary = "Criado morador Maria", createdAt = Date()),
      ),
    )

    val repo = FirebaseAdminAgentRepository(databaseReader = fakeReader)

    val residentsJson = repo.executeReadOnlyTool("listResidents", mapOf("query" to JsonPrimitive("Maria")))
    assertEquals("ok", residentsJson["status"]?.jsonPrimitive?.content)
    assertEquals("1", residentsJson["count"]?.jsonPrimitive?.content)
    assertFalse(residentsJson.toString().contains("SECRET1"))
    assertTrue(residentsJson["residents"]!!.jsonArray.first().jsonObject["name"]!!.jsonPrimitive.content == "Maria Silva")

    val knowledgeJson = repo.executeReadOnlyTool("listKnowledge", emptyMap())
    assertEquals("ok", knowledgeJson["status"]?.jsonPrimitive?.content)
    assertTrue(knowledgeJson.toString().contains("Horário do Lixo"))

    val avisosJson = repo.executeReadOnlyTool("listAvisos", emptyMap())
    assertEquals("ok", avisosJson["status"]?.jsonPrimitive?.content)
    assertTrue(avisosJson.toString().contains("Elevador"))

    val occJson = repo.executeReadOnlyTool("listOcorrencias", emptyMap())
    assertEquals("ok", occJson["status"]?.jsonPrimitive?.content)
    assertTrue(occJson.toString().contains("Fuga perto do lugar 4"))
    assertFalse(occJson.toString().contains("SECRET1"))

    val configJson = repo.executeReadOnlyTool("getConfig", emptyMap())
    assertEquals("ok", configJson["status"]?.jsonPrimitive?.content)
    assertTrue(configJson.toString().contains("https://chat.whatsapp.com/ABC123"))

    val logJson = repo.executeReadOnlyTool("listAdminLog", emptyMap())
    assertEquals("ok", logJson["status"]?.jsonPrimitive?.content)
    assertTrue(logJson.toString().contains("addResident"))

    val unknownJson = repo.executeReadOnlyTool("unknownRead", emptyMap())
    assertEquals("error", unknownJson["status"]?.jsonPrimitive?.content)

    fakeReader.shouldFail = true
    val failJson = repo.executeReadOnlyTool("listResidents", emptyMap())
    assertEquals("error", failJson["status"]?.jsonPrimitive?.content)
    assertTrue(failJson.toString().contains("PERMISSION_DENIED"))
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
