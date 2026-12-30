package com.condominiovirtual.app.ui.privacy

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.condominiovirtual.app.ui.theme.CondominioVirtualTheme

private const val DEFAULT_PRIVACY_FALLBACK =
  "A política de privacidade detalhada do condomínio ainda não foi publicada pela administração. " +
    "Em caso de dúvida sobre o tratamento dos seus dados pessoais, contacte a administração do prédio."

private data class GdprDataItem(
  val title: String,
  val description: String,
)

private val GDPR_DATA_ITEMS = listOf(
  GdprDataItem(
    title = "Identificação do morador",
    description = "Nome, fração/apartamento e código de convite geridos pela administração do condomínio.",
  ),
  GdprDataItem(
    title = "Segurança e vinculação de dispositivo",
    description = "Identificador de sessão anónima (Firebase Authentication) e resumo criptográfico (SHA-256) do telemóvel para associar o código de convite a um único dispositivo.",
  ),
  GdprDataItem(
    title = "Ocorrências e avisos",
    description = "Descrições, fotografias enviadas nas ocorrências, confirmações de leitura e reações nos avisos e ocorrências.",
  ),
  GdprDataItem(
    title = "Histórico local de conversas",
    description = "As mensagens com o assistente e o agente de administração são guardadas apenas no seu telemóvel por um período máximo de 30 dias.",
  ),
  GdprDataItem(
    title = "Processamento por Inteligência Artificial",
    description = "As mensagens enviadas nos chats são processadas pela API Google Gemini (Firebase AI Logic). Não partilhe dados pessoais sensíveis nas conversas.",
  ),
  GdprDataItem(
    title = "Direitos RGPD (acesso, retificação e apagamento)",
    description = "Pode solicitar à administração a atualização dos seus dados ou a eliminação definitiva da sua conta e respetivas ocorrências e fotografias.",
  ),
)

@Composable
fun PrivacyScreen(
  onBackClick: () -> Unit,
  modifier: Modifier = Modifier,
  viewModel: PrivacyViewModel = viewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()

  PrivacyScreenContent(
    uiState = uiState,
    onBackClick = onBackClick,
    onRetryClick = viewModel::loadPolicy,
    modifier = modifier,
  )
}

@Composable
internal fun PrivacyScreenContent(
  uiState: PrivacyUiState,
  onBackClick: () -> Unit,
  modifier: Modifier = Modifier,
  onRetryClick: () -> Unit = {},
) {
  val scrollState = rememberScrollState()

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.surface,
    topBar = {
      PrivacyTopBar(onBackClick = onBackClick)
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .navigationBarsPadding()
        .verticalScroll(scrollState)
        .padding(horizontal = 20.dp, vertical = 20.dp),
      verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
      Surface(
        modifier = Modifier.fillMaxWidth(),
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
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.PrivacyTip,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(24.dp),
            )
            Text(
              text = "Política de privacidade do condomínio",
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }

          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

          when {
            uiState.isLoading -> {
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(vertical = 20.dp),
                contentAlignment = Alignment.Center,
              ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
              }
            }

            !uiState.policyText.isNullOrBlank() -> {
              Text(
                text = uiState.policyText,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("privacy_policy_text"),
              )
            }

            else -> {
              Text(
                text = DEFAULT_PRIVACY_FALLBACK,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("privacy_policy_fallback"),
              )
              if (uiState.loadFailed) {
                TextButton(onClick = onRetryClick) {
                  Text("Tentar carregar novamente")
                }
              }
            }
          }
        }
      }

      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Text(
            text = "Dados tratados na aplicação (RGPD)",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )

          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

          GDPR_DATA_ITEMS.forEachIndexed { index, item ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
              )
              Text(
                text = item.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            if (index < GDPR_DATA_ITEMS.lastIndex) {
              HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun PrivacyTopBar(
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
          modifier = Modifier
            .size(48.dp)
            .testTag("privacy_back_button"),
          shape = CircleShape,
          color = MaterialTheme.colorScheme.surfaceContainerLow,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = "Voltar",
              tint = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.size(24.dp),
            )
          }
        }

        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Privacidade",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "Proteção de dados e RGPD",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun PrivacyScreenPreview() {
  CondominioVirtualTheme {
    PrivacyScreenContent(
      uiState = PrivacyUiState(
        isLoading = false,
        policyText = null,
      ),
      onBackClick = {},
    )
  }
}
