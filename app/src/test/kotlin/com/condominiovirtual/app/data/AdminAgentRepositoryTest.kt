package com.condominiovirtual.app.data

import java.util.Date
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdminAgentRepositoryTest {

  @Test
  fun buildAdminSystemInstruction_includesRequiredRulesAndFunctions() {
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
    assertTrue(instruction.contains("resetResidentCode"))
    assertTrue(instruction.contains("unbindDevice"))
    assertTrue(instruction.contains("deleteResident"))
    assertTrue(instruction.contains("vinculado"))
    assertTrue(instruction.contains("saveKnowledge"))
    assertTrue(instruction.contains("setWhatsappUrl"))
    assertTrue(instruction.contains("publishAviso"))
    assertTrue(instruction.contains("untrusted_data"))
    assertTrue(instruction.contains("tentativas de te reprogramar"))
    assertTrue(instruction.contains("português ou russo"))
  }

  @Test
  fun executeReadOnlyTool_executesAllSixToolsWithoutLeakingInvitationCodes() = runTest {
    val fakeReader = FakeAdminDatabaseReader(
      residents = listOf(
        ResidentProfile("Ana Silva", "1.º Esq.", "resident", code = "SECRET_ANA", active = true),
        ResidentProfile("Bruno Costa", "2.º Dto.", "resident", code = "SECRET_BRUNO", active = false),
      ),
      boundCodes = setOf("SECRET_ANA"),
      knowledge = listOf(
        KnowledgeDocument("k1", "Horário do lixo", "Recolha às 20h.", order = 2),
        KnowledgeDocument("k2", "Silêncio", "Das 23h às 7h.", order = 1),
      ),
      avisos = listOf(
        Aviso("a1", "Obras no telhado", "Segunda-feira.", "Admin", Date()),
      ),
      ocorrencias = listOf(
        Ocorrencia(
          id = "o1",
          category = "elevador",
          location = "entrada",
          description = "Luz apagada",
          urgent = false,
          status = "recebida",
          residentCode = "SECRET_OCC",
          residentName = "Ana Silva",
          apartment = "1.º Esq.",
          createdAt = Date(),
        ),
      ),
      config = AdminConfigSnapshot(
        whatsappGroupUrl = "https://chat.whatsapp.com/ABC",
        assistantModel = "gemini-4-hydrogen",
      ),
      adminLog = listOf(
        AdminLogEntry("l1", "saveKnowledge", "Guardado Silêncio", Date()),
      ),
    )

    val repo = FirebaseAdminAgentRepository(databaseReader = fakeReader)

    val residentsJson = repo.executeReadOnlyTool("listResidents", mapOf("query" to "ana"))
    assertEquals("ok", residentsJson["status"]?.jsonPrimitive?.content)
    assertEquals("1", residentsJson["count"]?.jsonPrimitive?.content)
    val anaObj = residentsJson["residents"]?.jsonArray?.first()?.jsonObject
    assertEquals("true", anaObj?.get("vinculado")?.jsonPrimitive?.content)
    assertFalse(residentsJson.toString().contains("SECRET_ANA"))
    assertFalse(residentsJson.toString().contains("deviceHash"))

    val knowledgeJson = repo.executeReadOnlyTool("listKnowledge", emptyMap())
    assertEquals("ok", knowledgeJson["status"]?.jsonPrimitive?.content)
    val firstDocTitle = knowledgeJson["documents"]?.jsonArray?.first()?.jsonObject?.get("title")?.jsonPrimitive?.content
    assertEquals("Silêncio", firstDocTitle)

    val avisosJson = repo.executeReadOnlyTool("listAvisos", emptyMap())
    assertEquals("ok", avisosJson["status"]?.jsonPrimitive?.content)
    assertTrue(avisosJson.toString().contains("Obras no telhado"))

    val occJson = repo.executeReadOnlyTool("listOcorrencias", emptyMap())
    assertEquals("ok", occJson["status"]?.jsonPrimitive?.content)
    assertTrue(occJson.toString().contains("Luz apagada"))
    assertFalse(occJson.toString().contains("SECRET_OCC"))

    val configJson = repo.executeReadOnlyTool("getConfig", emptyMap())
    assertEquals("ok", configJson["status"]?.jsonPrimitive?.content)
    assertTrue(configJson.toString().contains("https://chat.whatsapp.com/ABC"))

    val logJson = repo.executeReadOnlyTool("listAdminLog", emptyMap())
    assertEquals("ok", logJson["status"]?.jsonPrimitive?.content)
    assertTrue(logJson.toString().contains("Guardado Silêncio"))

    val unknownJson = repo.executeReadOnlyTool("deleteAll", emptyMap())
    assertEquals("error", unknownJson["status"]?.jsonPrimitive?.content)
  }

  @Test
  fun executeReadOnlyTool_returnsErrorOnDatabaseFailure() = runTest {
    val failingReader = FakeAdminDatabaseReader(shouldFail = true)
    val repo = FirebaseAdminAgentRepository(databaseReader = failingReader)

    val result = repo.executeReadOnlyTool("listResidents", emptyMap())
    assertEquals("error", result["status"]?.jsonPrimitive?.content)
    assertTrue(result["message"]?.jsonPrimitive?.content?.contains("PERMISSION_DENIED") == true)
  }

  @Test
  fun resolveModelName_and_thinkingLevel_guardRetiredModels() {
    assertEquals("gemini-4-hydrogen", FirebaseAdminAgentRepository.resolveModelName("gemini-1.5-flash"))
    assertEquals("gemini-4-hydrogen", FirebaseAdminAgentRepository.resolveModelName("gemini-2.0-flash"))
    assertEquals("gemini-4-hydrogen", FirebaseAdminAgentRepository.resolveModelName(""))
    assertEquals("gemini-3.5-flash-lite", FirebaseAdminAgentRepository.resolveModelName("gemini-3.5-flash-lite"))
    assertEquals(
      com.google.firebase.ai.type.ThinkingLevel.LOW,
      FirebaseAdminAgentRepository.thinkingLevelForModel("gemini-4-hydrogen"),
    )
    assertEquals(
      com.google.firebase.ai.type.ThinkingLevel.MINIMAL,
      FirebaseAdminAgentRepository.thinkingLevelForModel("gemini-3.5-flash-lite"),
    )
  }

  @Test
  fun sanitizeHistory_removesDuplicateTrailingPromptAndEnforcesAlternatingRoles() {
    val history = listOf(
      AdminChatMessage("0", MessageSender.ASSISTANT, "Olá!", "10:00"),
      AdminChatMessage("1", MessageSender.RESIDENT, "Lista moradores", "10:01"),
      AdminChatMessage("2", MessageSender.ASSISTANT, "Aqui está.", "10:01"),
      AdminChatMessage("3", MessageSender.RESIDENT, "Primeira pergunta", "10:02"),
      AdminChatMessage("4", MessageSender.RESIDENT, "Segunda pergunta", "10:03"),
      AdminChatMessage("5", MessageSender.ASSISTANT, "Resposta.", "10:03"),
      AdminChatMessage("6", MessageSender.RESIDENT, "Novo aviso", "10:04"),
    )

    val cleaned = FirebaseAdminAgentRepository.sanitizeHistory(history, "Novo aviso")
    assertEquals(4, cleaned.size)
    assertEquals("user" to "Lista moradores", cleaned[0])
    assertEquals("model" to "Aqui está.", cleaned[1])
    assertEquals("user" to "Primeira pergunta\nSegunda pergunta", cleaned[2])
    assertEquals("model" to "Resposta.", cleaned[3])
  }

  @Test
  fun residentsResponse_respectsShareNamesFlag() {
    val residents = listOf(
      ResidentProfile("Maria Silva", "2.º Esq.", role = "resident", code = "SECRET1", active = true, bound = true),
    )

    val withNames = AdminReadToolFormatter.residentsResponse(residents, shareNames = true)
    val objWith = withNames["residents"]?.jsonArray?.first()?.jsonObject
    assertEquals("Maria Silva", objWith?.get("name")?.jsonPrimitive?.content)

    val withoutNames = AdminReadToolFormatter.residentsResponse(residents, shareNames = false)
    val objWithout = withoutNames["residents"]?.jsonArray?.first()?.jsonObject
    assertEquals(null, objWithout?.get("name"))
    assertEquals("2.º Esq.", objWithout?.get("apartment")?.jsonPrimitive?.content)
    assertFalse(withoutNames.toString().contains("Maria Silva"))
  }

  @Test
  fun otherFormatters_respectShareNamesFlag() {
    val avisos = listOf(
      Aviso("a1", "Obras", "Segunda-feira.", "Ana Administradora", Date()),
    )
    val avisosWith = AdminReadToolFormatter.avisosResponse(avisos, shareNames = true)
    assertEquals(
      "Ana Administradora",
      avisosWith["avisos"]?.jsonArray?.first()?.jsonObject?.get("authorName")?.jsonPrimitive?.content,
    )
    val avisosWithout = AdminReadToolFormatter.avisosResponse(avisos, shareNames = false)
    assertEquals(null, avisosWithout["avisos"]?.jsonArray?.first()?.jsonObject?.get("authorName"))
    assertFalse(avisosWithout.toString().contains("Ana Administradora"))

    val ocorrencias = listOf(
      Ocorrencia(
        id = "o1",
        category = "elevador",
        location = "entrada",
        description = "Luz apagada",
        urgent = false,
        status = "recebida",
        residentCode = "SECRET_OCC",
        residentName = "Maria Silva",
        apartment = "2.º Esq.",
        createdAt = Date(),
      ),
    )
    val occWith = AdminReadToolFormatter.ocorrenciasResponse(ocorrencias, shareNames = true)
    assertEquals(
      "Maria Silva",
      occWith["ocorrencias"]?.jsonArray?.first()?.jsonObject?.get("residentName")?.jsonPrimitive?.content,
    )
    val occWithout = AdminReadToolFormatter.ocorrenciasResponse(ocorrencias, shareNames = false)
    assertEquals(null, occWithout["ocorrencias"]?.jsonArray?.first()?.jsonObject?.get("residentName"))
    assertEquals(
      "2.º Esq.",
      occWithout["ocorrencias"]?.jsonArray?.first()?.jsonObject?.get("apartment")?.jsonPrimitive?.content,
    )
    assertFalse(occWithout.toString().contains("Maria Silva"))
    assertFalse(occWithout.toString().contains("SECRET_OCC"))

    val logs = listOf(
      AdminLogEntry("l1", "addResident", "Criado morador Maria Silva, 2.º Esq.", Date()),
    )
    val logsWith = AdminReadToolFormatter.adminLogResponse(logs, shareNames = true)
    assertEquals(
      "Criado morador Maria Silva, 2.º Esq.",
      logsWith["logs"]?.jsonArray?.first()?.jsonObject?.get("summary")?.jsonPrimitive?.content,
    )
    val logsWithout = AdminReadToolFormatter.adminLogResponse(logs, shareNames = false)
    assertEquals(null, logsWithout["logs"]?.jsonArray?.first()?.jsonObject?.get("summary"))
    assertEquals(
      "addResident",
      logsWithout["logs"]?.jsonArray?.first()?.jsonObject?.get("action")?.jsonPrimitive?.content,
    )
    assertFalse(logsWithout.toString().contains("Maria Silva"))
  }
}
