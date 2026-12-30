package com.condominiovirtual.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.condominiovirtual.app.data.AuthRepository
import com.condominiovirtual.app.data.AuthState
import com.condominiovirtual.app.data.CondominioRepository
import com.condominiovirtual.app.data.UnreadBadgeStore
import com.condominiovirtual.app.notification.NotificationScheduler
import com.condominiovirtual.app.ui.admin.AdminChatScreen
import com.condominiovirtual.app.ui.avisos.AvisosScreen
import com.condominiovirtual.app.ui.chat.AssistantChatScreen
import com.condominiovirtual.app.ui.home.HomeScreen
import com.condominiovirtual.app.ui.login.LoginScreen
import com.condominiovirtual.app.ui.ocorrencias.NewOcorrenciaScreen
import com.condominiovirtual.app.ui.ocorrencias.OcorrenciaDetailScreen
import com.condominiovirtual.app.ui.ocorrencias.OcorrenciasListScreen
import com.condominiovirtual.app.ui.privacy.PrivacyScreen
import kotlinx.coroutines.launch

@Composable
fun MainNavigation(
  authRepository: AuthRepository = CondominioRepository.authRepository,
  initialNavigateTo: String? = null,
) {
  val authState by authRepository.authState.collectAsStateWithLifecycle()
  val sessionNotice by authRepository.sessionNotice.collectAsStateWithLifecycle()
  val coroutineScope = rememberCoroutineScope()
  val context = LocalContext.current

  LaunchedEffect(Unit) {
    authRepository.checkAutoLogin()
  }

  LaunchedEffect(sessionNotice) {
    if (sessionNotice != null) {
      NotificationScheduler.onUserLoggedOut(context)
    }
  }

  when (val state = authState) {
    is AuthState.Loading -> {
      Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface,
      ) {
        Box(
          modifier = Modifier.fillMaxSize(),
          contentAlignment = Alignment.Center,
        ) {
          CircularProgressIndicator(
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }
    }

    is AuthState.LoggedOut -> {
      val backStack = rememberNavBackStack(LoginRoute)
      val entryDecorators = listOf<NavEntryDecorator<Any>>(
        rememberSaveableStateHolderNavEntryDecorator(),
        rememberViewModelStoreNavEntryDecorator(),
      )

      NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        entryDecorators = entryDecorators,
        entryProvider = entryProvider {
          entry<LoginRoute> {
            LoginScreen(
              sessionNotice = sessionNotice,
              onDismissSessionNotice = authRepository::clearSessionNotice,
              onOpenPrivacy = { backStack.add(PrivacyRoute) },
              onLoginSuccess = {
                backStack.clear()
                backStack.add(HomeRoute)
              },
            )
          }

          entry<HomeRoute> {
            HomeScreen(
              onOpenAssistant = { backStack.add(AssistantChatRoute) },
              onOpenAvisos = { backStack.add(AvisosRoute) },
              onOpenOcorrencias = { backStack.add(OcorrenciasRoute) },
              onOpenAdmin = { backStack.add(AdminRoute) },
              onOpenPrivacy = { backStack.add(PrivacyRoute) },
              onLogout = {
                NotificationScheduler.onUserLoggedOut(context)
                coroutineScope.launch { authRepository.logout() }
              },
            )
          }

          entry<AssistantChatRoute> {
            AssistantChatScreen(onBackClick = { backStack.removeLastOrNull() })
          }

          entry<AvisosRoute> {
            AvisosScreen(onBackClick = { backStack.removeLastOrNull() })
          }

          entry<OcorrenciasRoute> {
            OcorrenciasListScreen(
              onBackClick = { backStack.removeLastOrNull() },
              onOpenNewOcorrencia = { backStack.add(NewOcorrenciaRoute) },
              onOpenOcorrenciaDetail = { id -> backStack.add(OcorrenciaDetailRoute(id)) },
            )
          }

          entry<NewOcorrenciaRoute> {
            NewOcorrenciaScreen(
              onBackClick = { backStack.removeLastOrNull() },
              onSuccess = { backStack.removeLastOrNull() },
              onOpenOcorrenciaDetail = { id -> backStack.add(OcorrenciaDetailRoute(id)) },
            )
          }

          entry<OcorrenciaDetailRoute> { key ->
            OcorrenciaDetailScreen(
              ocorrenciaId = key.id,
              onBackClick = { backStack.removeLastOrNull() },
            )
          }

          entry<AdminRoute> {
            AdminChatScreen(onBackClick = { backStack.removeLastOrNull() })
          }

          entry<PrivacyRoute> {
            PrivacyScreen(onBackClick = { backStack.removeLastOrNull() })
          }
        },
      )
    }

    is AuthState.LoggedIn -> {
      val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
      ) {}

      LaunchedEffect(state.profile.code) {
        NotificationScheduler.onUserLoggedIn(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
          }
        }
      }

      val backStack = rememberNavBackStack(HomeRoute)
      LaunchedEffect(initialNavigateTo) {
        when (initialNavigateTo) {
          "avisos" -> backStack.add(AvisosRoute)
          "ocorrencias" -> backStack.add(OcorrenciasRoute)
        }
      }

      val entryDecorators = listOf<NavEntryDecorator<Any>>(
        rememberSaveableStateHolderNavEntryDecorator(),
        rememberViewModelStoreNavEntryDecorator(),
      )

      NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        entryDecorators = entryDecorators,
        entryProvider = entryProvider {
          entry<LoginRoute> {
            LoginScreen(
              sessionNotice = sessionNotice,
              onDismissSessionNotice = authRepository::clearSessionNotice,
              onOpenPrivacy = { backStack.add(PrivacyRoute) },
              onLoginSuccess = {
                backStack.clear()
                backStack.add(HomeRoute)
              },
            )
          }

          entry<HomeRoute> {
            HomeScreen(
              resident = state.profile,
              onOpenAssistant = { backStack.add(AssistantChatRoute) },
              onOpenAvisos = { backStack.add(AvisosRoute) },
              onOpenOcorrencias = { backStack.add(OcorrenciasRoute) },
              onOpenAdmin = { backStack.add(AdminRoute) },
              onOpenPrivacy = { backStack.add(PrivacyRoute) },
              onLogout = {
                NotificationScheduler.onUserLoggedOut(context)
                coroutineScope.launch { authRepository.logout() }
              },
            )
          }

          entry<AssistantChatRoute> {
            AssistantChatScreen(
              resident = state.profile,
              onBackClick = { backStack.removeLastOrNull() },
            )
          }

          entry<AvisosRoute> {
            AvisosScreen(
              resident = state.profile,
              onBackClick = { backStack.removeLastOrNull() },
            )
          }

          entry<OcorrenciasRoute> {
            OcorrenciasListScreen(
              resident = state.profile,
              onBackClick = {
                UnreadBadgeStore.markOcorrenciasOpened(context, state.profile.code)
                backStack.removeLastOrNull()
              },
              onOpenNewOcorrencia = { backStack.add(NewOcorrenciaRoute) },
              onOpenOcorrenciaDetail = { id -> backStack.add(OcorrenciaDetailRoute(id)) },
            )
          }

          entry<NewOcorrenciaRoute> {
            NewOcorrenciaScreen(
              resident = state.profile,
              onBackClick = { backStack.removeLastOrNull() },
              onSuccess = { backStack.removeLastOrNull() },
              onOpenOcorrenciaDetail = { id -> backStack.add(OcorrenciaDetailRoute(id)) },
            )
          }

          entry<OcorrenciaDetailRoute> { key ->
            OcorrenciaDetailScreen(
              ocorrenciaId = key.id,
              resident = state.profile,
              onBackClick = { backStack.removeLastOrNull() },
            )
          }

          entry<AdminRoute> {
            AdminChatScreen(
              resident = state.profile,
              onBackClick = { backStack.removeLastOrNull() },
            )
          }

          entry<PrivacyRoute> {
            PrivacyScreen(onBackClick = { backStack.removeLastOrNull() })
          }
        },
      )
    }
  }
}
