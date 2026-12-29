package com.condominiovirtual.app.notification

import java.util.Date

data class NotificationItem(
  val id: String,
  val channelId: String,
  val title: String,
  val body: String,
  val targetScreen: String,
)

object NotificationPlanner {

  fun planAvisosNotification(
    latestAvisos: List<Pair<String, Date>>,
    lastCheckedDate: Date?,
  ): Pair<NotificationItem?, Date> {
    if (latestAvisos.isEmpty()) return null to (lastCheckedDate ?: Date())

    val newestDate = latestAvisos.maxOf { it.second }
    if (lastCheckedDate == null) {
      return null to newestDate
    }

    val newAviso = latestAvisos.firstOrNull { it.second.after(lastCheckedDate) }
    if (newAviso != null) {
      val item = NotificationItem(
        id = "aviso-${newAviso.first}",
        channelId = "avisos",
        title = "Novo aviso",
        body = newAviso.first,
        targetScreen = "avisos",
      )
      return item to newestDate
    }

    return null to lastCheckedDate
  }

  fun planResidentOcorrenciaNotification(
    ownOcorrencias: List<Triple<String, String, Date>>,
    lastCheckedDate: Date?,
  ): Pair<NotificationItem?, Date> {
    if (ownOcorrencias.isEmpty()) return null to (lastCheckedDate ?: Date())

    val newestDate = ownOcorrencias.maxOf { it.third }
    if (lastCheckedDate == null) {
      return null to newestDate
    }

    val updatedOcc = ownOcorrencias.firstOrNull { it.third.after(lastCheckedDate) }
    if (updatedOcc != null) {
      val item = NotificationItem(
        id = "occ-${updatedOcc.first}",
        channelId = "atualizacoes",
        title = "A sua ocorrência foi atualizada",
        body = "Estado: ${updatedOcc.second}",
        targetScreen = "ocorrencias",
      )
      return item to newestDate
    }

    return null to lastCheckedDate
  }

  fun planAdminOcorrenciaNotification(
    recentOcorrencias: List<Triple<String, String, String>>,
    lastCheckedIds: Set<String>,
  ): Pair<NotificationItem?, Set<String>> {
    val allIds = lastCheckedIds + recentOcorrencias.map { it.first }
    val newRecebidas = recentOcorrencias.filter { it.third == "recebida" && it.first !in lastCheckedIds }

    if (lastCheckedIds.isEmpty()) {
      return null to allIds
    }

    val firstNew = newRecebidas.firstOrNull()
    if (firstNew != null) {
      val item = NotificationItem(
        id = "admin-occ-${firstNew.first}",
        channelId = "atualizacoes",
        title = "Nova ocorrência",
        body = firstNew.second,
        targetScreen = "ocorrencias",
      )
      return item to allIds
    }

    return null to allIds
  }
}
