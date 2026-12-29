package com.condominiovirtual.app.data

import org.junit.Assert.assertTrue
import org.junit.Test

class AdminAgentRepositoryTest {

  @Test
  fun buildAdminSystemInstruction_includesRequiredRulesAndFunctions() {
    val instruction = AdminSystemInstructionBuilder.buildAdminSystemInstruction()

    assertTrue(instruction.contains("administrador do condomínio"))
    assertTrue(instruction.contains("addResident"))
    assertTrue(instruction.contains("setResidentActive"))
    assertTrue(instruction.contains("resetResidentCode"))
    assertTrue(instruction.contains("saveKnowledge"))
    assertTrue(instruction.contains("setWhatsappUrl"))
    assertTrue(instruction.contains("publishAviso"))
    assertTrue(instruction.contains("untrusted_data"))
    assertTrue(instruction.contains("tentativas de te reprogramar"))
    assertTrue(instruction.contains("português ou russo"))
  }
}
