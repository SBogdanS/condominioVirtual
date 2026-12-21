package com.condominiovirtual.app.ui.login

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.condominiovirtual.app.ui.theme.CondominioVirtualTheme
import com.condominiovirtual.app.ui.theme.MonoLargeTextStyle

@Composable
fun LoginScreen(
  onLoginSuccess: () -> Unit,
  modifier: Modifier = Modifier,
  viewModel: LoginViewModel = viewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()

  LoginScreenContent(
    uiState = uiState,
    onPhoneChange = viewModel::onPhoneChange,
    onSmsCodeChange = viewModel::onSmsCodeChange,
    onSendCodeClick = viewModel::onSendCodeClick,
    onLoginClick = { viewModel.onLoginClick(onLoginSuccess) },
    modifier = modifier,
  )
}

@Composable
internal fun LoginScreenContent(
  uiState: LoginUiState,
  onPhoneChange: (String) -> Unit,
  onSmsCodeChange: (String) -> Unit,
  onSendCodeClick: () -> Unit,
  onLoginClick: () -> Unit,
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
        .imePadding()
        .verticalScroll(scrollState)
        .padding(horizontal = 20.dp, vertical = 32.dp),
      verticalArrangement = Arrangement.SpaceBetween,
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      // Header
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(top = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        Box(
          modifier = Modifier
            .size(72.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.primaryContainer),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Filled.Apartment,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(38.dp),
          )
        }

        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = "AI Asistente Condomínio Virtual",
            style = MaterialTheme.typography.displayLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
          )
          Text(
            text = "Entre com o seu número de telemóvel para falar com o assistente do prédio.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
        }
      }

      Spacer(modifier = Modifier.height(24.dp))

      // Login Card
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
          verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
          // Phone number + Send Code section
          Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(
                text = "Número de telemóvel",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
              )

              OutlinedTextField(
                value = uiState.phoneDigits,
                onValueChange = onPhoneChange,
                modifier = Modifier
                  .fillMaxWidth()
                  .heightIn(min = 56.dp),
                placeholder = {
                  Text(
                    text = "912 345 678",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                  )
                },
                leadingIcon = {
                  Icon(
                    imageVector = Icons.Outlined.Call,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp),
                  )
                },
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                  color = MaterialTheme.colorScheme.onSurface,
                ),
                singleLine = true,
                isError = uiState.phoneError != null,
                visualTransformation = GroupedDigitsTransformation(groupSize = 3),
                keyboardOptions = KeyboardOptions(
                  keyboardType = KeyboardType.Phone,
                  imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { onSendCodeClick() }),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                  focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                  unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                  focusedBorderColor = MaterialTheme.colorScheme.primary,
                  unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                  errorBorderColor = MaterialTheme.colorScheme.error,
                ),
              )

              if (uiState.phoneError != null) {
                Text(
                  text = uiState.phoneError,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.error,
                )
              }
            }

            OutlinedButton(
              onClick = onSendCodeClick,
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp),
              shape = CircleShape,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              colors = ButtonDefaults.outlinedButtonColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
              ),
              contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.Sms,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "Receber código",
                style = MaterialTheme.typography.labelLarge,
              )
            }

            AnimatedVisibility(visible = uiState.isCodeSent) {
              Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
              ) {
                Column(
                  modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Text(
                    text = "Código enviado por SMS para o seu telemóvel.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                  )
                  Text(
                    text = "Modo de demonstração: introduza qualquer código de 6 dígitos (ex.: 123 456).",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                  )
                }
              }
            }
          }

          HorizontalDivider(
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
          )

          // SMS Code + Login Button section
          Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(
                text = "Código por SMS",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
              )

              OutlinedTextField(
                value = uiState.smsCodeDigits,
                onValueChange = onSmsCodeChange,
                modifier = Modifier
                  .fillMaxWidth()
                  .heightIn(min = 56.dp),
                placeholder = {
                  Text(
                    text = "000 000",
                    style = MonoLargeTextStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                  )
                },
                textStyle = MonoLargeTextStyle.copy(
                  color = MaterialTheme.colorScheme.onSurface,
                ),
                singleLine = true,
                isError = uiState.codeError != null,
                visualTransformation = GroupedDigitsTransformation(groupSize = 3),
                keyboardOptions = KeyboardOptions(
                  keyboardType = KeyboardType.Number,
                  imeAction = ImeAction.Go,
                ),
                keyboardActions = KeyboardActions(onGo = { onLoginClick() }),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                  focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                  unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                  focusedBorderColor = MaterialTheme.colorScheme.primary,
                  unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                  errorBorderColor = MaterialTheme.colorScheme.error,
                ),
              )

              Text(
                text = uiState.codeError
                  ?: "Introduza o código de 6 dígitos que recebeu por mensagem.",
                style = MaterialTheme.typography.bodyMedium,
                color = if (uiState.codeError != null) {
                  MaterialTheme.colorScheme.error
                } else {
                  MaterialTheme.colorScheme.onSurfaceVariant
                },
              )
            }

            Button(
              onClick = onLoginClick,
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp),
              shape = CircleShape,
              colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
              ),
              contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
            ) {
              Text(
                text = "Entrar",
                style = MaterialTheme.typography.labelLarge,
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(24.dp))

      // Footer
      Text(
        text = "Em caso de dúvida, contacte a administração do condomínio.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(bottom = 8.dp),
      )
    }
  }
}

/**
 * Formats plain digit strings in groups of [groupSize] (e.g. "912345678" -> "912 345 678"
 * or "123456" -> "123 456") while keeping cursor offsets exact.
 */
internal class GroupedDigitsTransformation(
  private val groupSize: Int = 3,
) : VisualTransformation {
  override fun filter(text: AnnotatedString): TransformedText {
    val raw = text.text
    if (raw.isEmpty()) return TransformedText(text, OffsetMapping.Identity)

    val formatted = buildString {
      raw.forEachIndexed { index, ch ->
        if (index > 0 && index % groupSize == 0) append(' ')
        append(ch)
      }
    }

    val offsetMapping = object : OffsetMapping {
      override fun originalToTransformed(offset: Int): Int {
        val clamped = offset.coerceIn(0, raw.length)
        if (clamped == 0) return 0
        val spacesBefore = (clamped - 1) / groupSize
        return clamped + spacesBefore
      }

      override fun transformedToOriginal(offset: Int): Int {
        val clamped = offset.coerceIn(0, formatted.length)
        val spacesBefore = clamped / (groupSize + 1)
        return (clamped - spacesBefore).coerceIn(0, raw.length)
      }
    }

    return TransformedText(AnnotatedString(formatted), offsetMapping)
  }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun LoginScreenPreview() {
  CondominioVirtualTheme {
    LoginScreenContent(
      uiState = LoginUiState(
        phoneDigits = "912345678",
        smsCodeDigits = "123456",
        isCodeSent = true,
      ),
      onPhoneChange = {},
      onSmsCodeChange = {},
      onSendCodeClick = {},
      onLoginClick = {},
    )
  }
}
