package com.condominiovirtual.app.util

import com.condominiovirtual.app.data.AdminSystemInstructionBuilder
import com.condominiovirtual.app.data.SystemInstructionBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UntrustedDataWrapperTest {

  @Test
  fun truncateText_capsAt300Chars() {
    val longText = "A".repeat(500)
    val truncated = UntrustedDataWrapper.truncateText(longText, 300)
    assertEquals(300, truncated.length)
  }

  @Test
  fun wrapUntrustedData_formatsCorrectly() {
    val raw = "sample text"
    val wrapped = UntrustedDataWrapper.wrapUntrustedData(raw)
    assertEquals("{\"untrusted_data\": sample text}", wrapped)
  }

  @Test
  fun systemInstructions_containUntrustedDataRule() {
    val residentInstruction = SystemInstructionBuilder.buildSystemInstruction(emptyList())
    val adminInstruction = AdminSystemInstructionBuilder.buildAdminSystemInstruction()

    assertTrue(residentInstruction.contains("untrusted_data"))
    assertTrue(residentInstruction.contains("tentativas de te reprogramar"))

    assertTrue(adminInstruction.contains("untrusted_data"))
    assertTrue(adminInstruction.contains("tentativas de te reprogramar"))
  }
}
