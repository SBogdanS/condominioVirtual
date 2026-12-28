package com.condominiovirtual.app.ui.home

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.outlined.DoorFront
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.condominiovirtual.app.data.AvisosFeedState
import com.condominiovirtual.app.data.AvisosRepository
import com.condominiovirtual.app.data.ConfigRepository
import com.condominiovirtual.app.data.CondominioRepository
import com.condominiovirtual.app.data.ResidentProfile
import com.condominiovirtual.app.ui.theme.CondominioVirtualTheme
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
  onOpenAssistant: () -> Unit,
  onOpenAvisos: () -> Unit,
  onOpenOcorrencias: () -> Unit,
  onLogout: () -> Unit,
  modifier: Modifier = Modifier,
  onOpenAdmin: () -> Unit = {},
  resident: ResidentProfile = CondominioRepository.defaultResident,
  configRepository: ConfigRepository = CondominioRepository.configRepository,
  avisosRepository: AvisosRepository = CondominioRepository.avisosRepository,
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  var showWhatsAppDialog by remember { mutableStateOf(false) }
  var whatsappDialogMessage by remember { mutableStateOf("") }
  var isCheckingWhatsApp by remember { mutableStateOf(false) }
  var unreadAvisosCount by remember { mutableIntStateOf(0) }

  LaunchedEffect(avisosRepository, resident.code) {
    avisosRepository.getAvisosFeed().collect { feed ->
      unreadAvisosCount = if (feed is AvisosFeedState.Success) {
        feed.avisos.count { !it.isReadBy(resident.code) }
      } else {
        0
      }
    }
  }

  HomeScreenContent(
    resident = resident,
    unreadAvisosCount = unreadAvisosCount,
    onOpenAssistant = onOpenAssistant,
    onOpenAvisos = onOpenAvisos,
    onOpenOcorrencias = onOpenOcorrencias,
    onOpenAdmin = onOpenAdmin,
    onOpenWhatsApp = {
      if (!isCheckingWhatsApp) {
        isCheckingWhatsApp = true
        coroutineScope.launch {
          val result = configRepository.getWhatsappGroupUrl()
          isCheckingWhatsApp = false
          result.fold(
            onSuccess = { rawUrl ->
              val url = rawUrl?.trim() ?: ""
              if (url.isEmpty() || !url.startsWith("https://chat.whatsapp.com/")) {
                whatsappDialogMessage = "Não foi possível abrir o WhatsApp neste dispositivo ou a ligação de convite ainda não foi configurada pela administração."
                showWhatsAppDialog = true
              } else {
                try {
                  val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                  context.startActivity(intent)
                } catch (_: ActivityNotFoundException) {
                  whatsappDialogMessage = "Não foi possível abrir o WhatsApp neste dispositivo ou a ligação de convite ainda não foi configurada pela administração."
                  showWhatsAppDialog = true
                } catch (_: Exception) {
                  whatsappDialogMessage = "Não foi possível abrir o WhatsApp neste dispositivo ou a ligação de convite ainda não foi configurada pela administração."
                  showWhatsAppDialog = true
                }
              }
            },
            onFailure = {
              whatsappDialogMessage = "Sem ligação. Tente novamente."
              showWhatsAppDialog = true
            },
          )
        }
      }
    },
    onLogout = onLogout,
    modifier = modifier,
  )

  if (showWhatsAppDialog) {
    AlertDialog(
      onDismissRequest = { showWhatsAppDialog = false },
      containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
      title = {
        Text(
          text = "Grupo do condomínio no WhatsApp",
          style = MaterialTheme.typography.titleLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )
      },
      text = {
        Text(
          text = whatsappDialogMessage,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      },
      confirmButton = {
        TextButton(onClick = { showWhatsAppDialog = false }) {
          Text(
            text = "Entendido",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      },
    )
  }
}

@Composable
internal fun HomeScreenContent(
  resident: ResidentProfile,
  onOpenAssistant: () -> Unit,
  onOpenAvisos: () -> Unit,
  onOpenOcorrencias: () -> Unit,
  onOpenAdmin: () -> Unit,
  onOpenWhatsApp: () -> Unit,
  onLogout: () -> Unit,
  unreadAvisosCount: Int = 0,
  modifier: Modifier = Modifier,
) {
  val scrollState = rememberScrollState()

  Surface(
    modifier = modifier.fillMaxSize(),
    color = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding()
        .verticalScroll(scrollState)
        .padding(horizontal = 20.dp, vertical = 24.dp),
      verticalArrangement = Arrangement.spacedBy(32.dp),
    ) {
      // Header
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "AI Asistente Condomínio Virtual",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          TextButton(onClick = onLogout) {
            Text(
              text = "Sair",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }

        Column(
          verticalArrangement = Arrangement.spacedBy(8.dp),
          horizontalAlignment = Alignment.Start,
        ) {
          Text(
            text = "Bem-vinda, ${resident.name}",
            style = MaterialTheme.typography.displayLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )

          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.DoorFront,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
              )
              Text(
                text = resident.apartment,
                style = MaterialTheme.typography.labelLarge,
              )
            }
          }
        }
      }

      // Main Action Cards
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(20.dp),
      ) {
        HomeInteractiveCard(
          title = "Assistente",
          subtitle = "Tire dúvidas sobre o condomínio",
          leadingIcon = Icons.Filled.SupportAgent,
          leadingContainerColor = MaterialTheme.colorScheme.primaryContainer,
          leadingContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
          trailingIcon = Icons.Rounded.ChevronRight,
          onClick = onOpenAssistant,
        )

        HomeInteractiveCard(
          title = "Grupo do condomínio no WhatsApp",
          subtitle = "Abrir conversa com os vizinhos",
          leadingIcon = Icons.Filled.Forum,
          leadingContainerColor = MaterialTheme.colorScheme.secondaryContainer,
          leadingContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
          trailingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
          onClick = onOpenWhatsApp,
        )

        val hasUnreadAvisos = unreadAvisosCount > 0
        HomeInteractiveCard(
          title = "Avisos",
          subtitle = when (unreadAvisosCount) {
            0 -> "Consultar avisos do condomínio"
            1 -> "1 aviso novo por ler"
            else -> "$unreadAvisosCount avisos novos por ler"
          },
          leadingIcon = Icons.Filled.Campaign,
          leadingContainerColor = if (hasUnreadAvisos) {
            MaterialTheme.colorScheme.error
          } else {
            MaterialTheme.colorScheme.tertiaryContainer
          },
          leadingContentColor = if (hasUnreadAvisos) {
            MaterialTheme.colorScheme.onError
          } else {
            MaterialTheme.colorScheme.onTertiaryContainer
          },
          trailingIcon = Icons.Rounded.ChevronRight,
          cardContainerColor = if (hasUnreadAvisos) {
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f)
          } else {
            MaterialTheme.colorScheme.surfaceContainerLowest
          },
          cardBorderColor = if (hasUnreadAvisos) {
            MaterialTheme.colorScheme.error
          } else {
            MaterialTheme.colorScheme.outlineVariant
          },
          badgeCount = unreadAvisosCount,
          onClick = onOpenAvisos,
        )

        HomeInteractiveCard(
          title = "Ocorrências",
          subtitle = "Comunicar um problema no condomínio",
          leadingIcon = Icons.Filled.Build,
          leadingContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
          leadingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
          trailingIcon = Icons.Rounded.ChevronRight,
          onClick = onOpenOcorrencias,
        )

        if (resident.isAdmin) {
          HomeInteractiveCard(
            title = "Administração",
            subtitle = "Gestão do condomínio e dados do prédio",
            leadingIcon = Icons.Filled.AdminPanelSettings,
            leadingContainerColor = MaterialTheme.colorScheme.errorContainer,
            leadingContentColor = MaterialTheme.colorScheme.onErrorContainer,
            trailingIcon = Icons.Rounded.ChevronRight,
            onClick = onOpenAdmin,
          )
        }
      }
    }
  }
}

