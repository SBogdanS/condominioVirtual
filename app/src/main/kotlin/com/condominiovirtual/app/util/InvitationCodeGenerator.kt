package com.condominiovirtual.app.util

import java.security.SecureRandom

object InvitationCodeGenerator {
  const val CHARSET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
  private val random = SecureRandom()

  fun generateCode(length: Int = 8): String {
    val sb = StringBuilder(length)
    repeat(length) {
      val index = random.nextInt(CHARSET.length)
      sb.append(CHARSET[index])
    }
    return sb.toString()
  }

  suspend fun generateUniqueCode(
    maxAttempts: Int = 5,
    length: Int = 8,
    codeGenerator: (Int) -> String = ::generateCode,
    exists: suspend (String) -> Boolean,
  ): String? {
    repeat(maxAttempts) {
      val candidate = codeGenerator(length)
      if (!exists(candidate)) {
        return candidate
      }
    }
    return null
  }
}
