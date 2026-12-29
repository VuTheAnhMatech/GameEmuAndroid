package com.vutheanh.gameemuandroid.presentation.common

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update

/**
 * Owns screen state [S] and one-shot effects [E] (snackbars, navigation requests),
 * matching the ViewModel/Container role in docs/contracts.md.
 * Use [Nothing] for [E] on screens without effects.
 */
abstract class BaseViewModel<S, E>(initialState: S) : ViewModel() {
    private val _uiState = MutableStateFlow(initialState)
    val uiState: StateFlow<S> = _uiState.asStateFlow()

    // A channel delivers each effect once, and buffers it until the UI is collecting.
    private val _effects = Channel<E>(Channel.BUFFERED)
    val effects: Flow<E> = _effects.receiveAsFlow()

    protected val currentState: S
        get() = _uiState.value

    protected fun setState(reduce: S.() -> S) {
        _uiState.update(reduce)
    }

    protected fun sendEffect(effect: E) {
        _effects.trySend(effect)
    }
}
