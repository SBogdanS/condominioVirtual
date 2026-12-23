package com.condominiovirtual.app.data

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.ktx.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

data class ResidentProfile(
  val name: String,
  val apartment: String,
  val role: String = "resident",
  val code: String = "",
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

interface AuthRepository {
  val authState: StateFlow<AuthState>
  suspend fun checkAutoLogin()
  suspend fun loginWithInvitationCode(code: String): LoginResult
  suspend fun logout()
}

class FirebaseAuthRepository : AuthRepository {
  private val auth: FirebaseAuth get() = Firebase.auth
  private val firestore: FirebaseFirestore get() = Firebase.firestore

  private val _authState = MutableStateFlow<AuthState>(AuthState.Loading)
  override val authState: StateFlow<AuthState> = _authState.asStateFlow()

  override suspend fun checkAutoLogin() {
    _authState.value = AuthState.Loading
    val user = auth.currentUser
    if (user == null) {
      _authState.value = AuthState.LoggedOut
      return
    }

    try {
      val uid = user.uid
      val userDoc = firestore.collection("users").document(uid).get().await()
      val residentCode = userDoc.getString("residentCode") ?: ""
      if (residentCode.isBlank()) {
        auth.signOut()
        _authState.value = AuthState.LoggedOut
        return
      }

      val residentDoc = firestore.collection("residents").document(residentCode).get().await()
      val isActive = residentDoc.getBoolean("active") == true
      val name = residentDoc.getString("name") ?: ""
      val apartment = residentDoc.getString("apartment") ?: ""
      val role = residentDoc.getString("role") ?: "resident"

      if (residentDoc.exists() && isActive) {
        _authState.value = AuthState.LoggedIn(ResidentProfile(name, apartment, role, residentCode))
      } else {
        auth.signOut()
        _authState.value = AuthState.LoggedOut
      }
    } catch (_: Exception) {
      _authState.value = AuthState.LoggedOut
    }
  }

  override suspend fun loginWithInvitationCode(code: String): LoginResult {
    val normalizedCode = code.uppercase().filter { !it.isWhitespace() }
    if (normalizedCode.isBlank()) {
      return LoginResult.Error("Introduza o código de convite.")
    }

    try {
      auth.signInAnonymously().await()
      val currentUser = auth.currentUser
        ?: return LoginResult.Error("Código inválido. Contacte a administração.")

      val residentDoc = firestore.collection("residents").document(normalizedCode).get().await()
      val isActive = residentDoc.getBoolean("active") == true
      if (!residentDoc.exists() || !isActive) {
        auth.signOut()
        return LoginResult.Error("Código inválido. Contacte a administração.")
      }

      val name = residentDoc.getString("name") ?: ""
      val apartment = residentDoc.getString("apartment") ?: ""
      val role = residentDoc.getString("role") ?: "resident"
      val profile = ResidentProfile(name, apartment, role, normalizedCode)

      val uid = currentUser.uid
      firestore.collection("users").document(uid)
        .set(mapOf("residentCode" to normalizedCode))
        .await()

      _authState.value = AuthState.LoggedIn(profile)
      return LoginResult.Success(profile)
    } catch (e: Exception) {
      try {
        auth.signOut()
      } catch (_: Exception) {}
      val isNetwork = e is FirebaseNetworkException ||
          e.message?.contains("network", ignoreCase = true) == true ||
          e.message?.contains("unavailable", ignoreCase = true) == true ||
          e.cause?.message?.contains("network", ignoreCase = true) == true
      val errorMsg = if (isNetwork) {
        "Sem ligação à internet. Tente novamente."
      } else {
        "Código inválido. Contacte a administração."
      }
      return LoginResult.Error(errorMsg)
    }
  }

  override suspend fun logout() {
    try {
      auth.signOut()
    } catch (_: Exception) {}
    _authState.value = AuthState.LoggedOut
  }
}

class FakeAuthRepository(
  initialState: AuthState = AuthState.LoggedOut,
  private val validResidents: Map<String, ResidentProfile> = mapOf(
    "K7M2QP" to ResidentProfile("Ana", "Apartamento 3.º Direito", code = "K7M2QP")
  ),
) : AuthRepository {
  private val _authState = MutableStateFlow(initialState)
  override val authState: StateFlow<AuthState> = _authState.asStateFlow()

  override suspend fun checkAutoLogin() {
    if (_authState.value is AuthState.Loading) {
      _authState.value = AuthState.LoggedOut
    }
  }

  override suspend fun loginWithInvitationCode(code: String): LoginResult {
    val normalizedCode = code.uppercase().filter { !it.isWhitespace() }
    if (normalizedCode.isBlank()) {
      return LoginResult.Error("Introduza o código de convite.")
    }
    val profile = validResidents[normalizedCode]
    return if (profile != null) {
      val resultProfile = profile
      _authState.value = AuthState.LoggedIn(resultProfile)
      LoginResult.Success(resultProfile)
    } else {
      LoginResult.Error("Código inválido. Contacte a administração.")
    }
  }

  override suspend fun logout() {
    _authState.value = AuthState.LoggedOut
  }
}
