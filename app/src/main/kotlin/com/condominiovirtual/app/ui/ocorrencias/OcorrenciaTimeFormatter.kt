package com.condominiovirtual.app.ui.ocorrencias

import com.condominiovirtual.app.OCORRENCIA_ALERTA_DIAS
import java.util.Date

data class OcorrenciaTimeDisplay(
  val text: String,
  val isAlert: Boolean,
)

object OcorrenciaTimeFormatter {
  fun formatTime(
    status: String,
    createdAt: Date?,
    resolvedAt: Date?,
    now: Date = Date(),
    alertDaysThreshold: Int = OCORRENCIA_ALERTA_DIAS,
  ): OcorrenciaTimeDisplay {
    if (createdAt == null) {
      return OcorrenciaTimeDisplay("", false)
    }

    val isResolved = status == "resolvida"
    val endTime = if (isResolved) (resolvedAt ?: now) else now
    val diffMs = maxOf(0L, endTime.time - createdAt.time)

    val diffMinutes = (diffMs / (1000 * 60)).toInt()
    val diffHours = (diffMs / (1000 * 60 * 60)).toInt()
    val diffDays = (diffMs / (1000 * 60 * 60 * 24)).toInt()

    val timeString = when {
      diffDays >= 1 -> if (diffDays == 1) "1 dia" else "$diffDays dias"
      diffHours >= 1 -> if (diffHours == 1) "1 hora" else "$diffHours horas"
      diffMinutes >= 1 -> if (diffMinutes == 1) "1 minuto" else "$diffMinutes minutos"
      else -> "menos de 1 minuto"
    }

    return if (isResolved) {
      OcorrenciaTimeDisplay("Resolvida em $timeString", false)
    } else {
      val isAlert = diffDays >= alertDaysThreshold
      OcorrenciaTimeDisplay("Aberta há $timeString", isAlert)
    }
  }
}
