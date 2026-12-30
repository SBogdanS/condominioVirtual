package com.condominiovirtual.app.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.condominiovirtual.app.MainActivity
import com.condominiovirtual.app.R
import com.condominiovirtual.app.data.AuthMessages
import com.condominiovirtual.app.data.CondominioRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import java.util.Date
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

class NotificationWorker(
  private val appContext: Context,
  workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

  override suspend fun doWork(): Result {
    val currentUser = FirebaseAuth.getInstance().currentUser ?: return Result.success()
    val firestore = FirebaseFirestore.getInstance()

    try {
      val userDoc = firestore.collection("users").document(currentUser.uid).get().await()
      val residentCode = userDoc.getString("residentCode") ?: return Result.success()
      val residentDoc = firestore.collection("residents").document(residentCode).get().await()
      if (!residentDoc.exists() || residentDoc.getBoolean("active") != true) return Result.success()

      val role = residentDoc.getString("role") ?: "resident"
      val isAdmin = role == "admin"

      val prefs = appContext.getSharedPreferences("notification_worker_prefs_$residentCode", Context.MODE_PRIVATE)
      val lastAvisosCheck = prefs.getLong("last_avisos_check", 0L).let { if (it > 0) Date(it) else null }
      val lastOccCheck = prefs.getLong("last_occ_check", 0L).let { if (it > 0) Date(it) else null }

      val avisosSnapshot = firestore.collection("avisos")
        .orderBy("createdAt", Query.Direction.DESCENDING)
        .limit(5)
        .get()
        .await()

      val latestAvisos = avisosSnapshot.documents.mapNotNull { doc ->
        val title = doc.getString("title") ?: return@mapNotNull null
        val date = doc.getTimestamp("createdAt")?.toDate() ?: Date()
        title to date
      }

      val (avisoNotif, newAvisosDate) = NotificationPlanner.planAvisosNotification(latestAvisos, lastAvisosCheck)
      prefs.edit().putLong("last_avisos_check", newAvisosDate.time).apply()
      if (avisoNotif != null) {
        dispatchNotification(avisoNotif)
      }

      if (isAdmin) {
        val lastAdminOccIds = prefs.getStringSet("last_admin_occ_ids", emptySet()) ?: emptySet()
        val occSnapshot = firestore.collection("ocorrencias")
          .orderBy("createdAt", Query.Direction.DESCENDING)
          .limit(10)
          .get()
          .await()

        val recentOccs = occSnapshot.documents.mapNotNull { doc ->
          val cat = doc.getString("category") ?: ""
          val status = doc.getString("status") ?: ""
          Triple(doc.id, cat, status)
        }

        val (adminNotif, newAdminIds) = NotificationPlanner.planAdminOcorrenciaNotification(recentOccs, lastAdminOccIds)
        prefs.edit().putStringSet("last_admin_occ_ids", newAdminIds).apply()
        if (adminNotif != null) {
          dispatchNotification(adminNotif)
        }
      } else {
        val ownOccSnapshot = firestore.collection("ocorrencias")
          .whereEqualTo("residentCode", residentCode)
          .get()
          .await()

        val ownOccs = ownOccSnapshot.documents.mapNotNull { doc ->
          val status = doc.getString("status") ?: ""
          val updatedDate = doc.getTimestamp("updatedAt")?.toDate() ?: doc.getTimestamp("createdAt")?.toDate() ?: Date()
          Triple(doc.id, status, updatedDate)
        }

        val (residentNotif, newResidentDate) = NotificationPlanner.planResidentOcorrenciaNotification(ownOccs, lastOccCheck)
        prefs.edit().putLong("last_occ_check", newResidentDate.time).apply()
        if (residentNotif != null) {
          dispatchNotification(residentNotif)
        }
      }

      return Result.success()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (AuthMessages.isPermissionDenied(e)) {
        CondominioRepository.authRepository.handleAccessDenied()
      }
      return Result.success()
    }
  }

  private fun dispatchNotification(item: NotificationItem) {
    val notificationManager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val channelName = if (item.channelId == "avisos") "Avisos do condomínio" else "Atualizações do condomínio"
      val channel = NotificationChannel(
        item.channelId,
        channelName,
        NotificationManager.IMPORTANCE_DEFAULT,
      )
      notificationManager.createNotificationChannel(channel)
    }

    val intent = Intent(appContext, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
      putExtra("navigate_to", item.targetScreen)
    }

    val pendingIntent = PendingIntent.getActivity(
      appContext,
      item.id.hashCode(),
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val notification = NotificationCompat.Builder(appContext, item.channelId)
      .setSmallIcon(R.mipmap.ic_launcher)
      .setContentTitle(item.title)
      .setContentText(item.body)
      .setAutoCancel(true)
      .setContentIntent(pendingIntent)
      .build()

    notificationManager.notify(item.id.hashCode(), notification)
  }
}
