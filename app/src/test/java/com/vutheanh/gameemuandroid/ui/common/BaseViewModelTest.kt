package com.vutheanh.gameemuandroid.ui.common

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import org.junit.Assert.assertEquals
import org.junit.Test

class BaseViewModelTest {
    private class Counter : BaseViewModel<Int, Int>(0) {
        fun increment() {
            setState { this + 1 }
            sendEffect(currentState)
        }
    }

    @Test
    fun statePersistsButOnlyPendingEffectsReachTheNextCollector() {
        val model = Counter()
        val scope = CoroutineScope(Dispatchers.Unconfined)
        val received = mutableListOf<Int>()
        try {
            val first = model.effects.onEach { received.add(it) }.launchIn(scope)
            model.increment()
            first.cancel()
            model.increment()
            assertEquals(2, model.uiState.value)
            assertEquals(listOf(1), received)
            model.effects.onEach { received.add(it) }.launchIn(scope)
            assertEquals(listOf(1, 2), received)
        } finally {
            scope.cancel()
        }
    }
}
