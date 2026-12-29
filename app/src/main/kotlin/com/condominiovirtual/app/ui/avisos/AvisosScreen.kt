package com.condominiovirtual.app.ui.avisos

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.condominiovirtual.app.data.AVISO_REACTION_EMOJIS
import com.condominiovirtual.app.data.Aviso
import com.condominiovirtual.app.data.AvisoReadReceipt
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
    onPublishClick = {
      viewModel.publishAviso(
        authorName = resident.name,
        authorCode = resident.code,
        authorApartment = resident.apartment,
      )
    },
    onAvisoClick = { aviso -> viewModel.onAvisoClick(aviso, resident) },
    onMarkAllRead = { viewModel.markAllAsRead(resident) },
    onToggleReaction = { aviso, emoji -> viewModel.toggleReaction(aviso, resident, emoji) },
    onDismissReadersDialog = viewModel::onDismissReadersDialog,
    onRequestDeleteAviso = viewModel::onRequestDeleteAviso,
    onDismissDeleteAvisoDialog = viewModel::onDismissDeleteAvisoDialog,
    onConfirmDeleteAviso = { viewModel.confirmDeleteAviso(resident) },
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
  onAvisoClick: (Aviso) -> Unit = {},
  onMarkAllRead: () -> Unit = {},
  onToggleReaction: (Aviso, String) -> Unit = { _, _ -> },
  onDismissReadersDialog: () -> Unit = {},
  onRequestDeleteAviso: (String) -> Unit = {},
  onDismissDeleteAvisoDialog: () -> Unit = {},
  onConfirmDeleteAviso: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val unreadCount = remember(uiState.feedState, resident.code) {
    val feed = uiState.feedState as? AvisosFeedState.Success
    feed?.avisos?.count { !it.isReadBy(resident.code) } ?: 0
  }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.surface,
    topBar = {
      AvisosTopBar(
        onBackClick = onBackClick,
        unreadCount = unreadCount,
        onMarkAllRead = onMarkAllRead,
      )
    },
    floatingActionButton = {
      if (resident.isAdmin) {
        ExtendedFloatingActionButton(
          onClick = onOpenPublishDialog,
          modifier = Modifier.testTag("new_aviso_fab"),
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
              contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 20.dp,
                bottom = if (resident.isAdmin) 96.dp else 24.dp,
              ),
              verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
              items(
                items = feed.avisos,
                key = { it.id },
              ) { aviso ->
                AvisoCardItem(
                  aviso = aviso,
                  resident = resident,
                  onClick = { onAvisoClick(aviso) },
                  onToggleReaction = { emoji -> onToggleReaction(aviso, emoji) },
                  onDeleteClick = { onRequestDeleteAviso(aviso.id) },
                )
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

    val selectedAviso = uiState.selectedAvisoForReaders
    if (resident.isAdmin && selectedAviso != null) {
      AvisoReadersDialog(
        aviso = selectedAviso,
        onDismiss = onDismissReadersDialog,
      )
    }

    val pendingDelete = uiState.avisoPendingDelete
    if (resident.isAdmin && pendingDelete != null) {
      DeleteAvisoConfirmDialog(
        avisoTitle = pendingDelete.title,
        isDeleting = uiState.isDeletingAviso,
        error = uiState.deleteError,
        onDismiss = onDismissDeleteAvisoDialog,
        onConfirm = onConfirmDeleteAviso,
      )
    }
  }
}

@Composable
private fun AvisosTopBar(
  onBackClick: () -> Unit,
  unreadCount: Int,
  onMarkAllRead: () -> Unit,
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
          modifier = Modifier
            .size(48.dp)
            .testTag("avisos_back_button"),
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
            text = if (unreadCount > 0) {
              if (unreadCount == 1) "1 aviso por ler" else "$unreadCount avisos por ler"
            } else {
              "Informações do condomínio"
            },
            style = MaterialTheme.typography.labelMedium,
            color = if (unreadCount > 0) {
              MaterialTheme.colorScheme.error
            } else {
              MaterialTheme.colorScheme.onSurfaceVariant
            },
          )
        }

        if (unreadCount > 0) {
          TextButton(
            onClick = onMarkAllRead,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("mark_all_avisos_read_button"),
          ) {
            Text(
              text = "Marcar lidos",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.error,
            )
          }
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
  }
}

