package com.condominiovirtual.app.data

import com.condominiovirtual.app.util.DeviceHashUtil
import com.condominiovirtual.app.util.DeviceIdProvider
import com.condominiovirtual.app.util.FakeDeviceIdProvider
import com.condominiovirtual.app.util.InMemorySessionCacheStore
import com.condominiovirtual.app.util.SessionCacheStore
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

data class ResidentProfile(
  val name: String,
  val apartment: String,
  val role: String = "resident",
  val code: String = "",
  val active: Boolean = true,
  val bound: Boolean = false,
) {
  val isAdmin: Boolean get() = role == "admin"
}

sealed interface AuthState {
  data object Loading : AuthState
  data object LoggedOut : AuthState
  data class LoggedIn(val profile: ResidentProfile) : AuthState
}

sealed interface LoginResult {
  data class Success(val profile: ResidentProfile) : LoginResult
  data class Error(val message: String) : LoginResult
}

object AuthMessages {
  const val EMPTY_CODE = "Introduza o código de convite."
  const val INVALID_CODE = "Código inválido. Contacte a administração."
  const val NETWORK_ERROR = "Sem ligação à internet. Tente novamente."
  const val DEVICE_ALREADY_BOUND =
    "Este código já está a ser utilizado noutro telemóvel. Peça à administração para o libertar."
  const val SESSION_ENDED =
    "A sua sessão foi terminada. Contacte a administração."

  fun isPermissionDenied(error: Throwable?): Boolean {
    if (error is FirebaseFirestoreException && error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
      return true
    }
    return error?.message?.contains("PERMISSION_DENIED", ignoreCase = true) == true
  }
}

interface AuthRepository {
  val authState: StateFlow<AuthState>
  val sessionNotice: StateFlow<String?>
  fun clearSessionNotice()
  suspend fun checkAutoLogin()
  suspend fun loginWithInvitationCode(code: String): LoginResult
  suspend fun logout()
  suspend fun handleAccessDenied()
}

