package com.condominiovirtual.app.ui.chat

import com.condominiovirtual.app.data.Aviso
import com.condominiovirtual.app.data.KnowledgeDocument
import com.condominiovirtual.app.data.Ocorrencia
import com.condominiovirtual.app.data.SystemInstructionBuilder
import java.util.Date
import org.junit.Assert.assertFalse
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

  @Test
  fun buildSystemInstruction_includesPublicInfoWithoutPersonalData() {
    val instruction = SystemInstructionBuilder.buildSystemInstruction(
      documents = listOf(KnowledgeDocument(id = "1", title = "Regras", text = "Silêncio às 23h", order = 1)),
      avisos = listOf(Aviso(id = "a1", title = "Corte de Água", body = "Amanhã às 9h.", createdAt = Date())),
      ocorrencias = listOf(
        Ocorrencia(
          id = "o1",
          category = "elevador",
          location = "entrada",
          description = "Porta não fecha bem",
          urgent = true,
          status = "em_curso",
          residentCode = "PRIVCODE",
          residentName = "Ana Secreta",
          apartment = "4.º Esq.",
          adminNote = "Técnico agendado",
          createdAt = Date(),
        ),
      ),
      whatsappGroupUrl = "https://chat.whatsapp.com/GROUP123",
    )

    assertTrue(instruction.contains("APENAS DE LEITURA"))
    assertTrue(instruction.contains("https://chat.whatsapp.com/GROUP123"))
    assertTrue(instruction.contains("Corte de Água"))
    assertTrue(instruction.contains("Porta não fecha bem"))
    assertTrue(instruction.contains("Técnico agendado"))
    assertFalse(instruction.contains("PRIVCODE"))
    assertFalse(instruction.contains("Ana Secreta"))
    assertFalse(instruction.contains("4.º Esq."))
  }
}
