package com.condominiovirtual.app.util

import android.content.Context
import android.provider.Settings
import com.condominiovirtual.app.data.ResidentProfile
import java.security.MessageDigest
import java.util.UUID

object DeviceHashUtil {
  private const val SALT = "condominiovirtual"
  private const val INVALID_ANDROID_ID = "9774d56d682e549c"

  fun normalizeInvitationCode(code: String): String =
    code.uppercase().filter { !it.isWhitespace() }

  fun isValidAndroidId(rawId: String?): Boolean {
    val clean = rawId?.trim().orEmpty()
    return clean.isNotEmpty() && !clean.equals(INVALID_ANDROID_ID, ignoreCase = true)
  }

  /**
   * Computes SHA-256(deviceId + ":" + normalizedCode + ":condominiovirtual")
   * as a 64-character lowercase hexadecimal string.
   */
  fun computeDeviceHash(deviceId: String, invitationCode: String): String {
    val normalizedCode = normalizeInvitationCode(invitationCode)
    val input = "${deviceId.trim()}:$normalizedCode:$SALT"
    val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
    return digest.joinToString(separator = "") { byte -> "%02x".format(byte) }
  }
}

interface DeviceIdProvider {
  fun getDeviceId(): String
}

class AndroidDeviceIdProvider(
  context: Context,
) : DeviceIdProvider {
  private val appContext = context.applicationContext
  private val prefs by lazy {
    appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  }

  override fun getDeviceId(): String {
    val rawAndroidId = try {
      Settings.Secure.getString(appContext.contentResolver, Settings.Secure.ANDROID_ID)
    } catch (_: Exception) {
      null
    }
    if (DeviceHashUtil.isValidAndroidId(rawAndroidId)) {
      return rawAndroidId!!.trim()
    }
    val existingFallback = prefs.getString(KEY_FALLBACK_UUID, null)
    if (!existingFallback.isNullOrBlank()) {
      return existingFallback
    }
    val generated = UUID.randomUUID().toString()
    prefs.edit().putString(KEY_FALLBACK_UUID, generated).apply()
    return generated
  }

  private companion object {
    const val PREFS_NAME = "device_binding_prefs"
    const val KEY_FALLBACK_UUID = "fallback_device_uuid"
  }
}

class FakeDeviceIdProvider(
  var fakeId: String = "device-android-id-alpha",
) : DeviceIdProvider {
  override fun getDeviceId(): String = fakeId
}

interface SessionCacheStore {
  fun saveProfile(profile: ResidentProfile)
  fun loadProfile(): ResidentProfile?
  fun clear()
}

class SharedPrefsSessionCacheStore(
  context: Context,
) : SessionCacheStore {
  private val prefs by lazy {
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  }

  override fun saveProfile(profile: ResidentProfile) {
    prefs.edit()
      .putString(KEY_NAME, profile.name)
      .putString(KEY_APARTMENT, profile.apartment)
      .putString(KEY_ROLE, profile.role)
      .putString(KEY_CODE, profile.code)
      .apply()
  }

  override fun loadProfile(): ResidentProfile? {
    val code = prefs.getString(KEY_CODE, null)?.takeIf { it.isNotBlank() } ?: return null
    val name = prefs.getString(KEY_NAME, "") ?: ""
    val apartment = prefs.getString(KEY_APARTMENT, "") ?: ""
    val role = prefs.getString(KEY_ROLE, "resident") ?: "resident"
    return ResidentProfile(name = name, apartment = apartment, role = role, code = code)
  }

  override fun clear() {
    prefs.edit().clear().apply()
  }

  private companion object {
    const val PREFS_NAME = "session_profile_cache"
    const val KEY_NAME = "name"
    const val KEY_APARTMENT = "apartment"
    const val KEY_ROLE = "role"
    const val KEY_CODE = "code"
  }
}

class InMemorySessionCacheStore(
  private var cached: ResidentProfile? = null,
) : SessionCacheStore {
  override fun saveProfile(profile: ResidentProfile) {
    cached = profile
  }

  override fun loadProfile(): ResidentProfile? = cached

  override fun clear() {
    cached = null
  }
}