class FirebaseAuthRepository(
  private val deviceIdProvider: DeviceIdProvider? = null,
  private val sessionCacheStore: SessionCacheStore = InMemorySessionCacheStore(),
) : AuthRepository {
  private val auth: FirebaseAuth get() = FirebaseAuth.getInstance()
  private val firestore: FirebaseFirestore get() = FirebaseFirestore.getInstance()
  private val accessProbeMutex = Mutex()

  private val _authState = MutableStateFlow<AuthState>(AuthState.Loading)
  override val authState: StateFlow<AuthState> = _authState.asStateFlow()

  private val _sessionNotice = MutableStateFlow<String?>(null)
  override val sessionNotice: StateFlow<String?> = _sessionNotice.asStateFlow()

  override fun clearSessionNotice() {
    _sessionNotice.value = null
  }

  override suspend fun checkAutoLogin() {
    _authState.value = AuthState.Loading
    val user = auth.currentUser
    if (user == null) {
      sessionCacheStore.clear()
      _authState.value = AuthState.LoggedOut
      return
    }

    try {
      val uid = user.uid
      val userDoc = firestore.collection("users").document(uid).get().await()
      val residentCode = userDoc.getString("residentCode") ?: ""
      if (residentCode.isBlank()) {
        endSessionWithNotice()
        return
      }

      val residentDoc = firestore.collection("residents").document(residentCode).get().await()
      val isActive = residentDoc.getBoolean("active") == true
      val name = residentDoc.getString("name") ?: ""
      val apartment = residentDoc.getString("apartment") ?: ""
      val role = residentDoc.getString("role") ?: "resident"

      if (!residentDoc.exists() || !isActive) {
        endSessionWithNotice()
        return
      }

      // Probe read: config/app is readable only when isResident() (including bindingOk()) passes.
      firestore.collection("config").document("app").get().await()

      val profile = ResidentProfile(name, apartment, role, residentCode)
      sessionCacheStore.saveProfile(profile)
      _sessionNotice.value = null
      _authState.value = AuthState.LoggedIn(profile)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (isPermissionDenied(e)) {
        endSessionWithNotice()
      } else {
        val cached = sessionCacheStore.loadProfile()
        if (cached != null) {
          _authState.value = AuthState.LoggedIn(cached)
        } else {
          _authState.value = AuthState.LoggedOut
        }
      }
    }
  }

  override suspend fun loginWithInvitationCode(code: String): LoginResult {
    val normalizedCode = DeviceHashUtil.normalizeInvitationCode(code)
    if (normalizedCode.isBlank()) {
      return LoginResult.Error(AuthMessages.EMPTY_CODE)
    }

    val provider = deviceIdProvider
      ?: return LoginResult.Error(AuthMessages.INVALID_CODE)

    try {
      auth.signInAnonymously().await()
      val currentUser = auth.currentUser
        ?: return LoginResult.Error(AuthMessages.INVALID_CODE)

      val residentDoc = firestore.collection("residents").document(normalizedCode).get().await()
      val isActive = residentDoc.getBoolean("active") == true
      if (!residentDoc.exists() || !isActive) {
        safeSignOut()
        return LoginResult.Error(AuthMessages.INVALID_CODE)
      }

      val name = residentDoc.getString("name") ?: ""
      val apartment = residentDoc.getString("apartment") ?: ""
      val role = residentDoc.getString("role") ?: "resident"
      val profile = ResidentProfile(name, apartment, role, normalizedCode)

      val uid = currentUser.uid
      val deviceHash = DeviceHashUtil.computeDeviceHash(provider.getDeviceId(), normalizedCode)
      val userRef = firestore.collection("users").document(uid)
      val bindingRef = firestore.collection("bindings").document(normalizedCode)
      val userData = mapOf(
        "residentCode" to normalizedCode,
        "deviceHash" to deviceHash,
      )

      // Attempt A: First login with this code — create users/{uid} and bindings/{code} atomically.
      val attemptASucceeded = try {
        val batch = firestore.batch()
        batch.set(userRef, userData)
        batch.set(bindingRef, mapOf("deviceHash" to deviceHash))
        batch.commit().await()
        true
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        if (!isPermissionDenied(e)) throw e
        false
      }

      if (!attemptASucceeded) {
        // Attempt B: Binding already exists — write only users/{uid}; rules verify matching deviceHash.
        try {
          userRef.set(userData).await()
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          if (isPermissionDenied(e)) {
            safeSignOut()
            sessionCacheStore.clear()
            return LoginResult.Error(AuthMessages.DEVICE_ALREADY_BOUND)
          }
          throw e
        }
      }

      sessionCacheStore.saveProfile(profile)
      _sessionNotice.value = null
      _authState.value = AuthState.LoggedIn(profile)
      return LoginResult.Success(profile)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      safeSignOut()
      val errorMsg = if (isNetworkError(e)) {
        AuthMessages.NETWORK_ERROR
      } else {
        AuthMessages.INVALID_CODE
      }
      return LoginResult.Error(errorMsg)
    }
  }

  override suspend fun logout() {
    safeSignOut()
    sessionCacheStore.clear()
    _sessionNotice.value = null
    _authState.value = AuthState.LoggedOut
  }

  override suspend fun handleAccessDenied() {
    accessProbeMutex.withLock {
      if (auth.currentUser == null || _authState.value !is AuthState.LoggedIn) return
      try {
        firestore.collection("config").document("app").get().await()
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        if (isPermissionDenied(e)) {
          endSessionWithNotice()
        }
      }
    }
  }

  private fun endSessionWithNotice() {
    safeSignOut()
    sessionCacheStore.clear()
    _sessionNotice.value = AuthMessages.SESSION_ENDED
    _authState.value = AuthState.LoggedOut
  }

  private fun safeSignOut() {
    try {
      auth.signOut()
    } catch (_: Exception) {}
  }

  private fun isPermissionDenied(e: Exception): Boolean {
    if (e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
      return true
    }
    return e.message?.contains("PERMISSION_DENIED", ignoreCase = true) == true
  }

  private fun isNetworkError(e: Exception): Boolean {
    if (e is FirebaseNetworkException) return true
    if (e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.UNAVAILABLE) {
      return true
    }
    return e.message?.contains("network", ignoreCase = true) == true ||
      e.message?.contains("unavailable", ignoreCase = true) == true ||
      e.cause?.message?.contains("network", ignoreCase = true) == true
  }
}

