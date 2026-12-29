package com.condominiovirtual.app.ui.avisos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.condominiovirtual.app.data.Aviso
import com.condominiovirtual.app.data.AvisosFeedState
import com.condominiovirtual.app.data.AvisosRepository
import com.condominiovirtual.app.data.CondominioRepository
import com.condominiovirtual.app.data.ResidentProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AvisosUiState(
  val feedState: AvisosFeedState = AvisosFeedState.Loading,
  val isPublishing: Boolean = false,
  val publishError: String? = null,
  val showPublishDialog: Boolean = false,
  val draftTitle: String = "",
  val draftBody: String = "",
  val selectedAvisoIdForReaders: String? = null,
  val avisoToDeleteId: String? = null,
  val isDeletingAviso: Boolean = false,
  val deleteError: String? = null,
) {
  val selectedAvisoForReaders: Aviso?
    get() {
      val id = selectedAvisoIdForReaders ?: return null
      val feed = feedState as? AvisosFeedState.Success ?: return null
      return feed.avisos.find { it.id == id }
    }

  val avisoPendingDelete: Aviso?
    get() {
      val id = avisoToDeleteId ?: return null
      val feed = feedState as? AvisosFeedState.Success ?: return null
      return feed.avisos.find { it.id == id }
    }
}

class AvisosViewModel(
  private val avisosRepository: AvisosRepository = CondominioRepository.avisosRepository,
) : ViewModel() {
  private val _uiState = MutableStateFlow(AvisosUiState())
  val uiState: StateFlow<AvisosUiState> = _uiState.asStateFlow()

  init {
    viewModelScope.launch {
      avisosRepository.getAvisosFeed().collect { feed ->
        _uiState.update { it.copy(feedState = feed) }
      }
    }
  }

  fun onDraftTitleChange(newTitle: String) {
    if (newTitle.length <= 120) {
      _uiState.update { it.copy(draftTitle = newTitle, publishError = null) }
    }
  }

  fun onDraftBodyChange(newBody: String) {
    if (newBody.length <= 2000) {
      _uiState.update { it.copy(draftBody = newBody, publishError = null) }
    }
  }

  fun onOpenPublishDialog() {
    _uiState.update {
      it.copy(
        showPublishDialog = true,
        draftTitle = "",
        draftBody = "",
        publishError = null,
      )
    }
  }

  fun onDismissPublishDialog() {
    _uiState.update {
      it.copy(
        showPublishDialog = false,
        draftTitle = "",
        draftBody = "",
        publishError = null,
      )
    }
  }

  fun onAvisoClick(aviso: Aviso, resident: ResidentProfile) {
    if (!aviso.isReadBy(resident.code)) {
      markAvisoAsRead(aviso.id, resident)
    }
    if (resident.isAdmin) {
      _uiState.update { it.copy(selectedAvisoIdForReaders = aviso.id) }
    }
  }

  fun onDismissReadersDialog() {
    _uiState.update { it.copy(selectedAvisoIdForReaders = null) }
  }

  fun onRequestDeleteAviso(avisoId: String) {
    _uiState.update { it.copy(avisoToDeleteId = avisoId, deleteError = null) }
  }

  fun onDismissDeleteAvisoDialog() {
    if (_uiState.value.isDeletingAviso) return
    _uiState.update { it.copy(avisoToDeleteId = null, deleteError = null) }
  }

  fun confirmDeleteAviso(resident: ResidentProfile) {
    if (!resident.isAdmin) return
    val id = _uiState.value.avisoToDeleteId ?: return

    _uiState.update { it.copy(isDeletingAviso = true, deleteError = null) }
    viewModelScope.launch {
      val result = avisosRepository.deleteAviso(id)
      result.fold(
        onSuccess = {
          _uiState.update { state ->
            state.copy(
              isDeletingAviso = false,
              avisoToDeleteId = null,
              deleteError = null,
              selectedAvisoIdForReaders = if (state.selectedAvisoIdForReaders == id) null else state.selectedAvisoIdForReaders,
            )
          }
        },
        onFailure = { error ->
          _uiState.update {
            it.copy(
              isDeletingAviso = false,
              deleteError = error.message ?: "Não foi possível eliminar o aviso.",
            )
          }
        },
      )
    }
  }

  fun markAvisoAsRead(avisoId: String, resident: ResidentProfile) {
    if (resident.code.isBlank()) return
    viewModelScope.launch {
      avisosRepository.markAvisoAsRead(avisoId, resident)
    }
  }

  fun markAllAsRead(resident: ResidentProfile) {
    if (resident.code.isBlank()) return
    val feed = _uiState.value.feedState as? AvisosFeedState.Success ?: return
    val unread = feed.avisos.filter { !it.isReadBy(resident.code) }
    if (unread.isEmpty()) return
    viewModelScope.launch {
      unread.forEach { aviso ->
        avisosRepository.markAvisoAsRead(aviso.id, resident)
      }
    }
  }

  fun toggleReaction(aviso: Aviso, resident: ResidentProfile, emoji: String) {
    if (resident.code.isBlank()) return
    viewModelScope.launch {
      if (!aviso.isReadBy(resident.code)) {
        avisosRepository.markAvisoAsRead(aviso.id, resident)
      }
      avisosRepository.toggleReaction(
        avisoId = aviso.id,
        residentCode = resident.code,
        emoji = emoji,
        currentEmoji = aviso.myReaction(resident.code),
      )
    }
  }

  fun publishAviso(
    authorName: String,
    authorCode: String = "",
    authorApartment: String = "",
    onSuccess: () -> Unit = {},
  ) {
    val title = _uiState.value.draftTitle.trim()
    val body = _uiState.value.draftBody.trim()

    if (title.isBlank() || body.isBlank()) return

    _uiState.update { it.copy(isPublishing = true, publishError = null) }

    viewModelScope.launch {
      val result = avisosRepository.publishAviso(
        title = title,
        body = body,
        authorName = authorName,
        authorCode = authorCode,
        authorApartment = authorApartment,
      )
      result.fold(
        onSuccess = {
          _uiState.update {
            it.copy(
              isPublishing = false,
              showPublishDialog = false,
              draftTitle = "",
              draftBody = "",
              publishError = null,
            )
          }
          onSuccess()
        },
        onFailure = {
          _uiState.update {
            it.copy(
              isPublishing = false,
              publishError = "Não foi possível publicar o aviso. Tente novamente.",
            )
          }
        },
      )
    }
  }
}
