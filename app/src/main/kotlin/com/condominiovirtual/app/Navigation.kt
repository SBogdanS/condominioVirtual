package com.condominiovirtual.app

import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.condominiovirtual.app.ui.chat.AssistantChatScreen
import com.condominiovirtual.app.ui.home.HomeScreen
import com.condominiovirtual.app.ui.login.LoginScreen

@Composable
fun MainNavigation() {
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
          onLogout = {
            backStack.clear()
            backStack.add(LoginRoute)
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
    },
  )
}
