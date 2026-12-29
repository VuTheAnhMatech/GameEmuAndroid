package com.vutheanh.gameemuandroid.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vutheanh.gameemuandroid.BuildConfig
import com.vutheanh.gameemuandroid.R
import com.vutheanh.gameemuandroid.domain.PaywallSession
import com.vutheanh.gameemuandroid.domain.ProductChoice
import kotlinx.coroutines.launch

@Composable
internal fun PaywallContent(session: PaywallSession) {
    val busy by session.busy.collectAsStateWithLifecycle()
    val unlocked by session.canClose.collectAsStateWithLifecycle()
    val pending by session.pending.collectAsStateWithLifecycle()
    val error by session.error.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var choices by remember(session) { mutableStateOf<List<ProductChoice>?>(null) }
    var selected by remember(session) { mutableStateOf(session.selectedId) }
    var attempt by remember(session) { mutableIntStateOf(0) }
    var restoreAttempted by remember(session) { mutableStateOf(false) }
    LaunchedEffect(session, attempt) {
        if (!session.watchOnly) {
            choices = null
            val catalog = session.products()
            if (catalog.none { it.id == selected }) selected = catalog.firstOrNull()?.id
            choices = catalog
        }
    }

    Surface(
        modifier = Modifier.safeDrawingPadding().widthIn(max = 520.dp).fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TextButton(
                onClick = session::close, enabled = unlocked && !busy,
                modifier = Modifier.align(Alignment.End)
            ) { Text(stringResource(R.string.pay_close)) }
            Text(
                session.title ?: stringResource(if (session.watchOnly) R.string.pay_watch else R.string.pay_upgrade),
                style = MaterialTheme.typography.headlineSmall
            )
            if (BuildConfig.DEBUG) Text(stringResource(R.string.pay_test), color = MaterialTheme.colorScheme.primary)
            session.benefits.forEach { Text(it, style = MaterialTheme.typography.bodyLarge) }
            if (!session.watchOnly) {
                val products = choices
                when {
                    products == null -> CircularProgressIndicator()
                    products.isEmpty() -> TextButton(onClick = { attempt++ }, enabled = !busy) {
                        Text(stringResource(R.string.pay_retry))
                    }
                    else -> {
                        Column(Modifier.selectableGroup()) {
                            products.forEach { item ->
                                val checked = selected == item.id
                                Row(
                                    Modifier.fillMaxWidth().selectable(
                                        checked, enabled = !busy && !pending, role = Role.RadioButton,
                                        onClick = { selected = item.id }
                                    ).padding(vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    RadioButton(selected = checked, onClick = null)
                                    Column {
                                        Text(item.title, style = MaterialTheme.typography.titleMedium)
                                        Text(item.price)
                                    }
                                }
                            }
                        }
                        Button(
                            onClick = {
                                restoreAttempted = false
                                selected?.let { id -> scope.launch { session.purchase(id) } }
                            },
                            enabled = !busy && !pending && products.any { it.id == selected },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(stringResource(R.string.pay_continue)) }
                    }
                }
                TextButton(
                    onClick = {
                        scope.launch {
                            session.restore()
                            restoreAttempted = true
                        }
                    },
                    enabled = !busy
                ) { Text(stringResource(R.string.pay_restore)) }
            }
            if (session.canWatchAd) {
                Button(
                    onClick = { scope.launch { session.watchAd() } },
                    enabled = !busy, modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.pay_watch)) }
            }
            when {
                busy -> CircularProgressIndicator()
                pending -> Text(stringResource(R.string.pay_pending))
                error != null -> Text(stringResource(R.string.pay_error), color = MaterialTheme.colorScheme.error)
                restoreAttempted -> Text(stringResource(R.string.pay_none))
            }
        }
    }
}
