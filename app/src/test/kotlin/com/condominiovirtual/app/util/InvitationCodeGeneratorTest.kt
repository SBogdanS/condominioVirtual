package com.condominiovirtual.app.util

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InvitationCodeGeneratorTest {

  @Test
  fun generateCode_returnsCorrectLengthAndCharset() {
    val code = InvitationCodeGenerator.generateCode(8)
    assertEquals(8, code.length)
    assertTrue(code.all { it in InvitationCodeGenerator.CHARSET })
  }

  @Test
  fun generateCode_generatesUniqueCodes() {
    val codes = (1..100).map { InvitationCodeGenerator.generateCode(8) }.toSet()
    assertEquals(100, codes.size)
  }

  @Test
  fun generateUniqueCode_retriesOnCollisionAndReturnsFirstFreeCode() = runTest {
    val candidates = ArrayDeque(listOf("AAAAAAAA", "BBBBBBBB", "CCCCCCCC"))
    val existingCodes = setOf("AAAAAAAA", "BBBBBBBB")
    var attempts = 0

    val result = InvitationCodeGenerator.generateUniqueCode(
      maxAttempts = 5,
      codeGenerator = { candidates.removeFirst() },
      exists = { code ->
        attempts++
        code in existingCodes
      },
    )

    assertEquals("CCCCCCCC", result)
    assertEquals(3, attempts)
  }

  @Test
  fun generateUniqueCode_returnsNullAfterMaxAttemptsWhenAllCollide() = runTest {
    var attempts = 0

    val result = InvitationCodeGenerator.generateUniqueCode(
      maxAttempts = 5,
      codeGenerator = { "COLLIDE1" },
      exists = {
        attempts++
        true
      },
    )

    assertNull(result)
    assertEquals(5, attempts)
  }
}
