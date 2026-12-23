package com.condominiovirtual.app.ui.ocorrencias

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.condominiovirtual.app.data.CondominioRepository
import com.condominiovirtual.app.data.Ocorrencia
import com.condominiovirtual.app.data.OcorrenciasRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class OcorrenciaDetailUiState(
  val ocorrencia: Ocorrencia? = null,
  val photoBitmap: Bitmap? = null,
  val isLoadingPhoto: Boolean = false,
  val photoError: String? = null,
  val adminNoteDraft: String = "",
  val selectedStatusDraft: String = "recebida",
  val isUpdatingStatus: Boolean = false,
  val updateError: String? = null,
)

class OcorrenciaDetailViewModel(
  private val repository: OcorrenciasRepository = CondominioRepository.ocorrenciasRepository,
) : ViewModel() {
  private val _uiState = MutableStateFlow(OcorrenciaDetailUiState())
  val uiState: StateFlow<OcorrenciaDetailUiState> = _uiState.asStateFlow()

  fun initDetail(ocorrenciaId: String) {
    viewModelScope.launch {
      repository.getOcorrenciaById(ocorrenciaId).collect { item ->
        _uiState.update { state ->
          state.copy(
            ocorrencia = item,
            adminNoteDraft = if (state.adminNoteDraft.isBlank() && item != null) item.adminNote else state.adminNoteDraft,
            selectedStatusDraft = if (item != null) item.status else state.selectedStatusDraft,
          )
        }

        if (item != null && item.hasPhoto && _uiState.value.photoBitmap == null && !_uiState.value.isLoadingPhoto) {
          loadPhoto(ocorrenciaId)
        }
      }
    }
  }

  private fun loadPhoto(ocorrenciaId: String) {
    _uiState.update { it.copy(isLoadingPhoto = true, photoError = null) }
    viewModelScope.launch {
      val result = repository.getOcorrenciaFoto(ocorrenciaId)
      result.fold(
        onSuccess = { base64 ->
          if (!base64.isNullOrEmpty()) {
            val bitmap = try {
              val decodedBytes = Base64.decode(base64, Base64.NO_WRAP)
              BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.size)
            } catch (_: Exception) {
              null
            }
            _uiState.update { it.copy(isLoadingPhoto = false, photoBitmap = bitmap) }
          } else {
            _uiState.update { it.copy(isLoadingPhoto = false) }
          }
        },
        onFailure = {
          _uiState.update {
            it.copy(
              isLoadingPhoto = false,
              photoError = "Não foi possível carregar a foto.",
            )
          }
        },
      )
    }
  }

  fun onAdminNoteChange(newNote: String) {
    if (newNote.length <= 500) {
      _uiState.update { it.copy(adminNoteDraft = newNote, updateError = null) }
    }
  }

  fun onStatusSelect(status: String) {
    _uiState.update { it.copy(selectedStatusDraft = status, updateError = null) }
  }

  fun updateStatus(onSuccess: () -> Unit = {}) {
    val item = _uiState.value.ocorrencia ?: return
    _uiState.update { it.copy(isUpdatingStatus = true, updateError = null) }

    viewModelScope.launch {
      val result = repository.updateOcorrenciaStatus(
        id = item.id,
        newStatus = _uiState.value.selectedStatusDraft,
        adminNote = _uiState.value.adminNoteDraft,
        currentStatus = item.status,
      )

      result.fold(
        onSuccess = {
          _uiState.update { it.copy(isUpdatingStatus = false) }
          onSuccess()
        },
        onFailure = {
          _uiState.update {
            it.copy(
              isUpdatingStatus = false,
              updateError = "Não foi possível atualizar a ocorrência.",
            )
          }
        },
      )
    }
  }
}
