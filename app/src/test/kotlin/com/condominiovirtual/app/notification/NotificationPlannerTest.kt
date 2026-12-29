package com.condominiovirtual.app.notification

import java.util.Date
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class NotificationPlannerTest {

  @Test
  fun planAvisosNotification_firstRun_returnsNoNotificationAndSetsBaseline() {
    val now = Date()
    val avisos = listOf("Aviso 1" to now)
    val (notif, baseline) = NotificationPlanner.planAvisosNotification(avisos, null)

    assertNull(notif)
    assertEquals(now, baseline)
  }

  @Test
  fun planAvisosNotification_newAviso_returnsNotificationItem() {
    val oldDate = Date(System.currentTimeMillis() - 10000)
    val newDate = Date(System.currentTimeMillis())
    val avisos = listOf("Aviso Novo" to newDate)

    val (notif, baseline) = NotificationPlanner.planAvisosNotification(avisos, oldDate)

    assertNotNull(notif)
    assertEquals("Novo aviso", notif?.title)
    assertEquals("Aviso Novo", notif?.body)
    assertEquals(newDate, baseline)
  }

  @Test
  fun planResidentOcorrenciaNotification_updatedOcc_returnsNotificationItem() {
    val oldDate = Date(System.currentTimeMillis() - 10000)
    val newDate = Date(System.currentTimeMillis())
    val ownOccs = listOf(Triple("id-1", "Em curso", newDate))

    val (notif, baseline) = NotificationPlanner.planResidentOcorrenciaNotification(ownOccs, oldDate)

    assertNotNull(notif)
    assertEquals("A sua ocorrência foi atualizada", notif?.title)
    assertEquals("Estado: Em curso", notif?.body)
    assertEquals(newDate, baseline)
  }

  @Test
  fun planAdminOcorrenciaNotification_newRecebida_returnsNotificationItem() {
    val knownIds = setOf("old-id-1")
    val recentOccs = listOf(
      Triple("old-id-1", "Iluminação", "recebida"),
      Triple("new-id-2", "Elevador", "recebida"),
    )

    val (notif, newKnown) = NotificationPlanner.planAdminOcorrenciaNotification(recentOccs, knownIds)

    assertNotNull(notif)
    assertEquals("Nova ocorrência", notif?.title)
    assertEquals("Elevador", notif?.body)
    assertEquals(setOf("old-id-1", "new-id-2"), newKnown)
  }
}
