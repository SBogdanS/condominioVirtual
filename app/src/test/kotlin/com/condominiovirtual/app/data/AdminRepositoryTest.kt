package com.condominiovirtual.app.data

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdminRepositoryTest {

  @Test
  fun createResident_validatesNameAndApartmentLimits() = runTest {
    val repo = FakeAdminRepository()

    val emptyName = repo.createResident("", "1.º Dto")
    assertTrue(emptyName.isFailure)

    val longName = repo.createResident("A".repeat(81), "1.º Dto")
    assertTrue(longName.isFailure)

    val emptyApt = repo.createResident("Maria", "")
    assertTrue(emptyApt.isFailure)

    val longApt = repo.createResident("Maria", "B".repeat(41))
    assertTrue(longApt.isFailure)

    val valid = repo.createResident("Maria Silva", "2.º Esq.")
    assertTrue(valid.isSuccess)
  }

  @Test
  fun saveKnowledge_validatesTitleAndTextLimits() = runTest {
    val repo = FakeAdminRepository()

    val emptyTitle = repo.saveKnowledge("", "Texto")
    assertTrue(emptyTitle.isFailure)

    val longTitle = repo.saveKnowledge("T".repeat(121), "Texto")
    assertTrue(longTitle.isFailure)

    val emptyText = repo.saveKnowledge("Título", "")
    assertTrue(emptyText.isFailure)

    val longText = repo.saveKnowledge("Título", "T".repeat(20001))
    assertTrue(longText.isFailure)

    val valid = repo.saveKnowledge("Regulamento", "Regra 1.")
    assertTrue(valid.isSuccess)
  }

  @Test
  fun setWhatsappUrl_validatesUrlPrefix() = runTest {
    val repo = FakeAdminRepository()

    val invalidPrefix = repo.setWhatsappUrl("https://example.com/chat")
    assertTrue(invalidPrefix.isFailure)

    val valid = repo.setWhatsappUrl("https://chat.whatsapp.com/AbCdEf123")
    assertTrue(valid.isSuccess)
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
  fun resetResidentCode_createsNewCodeAndDeletesOld() = runTest {
    val repo = FakeAdminRepository(
      initialResidents = listOf(
        ResidentProfile("Maria Silva", "2.º Esq.", code = "OLDCODE1", active = true, bound = true),
      ),
      initialBoundCodes = setOf("OLDCODE1"),
    )

    val result = repo.resetResidentCode("OLDCODE1", "Maria Silva", "2.º Esq.")
    assertTrue(result.isSuccess)
    val newCode = result.getOrThrow()
    assertTrue(newCode.startsWith("NEWFAKE"))

    assertTrue(repo.residents.none { it.code == "OLDCODE1" })
    assertFalse("OLDCODE1" in repo.boundCodes)
    assertFalse(newCode in repo.boundCodes)

    val newProfile = repo.residents.first { it.code == newCode }
    assertTrue(newProfile.active)
    assertFalse(newProfile.bound)
    assertEquals("Maria Silva", newProfile.name)
  }

  @Test
  fun unbindDevice_removesBindingLogsWithoutCodeAndBlocksAdmin() = runTest {
    val repo = FakeAdminRepository(
      initialResidents = listOf(
        ResidentProfile("Maria Silva", "2.º Esq.", code = "CODE1", active = true, bound = true),
        ResidentProfile("Admin", "0.º", role = "admin", code = "ADMIN1", active = true, bound = true),
      ),
      initialBoundCodes = setOf("CODE1", "ADMIN1"),
    )

    val unbindRes = repo.unbindDevice("CODE1")
    assertTrue(unbindRes.isSuccess)
    assertFalse("CODE1" in repo.boundCodes)
    assertFalse(repo.residents.first { it.code == "CODE1" }.bound)
    val (action, summary) = repo.logs.last()
    assertEquals("unbindDevice", action)
    assertTrue(summary.contains("Maria Silva"))
    assertFalse(summary.contains("CODE1"))

    val unbindAdmin = repo.unbindDevice("ADMIN1")
    assertTrue(unbindAdmin.isFailure)
    assertTrue("ADMIN1" in repo.boundCodes)
  }

  @Test
  fun deleteResident_removesResidentBindingLogsWithoutCodeAndBlocksAdmin() = runTest {
    val repo = FakeAdminRepository(
      initialResidents = listOf(
        ResidentProfile("Maria Silva", "2.º Esq.", code = "CODE1", active = true, bound = true),
        ResidentProfile("Admin", "0.º", role = "admin", code = "ADMIN1", active = true, bound = true),
      ),
      initialBoundCodes = setOf("CODE1", "ADMIN1"),
    )

    val deleteRes = repo.deleteResident("CODE1", "Maria Silva", "2.º Esq.")
    assertTrue(deleteRes.isSuccess)
    assertTrue(repo.residents.none { it.code == "CODE1" })
    assertFalse("CODE1" in repo.boundCodes)
    val (action, summary) = repo.logs.last()
    assertEquals("deleteResident", action)
    assertEquals("Eliminada conta de morador e respetivos dados (RGPD)", summary)
    assertFalse(summary.contains("Maria Silva"))
    assertFalse(summary.contains("2.º Esq."))
    assertFalse(summary.contains("CODE1"))

    val deleteAdmin = repo.deleteResident("ADMIN1", "Admin", "0.º")
    assertTrue(deleteAdmin.isFailure)
    assertTrue(repo.residents.any { it.code == "ADMIN1" })
    assertTrue("ADMIN1" in repo.boundCodes)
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
