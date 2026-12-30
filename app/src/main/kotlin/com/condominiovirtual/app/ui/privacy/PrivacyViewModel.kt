package com.condominiovirtual.app.ui.privacy

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.condominiovirtual.app.data.CondominioRepository
import com.condominiovirtual.app.data.ConfigRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PrivacyUiState(
  val isLoading: Boolean = true,
  val policyText: String? = null,
  val loadFailed: Boolean = false,
)

class PrivacyViewModel(
  private val configRepository: ConfigRepository = CondominioRepository.configRepository,
) : ViewModel() {

  private val _uiState = MutableStateFlow(PrivacyUiState())
  val uiState: StateFlow<PrivacyUiState> = _uiState.asStateFlow()

  init {
    loadPolicy()
  }

  fun loadPolicy() {
    _uiState.update { it.copy(isLoading = true, loadFailed = false) }
    viewModelScope.launch {
      val result = configRepository.getPrivacyPolicy()
      result.fold(
        onSuccess = { rawText ->
          val cleaned = rawText?.trim()?.takeIf { it.isNotEmpty() }
          _uiState.update {
            it.copy(
              isLoading = false,
              policyText = cleaned,
              loadFailed = false,
            )
          }
        },
        onFailure = {
          _uiState.update {
            it.copy(
              isLoading = false,
              loadFailed = true,
            )
          }
        },
      )
    }
  }
}