@Composable
private fun AvisoCardItem(
  aviso: Aviso,
  resident: ResidentProfile,
  onClick: () -> Unit,
  onToggleReaction: (String) -> Unit,
  onDeleteClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val isUnread = !aviso.isReadBy(resident.code)
  val formattedDate = remember(aviso.createdAt) {
    if (aviso.createdAt != null) {
      SimpleDateFormat("d 'de' MMM. yyyy, HH:mm", Locale.forLanguageTag("pt-PT")).format(aviso.createdAt)
    } else {
      ""
    }
  }
  val counts = remember(aviso.reactions) { aviso.reactionCounts() }
  val myReaction = aviso.myReaction(resident.code)
  val readersCount = aviso.readBy.size

  val containerColor = if (isUnread) {
    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.28f)
  } else {
    MaterialTheme.colorScheme.surfaceContainerLowest
  }
  val borderColor = if (isUnread) {
    MaterialTheme.colorScheme.error
  } else {
    MaterialTheme.colorScheme.outlineVariant
  }

  Surface(
    onClick = onClick,
    modifier = modifier
      .fillMaxWidth()
      .testTag("aviso_card_${aviso.id}"),
    shape = RoundedCornerShape(20.dp),
    color = containerColor,
    border = BorderStroke(if (isUnread) 1.5.dp else 1.dp, borderColor),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = aviso.title,
          style = MaterialTheme.typography.titleLarge,
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.weight(1f),
        )

        if (isUnread) {
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.error,
          ) {
            Text(
              text = "Novo",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onError,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
          }
        }

        if (resident.isAdmin) {
          IconButton(
            onClick = onDeleteClick,
            modifier = Modifier.testTag("delete_aviso_button_${aviso.id}"),
          ) {
            Icon(
              imageVector = Icons.Filled.Delete,
              contentDescription = "Eliminar aviso",
              tint = MaterialTheme.colorScheme.error,
              modifier = Modifier.size(22.dp),
            )
          }
        }
      }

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

      if (resident.isAdmin) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.Visibility,
            contentDescription = "Ver quem leu este aviso",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = when (readersCount) {
              0 -> "Ainda ninguém leu — toque para ver"
              1 -> "1 leitura — toque para ver quem leu"
              else -> "$readersCount leituras — toque para ver quem leu"
            },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        AVISO_REACTION_EMOJIS.forEach { emoji ->
          val count = counts[emoji] ?: 0
          val isSelected = myReaction == emoji
          Box(
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("aviso_reaction_${aviso.id}_$emoji")
              .clickable { onToggleReaction(emoji) },
            contentAlignment = Alignment.Center,
          ) {
            Surface(
              shape = CircleShape,
              color = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer
              } else {
                MaterialTheme.colorScheme.surfaceContainerLow
              },
              border = BorderStroke(
                width = 1.dp,
                color = if (isSelected) {
                  MaterialTheme.colorScheme.primary
                } else {
                  MaterialTheme.colorScheme.outlineVariant
                },
              ),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Text(text = emoji, fontSize = 16.sp)
                if (count > 0) {
                  Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) {
                      MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                      MaterialTheme.colorScheme.onSurfaceVariant
                    },
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun AvisoReadersDialog(
  aviso: Aviso,
  onDismiss: () -> Unit,
) {
  val readers = remember(aviso.readBy) { aviso.readersSorted() }
  val dateFormat = remember {
    SimpleDateFormat("d 'de' MMM., HH:mm", Locale.forLanguageTag("pt-PT"))
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    title = {
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = "Quem leu o aviso",
          style = MaterialTheme.typography.titleLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = aviso.title,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    },
    text = {
      if (readers.isEmpty()) {
        Text(
          text = "Ainda nenhum morador leu este aviso.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      } else {
        LazyColumn(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 320.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          items(
            items = readers,
            key = { it.residentCode },
          ) { reader ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = reader.name,
                  style = MaterialTheme.typography.bodyLarge,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                if (reader.apartment.isNotBlank()) {
                  Text(
                    text = reader.apartment,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              if (reader.readAt != null) {
                Text(
                  text = dateFormat.format(reader.readAt),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }
            HorizontalDivider(
              modifier = Modifier.padding(top = 8.dp),
              color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
            )
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) {
        Text("Fechar", style = MaterialTheme.typography.labelLarge)
      }
    },
  )
}

@Composable
private fun DeleteAvisoConfirmDialog(
  avisoTitle: String,
  isDeleting: Boolean,
  error: String?,
  onDismiss: () -> Unit,
  onConfirm: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = { if (!isDeleting) onDismiss() },
    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    title = {
      Text(
        text = "Eliminar aviso",
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Tem a certeza que pretende eliminar o aviso \"$avisoTitle\"?",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (error != null) {
          Text(
            text = error,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = onConfirm,
        enabled = !isDeleting,
        modifier = Modifier.testTag("confirm_delete_aviso_button"),
        colors = ButtonDefaults.buttonColors(
          containerColor = MaterialTheme.colorScheme.error,
          contentColor = MaterialTheme.colorScheme.onError,
        ),
      ) {
        if (isDeleting) {
          CircularProgressIndicator(
            modifier = Modifier.size(18.dp),
            color = MaterialTheme.colorScheme.onError,
            strokeWidth = 2.dp,
          )
        } else {
          Text("Eliminar")
        }
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        enabled = !isDeleting,
      ) {
        Text("Cancelar")
      }
    },
  )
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
              readBy = mapOf(
                "CODE1" to AvisoReadReceipt("CODE1", "Maria Silva", "2.º Esq.", Date()),
              ),
              reactions = mapOf("CODE1" to "👍", "CODE2" to "👍", "CODE3" to "❤️"),
            ),
          ),
        ),
      ),
      resident = ResidentProfile("Ana", "Apartamento 3.º Direito", role = "admin", code = "ADMIN1"),
      onBackClick = {},
      onOpenPublishDialog = {},
      onDismissPublishDialog = {},
      onDraftTitleChange = {},
      onDraftBodyChange = {},
      onPublishClick = {},
    )
  }
}
