package com.condominiovirtual.app.ui.avisos

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.condominiovirtual.app.data.Aviso
import com.condominiovirtual.app.data.AvisosFeedState
import com.condominiovirtual.app.data.CondominioRepository
import com.condominiovirtual.app.data.ResidentProfile
import com.condominiovirtual.app.ui.theme.CondominioVirtualTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AvisosScreen(
  onBackClick: () -> Unit,
  modifier: Modifier = Modifier,
  resident: ResidentProfile = CondominioRepository.defaultResident,
  viewModel: AvisosViewModel = viewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()

  AvisosContent(
    uiState = uiState,
    resident = resident,
    onBackClick = onBackClick,
    onOpenPublishDialog = viewModel::onOpenPublishDialog,
    onDismissPublishDialog = viewModel::onDismissPublishDialog,
    onDraftTitleChange = viewModel::onDraftTitleChange,
    onDraftBodyChange = viewModel::onDraftBodyChange,
    onPublishClick = { viewModel.publishAviso(resident.name) },
    modifier = modifier,
  )
}

@Composable
internal fun AvisosContent(
  uiState: AvisosUiState,
  resident: ResidentProfile,
  onBackClick: () -> Unit,
  onOpenPublishDialog: () -> Unit,
  onDismissPublishDialog: () -> Unit,
  onDraftTitleChange: (String) -> Unit,
  onDraftBodyChange: (String) -> Unit,
  onPublishClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.surface,
    topBar = {
      AvisosTopBar(onBackClick = onBackClick)
    },
    floatingActionButton = {
      if (resident.isAdmin) {
        ExtendedFloatingActionButton(
          onClick = onOpenPublishDialog,
          icon = { Icon(Icons.Filled.Add, contentDescription = null) },
          text = { Text("Novo aviso", style = MaterialTheme.typography.labelLarge) },
          containerColor = MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary,
          shape = CircleShape,
        )
      }
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
    ) {
      when (val feed = uiState.feedState) {
        is AvisosFeedState.Loading -> {
          Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
          ) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
          }
        }

        is AvisosFeedState.Error -> {
          Box(
            modifier = Modifier
              .fillMaxSize()
              .padding(24.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = feed.message,
              style = MaterialTheme.typography.bodyLarge,
              color = MaterialTheme.colorScheme.error,
              textAlign = TextAlign.Center,
            )
          }
        }

        is AvisosFeedState.Success -> {
          if (feed.avisos.isEmpty()) {
            Box(
              modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = "Ainda não há avisos.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
              )
            }
          } else {
            LazyColumn(
              modifier = Modifier.fillMaxSize(),
              contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
              verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
              items(
                items = feed.avisos,
                key = { it.id },
              ) { aviso ->
                AvisoCardItem(aviso = aviso)
              }
            }
          }
        }
      }
    }

    if (uiState.showPublishDialog) {
      PublishAvisoDialog(
        uiState = uiState,
        onDismiss = onDismissPublishDialog,
        onTitleChange = onDraftTitleChange,
        onBodyChange = onDraftBodyChange,
        onPublishClick = onPublishClick,
      )
    }
  }
}

@Composable
private fun AvisosTopBar(
  onBackClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier.fillMaxWidth(),
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
  ) {
    Column {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .statusBarsPadding()
          .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        Surface(
          onClick = onBackClick,
          modifier = Modifier.size(48.dp),
          shape = CircleShape,
          color = MaterialTheme.colorScheme.surfaceContainerLow,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = "Voltar ao início",
              tint = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.size(24.dp),
            )
          }
        }

        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Avisos",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "Informações do condomínio",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
  }
}

@Composable
private fun AvisoCardItem(
  aviso: Aviso,
  modifier: Modifier = Modifier,
) {
  val formattedDate = remember(aviso.createdAt) {
    if (aviso.createdAt != null) {
      SimpleDateFormat("d 'de' MMM. yyyy, HH:mm", Locale.forLanguageTag("pt-PT")).format(aviso.createdAt)
    } else {
      ""
    }
  }

  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = aviso.title,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
      )

      Text(
        text = aviso.body,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = aviso.authorName,
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
        )

        if (formattedDate.isNotBlank()) {
          Text(
            text = formattedDate,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@Composable
private fun PublishAvisoDialog(
  uiState: AvisosUiState,
  onDismiss: () -> Unit,
  onTitleChange: (String) -> Unit,
  onBodyChange: (String) -> Unit,
  onPublishClick: () -> Unit,
) {
  val isFormValid = uiState.draftTitle.trim().isNotEmpty() && uiState.draftBody.trim().isNotEmpty()

  AlertDialog(
    onDismissRequest = { if (!uiState.isPublishing) onDismiss() },
    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    title = {
      Text(
        text = "Novo aviso",
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
      )
    },
    text = {
      Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "Título",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          OutlinedTextField(
            value = uiState.draftTitle,
            onValueChange = onTitleChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Título do aviso") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
              focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
              unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
          )
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "Mensagem",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          OutlinedTextField(
            value = uiState.draftBody,
            onValueChange = onBodyChange,
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 120.dp),
            placeholder = { Text("Escreva aqui o aviso...") },
            minLines = 4,
            maxLines = 8,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
              focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
              unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
          )
        }

        if (uiState.publishError != null) {
          Text(
            text = uiState.publishError,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = onPublishClick,
        enabled = isFormValid && !uiState.isPublishing,
        colors = ButtonDefaults.buttonColors(
          containerColor = MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
      ) {
        if (uiState.isPublishing) {
          CircularProgressIndicator(
            modifier = Modifier.size(20.dp),
            color = MaterialTheme.colorScheme.onPrimary,
            strokeWidth = 2.dp,
          )
        } else {
          Text("Publicar", style = MaterialTheme.typography.labelLarge)
        }
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        enabled = !uiState.isPublishing,
      ) {
        Text("Cancelar", style = MaterialTheme.typography.labelLarge)
      }
    },
  )
}

@Preview(showBackground = true)
@Composable
private fun AvisosScreenPreview() {
  CondominioVirtualTheme {
    AvisosContent(
      uiState = AvisosUiState(
        feedState = AvisosFeedState.Success(
          listOf(
            Aviso(
              id = "1",
              title = "Reunião de Condomínio",
              body = "A próxima reunião de condomínio realizar-se-á no dia 15 de janeiro, às 20:30, na sala de reuniões.",
              authorName = "Administração",
              createdAt = Date(),
            ),
          ),
        ),
      ),
      resident = ResidentProfile("Ana", "Apartamento 3.º Direito", role = "admin"),
      onBackClick = {},
      onOpenPublishDialog = {},
      onDismissPublishDialog = {},
      onDraftTitleChange = {},
      onDraftBodyChange = {},
      onPublishClick = {},
    )
  }
}
