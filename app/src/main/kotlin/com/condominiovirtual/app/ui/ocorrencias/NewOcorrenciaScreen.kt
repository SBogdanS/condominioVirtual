package com.condominiovirtual.app.ui.ocorrencias

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Elevator
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.condominiovirtual.app.data.CondominioRepository
import com.condominiovirtual.app.data.ResidentProfile
import com.condominiovirtual.app.ui.theme.CondominioVirtualTheme

@Composable
fun NewOcorrenciaScreen(
  onBackClick: () -> Unit,
  onSuccess: () -> Unit,
  onOpenOcorrenciaDetail: (String) -> Unit = {},
  modifier: Modifier = Modifier,
  resident: ResidentProfile = CondominioRepository.defaultResident,
  viewModel: NewOcorrenciaViewModel = viewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val context = LocalContext.current

  LaunchedEffect(resident) {
    viewModel.initFeed(resident)
  }

  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri: Uri? ->
    if (uri != null) {
      viewModel.onPhotoSelected(context, uri)
    }
  }

  NewOcorrenciaContent(
    uiState = uiState,
    onBackClick = onBackClick,
    onCategorySelect = viewModel::onCategorySelect,
    onLocationSelect = viewModel::onLocationSelect,
    onDescriptionChange = viewModel::onDescriptionChange,
    onUrgentToggle = viewModel::onUrgentToggle,
    onAddPhotoClick = {
      photoPickerLauncher.launch(
        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
      )
    },
    onRemovePhoto = viewModel::onRemovePhoto,
    onOpenOcorrenciaDetail = onOpenOcorrenciaDetail,
    onSubmitClick = { viewModel.submitOcorrencia(resident, onSuccess) },
    modifier = modifier,
  )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun NewOcorrenciaContent(
  uiState: NewOcorrenciaUiState,
  onBackClick: () -> Unit,
  onCategorySelect: (String) -> Unit,
  onLocationSelect: (String) -> Unit,
  onDescriptionChange: (String) -> Unit,
  onUrgentToggle: (Boolean) -> Unit,
  onAddPhotoClick: () -> Unit,
  onRemovePhoto: () -> Unit,
  onOpenOcorrenciaDetail: (String) -> Unit,
  onSubmitClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val scrollState = rememberScrollState()
  val context = LocalContext.current

  val categories = listOf(
    "elevador" to "Elevador",
    "iluminacao" to "Iluminação",
    "limpeza" to "Limpeza",
    "garagem" to "Garagem e portão",
    "agua" to "Água e fugas",
    "ruido" to "Ruído",
    "outro" to "Outro",
  )

  val locations = listOf(
    "entrada" to "Entrada",
    "escadas" to "Escadas",
    "garagem" to "Garagem",
    "andar" to "Andar / corredor",
    "exterior" to "Exterior",
    "outro" to "Outro",
  )

  val isFormValid = uiState.selectedCategory.isNotBlank() && uiState.selectedLocation.isNotBlank()
  val duplicate = uiState.duplicateOcorrencia

  val duplicateTimeAgo = remember(duplicate?.createdAt) {
    if (duplicate != null) {
      val display = OcorrenciaTimeFormatter.formatTime(
        status = duplicate.status,
        createdAt = duplicate.createdAt,
        resolvedAt = duplicate.resolvedAt,
      )
      display.text.removePrefix("Aberta ")
    } else ""
  }

  val previewBitmap = remember(uiState.selectedPhotoUri) {
    uiState.selectedPhotoUri?.let { uri ->
      try {
        context.contentResolver.openInputStream(uri)?.use { stream ->
          BitmapFactory.decodeStream(stream)?.asImageBitmap()
        }
      } catch (_: Exception) {
        null
      }
    }
  }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.surface,
    topBar = {
      NewOcorrenciaTopBar(onBackClick = onBackClick)
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .navigationBarsPadding()
        .imePadding()
        .verticalScroll(scrollState)
        .padding(horizontal = 20.dp, vertical = 20.dp),
      verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
      // Category Section
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
          text = "Categoria *",
          style = MaterialTheme.typography.titleLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )

        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          categories.forEach { (code, label) ->
            val isSelected = uiState.selectedCategory == code
            val icon = getCategoryIcon(code)

            FilterChip(
              selected = isSelected,
              onClick = { onCategorySelect(code) },
              label = { Text(label, style = MaterialTheme.typography.labelLarge) },
              leadingIcon = {
                Icon(
                  imageVector = icon,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
              },
              shape = RoundedCornerShape(12.dp),
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
              ),
            )
          }
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      // Location Section
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
          text = "Localização *",
          style = MaterialTheme.typography.titleLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )

        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          locations.forEach { (code, label) ->
            val isSelected = uiState.selectedLocation == code

            FilterChip(
              selected = isSelected,
              onClick = { onLocationSelect(code) },
              label = { Text(label, style = MaterialTheme.typography.labelLarge) },
              shape = RoundedCornerShape(12.dp),
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
              ),
            )
          }
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      // Description Section
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Descrição (opcional)",
          style = MaterialTheme.typography.titleLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )

        OutlinedTextField(
          value = uiState.description,
          onValueChange = onDescriptionChange,
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 120.dp),
          placeholder = { Text("Descreva o problema com mais detalhe...") },
          minLines = 4,
          maxLines = 8,
          shape = RoundedCornerShape(16.dp),
          colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
          ),
        )
      }

      // Urgent Switch Row
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Urgente",
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "Requer atenção imediata da administração",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          Switch(
            checked = uiState.urgent,
            onCheckedChange = onUrgentToggle,
          )
        }
      }

      // Photo Section
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
          text = "Fotografia (opcional)",
          style = MaterialTheme.typography.titleLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )

        if (previewBitmap != null) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(200.dp)
              .clip(RoundedCornerShape(16.dp))
              .background(MaterialTheme.colorScheme.surfaceContainerLow),
          ) {
            Image(
              bitmap = previewBitmap,
              contentDescription = null,
              modifier = Modifier.fillMaxSize(),
              contentScale = ContentScale.Crop,
            )

            IconButton(
              onClick = onRemovePhoto,
              modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
                .background(
                  color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                  shape = CircleShape,
                ),
            ) {
              Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = "Remover foto",
                tint = MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        } else {
          OutlinedButton(
            onClick = onAddPhotoClick,
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 56.dp),
            shape = CircleShape,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          ) {
            Icon(
              imageVector = Icons.Filled.AddAPhoto,
              contentDescription = null,
              modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Adicionar foto", style = MaterialTheme.typography.labelLarge)
          }
        }
      }

      if (duplicate != null) {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.tertiaryContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.Info,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onTertiaryContainer,
              modifier = Modifier.size(24.dp),
            )

            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Já existe uma ocorrência aberta para este problema (${duplicate.statusDisplayName}, $duplicateTimeAgo).",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
              )
            }

            TextButton(
              onClick = { onOpenOcorrenciaDetail(duplicate.id) },
            ) {
              Text(
                text = "Ver",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
              )
            }
          }
        }
      }

      if (uiState.submitError != null) {
        Text(
          text = uiState.submitError,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.error,
        )
      }

      // Submit Button
      Button(
        onClick = onSubmitClick,
        enabled = isFormValid && !uiState.isSubmitting,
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
        if (uiState.isSubmitting) {
          CircularProgressIndicator(
            modifier = Modifier.size(24.dp),
            color = MaterialTheme.colorScheme.onPrimary,
            strokeWidth = 2.5.dp,
          )
        } else {
          Text(
            text = if (duplicate != null) "Enviar mesmo assim" else "Enviar ocorrência",
            style = MaterialTheme.typography.labelLarge,
          )
        }
      }
    }
  }
}

@Composable
private fun NewOcorrenciaTopBar(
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
            text = "Nova ocorrência",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "Comunicar problema no prédio",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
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
private fun NewOcorrenciaScreenPreview() {
  CondominioVirtualTheme {
    NewOcorrenciaContent(
      uiState = NewOcorrenciaUiState(
        selectedCategory = "elevador",
        selectedLocation = "entrada",
      ),
      onBackClick = {},
      onCategorySelect = {},
      onLocationSelect = {},
      onDescriptionChange = {},
      onUrgentToggle = {},
      onAddPhotoClick = {},
      onRemovePhoto = {},
      onOpenOcorrenciaDetail = {},
      onSubmitClick = {},
    )
  }
}
