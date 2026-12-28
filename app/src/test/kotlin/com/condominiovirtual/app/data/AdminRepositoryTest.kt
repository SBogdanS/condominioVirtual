package com.condominiovirtual.app.data

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdminRepositoryTest {

  @Test
  fun inputValidator_enforcesBoundariesAndEmptyValues() {
    assertFalse(AdminInputValidator.isValidName(""))
    assertFalse(AdminInputValidator.isValidName("   "))
    assertTrue(AdminInputValidator.isValidName("A".repeat(80)))
    assertFalse(AdminInputValidator.isValidName("A".repeat(81)))

    assertFalse(AdminInputValidator.isValidApartment(""))
    assertFalse(AdminInputValidator.isValidApartment("   "))
    assertTrue(AdminInputValidator.isValidApartment("B".repeat(40)))
    assertFalse(AdminInputValidator.isValidApartment("B".repeat(41)))

    assertFalse(AdminInputValidator.isValidTitle(""))
    assertTrue(AdminInputValidator.isValidTitle("T".repeat(120)))
    assertFalse(AdminInputValidator.isValidTitle("T".repeat(121)))

    assertFalse(AdminInputValidator.isValidAvisoBody(""))
    assertTrue(AdminInputValidator.isValidAvisoBody("M".repeat(2000)))
    assertFalse(AdminInputValidator.isValidAvisoBody("M".repeat(2001)))

    assertFalse(AdminInputValidator.isValidKnowledgeText(""))
    assertTrue(AdminInputValidator.isValidKnowledgeText("K".repeat(20000)))
    assertFalse(AdminInputValidator.isValidKnowledgeText("K".repeat(20001)))

    assertFalse(AdminInputValidator.isValidWhatsappUrl(""))
    assertFalse(AdminInputValidator.isValidWhatsappUrl("https://chat.whatsapp.com/"))
    assertFalse(AdminInputValidator.isValidWhatsappUrl("https://example.com/group"))
    assertTrue(AdminInputValidator.isValidWhatsappUrl("https://chat.whatsapp.com/AbCdEf123"))
  }

  @Test
  fun findResidents_returnsSingleMultipleOrNone() = runTest {
    val repo = FakeAdminRepository(
      initialResidents = listOf(
        ResidentProfile("Maria Silva", "2.º Esq.", code = "CODE1"),
        ResidentProfile("Maria Santos", "3.º Dto.", code = "CODE2"),
        ResidentProfile("Carlos Mendes", "1.º Esq.", role = "admin", code = "ADMIN1"),
      ),
    )

    val single = repo.findResidents("Maria Silva", "2º Esq").getOrThrow()
    assertEquals(1, single.size)
    assertEquals("CODE1", single.first().code)

    val multiple = repo.findResidents("Maria", "").getOrThrow()
    assertEquals(2, multiple.size)

    val none = repo.findResidents("Inexistente", "9.º").getOrThrow()
    assertTrue(none.isEmpty())
  }

  @Test
  fun setResidentActive_updatesResidentAndBlocksAdminDeactivation() = runTest {
    val repo = FakeAdminRepository(
      initialResidents = listOf(
        ResidentProfile("Maria Silva", "2.º Esq.", code = "CODE1", active = true),
        ResidentProfile("Admin", "0.º", role = "admin", code = "ADMIN1", active = true),
      ),
    )

    val residentDisable = repo.setResidentActive("CODE1", false)
    assertTrue(residentDisable.isSuccess)
    assertFalse(repo.residents.first { it.code == "CODE1" }.active)

    val adminDisable = repo.setResidentActive("ADMIN1", false)
    assertTrue(adminDisable.isFailure)
    assertTrue(repo.residents.first { it.code == "ADMIN1" }.active)
  }

  @Test
  fun createResident_logsWithoutExposingCode() = runTest {
    val repo = FakeAdminRepository()
    val code = repo.createResident("  Ana Costa  ", "  4.º Dto  ").getOrThrow()

    assertEquals(1, repo.logs.size)
    val (action, summary) = repo.logs.first()
    assertEquals("addResident", action)
    assertTrue(summary.contains("Ana Costa"))
    assertFalse(summary.contains(code))
  }
}
