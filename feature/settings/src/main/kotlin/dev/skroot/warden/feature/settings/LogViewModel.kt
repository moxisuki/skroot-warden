package dev.skroot.warden.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.skroot.warden.contract.WardenResult
import dev.skroot.warden.contract.port.LogPort
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LogUiState(
    val text: String? = null,
    val loading: Boolean = false,
    val busy: Boolean = false,
    val message: String? = null,
)

@HiltViewModel
class LogViewModel @Inject constructor(
    private val logs: LogPort,
) : ViewModel() {

    private val _state = MutableStateFlow(LogUiState())
    val state: StateFlow<LogUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        _state.update { it.copy(loading = true) }
        viewModelScope.launch {
            val result = logs.read()
            _state.update {
                it.copy(
                    loading = false,
                    text = if (result is WardenResult.Success) result.value else it.text,
                    message = if (result is WardenResult.Failure) "读取失败" else null,
                )
            }
        }
    }

    fun clear() {
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            val result = logs.clear()
            _state.update {
                it.copy(
                    busy = false,
                    text = if (result is WardenResult.Success) "" else it.text,
                    message = if (result is WardenResult.Failure) "清空失败" else null,
                )
            }
        }
    }
}
