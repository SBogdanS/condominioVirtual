package com.condominiovirtual.app.ui.ocorrencias

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.condominiovirtual.app.data.CondominioRepository
import com.condominiovirtual.app.data.Ocorrencia
import com.condominiovirtual.app.data.OcorrenciasFeedState
import com.condominiovirtual.app.data.OcorrenciasRepository
import com.condominiovirtual.app.data.ResidentProfile
import com.condominiovirtual.app.util.PhotoCompressor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class NewOcorrenciaUiState(
  val selectedCategory: String = "",
  val selectedLocation: String = "",
  val description: String = "",
  val urgent: Boolean = false,
  val selectedPhotoUri: Uri? = null,
  val photoBase64: String? = null,
  val isSubmitting: Boolean = false,
  val submitError: String? = null,
  val existingOpenOcorrencias: List<Ocorrencia> = emptyList(),
) {
  val duplicateOcorrencia: Ocorrencia?
    get() {
      if (selectedCategory.isBlank() || selectedLocation.isBlank()) return null
      return existingOpenOcorrencias.firstOrNull {
        it.category == selectedCategory &&
            it.location == selectedLocation &&
            it.status != "resolvida"
      }
    }
}

class NewOcorrenciaViewModel(
  private val repository: OcorrenciasRepository = CondominioRepository.ocorrenciasRepository,
) : ViewModel() {
  private val _uiState = MutableStateFlow(NewOcorrenciaUiState())
  val uiState: StateFlow<NewOcorrenciaUiState> = _uiState.asStateFlow()

  fun initFeed(resident: ResidentProfile) {
    viewModelScope.launch {
      val flow = if (resident.isAdmin) {
        repository.getOcorrenciasForAdmin()
      } else {
        repository.getOcorrenciasForResident(resident.apartment)
      }
      flow.collect { feed ->
        if (feed is OcorrenciasFeedState.Success) {
          _uiState.update { it.copy(existingOpenOcorrencias = feed.ocorrencias) }
        }
      }
    }
  }

  fun onCategorySelect(category: String) {
    _uiState.update { it.copy(selectedCategory = category, submitError = null) }
  }

  fun onLocationSelect(location: String) {
    _uiState.update { it.copy(selectedLocation = location, submitError = null) }
  }

  fun onDescriptionChange(newDesc: String) {
    if (newDesc.length <= 1000) {
      _uiState.update { it.copy(description = newDesc, submitError = null) }
    }
  }

  fun onUrgentToggle(urgent: Boolean) {
    _uiState.update { it.copy(urgent = urgent) }
  }

  fun onPhotoSelected(context: Context, uri: Uri) {
    _uiState.update { it.copy(isSubmitting = true, submitError = null) }

    viewModelScope.launch {
      val result = PhotoCompressor.compressAndEncode(context, uri)
      result.fold(
        onSuccess = { base64 ->
          _uiState.update {
            it.copy(
              selectedPhotoUri = uri,
              photoBase64 = base64,
              isSubmitting = false,
              submitError = null,
            )
          }
        },
        onFailure = { error ->
          _uiState.update {
            it.copy(
              selectedPhotoUri = null,
              photoBase64 = null,
              isSubmitting = false,
              submitError = error.message ?: "A foto é demasiado grande.",
            )
          }
        },
      )
    }
  }

  fun onRemovePhoto() {
    _uiState.update {
      it.copy(selectedPhotoUri = null, photoBase64 = null, submitError = null)
    }
  }

  fun submitOcorrencia(resident: ResidentProfile, onSuccess: () -> Unit) {
    val state = _uiState.value
    if (state.selectedCategory.isBlank() || state.selectedLocation.isBlank()) return

    _uiState.update { it.copy(isSubmitting = true, submitError = null) }

    viewModelScope.launch {
      val result = repository.createOcorrencia(
        category = state.selectedCategory,
        location = state.selectedLocation,
        description = state.description,
        urgent = state.urgent,
        photoBase64 = state.photoBase64,
        residentCode = resident.code,
        residentName = resident.name,
        apartment = resident.apartment,
      )

      result.fold(
        onSuccess = {
          _uiState.update { it.copy(isSubmitting = false) }
          onSuccess()
        },
        onFailure = { error ->
          _uiState.update {
            it.copy(
              isSubmitting = false,
              submitError = error.message ?: "Não foi possível enviar a ocorrência. Tente novamente.",
            )
          }
        },
      )
    }
  }
}
