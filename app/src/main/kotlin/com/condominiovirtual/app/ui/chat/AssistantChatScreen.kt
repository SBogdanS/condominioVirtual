package com.condominiovirtual.app.ui.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.condominiovirtual.app.data.ChatMessage
import com.condominiovirtual.app.data.CondominioRepository
import com.condominiovirtual.app.data.MessageSender
import com.condominiovirtual.app.data.ResidentProfile
import com.condominiovirtual.app.ui.theme.CondominioVirtualTheme

@Composable
fun AssistantChatScreen(
  onBackClick: () -> Unit,
  modifier: Modifier = Modifier,
  resident: ResidentProfile = CondominioRepository.defaultResident,
  viewModel: AssistantChatViewModel = viewModel(
    key = "assistant_${resident.code.ifBlank { resident.name }}",
  ) {
    AssistantChatViewModel(
      resident = resident,
      chatCacheStore = CondominioRepository.chatCacheStore,
    )
  },
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()

  AssistantChatContent(
    uiState = uiState,
    onBackClick = onBackClick,
    onDraftChange = viewModel::onDraftChange,
    onSendClick = viewModel::sendMessage,
    modifier = modifier,
  )
}

@Composable
internal fun AssistantChatContent(
  uiState: AssistantChatUiState,
  onBackClick: () -> Unit,
  onDraftChange: (String) -> Unit,
  onSendClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val listState = rememberLazyListState()

  LaunchedEffect(uiState.messages.size, uiState.isAssistantTyping) {
    val targetIndex = uiState.messages.lastIndex + if (uiState.isAssistantTyping) 1 else 0
    if (targetIndex >= 0) {
      listState.animateScrollToItem(targetIndex)
    }
  }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.surface,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    topBar = {
      ChatTopBar(onBackClick = onBackClick)
    },
    bottomBar = {
      ChatComposerBar(
        draftMessage = uiState.draftMessage,
        isAssistantTyping = uiState.isAssistantTyping,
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
        ChatBubbleItem(message = message)
      }

      if (uiState.isAssistantTyping) {
        item(key = "typing-indicator") {
          TypingIndicatorBubble()
        }
      }
    }
  }
}

@Composable
private fun ChatTopBar(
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
            .background(MaterialTheme.colorScheme.primaryContainer),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Filled.SupportAgent,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(24.dp),
          )
        }

        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Assistente do condomínio",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "Disponível para ajudar",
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
private fun ChatBubbleItem(
  message: ChatMessage,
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
      border = if (isResident) {
        null
      } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
      },
    ) {
      Text(
        text = message.text,
        style = MaterialTheme.typography.bodyLarge,
        color = if (isResident) {
          MaterialTheme.colorScheme.onPrimary
        } else {
          MaterialTheme.colorScheme.onSurface
        },
        modifier = Modifier.padding(20.dp),
      )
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
private fun TypingIndicatorBubble(modifier: Modifier = Modifier) {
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
        text = "A escrever resposta...",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
      )
    }
  }
}

@Composable
private fun ChatComposerBar(
  draftMessage: String,
  isAssistantTyping: Boolean,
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
          enabled = !isAssistantTyping,
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 56.dp),
          placeholder = {
            Text(
              text = "Escreva a sua pergunta...",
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
          enabled = draftMessage.isNotBlank() && !isAssistantTyping,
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
            contentDescription = "Enviar mensagem",
            modifier = Modifier.size(26.dp),
          )
        }
      }
    }
  }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun AssistantChatScreenPreview() {
  CondominioVirtualTheme {
    AssistantChatContent(
      uiState = AssistantChatUiState(),
      onBackClick = {},
      onDraftChange = {},
      onSendClick = {},
    )
  }
}
