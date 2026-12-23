package com.condominiovirtual.app.ui.ocorrencias

import java.util.Date
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OcorrenciaTimeFormatterTest {
  @Test
  fun openOcorrencia_underThreshold_isNotAlert() {
    val now = Date()
    val createdAt = Date(now.time - (2 * 24 * 60 * 60 * 1000L)) // 2 days ago
    val display = OcorrenciaTimeFormatter.formatTime("recebida", createdAt, null, now, alertDaysThreshold = 3)

    assertEquals("Aberta há 2 dias", display.text)
    assertFalse(display.isAlert)
  }

  @Test
  fun openOcorrencia_atOrOverThreshold_isAlert() {
    val now = Date()
    val createdAt = Date(now.time - (4 * 24 * 60 * 60 * 1000L)) // 4 days ago
    val display = OcorrenciaTimeFormatter.formatTime("recebida", createdAt, null, now, alertDaysThreshold = 3)

    assertEquals("Aberta há 4 dias", display.text)
    assertTrue(display.isAlert)
  }

  @Test
  fun resolvedOcorrencia_showsResolvedTimeAndNotAlert() {
    val createdAt = Date(1000000L)
    val resolvedAt = Date(1000000L + (1 * 24 * 60 * 60 * 1000L)) // 1 day later
    val display = OcorrenciaTimeFormatter.formatTime("resolvida", createdAt, resolvedAt, Date(), alertDaysThreshold = 3)

    assertEquals("Resolvida em 1 dia", display.text)
    assertFalse(display.isAlert)
  }
}
