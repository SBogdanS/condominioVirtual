package com.condominiovirtual.app.ui.ocorrencias

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Elevator
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.condominiovirtual.app.data.CondominioRepository
import com.condominiovirtual.app.data.Ocorrencia
import com.condominiovirtual.app.data.ResidentProfile
import com.condominiovirtual.app.ui.theme.CondominioVirtualTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun OcorrenciaDetailScreen(
  ocorrenciaId: String,
  onBackClick: () -> Unit,
  modifier: Modifier = Modifier,
  resident: ResidentProfile = CondominioRepository.defaultResident,
  viewModel: OcorrenciaDetailViewModel = viewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()

  LaunchedEffect(ocorrenciaId) {
    viewModel.initDetail(ocorrenciaId)
  }

  OcorrenciaDetailContent(
    uiState = uiState,
    resident = resident,
    onBackClick = onBackClick,
    onStatusSelect = viewModel::onStatusSelect,
    onAdminNoteChange = viewModel::onAdminNoteChange,
    onSaveClick = viewModel::updateStatus,
    modifier = modifier,
  )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OcorrenciaDetailContent(
  uiState: OcorrenciaDetailUiState,
  resident: ResidentProfile,
  onBackClick: () -> Unit,
  onStatusSelect: (String) -> Unit,
  onAdminNoteChange: (String) -> Unit,
  onSaveClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val scrollState = rememberScrollState()
  val item = uiState.ocorrencia

  val timeDisplay = remember(item?.status, item?.createdAt, item?.resolvedAt) {
    if (item != null) {
      OcorrenciaTimeFormatter.formatTime(
        status = item.status,
        createdAt = item.createdAt,
        resolvedAt = item.resolvedAt,
      )
    } else {
      null
    }
  }

  val formattedCreatedDate = remember(item?.createdAt) {
    item?.createdAt?.let {
      SimpleDateFormat("d 'de' MMM. yyyy, HH:mm", Locale.forLanguageTag("pt-PT")).format(it)
    } ?: ""
  }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.surface,
    topBar = {
      OcorrenciaDetailTopBar(onBackClick = onBackClick)
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
    ) {
      if (item == null) {
        Box(
          modifier = Modifier.fillMaxSize(),
          contentAlignment = Alignment.Center,
        ) {
          CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
      } else {
        Column(
          modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp, vertical = 20.dp),
          verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
          // Header Card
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
              verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                  modifier = Modifier.weight(1f),
                ) {
                  Box(
                    modifier = Modifier
                      .size(48.dp)
                      .clip(RoundedCornerShape(12.dp))
                      .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                  ) {
                    Icon(
                      imageVector = getCategoryIcon(item.category),
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.onPrimaryContainer,
                      modifier = Modifier.size(26.dp),
                    )
                  }

                  Column {
                    Text(
                      text = item.categoryDisplayName,
                      style = MaterialTheme.typography.titleLarge,
                      color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                      text = "Local: ${item.locationDisplayName}",
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }

                StatusBadge(status = item.status, statusName = item.statusDisplayName)
              }

              if (item.urgent) {
                Surface(
                  shape = CircleShape,
                  color = MaterialTheme.colorScheme.errorContainer,
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Outlined.Warning,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.onErrorContainer,
                      modifier = Modifier.size(16.dp),
                    )
                    Text(
                      text = "Urgente",
                      style = MaterialTheme.typography.labelMedium,
                      color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                  }
                }
              }

              HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

              // Resident info & Dates
              Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (resident.isAdmin) {
                  Text(
                    text = "Apresentada por: ${item.residentName} (${item.apartment})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                } else if (resident.code.isNotBlank() && item.residentCode == resident.code) {
                  Text(
                    text = "A minha ocorrência",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
                if (formattedCreatedDate.isNotBlank()) {
                  Text(
                    text = "Data: $formattedCreatedDate",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                if (timeDisplay != null && timeDisplay.text.isNotBlank()) {
                  Text(
                    text = timeDisplay.text,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (timeDisplay.isAlert) {
                      MaterialTheme.colorScheme.error
                    } else {
                      MaterialTheme.colorScheme.primary
                    },
                  )
                }
              }

              // Description
              if (item.description.isNotBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Text(
                    text = "Descrição:",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }

          // Photo Section
          if (item.hasPhoto) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(
                text = "Fotografia",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
              )

              if (uiState.isLoadingPhoto) {
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow),
                  contentAlignment = Alignment.Center,
                ) {
                  CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
              } else if (uiState.photoError != null) {
                Text(
                  text = uiState.photoError,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.error,
                )
              } else if (uiState.photoBitmap != null) {
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                  Image(
                    bitmap = uiState.photoBitmap.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                  )
                }
              }
            }
          }

          // Admin Note for residents
          if (!resident.isAdmin && item.adminNote.isNotBlank()) {
            Surface(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.secondaryContainer,
            ) {
              Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(
                  text = "Nota da administração:",
                  style = MaterialTheme.typography.labelLarge,
                  color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Text(
                  text = item.adminNote,
                  style = MaterialTheme.typography.bodyLarge,
                  color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
              }
            }
          }

          // Admin Management Section
          if (resident.isAdmin) {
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
                verticalArrangement = Arrangement.spacedBy(16.dp),
              ) {
                Text(
                  text = "Gestão da administração",
                  style = MaterialTheme.typography.titleLarge,
                  color = MaterialTheme.colorScheme.onSurface,
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Text(
                    text = "Alterar estado:",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                  )

                  val statusOptions = listOf(
                    "recebida" to "Recebida",
                    "em_curso" to "Em curso",
                    "resolvida" to "Resolvida",
                  )

                  FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    statusOptions.forEach { (statusKey, label) ->
                      val isSelected = uiState.selectedStatusDraft == statusKey

                      FilterChip(
                        selected = isSelected,
                        onClick = { onStatusSelect(statusKey) },
                        label = { Text(label, style = MaterialTheme.typography.labelLarge) },
                        shape = CircleShape,
                        colors = FilterChipDefaults.filterChipColors(
                          selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                          selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                      )
                    }
                  }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Text(
                    text = "Comentário da administração:",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                  )

                  OutlinedTextField(
                    value = uiState.adminNoteDraft,
                    onValueChange = onAdminNoteChange,
                    modifier = Modifier
                      .fillMaxWidth()
                      .heightIn(min = 100.dp),
                    placeholder = { Text("Escreva uma observação para o жилец...") },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                      focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                      unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                  )
                }

                if (uiState.updateError != null) {
                  Text(
                    text = uiState.updateError,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                  )
                }

                Button(
                  onClick = onSaveClick,
                  enabled = !uiState.isUpdatingStatus,
                  modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp),
                  shape = CircleShape,
                  colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                  ),
                ) {
                  if (uiState.isUpdatingStatus) {
                    CircularProgressIndicator(
                      modifier = Modifier.size(22.dp),
                      color = MaterialTheme.colorScheme.onPrimary,
                      strokeWidth = 2.dp,
                    )
                  } else {
                    Text("Guardar alterações", style = MaterialTheme.typography.labelLarge)
                  }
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
private fun OcorrenciaDetailTopBar(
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
            text = "Detalhes da ocorrência",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "Acompanhamento do problema",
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
private fun StatusBadge(
  status: String,
  statusName: String,
) {
  val (containerColor, contentColor) = when (status) {
    "resolvida" -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
    "em_curso" -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
    else -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
  }

  Surface(
    shape = CircleShape,
    color = containerColor,
  ) {
    Text(
      text = statusName,
      style = MaterialTheme.typography.labelMedium,
      color = contentColor,
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
    )
  }
}

private fun getCategoryIcon(category: String): ImageVector {
  return when (category) {
    "elevador" -> Icons.Filled.Elevator
    "iluminacao" -> Icons.Filled.Lightbulb
    "limpeza" -> Icons.Filled.CleaningServices
    "garagem" -> Icons.Filled.DirectionsCar
    "agua" -> Icons.Filled.WaterDrop
    "ruido" -> Icons.Filled.VolumeUp
    else -> Icons.Filled.Build
  }
}

@Preview(showBackground = true)
@Composable
private fun OcorrenciaDetailScreenPreview() {
  CondominioVirtualTheme {
    OcorrenciaDetailContent(
      uiState = OcorrenciaDetailUiState(
        ocorrencia = Ocorrencia(
          id = "1",
          category = "elevador",
          location = "entrada",
          description = "Elevador avariado no piso 0.",
          urgent = true,
          status = "em_curso",
          residentName = "Ana",
          apartment = "Apartamento 3.º Direito",
          createdAt = Date(),
          adminNote = "Técnico chamado.",
        ),
      ),
      resident = ResidentProfile("Ana", "Apartamento 3.º Direito", role = "admin"),
      onBackClick = {},
      onStatusSelect = {},
      onAdminNoteChange = {},
      onSaveClick = {},
    )
  }
}
