package com.condominiovirtual.app.ui.admin

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.condominiovirtual.app.data.AdminChatMessage
import com.condominiovirtual.app.data.CondominioRepository
import com.condominiovirtual.app.data.MessageSender
import com.condominiovirtual.app.data.ProposedAction
import com.condominiovirtual.app.data.ResidentProfile
import com.condominiovirtual.app.ui.theme.CondominioVirtualTheme

@Composable
fun AdminChatScreen(
  onBackClick: () -> Unit,
  modifier: Modifier = Modifier,
  resident: ResidentProfile = CondominioRepository.defaultResident,
  viewModel: AdminChatViewModel = viewModel(
    key = "admin_${resident.code.ifBlank { resident.name }}",
  ) {
    AdminChatViewModel(
      adminProfile = resident,
      chatCacheStore = CondominioRepository.chatCacheStore,
    )
  },
) {
  if (!resident.isAdmin) {
    Surface(
      modifier = modifier.fillMaxSize(),
      color = MaterialTheme.colorScheme.surface,
    ) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .padding(24.dp),
        contentAlignment = Alignment.Center,
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          Text(
            text = "Acesso restrito",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.error,
          )
          Text(
            text = "Esta área é reservada exclusivamente a administradores do condomínio.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Button(onClick = onBackClick) {
            Text("Voltar ao início")
          }
        }
      }
    }
    return
  }

  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val context = LocalContext.current

  AdminChatContent(
    uiState = uiState,
    onBackClick = onBackClick,
    onDraftChange = viewModel::onDraftChange,
    onSendClick = viewModel::sendMessage,
    onConfirmAction = viewModel::confirmAction,
    onCancelAction = { msgId, functionName -> viewModel.cancelAction(msgId, functionName) },
    modifier = modifier,
  )

  if (uiState.newCreatedCode != null) {
    val code = uiState.newCreatedCode!!
    AlertDialog(
      onDismissRequest = { viewModel.dismissCodeDialog() },
      containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
      title = {
        Text(
          text = "Morador criado com sucesso",
          style = MaterialTheme.typography.titleLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )
      },
      text = {
        Column(
          modifier = Modifier.fillMaxWidth(),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text(
            text = "Código de convite do morador:",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.padding(vertical = 8.dp),
          ) {
            Text(
              text = code,
              fontSize = 32.sp,
              fontWeight = FontWeight.Bold,
              letterSpacing = 4.sp,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
            )
          }
          Text(
            text = "Partilhe este código com o morador para efetuar o primeiro acesso no aplicativo.",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = ClipData.newPlainText("Código de convite", code)
            clipboard.setPrimaryClip(clip)
            viewModel.dismissCodeDialog()
          },
        ) {
          Text("Copiar código")
        }
      },
      dismissButton = {
        TextButton(onClick = { viewModel.dismissCodeDialog() }) {
          Text("Fechar")
        }
      },
    )
  }

  if (uiState.ambiguousNotice != null) {
    AlertDialog(
      onDismissRequest = { viewModel.dismissAmbiguousNotice() },
      containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
      title = { Text("Aviso da administração") },
      text = { Text(uiState.ambiguousNotice!!) },
      confirmButton = {
        TextButton(onClick = { viewModel.dismissAmbiguousNotice() }) {
          Text("Entendido")
        }
      },
    )
  }
}

@Composable
internal fun AdminChatContent(
  uiState: AdminChatUiState,
  onBackClick: () -> Unit,
  onDraftChange: (String) -> Unit,
  onSendClick: () -> Unit,
  onConfirmAction: (String, ProposedAction) -> Unit,
  onCancelAction: (String, String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val listState = rememberLazyListState()

  LaunchedEffect(uiState.messages.size, uiState.isAgentTyping) {
    val targetIndex = uiState.messages.lastIndex + if (uiState.isAgentTyping) 1 else 0
    if (targetIndex >= 0) {
      listState.animateScrollToItem(targetIndex)
    }
  }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.surface,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    topBar = {
      AdminChatTopBar(onBackClick = onBackClick)
    },
    bottomBar = {
      AdminChatComposerBar(
        draftMessage = uiState.draftMessage,
        isAgentTyping = uiState.isAgentTyping,
        rateLimitError = uiState.rateLimitError,
        onDraftChange = onDraftChange,
        onSendClick = onSendClick,
      )
    },
  ) { innerPadding ->
    LazyColumn(
      state = listState,
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
      verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
      items(
        items = uiState.messages,
        key = { it.id },
      ) { message ->
        AdminChatBubbleItem(
          message = message,
          isProcessing = uiState.isAgentTyping,
          onConfirmAction = { action -> onConfirmAction(message.id, action) },
          onCancelAction = { action ->
            onCancelAction(message.id, action.functionName)
          },
        )
      }

      if (uiState.isAgentTyping) {
        item(key = "typing-indicator") {
          AdminTypingIndicatorBubble()
        }
      }
    }
  }
}

