package com.condominiovirtual.app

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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.condominiovirtual.app.data.AuthRepository
import com.condominiovirtual.app.data.AuthState
import com.condominiovirtual.app.data.CondominioRepository
import com.condominiovirtual.app.ui.avisos.AvisosScreen
import com.condominiovirtual.app.ui.chat.AssistantChatScreen
import com.condominiovirtual.app.ui.home.HomeScreen
import com.condominiovirtual.app.ui.login.LoginScreen
import kotlinx.coroutines.launch

@Composable
fun MainNavigation(
  authRepository: AuthRepository = CondominioRepository.authRepository,
) {
  val authState by authRepository.authState.collectAsStateWithLifecycle()
  val coroutineScope = rememberCoroutineScope()

  LaunchedEffect(Unit) {
    authRepository.checkAutoLogin()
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

      NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        entryProvider = entryProvider {
          entry<LoginRoute> {
            LoginScreen(
              onLoginSuccess = {
                backStack.clear()
                backStack.add(HomeRoute)
              },
            )
          }

          entry<HomeRoute> {
            HomeScreen(
              onOpenAssistant = {
                backStack.add(AssistantChatRoute)
              },
              onOpenAvisos = {
                backStack.add(AvisosRoute)
              },
              onLogout = {
                coroutineScope.launch {
                  authRepository.logout()
                }
              },
            )
          }

          entry<AssistantChatRoute> {
            AssistantChatScreen(
              onBackClick = {
                backStack.removeLastOrNull()
              },
            )
          }

          entry<AvisosRoute> {
            AvisosScreen(
              onBackClick = {
                backStack.removeLastOrNull()
              },
            )
          }
        },
      )
    }

    is AuthState.LoggedIn -> {
      val backStack = rememberNavBackStack(HomeRoute)

      NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        entryProvider = entryProvider {
          entry<LoginRoute> {
            LoginScreen(
              onLoginSuccess = {
                backStack.clear()
                backStack.add(HomeRoute)
              },
            )
          }

          entry<HomeRoute> {
            HomeScreen(
              resident = state.profile,
              onOpenAssistant = {
                backStack.add(AssistantChatRoute)
              },
              onOpenAvisos = {
                backStack.add(AvisosRoute)
              },
              onLogout = {
                coroutineScope.launch {
                  authRepository.logout()
                }
              },
            )
          }

          entry<AssistantChatRoute> {
            AssistantChatScreen(
              onBackClick = {
                backStack.removeLastOrNull()
              },
            )
          }

          entry<AvisosRoute> {
            AvisosScreen(
              resident = state.profile,
              onBackClick = {
                backStack.removeLastOrNull()
              },
            )
          }
        },
      )
    }
  }
}
