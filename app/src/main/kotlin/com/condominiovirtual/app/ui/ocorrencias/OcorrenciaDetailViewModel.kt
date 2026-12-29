package com.condominiovirtual.app.ui.ocorrencias

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.condominiovirtual.app.data.CondominioRepository
import com.condominiovirtual.app.data.Ocorrencia
import com.condominiovirtual.app.data.OcorrenciasRepository
import com.condominiovirtual.app.data.ResidentProfile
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
  val showEditDialog: Boolean = false,
  val editCategoryDraft: String = "outro",
  val editLocationDraft: String = "outro",
  val editDescriptionDraft: String = "",
  val editUrgentDraft: Boolean = false,
  val isSavingResidentEdit: Boolean = false,
  val residentEditError: String? = null,
  val showDeleteConfirmDialog: Boolean = false,
  val isDeleting: Boolean = false,
  val deleteError: String? = null,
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

  fun onOpenEditDialog() {
    val item = _uiState.value.ocorrencia ?: return
    _uiState.update {
      it.copy(
        showEditDialog = true,
        editCategoryDraft = item.category.ifBlank { "outro" },
        editLocationDraft = item.location.ifBlank { "outro" },
        editDescriptionDraft = item.description,
        editUrgentDraft = item.urgent,
        residentEditError = null,
      )
    }
  }

  fun onDismissEditDialog() {
    if (_uiState.value.isSavingResidentEdit) return
    _uiState.update { it.copy(showEditDialog = false, residentEditError = null) }
  }

  fun onEditCategorySelect(category: String) {
    _uiState.update { it.copy(editCategoryDraft = category, residentEditError = null) }
  }

  fun onEditLocationSelect(location: String) {
    _uiState.update { it.copy(editLocationDraft = location, residentEditError = null) }
  }

  fun onEditDescriptionChange(description: String) {
    if (description.length <= 1000) {
      _uiState.update { it.copy(editDescriptionDraft = description, residentEditError = null) }
    }
  }

  fun onEditUrgentToggle(urgent: Boolean) {
    _uiState.update { it.copy(editUrgentDraft = urgent, residentEditError = null) }
  }

  fun saveResidentEdit(resident: ResidentProfile, onSuccess: () -> Unit = {}) {
    val state = _uiState.value
    val item = state.ocorrencia ?: return
    if (!item.canResidentEdit(resident)) return

    _uiState.update { it.copy(isSavingResidentEdit = true, residentEditError = null) }
    viewModelScope.launch {
      val result = repository.updateOcorrenciaByResident(
        id = item.id,
        category = state.editCategoryDraft,
        location = state.editLocationDraft,
        description = state.editDescriptionDraft,
        urgent = state.editUrgentDraft,
      )
      result.fold(
        onSuccess = {
          _uiState.update { it.copy(isSavingResidentEdit = false, showEditDialog = false) }
          onSuccess()
        },
        onFailure = { e ->
          _uiState.update {
            it.copy(
              isSavingResidentEdit = false,
              residentEditError = e.message ?: "Não foi possível guardar as alterações.",
            )
          }
        },
      )
    }
  }

  fun onOpenDeleteDialog() {
    _uiState.update { it.copy(showDeleteConfirmDialog = true, deleteError = null) }
  }

  fun onDismissDeleteDialog() {
    if (_uiState.value.isDeleting) return
    _uiState.update { it.copy(showDeleteConfirmDialog = false, deleteError = null) }
  }

  fun deleteOcorrencia(
    resident: ResidentProfile,
    nowMs: Long = System.currentTimeMillis(),
    onDeleted: () -> Unit = {},
  ) {
    val item = _uiState.value.ocorrencia ?: return
    val allowed = item.canResidentDelete(resident) || item.canAdminDelete(resident, nowMs)
    if (!allowed) return

    _uiState.update { it.copy(isDeleting = true, deleteError = null) }
    viewModelScope.launch {
      val result = repository.deleteOcorrencia(id = item.id, hasPhoto = item.hasPhoto)
      result.fold(
        onSuccess = {
          _uiState.update {
            it.copy(
              isDeleting = false,
              showDeleteConfirmDialog = false,
              deleteError = null,
            )
          }
          onDeleted()
        },
        onFailure = { e ->
          _uiState.update {
            it.copy(
              isDeleting = false,
              deleteError = e.message ?: "Não foi possível eliminar a ocorrência.",
            )
          }
        },
      )
    }
  }

  fun toggleReaction(resident: ResidentProfile, emoji: String) {
    val item = _uiState.value.ocorrencia ?: return
    if (resident.code.isBlank()) return
    viewModelScope.launch {
      repository.toggleReaction(
        ocorrenciaId = item.id,
        residentCode = resident.code,
        emoji = emoji,
        currentEmoji = item.myReaction(resident.code),
      )
    }
  }
}
