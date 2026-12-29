package dev.carloslira.cheguei.service

import dev.carloslira.cheguei.domain.model.MonitorState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MonitorStateHolder @Inject constructor() {
    private val _state = MutableStateFlow<MonitorState>(MonitorState.Idle)
    val state: StateFlow<MonitorState> = _state.asStateFlow()

    fun update(newState: MonitorState) {
        _state.value = newState
    }

    fun reset() {
        _state.value = MonitorState.Idle
    }
}
