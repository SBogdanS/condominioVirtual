package com.condominiovirtual.app.data

import android.content.Context
import android.content.SharedPreferences

object UnreadBadgeStore {
  private const val PREFS_NAME = "unread_badges_prefs"

  private fun prefs(context: Context): SharedPreferences =
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  fun getLastOpenedTimestamp(context: Context, residentCode: String): Long {
    return prefs(context).getLong("ocorrencias_last_opened_$residentCode", 0L)
  }

  fun markOcorrenciasOpened(context: Context, residentCode: String) {
    prefs(context).edit().putLong("ocorrencias_last_opened_$residentCode", System.currentTimeMillis()).apply()
  }
}
