package com.condominiovirtual.app.ui.avisos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.condominiovirtual.app.data.AvisosFeedState
import com.condominiovirtual.app.data.AvisosRepository
import com.condominiovirtual.app.data.CondominioRepository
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
)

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

  fun publishAviso(authorName: String, onSuccess: () -> Unit = {}) {
    val title = _uiState.value.draftTitle.trim()
    val body = _uiState.value.draftBody.trim()

    if (title.isBlank() || body.isBlank()) return

    _uiState.update { it.copy(isPublishing = true, publishError = null) }

    viewModelScope.launch {
      val result = avisosRepository.publishAviso(title, body, authorName)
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
