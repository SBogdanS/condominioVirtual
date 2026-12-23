package com.condominiovirtual.app.ui.ocorrencias

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.condominiovirtual.app.data.CondominioRepository
import com.condominiovirtual.app.data.OcorrenciasFeedState
import com.condominiovirtual.app.data.OcorrenciasRepository
import com.condominiovirtual.app.data.ResidentProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class OcorrenciasListUiState(
  val feedState: OcorrenciasFeedState = OcorrenciasFeedState.Loading,
  val selectedStatusFilter: String = "Todas", // "Todas", "Recebidas", "Em curso", "Resolvidas"
)

class OcorrenciasListViewModel(
  private val repository: OcorrenciasRepository = CondominioRepository.ocorrenciasRepository,
) : ViewModel() {
  private val _uiState = MutableStateFlow(OcorrenciasListUiState())
  val uiState: StateFlow<OcorrenciasListUiState> = _uiState.asStateFlow()

  fun initFeed(resident: ResidentProfile) {
    viewModelScope.launch {
      val flow = if (resident.isAdmin) {
        repository.getOcorrenciasForAdmin()
      } else {
        repository.getOcorrenciasForResident(resident.apartment)
      }

      flow.collect { feed ->
        _uiState.update { it.copy(feedState = feed) }
      }
    }
  }

  fun onStatusFilterChange(filter: String) {
    _uiState.update { it.copy(selectedStatusFilter = filter) }
  }
}
