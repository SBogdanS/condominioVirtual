package com.condominiovirtual.app.ui.ocorrencias

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Elevator
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.condominiovirtual.app.data.AVISO_REACTION_EMOJIS
import com.condominiovirtual.app.data.CondominioRepository
import com.condominiovirtual.app.data.Ocorrencia
import com.condominiovirtual.app.data.OcorrenciasFeedState
import com.condominiovirtual.app.data.ResidentProfile
import com.condominiovirtual.app.ui.theme.CondominioVirtualTheme
import java.util.Date

@Composable
fun OcorrenciasListScreen(
  onBackClick: () -> Unit,
  onOpenNewOcorrencia: () -> Unit,
  onOpenOcorrenciaDetail: (String) -> Unit,
  modifier: Modifier = Modifier,
  resident: ResidentProfile = CondominioRepository.defaultResident,
  viewModel: OcorrenciasListViewModel = viewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()

  LaunchedEffect(resident) {
    viewModel.initFeed(resident)
  }

  OcorrenciasListContent(
    uiState = uiState,
    resident = resident,
    onBackClick = onBackClick,
    onOpenNewOcorrencia = onOpenNewOcorrencia,
    onOpenOcorrenciaDetail = onOpenOcorrenciaDetail,
    onStatusFilterChange = viewModel::onStatusFilterChange,
    modifier = modifier,
  )
}

