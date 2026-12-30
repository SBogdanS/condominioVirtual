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
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.condominiovirtual.app.data.AvisosFeedState
import com.condominiovirtual.app.data.AvisosRepository
import com.condominiovirtual.app.data.ConfigRepository
import com.condominiovirtual.app.data.CondominioRepository
import com.condominiovirtual.app.data.ResidentProfile
import com.condominiovirtual.app.data.UnreadBadgeStore
import com.condominiovirtual.app.ui.theme.CondominioVirtualTheme
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
  onOpenAssistant: () -> Unit,
  onOpenAvisos: () -> Unit,
  onOpenOcorrencias: () -> Unit,
  onLogout: () -> Unit,
  modifier: Modifier = Modifier,
  onOpenAdmin: () -> Unit = {},
  onOpenPrivacy: () -> Unit = {},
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
  var unreadOcorrenciasCount by remember { mutableIntStateOf(0) }

  LaunchedEffect(resident.code, avisosRepository) {
    if (resident.code.isBlank()) {
      unreadAvisosCount = 0
      return@LaunchedEffect
    }
    avisosRepository.getAvisosFeed().collect { feedState ->
      if (feedState is AvisosFeedState.Success) {
        unreadAvisosCount = feedState.avisos.count { !it.isReadBy(resident.code) }
      }
    }
  }

  DisposableEffect(resident.code, resident.isAdmin) {
    val firestore = FirebaseFirestore.getInstance()
    val registration = if (resident.isAdmin) {
      firestore.collection("ocorrencias")
        .whereEqualTo("status", "recebida")
        .addSnapshotListener { snapshot, error ->
          if (error != null) {
            if (error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
              coroutineScope.launch { CondominioRepository.authRepository.handleAccessDenied() }
            }
          } else if (snapshot != null) {
            unreadOcorrenciasCount = snapshot.size()
          }
        }
    } else if (resident.code.isNotBlank()) {
      val lastOpened = UnreadBadgeStore.getLastOpenedTimestamp(context, resident.code)
      firestore.collection("ocorrencias")
        .whereEqualTo("residentCode", resident.code)
        .addSnapshotListener { snapshot, error ->
          if (error != null) {
            if (error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
              coroutineScope.launch { CondominioRepository.authRepository.handleAccessDenied() }
            }
          } else if (snapshot != null) {
            val count = snapshot.documents.count { doc ->
              val updated = doc.getTimestamp("updatedAt")?.toDate()?.time
                ?: doc.getTimestamp("createdAt")?.toDate()?.time ?: 0L
              updated > lastOpened
            }
            unreadOcorrenciasCount = count
          }
        }
    } else {
      unreadOcorrenciasCount = 0
      null
    }
    onDispose {
      registration?.remove()
    }
  }

  HomeScreenContent(
    resident = resident,
    unreadAvisosCount = unreadAvisosCount,
    unreadOcorrenciasCount = unreadOcorrenciasCount,
    onOpenAssistant = onOpenAssistant,
    onOpenAvisos = onOpenAvisos,
    onOpenOcorrencias = onOpenOcorrencias,
    onOpenAdmin = onOpenAdmin,
    onOpenPrivacy = onOpenPrivacy,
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
  unreadAvisosCount: Int = 0,
  unreadOcorrenciasCount: Int = 0,
  onOpenAssistant: () -> Unit,
  onOpenAvisos: () -> Unit,
  onOpenOcorrencias: () -> Unit,
  onOpenAdmin: () -> Unit,
  onOpenWhatsApp: () -> Unit,
  onLogout: () -> Unit,
  modifier: Modifier = Modifier,
  onOpenPrivacy: () -> Unit = {},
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
          subtitle = when {
            unreadAvisosCount == 0 -> "Consultar avisos do condomínio"
            unreadAvisosCount == 1 -> "1 aviso novo por ler"
            else -> "$unreadAvisosCount avisos novos por ler"
          },
          leadingIcon = Icons.Filled.Campaign,
          leadingContainerColor = if (hasUnreadAvisos) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiaryContainer,
          leadingContentColor = if (hasUnreadAvisos) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onTertiaryContainer,
          trailingIcon = Icons.Rounded.ChevronRight,
          badgeCount = unreadAvisosCount,
          isHighlighted = hasUnreadAvisos,
          onClick = onOpenAvisos,
        )

        val hasUnreadOcorrencias = unreadOcorrenciasCount > 0
        HomeInteractiveCard(
          title = "Ocorrências",
          subtitle = when {
            unreadOcorrenciasCount == 0 -> "Comunicar um problema no condomínio"
            resident.isAdmin && unreadOcorrenciasCount == 1 -> "1 ocorrência nova recebida"
            resident.isAdmin -> "$unreadOcorrenciasCount ocorrências novas recebidas"
            unreadOcorrenciasCount == 1 -> "1 ocorrência com atualização"
            else -> "$unreadOcorrenciasCount ocorrências com atualizações"
          },
          leadingIcon = Icons.Filled.Build,
          leadingContainerColor = if (hasUnreadOcorrencias) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.surfaceContainerHigh,
          leadingContentColor = if (hasUnreadOcorrencias) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onSurfaceVariant,
          trailingIcon = Icons.Rounded.ChevronRight,
          badgeCount = unreadOcorrenciasCount,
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

        OutlinedButton(
          onClick = onOpenPrivacy,
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .testTag("home_privacy_button"),
          shape = CircleShape,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Icon(
            imageVector = Icons.Outlined.PrivacyTip,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
          )
          Box(modifier = Modifier.size(8.dp))
          Text(
            text = "Privacidade e proteção de dados (RGPD)",
            style = MaterialTheme.typography.labelLarge,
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
  badgeCount: Int = 0,
  isHighlighted: Boolean = false,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    modifier = modifier
      .fillMaxWidth()
      .heightIn(min = 112.dp),
    shape = RoundedCornerShape(24.dp),
    color = if (isHighlighted) {
      MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)
    } else {
      MaterialTheme.colorScheme.surfaceContainerLowest
    },
    border = BorderStroke(
      width = if (isHighlighted) 1.5.dp else 1.dp,
      color = if (isHighlighted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant,
    ),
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
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          if (badgeCount > 0) {
            Surface(
              shape = CircleShape,
              color = MaterialTheme.colorScheme.error,
            ) {
              Text(
                text = badgeCount.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onError,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
              )
            }
          }
        }
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Icon(
        imageVector = trailingIcon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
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
