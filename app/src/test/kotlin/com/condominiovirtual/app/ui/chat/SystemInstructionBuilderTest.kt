package com.condominiovirtual.app.ui.chat

import com.condominiovirtual.app.data.KnowledgeDocument
import com.condominiovirtual.app.data.SystemInstructionBuilder
import org.junit.Assert.assertTrue
import org.junit.Test

class SystemInstructionBuilderTest {

  @Test
  fun buildSystemInstruction_withEmptyDocuments_returnsNoKnowledgeNotice() {
    val instruction = SystemInstructionBuilder.buildSystemInstruction(emptyList())

    assertTrue(instruction.contains("A base de conhecimento ainda não está preenchida"))
    assertTrue(instruction.contains("112"))
  }

  @Test
  fun buildSystemInstruction_withDocuments_includesFormattedDocsInOrder() {
    val d1 = KnowledgeDocument(id = "1", title = "Regulamento", text = "Regra 1", order = 1)
    val d2 = KnowledgeDocument(id = "2", title = "Lixo", text = "Horário 20h", order = 2)

    val instruction = SystemInstructionBuilder.buildSystemInstruction(listOf(d2, d1))

    assertTrue(instruction.contains("=== Documento: Regulamento ==="))
    assertTrue(instruction.contains("Regra 1"))
    assertTrue(instruction.contains("=== Documento: Lixo ==="))
    assertTrue(instruction.contains("Horário 20h"))

    val regIndex = instruction.indexOf("Regulamento")
    val lixoIndex = instruction.indexOf("Lixo")
    assertTrue(regIndex < lixoIndex)
  }

  @Test
  fun buildSystemInstruction_truncatesAt30kChars() {
    val longText = "A".repeat(20000)
    val d1 = KnowledgeDocument(id = "1", title = "Doc 1", text = longText, order = 1)
    val d2 = KnowledgeDocument(id = "2", title = "Doc 2", text = longText, order = 2)

    val instruction = SystemInstructionBuilder.buildSystemInstruction(listOf(d1, d2))

    assertTrue(instruction.length <= 31500)
  }
}