@Composable
internal fun OcorrenciasListContent(
  uiState: OcorrenciasListUiState,
  resident: ResidentProfile,
  onBackClick: () -> Unit,
  onOpenNewOcorrencia: () -> Unit,
  onOpenOcorrenciaDetail: (String) -> Unit,
  onStatusFilterChange: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val filters = if (resident.isAdmin) {
    listOf("Todas", "Recebidas", "Em curso", "Resolvidas", "As minhas")
  } else {
    listOf("Todas", "Abertas", "Resolvidas", "As minhas")
  }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.surface,
    topBar = {
      OcorrenciasTopBar(onBackClick = onBackClick)
    },
    floatingActionButton = {
      ExtendedFloatingActionButton(
        onClick = onOpenNewOcorrencia,
        icon = { Icon(Icons.Filled.Add, contentDescription = null) },
        text = { Text("Nova ocorrência", style = MaterialTheme.typography.labelLarge) },
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shape = CircleShape,
      )
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
    ) {
      StatusFilterBar(
        filters = filters,
        selectedFilter = uiState.selectedStatusFilter,
        onFilterSelected = onStatusFilterChange,
      )

      Box(modifier = Modifier.fillMaxSize()) {
        when (val feed = uiState.feedState) {
          is OcorrenciasFeedState.Loading -> {
            Box(
              modifier = Modifier.fillMaxSize(),
              contentAlignment = Alignment.Center,
            ) {
              CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
          }

          is OcorrenciasFeedState.Error -> {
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

          is OcorrenciasFeedState.Success -> {
            val filteredList = remember(feed.ocorrencias, uiState.selectedStatusFilter, resident.code) {
              when (uiState.selectedStatusFilter) {
                "Abertas" -> feed.ocorrencias.filter { it.status != "resolvida" }
                "Recebidas" -> feed.ocorrencias.filter { it.status == "recebida" }
                "Em curso" -> feed.ocorrencias.filter { it.status == "em_curso" }
                "Resolvidas" -> feed.ocorrencias.filter { it.status == "resolvida" }
                "As minhas" -> feed.ocorrencias.filter { it.residentCode == resident.code }
                else -> feed.ocorrencias
              }
            }

            if (filteredList.isEmpty()) {
              Box(
                modifier = Modifier
                  .fillMaxSize()
                  .padding(24.dp),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = "Ainda não há ocorrências.",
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
                  items = filteredList,
                  key = { it.id },
                ) { ocorrencia ->
                  OcorrenciaItemCard(
                    ocorrencia = ocorrencia,
                    currentResidentCode = resident.code,
                    isAdminView = resident.isAdmin,
                    onClick = { onOpenOcorrenciaDetail(ocorrencia.id) },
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
private fun StatusFilterBar(
  filters: List<String>,
  selectedFilter: String,
  onFilterSelected: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  LazyRow(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 20.dp, vertical = 12.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    items(filters) { filter ->
      FilterChip(
        selected = filter == selectedFilter,
        onClick = { onFilterSelected(filter) },
        label = { Text(filter, style = MaterialTheme.typography.labelMedium) },
        shape = CircleShape,
        colors = FilterChipDefaults.filterChipColors(
          selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
          selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
      )
    }
  }
}

@Composable
private fun OcorrenciasTopBar(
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
            text = "Ocorrências",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "Problemas e reparações",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OcorrenciaItemCard(
  ocorrencia: Ocorrencia,
  currentResidentCode: String,
  isAdminView: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val categoryIcon = getCategoryIcon(ocorrencia.category)
  val timeDisplay = remember(ocorrencia.status, ocorrencia.createdAt, ocorrencia.resolvedAt) {
    OcorrenciaTimeFormatter.formatTime(
      status = ocorrencia.status,
      createdAt = ocorrencia.createdAt,
      resolvedAt = ocorrencia.resolvedAt,
    )
  }
  val isMyOcorrencia = currentResidentCode.isNotBlank() && ocorrencia.residentCode == currentResidentCode

  Surface(
    onClick = onClick,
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
              .size(44.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = categoryIcon,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.size(24.dp),
            )
          }

          Column {
            Text(
              text = ocorrencia.categoryDisplayName,
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = ocorrencia.locationDisplayName,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        StatusBadge(status = ocorrencia.status, statusName = ocorrencia.statusDisplayName)
      }

      if (ocorrencia.description.isNotBlank()) {
        Text(
          text = ocorrencia.description,
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          if (isMyOcorrencia) {
            Surface(
              shape = CircleShape,
              color = MaterialTheme.colorScheme.primaryContainer,
            ) {
              Text(
                text = "A minha",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              )
            }
          }

          if (ocorrencia.urgent) {
            Surface(
              shape = CircleShape,
              color = MaterialTheme.colorScheme.errorContainer,
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Warning,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onErrorContainer,
                  modifier = Modifier.size(14.dp),
                )
                Text(
                  text = "Urgente",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onErrorContainer,
                )
              }
            }
          }

          if (isAdminView && ocorrencia.apartment.isNotBlank()) {
            Text(
              text = "${ocorrencia.residentName} (${ocorrencia.apartment})",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }

        if (timeDisplay.text.isNotBlank()) {
          Text(
            text = timeDisplay.text,
            style = MaterialTheme.typography.labelSmall,
            color = if (timeDisplay.isAlert) {
              MaterialTheme.colorScheme.error
            } else {
              MaterialTheme.colorScheme.onSurfaceVariant
            },
          )
        }
      }

      if (ocorrencia.reactions.isNotEmpty()) {
        val counts = remember(ocorrencia.reactions) { ocorrencia.reactionCounts() }
        val activeReactions = AVISO_REACTION_EMOJIS.filter { (counts[it] ?: 0) > 0 }
        if (activeReactions.isNotEmpty()) {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            activeReactions.forEach { emoji ->
              val count = counts[emoji] ?: 0
              val isMine = ocorrencia.myReaction(currentResidentCode) == emoji
              Surface(
                shape = CircleShape,
                color = if (isMine) {
                  MaterialTheme.colorScheme.primaryContainer
                } else {
                  MaterialTheme.colorScheme.surfaceContainerLow
                },
                border = BorderStroke(
                  width = 1.dp,
                  color = if (isMine) {
                    MaterialTheme.colorScheme.primary
                  } else {
                    MaterialTheme.colorScheme.outlineVariant
                  },
                ),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                  Text(text = emoji, fontSize = 13.sp)
                  Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isMine) FontWeight.Bold else FontWeight.Medium,
                    color = if (isMine) {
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
    "ruido" -> Icons.AutoMirrored.Filled.VolumeUp
    else -> Icons.Filled.Build
  }
}

@Preview(showBackground = true)
@Composable
private fun OcorrenciasListScreenPreview() {
  CondominioVirtualTheme {
    OcorrenciasListContent(
      uiState = OcorrenciasListUiState(
        feedState = OcorrenciasFeedState.Success(
          listOf(
            Ocorrencia(
              id = "1",
              category = "elevador",
              location = "entrada",
              description = "Elevador preso no 2.º andar com barulho forte.",
              urgent = true,
              status = "recebida",
              createdAt = Date(),
            ),
          ),
        ),
      ),
      resident = ResidentProfile("Ana", "Apartamento 3.º Direito", code = "K7M2QP"),
      onBackClick = {},
      onOpenNewOcorrencia = {},
      onOpenOcorrenciaDetail = {},
      onStatusFilterChange = {},
    )
  }
}
