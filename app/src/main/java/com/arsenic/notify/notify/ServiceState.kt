package com.arsenic.notify.notify

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** État du service d'écoute, partagé avec l'interface (en mémoire). */
object ServiceState {
    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected.asStateFlow()

    private val _connectedSince = MutableStateFlow<Long?>(null)
    val connectedSince: StateFlow<Long?> = _connectedSince.asStateFlow()

    fun setConnected(value: Boolean) {
        _connected.value = value
        _connectedSince.value = if (value) System.currentTimeMillis() else null
    }
}
