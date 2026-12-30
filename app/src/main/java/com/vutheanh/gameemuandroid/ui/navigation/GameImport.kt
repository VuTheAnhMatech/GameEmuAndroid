package com.vutheanh.gameemuandroid.ui.navigation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.compose.LifecycleEventEffect
import com.vutheanh.gameemuandroid.R
import com.vutheanh.gameemuandroid.ui.components.ImportPopup

@Composable
internal fun rememberGameImport(
    incoming: List<String>,
    canImport: Boolean,
    guiding: Boolean,
    consumeIncoming: () -> Unit,
    onAppReturn: () -> Unit,
    onImport: (List<String>) -> Unit
): () -> Unit {
    if (incoming.isNotEmpty() && canImport) {
        ImportPopup(pluralStringResource(R.plurals.open_shared, incoming.size, incoming.size),
            consumeIncoming, stringResource(R.string.import_confirm), {
                onImport(incoming)
                consumeIncoming()
            }, stringResource(R.string.cancel_action)) {
            Text(stringResource(R.string.import_sources))
            Text(stringResource(R.string.rom_formats))
        }
    }
    var picking by rememberSaveable { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        picking = false
        if (uris.isNotEmpty()) onImport(uris.map { it.toString() })
    }
    // Process events exclude configuration changes, navigation and short system prompts.
    // Remember eligibility at STOP, before a document result can clear the picker flag.
    val process = ProcessLifecycleOwner.get()
    var returning by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP, lifecycleOwner = process) {
        returning = !picking && !guiding && incoming.isEmpty()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME, lifecycleOwner = process) {
        val eligible = returning && !picking && !guiding && incoming.isEmpty()
        returning = false
        if (eligible) onAppReturn()
    }
    return {
        picking = true
        picker.launch(arrayOf("*/*"))
    }
}
