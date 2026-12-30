package com.vutheanh.gameemuandroid.ui.components

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.vutheanh.gameemuandroid.ui.common.UiMessage
import kotlinx.coroutines.flow.Flow

/** Collects one-shot effects only while the screen is at least STARTED. */
@Composable
internal fun <E> CollectEffects(effects: Flow<E>, onEffect: suspend (E) -> Unit) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnEffect by rememberUpdatedState(onEffect)
    LaunchedEffect(effects, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            effects.collect { currentOnEffect(it) }
        }
    }
}

@Composable
internal fun CollectMessages(effects: Flow<UiMessage>, duration: Int = Toast.LENGTH_SHORT) {
    val context = LocalContext.current
    CollectEffects(effects) { Toast.makeText(context, it.messageRes, duration).show() }
}