class FakeAuthRepository(
  initialState: AuthState = AuthState.LoggedOut,
  private val validResidents: Map<String, ResidentProfile> = mapOf(
    "K7M2QP" to ResidentProfile("Ana", "Apartamento 3.º Direito", code = "K7M2QP")
  ),
  private val deviceIdProvider: DeviceIdProvider = FakeDeviceIdProvider(),
  private val sessionCacheStore: SessionCacheStore = InMemorySessionCacheStore(),
  val bindings: MutableMap<String, String> = mutableMapOf(),
  var simulateAutoLoginPermissionDenied: Boolean = false,
  var simulateProbePermissionDenied: Boolean = false,
  var simulateNetworkError: Boolean = false,
) : AuthRepository {
  var handleAccessDeniedCalls: Int = 0
    private set
  private val _authState = MutableStateFlow(initialState)
  override val authState: StateFlow<AuthState> = _authState.asStateFlow()

  private val _sessionNotice = MutableStateFlow<String?>(null)
  override val sessionNotice: StateFlow<String?> = _sessionNotice.asStateFlow()

  override fun clearSessionNotice() {
    _sessionNotice.value = null
  }

  override suspend fun checkAutoLogin() {
    if (simulateAutoLoginPermissionDenied) {
      sessionCacheStore.clear()
      _sessionNotice.value = AuthMessages.SESSION_ENDED
      _authState.value = AuthState.LoggedOut
      return
    }

    val cached = sessionCacheStore.loadProfile()
    if (simulateNetworkError) {
      _authState.value = if (cached != null) AuthState.LoggedIn(cached) else AuthState.LoggedOut
      return
    }

    if (cached != null) {
      val resident = validResidents[cached.code]
      val expectedHash = DeviceHashUtil.computeDeviceHash(deviceIdProvider.getDeviceId(), cached.code)
      val currentBinding = bindings[cached.code]
      if (resident == null || !resident.active || currentBinding != expectedHash) {
        sessionCacheStore.clear()
        _sessionNotice.value = AuthMessages.SESSION_ENDED
        _authState.value = AuthState.LoggedOut
      } else {
        _sessionNotice.value = null
        _authState.value = AuthState.LoggedIn(resident)
      }
      return
    }

    if (_authState.value is AuthState.Loading) {
      _authState.value = AuthState.LoggedOut
    }
  }

  override suspend fun loginWithInvitationCode(code: String): LoginResult {
    val normalizedCode = DeviceHashUtil.normalizeInvitationCode(code)
    if (normalizedCode.isBlank()) {
      return LoginResult.Error(AuthMessages.EMPTY_CODE)
    }
    if (simulateNetworkError) {
      return LoginResult.Error(AuthMessages.NETWORK_ERROR)
    }
    val profile = validResidents[normalizedCode]
    if (profile == null || !profile.active) {
      return LoginResult.Error(AuthMessages.INVALID_CODE)
    }

    val deviceHash = DeviceHashUtil.computeDeviceHash(deviceIdProvider.getDeviceId(), normalizedCode)
    val existingBinding = bindings[normalizedCode]
    if (existingBinding == null) {
      // Attempt A: first login binds this code to the device hash.
      bindings[normalizedCode] = deviceHash
    } else if (existingBinding != deviceHash) {
      // Attempt B rejected: code already bound to another phone.
      sessionCacheStore.clear()
      return LoginResult.Error(AuthMessages.DEVICE_ALREADY_BOUND)
    }

    val loggedInProfile = profile.copy(code = normalizedCode)
    sessionCacheStore.saveProfile(loggedInProfile)
    _sessionNotice.value = null
    _authState.value = AuthState.LoggedIn(loggedInProfile)
    return LoginResult.Success(loggedInProfile)
  }

  override suspend fun logout() {
    sessionCacheStore.clear()
    _sessionNotice.value = null
    _authState.value = AuthState.LoggedOut
  }

  override suspend fun handleAccessDenied() {
    handleAccessDeniedCalls++
    if (_authState.value !is AuthState.LoggedIn) return
    if (simulateNetworkError) return
    if (simulateProbePermissionDenied || simulateAutoLoginPermissionDenied) {
      sessionCacheStore.clear()
      _sessionNotice.value = AuthMessages.SESSION_ENDED
      _authState.value = AuthState.LoggedOut
    }
  }
}
