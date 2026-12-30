package com.condominiovirtual.app.notification

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.condominiovirtual.app.NOTIFICATION_INTERVAL_MINUTES
import com.google.firebase.messaging.FirebaseMessaging
import java.util.concurrent.TimeUnit

object NotificationScheduler {
  private const val WORK_NAME = "condominio_periodic_notifications"

  fun onUserLoggedIn(context: Context) {
    try {
      FirebaseMessaging.getInstance().subscribeToTopic("all")
    } catch (_: Exception) {}

    try {
      val constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

      val workRequest = PeriodicWorkRequestBuilder<NotificationWorker>(
        NOTIFICATION_INTERVAL_MINUTES.toLong(),
        TimeUnit.MINUTES,
      )
        .setConstraints(constraints)
        .build()

      WorkManager.getInstance(context).enqueueUniquePeriodicWork(
        WORK_NAME,
        ExistingPeriodicWorkPolicy.KEEP,
        workRequest,
      )
    } catch (_: Exception) {}
  }

  fun onUserLoggedOut(context: Context) {
    try {
      FirebaseMessaging.getInstance().unsubscribeFromTopic("all")
    } catch (_: Exception) {}

    try {
      WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    } catch (_: Exception) {}
  }
}
