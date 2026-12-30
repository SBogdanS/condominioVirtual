package com.condominiovirtual.app.data

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ConfigRepositoryTest {

  @Test
  fun getWhatsappGroupUrl_success_returnsUrl() = runTest {
    val repository = FakeConfigRepository(
      urlResult = Result.success("https://chat.whatsapp.com/TEST12345"),
    )
    val result = repository.getWhatsappGroupUrl()

    assertTrue(result.isSuccess)
    assertEquals("https://chat.whatsapp.com/TEST12345", result.getOrNull())
  }

  @Test
  fun getWhatsappGroupUrl_empty_returnsNull() = runTest {
    val repository = FakeConfigRepository(
      urlResult = Result.success(null),
    )
    val result = repository.getWhatsappGroupUrl()

    assertTrue(result.isSuccess)
    assertNull(result.getOrNull())
  }

  @Test
  fun getWhatsappGroupUrl_invalidFormat_returnsRawString() = runTest {
    val repository = FakeConfigRepository(
      urlResult = Result.success("https://example.com/not-whatsapp"),
    )
    val result = repository.getWhatsappGroupUrl()

    assertTrue(result.isSuccess)
    assertEquals("https://example.com/not-whatsapp", result.getOrNull())
  }

  @Test
  fun getWhatsappGroupUrl_networkError_returnsFailure() = runTest {
    val repository = FakeConfigRepository(
      urlResult = Result.failure(Exception("Sem ligação.")),
    )
    val result = repository.getWhatsappGroupUrl()

    assertTrue(result.isFailure)
    assertEquals("Sem ligação.", result.exceptionOrNull()?.message)
  }

  @Test
  fun getPrivacyPolicy_returnsConfiguredOrNullOrError() = runTest {
    val withText = FakeConfigRepository(privacyResult = Result.success("Texto RGPD"))
    assertEquals("Texto RGPD", withText.getPrivacyPolicy().getOrNull())

    val empty = FakeConfigRepository(privacyResult = Result.success(null))
    assertNull(empty.getPrivacyPolicy().getOrNull())

    val failing = FakeConfigRepository(privacyResult = Result.failure(Exception("Erro")))
    assertTrue(failing.getPrivacyPolicy().isFailure)
  }
}