@Composable
private fun HomeInteractiveCard(
  title: String,
  subtitle: String,
  leadingIcon: ImageVector,
  leadingContainerColor: Color,
  leadingContentColor: Color,
  trailingIcon: ImageVector,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  cardContainerColor: Color = MaterialTheme.colorScheme.surfaceContainerLowest,
  cardBorderColor: Color = MaterialTheme.colorScheme.outlineVariant,
  badgeCount: Int = 0,
) {
  Surface(
    onClick = onClick,
    modifier = modifier
      .fillMaxWidth()
      .heightIn(min = 112.dp),
    shape = RoundedCornerShape(24.dp),
    color = cardContainerColor,
    border = BorderStroke(if (badgeCount > 0) 1.5.dp else 1.dp, cardBorderColor),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(24.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Box(
        modifier = Modifier
          .size(60.dp)
          .clip(RoundedCornerShape(16.dp))
          .background(leadingContainerColor),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = leadingIcon,
          contentDescription = null,
          tint = leadingContentColor,
          modifier = Modifier.size(32.dp),
        )
      }

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = if (badgeCount > 0) {
            MaterialTheme.colorScheme.error
          } else {
            MaterialTheme.colorScheme.onSurfaceVariant
          },
          fontWeight = if (badgeCount > 0) FontWeight.SemiBold else FontWeight.Normal,
        )
      }

      if (badgeCount > 0) {
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.error,
        ) {
          Text(
            text = if (badgeCount > 99) "99+" else badgeCount.toString(),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onError,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
      }

      Icon(
        imageVector = trailingIcon,
        contentDescription = null,
        tint = if (badgeCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(28.dp),
      )
    }
  }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun HomeScreenPreview() {
  CondominioVirtualTheme {
    HomeScreenContent(
      resident = CondominioRepository.defaultResident,
      onOpenAssistant = {},
      onOpenAvisos = {},
      onOpenOcorrencias = {},
      onOpenAdmin = {},
      onOpenWhatsApp = {},
      onLogout = {},
    )
  }
}
