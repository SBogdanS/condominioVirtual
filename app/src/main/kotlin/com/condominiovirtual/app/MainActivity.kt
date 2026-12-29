package com.condominiovirtual.app

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import com.condominiovirtual.app.data.CondominioRepository
import com.condominiovirtual.app.data.FileChatCacheStore
import com.condominiovirtual.app.data.FirebaseAuthRepository
import com.condominiovirtual.app.ui.theme.CondominioVirtualTheme
import com.condominiovirtual.app.util.AndroidDeviceIdProvider
import com.condominiovirtual.app.util.SharedPrefsSessionCacheStore
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

class MainActivity : ComponentActivity() {
  private val navigateToState = mutableStateOf<String?>(null)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    CondominioRepository.chatCacheStore = FileChatCacheStore(applicationContext)
    CondominioRepository.authRepository = FirebaseAuthRepository(
      deviceIdProvider = AndroidDeviceIdProvider(applicationContext),
      sessionCacheStore = SharedPrefsSessionCacheStore(applicationContext),
    )
    navigateToState.value = intent?.getStringExtra("navigate_to")

    try {
      FirebaseApp.initializeApp(this)
      val appCheck = FirebaseAppCheck.getInstance()
      val factory = if ((applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
        DebugAppCheckProviderFactory.getInstance()
      } else {
        PlayIntegrityAppCheckProviderFactory.getInstance()
      }
      appCheck.installAppCheckProviderFactory(factory)
    } catch (_: Exception) {}

    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
    )
    setContent {
      CondominioVirtualTheme {
        Surface(
          modifier = Modifier.fillMaxSize(),
          color = MaterialTheme.colorScheme.background,
        ) {
          MainNavigation(initialNavigateTo = navigateToState.value)
        }
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    intent.getStringExtra("navigate_to")?.let { target ->
      navigateToState.value = target
    }
  }
}