@Composable
private fun AdminChatTopBar(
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

        Box(
          modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.tertiaryContainer),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Filled.AdminPanelSettings,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier.size(24.dp),
          )
        }

        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Agente de Administração",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "Gestão de dados do condomínio",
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
private fun AdminChatBubbleItem(
  message: AdminChatMessage,
  isProcessing: Boolean,
  onConfirmAction: (ProposedAction) -> Unit,
  onCancelAction: (ProposedAction) -> Unit,
  modifier: Modifier = Modifier,
) {
  val isResident = message.sender == MessageSender.RESIDENT
  val alignment = if (isResident) Alignment.End else Alignment.Start
  val bubbleShape = if (isResident) {
    RoundedCornerShape(topStart = 24.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
  } else {
    RoundedCornerShape(topStart = 8.dp, topEnd = 24.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
  }

  Column(
    modifier = modifier.fillMaxWidth(),
    horizontalAlignment = alignment,
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Surface(
      modifier = Modifier.widthIn(max = 320.dp),
      shape = bubbleShape,
      color = if (isResident) {
        MaterialTheme.colorScheme.primary
      } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
      },
      border = if (isResident) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
      Column(modifier = Modifier.padding(16.dp)) {
        Text(
          text = message.text,
          style = MaterialTheme.typography.bodyLarge,
          color = if (isResident) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        )

        if (message.proposedAction != null) {
          Spacer(modifier = Modifier.height(12.dp))
          ConfirmationActionCard(
            action = message.proposedAction,
            completed = message.actionCompleted,
            resultText = message.actionResultText,
            enabled = !isProcessing,
            onConfirm = { onConfirmAction(message.proposedAction) },
            onCancel = { onCancelAction(message.proposedAction) },
          )
        }
      }
    }

    Text(
      text = message.timestamp,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(horizontal = 4.dp),
    )
  }
}

@Composable
private fun ConfirmationActionCard(
  action: ProposedAction,
  completed: Boolean,
  resultText: String?,
  enabled: Boolean,
  onConfirm: () -> Unit,
  onCancel: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      val title = when (action) {
        is ProposedAction.AddResident -> "Criar morador: ${action.name}, ${action.apartment}"
        is ProposedAction.SetResidentActive -> "${if (action.active) "Ativar" else "Desativar"} morador: ${action.name}, ${action.apartment}"
        is ProposedAction.ResetResidentCode -> "Gerar novo código para ${action.name}, ${action.apartment}. O registo com o código antigo será eliminado automaticamente."
        is ProposedAction.UnbindDevice -> "Libertar o telemóvel de ${action.name}, ${action.apartment}? O telemóvel atual perderá o acesso."
        is ProposedAction.DeleteResident -> "Eliminar o morador ${action.name}, ${action.apartment}, e todos os seus dados (ocorrências e fotografias)? Esta ação não pode ser desfeita."
        is ProposedAction.SaveKnowledge -> "Guardar documento: ${action.title}"
        is ProposedAction.SetWhatsappUrl -> "Atualizar ligação do WhatsApp: ${action.url}"
        is ProposedAction.PublishAviso -> "Publicar aviso: ${action.title}"
      }

      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
      )

      when (action) {
        is ProposedAction.SaveKnowledge -> {
          Text(
            text = action.text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        is ProposedAction.PublishAviso -> {
          Text(
            text = action.body,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        else -> Unit
      }

      if (completed) {
        val isSuccess = resultText == "Confirmado"
        Surface(
          shape = CircleShape,
          color = if (isSuccess) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
        ) {
          Text(
            text = resultText ?: "Concluído",
            style = MaterialTheme.typography.labelMedium,
            color = if (isSuccess) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
          )
        }
      } else {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        ) {
          OutlinedButton(
            onClick = onCancel,
            enabled = enabled,
            shape = CircleShape,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
          ) {
            Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.size(4.dp))
            Text("Cancelar")
          }

          Button(
            onClick = onConfirm,
            enabled = enabled,
            shape = CircleShape,
          ) {
            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.size(4.dp))
            Text("Confirmar")
          }
        }
      }
    }
  }
}

@Composable
private fun AdminTypingIndicatorBubble(modifier: Modifier = Modifier) {
  Column(
    modifier = modifier.fillMaxWidth(),
    horizontalAlignment = Alignment.Start,
  ) {
    Surface(
      shape = RoundedCornerShape(topStart = 8.dp, topEnd = 24.dp, bottomStart = 24.dp, bottomEnd = 24.dp),
      color = MaterialTheme.colorScheme.surfaceContainerLowest,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
      Text(
        text = "Agente a processar...",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
      )
    }
  }
}

@Composable
private fun AdminChatComposerBar(
  draftMessage: String,
  isAgentTyping: Boolean,
  rateLimitError: String?,
  onDraftChange: (String) -> Unit,
  onSendClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier
      .fillMaxWidth()
      .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars)),
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
  ) {
    Column {
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      if (rateLimitError != null) {
        Text(
          text = rateLimitError,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.error,
          modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
        )
      }

      Text(
        text = "As mensagens são processadas pelo Google Gemini. Não partilhe dados pessoais sensíveis.",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
      )

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = draftMessage,
          onValueChange = onDraftChange,
          enabled = !isAgentTyping,
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 56.dp),
          placeholder = {
            Text(
              text = "Instrução de administração...",
              style = MaterialTheme.typography.bodyLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            )
          },
          textStyle = MaterialTheme.typography.bodyLarge.copy(
            color = MaterialTheme.colorScheme.onSurface,
          ),
          maxLines = 4,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
          keyboardActions = KeyboardActions(onSend = { onSendClick() }),
          shape = CircleShape,
          colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
          ),
        )

        IconButton(
          onClick = onSendClick,
          enabled = draftMessage.isNotBlank() && !isAgentTyping,
          modifier = Modifier.size(56.dp),
          colors = IconButtonDefaults.iconButtonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
          ),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.Send,
            contentDescription = "Enviar instrução",
            modifier = Modifier.size(26.dp),
          )
        }
      }
    }
  }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun AdminChatScreenPreview() {
  CondominioVirtualTheme {
    AdminChatContent(
      uiState = AdminChatUiState(),
      onBackClick = {},
      onDraftChange = {},
      onSendClick = {},
      onConfirmAction = { _, _ -> },
      onCancelAction = { _, _ -> },
    )
  }
}
