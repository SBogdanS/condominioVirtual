package com.condominiovirtual.app.data

import com.condominiovirtual.app.util.FakeDeviceIdProvider
import com.condominiovirtual.app.util.InMemorySessionCacheStore
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthRepositoryDeviceBindingTest {

  @Test
  fun loginFlow_bindsFirstPhoneAllowsReloginAndBlocksSecondPhone() = runTest {
    val deviceProvider = FakeDeviceIdProvider("phone-A")
    val sessionCache = InMemorySessionCacheStore()
    val sharedBindings = mutableMapOf<String, String>()
    val residents = mapOf(
      "K7M2QP" to ResidentProfile("Maria Silva", "2.º Esq.", code = "K7M2QP", active = true),
    )

    val repoPhoneA = FakeAuthRepository(
      validResidents = residents,
      deviceIdProvider = deviceProvider,
      sessionCacheStore = sessionCache,
      bindings = sharedBindings,
    )

    // 1. First login on Phone A binds the code.
    val firstLogin = repoPhoneA.loginWithInvitationCode("k7m 2qp")
    assertTrue(firstLogin is LoginResult.Success)
    assertEquals(1, sharedBindings.size)

    // 2. Logout and re-login on Phone A succeeds.
    repoPhoneA.logout()
    assertTrue(repoPhoneA.authState.value is AuthState.LoggedOut)
    val relogin = repoPhoneA.loginWithInvitationCode("K7M2QP")
    assertTrue(relogin is LoginResult.Success)

    // 3. Login on Phone B with the same code is rejected.
    val repoPhoneB = FakeAuthRepository(
      validResidents = residents,
      deviceIdProvider = FakeDeviceIdProvider("phone-B"),
      sessionCacheStore = InMemorySessionCacheStore(),
      bindings = sharedBindings,
    )
    val secondPhoneLogin = repoPhoneB.loginWithInvitationCode("K7M2QP")
    assertTrue(secondPhoneLogin is LoginResult.Error)
    assertEquals(AuthMessages.DEVICE_ALREADY_BOUND, (secondPhoneLogin as LoginResult.Error).message)

    // 4. Admin unbinds the device -> Phone B can now log in, Phone A loses access on auto-login.
    sharedBindings.remove("K7M2QP")
    val phoneBAfterUnbind = repoPhoneB.loginWithInvitationCode("K7M2QP")
    assertTrue(phoneBAfterUnbind is LoginResult.Success)

    repoPhoneA.checkAutoLogin()
    assertTrue(repoPhoneA.authState.value is AuthState.LoggedOut)
    assertEquals(AuthMessages.SESSION_ENDED, repoPhoneA.sessionNotice.value)
  }

  @Test
  fun checkAutoLogin_permissionDeniedLogsOutAndNetworkErrorKeepsSession() = runTest {
    val deviceProvider = FakeDeviceIdProvider("phone-A")
    val sessionCache = InMemorySessionCacheStore()
    val sharedBindings = mutableMapOf<String, String>()
    val residents = mapOf(
      "K7M2QP" to ResidentProfile("Maria Silva", "2.º Esq.", code = "K7M2QP", active = true),
    )

    val repo = FakeAuthRepository(
      validResidents = residents,
      deviceIdProvider = deviceProvider,
      sessionCacheStore = sessionCache,
      bindings = sharedBindings,
    )

    assertTrue(repo.loginWithInvitationCode("K7M2QP") is LoginResult.Success)

    // Network unavailable -> keep user logged in with cached profile.
    repo.simulateNetworkError = true
    repo.checkAutoLogin()
    assertTrue(repo.authState.value is AuthState.LoggedIn)
    assertNull(repo.sessionNotice.value)

    // PERMISSION_DENIED -> sign out, clear cache, show session ended notice.
    repo.simulateNetworkError = false
    repo.simulateAutoLoginPermissionDenied = true
    repo.checkAutoLogin()
    assertTrue(repo.authState.value is AuthState.LoggedOut)
    assertEquals(AuthMessages.SESSION_ENDED, repo.sessionNotice.value)
    assertNull(sessionCache.loadProfile())
  }

  @Test
  fun handleAccessDenied_logsOutOnProbePermissionDeniedAndIgnoresNetworkError() = runTest {
    val deviceProvider = FakeDeviceIdProvider("phone-A")
    val sessionCache = InMemorySessionCacheStore()
    val sharedBindings = mutableMapOf<String, String>()
    val residents = mapOf(
      "K7M2QP" to ResidentProfile("Maria Silva", "2.º Esq.", code = "K7M2QP", active = true),
    )

    val repo = FakeAuthRepository(
      validResidents = residents,
      deviceIdProvider = deviceProvider,
      sessionCacheStore = sessionCache,
      bindings = sharedBindings,
    )
    assertTrue(repo.loginWithInvitationCode("K7M2QP") is LoginResult.Success)

    // Probe succeeds (no denial on config/app) -> keeps session
    repo.handleAccessDenied()
    assertTrue(repo.authState.value is AuthState.LoggedIn)
    assertNull(repo.sessionNotice.value)

    // Network error during probe -> ignored, keeps session
    repo.simulateNetworkError = true
    repo.simulateProbePermissionDenied = true
    repo.handleAccessDenied()
    assertTrue(repo.authState.value is AuthState.LoggedIn)
    assertNull(repo.sessionNotice.value)

    // Probe returns PERMISSION_DENIED -> logs out, clears cache, sets banner
    repo.simulateNetworkError = false
    repo.handleAccessDenied()
    assertTrue(repo.authState.value is AuthState.LoggedOut)
    assertEquals(AuthMessages.SESSION_ENDED, repo.sessionNotice.value)
    assertNull(sessionCache.loadProfile())
  }
}
