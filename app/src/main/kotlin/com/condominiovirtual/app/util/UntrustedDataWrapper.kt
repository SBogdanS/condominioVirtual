package com.condominiovirtual.app.util

object UntrustedDataWrapper {
  fun truncateText(text: String, maxLength: Int = 300): String {
    val trimmed = text.trim()
    return if (trimmed.length <= maxLength) trimmed else trimmed.take(maxLength)
  }

  fun wrapUntrustedData(content: String): String {
    return "{\"untrusted_data\": $content}"
  }
}
