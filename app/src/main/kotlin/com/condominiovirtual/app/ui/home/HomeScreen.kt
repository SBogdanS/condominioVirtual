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
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.condominiovirtual.app.WHATSAPP_GROUP_URL
import com.condominiovirtual.app.data.CondominioRepository
import com.condominiovirtual.app.data.ResidentProfile
import com.condominiovirtual.app.ui.theme.CondominioVirtualTheme

@Composable
fun HomeScreen(
  onOpenAssistant: () -> Unit,
  onLogout: () -> Unit,
  modifier: Modifier = Modifier,
  resident: ResidentProfile = CondominioRepository.defaultResident,
) {
  val context = LocalContext.current
  var showWhatsAppDialog by remember { mutableStateOf(false) }

  HomeScreenContent(
    resident = resident,
    onOpenAssistant = onOpenAssistant,
    onOpenWhatsApp = {
      if (WHATSAPP_GROUP_URL.isBlank() || WHATSAPP_GROUP_URL.contains("PLACEHOLDER")) {
        showWhatsAppDialog = true
      } else {
        try {
          val intent = Intent(Intent.ACTION_VIEW, Uri.parse(WHATSAPP_GROUP_URL))
          context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
          showWhatsAppDialog = true
        } catch (_: Exception) {
          showWhatsAppDialog = true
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
          text = "Não foi possível abrir o WhatsApp neste dispositivo ou a ligação de convite ainda não foi configurada pela administração.",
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
  onOpenWhatsApp: () -> Unit,
  onLogout: () -> Unit,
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

        NoticesCard()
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
) {
  Surface(
    onClick = onClick,
    modifier = modifier
      .fillMaxWidth()
      .heightIn(min = 112.dp),
    shape = RoundedCornerShape(24.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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

@Composable
private fun NoticesCard(modifier: Modifier = Modifier) {
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(24.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(24.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        Box(
          modifier = Modifier
            .size(52.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.tertiaryContainer),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Filled.Campaign,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier.size(28.dp),
          )
        }

        Text(
          text = "Avisos",
          style = MaterialTheme.typography.titleLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }

      Text(
        text = "Em breve os avisos aparecerão aqui",
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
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
      onOpenWhatsApp = {},
      onLogout = {},
    )
  }
}
