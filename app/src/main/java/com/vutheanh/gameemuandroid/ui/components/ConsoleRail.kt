package com.vutheanh.gameemuandroid.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vutheanh.gameemuandroid.R
import com.vutheanh.gameemuandroid.domain.model.skinLabel
import com.vutheanh.gameemuandroid.core.model.Console
import com.vutheanh.gameemuandroid.ui.theme.GamePalette
import com.vutheanh.gameemuandroid.ui.theme.GameShapes
import com.vutheanh.gameemuandroid.ui.theme.GameType
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
internal fun ConsoleRail(systems: List<Console?>, selected: Console?, select: (Console?) -> Unit) {
    val initial = systems.indexOf(selected).coerceAtLeast(0)
    val step = 52.dp
    val stepPx = with(LocalDensity.current) { step.roundToPx() }
    val list = rememberLazyListState(initialFirstVisibleItemIndex = initial)
    val position = remember(list, stepPx) {
        derivedStateOf { list.firstVisibleItemIndex + list.firstVisibleItemScrollOffset.toFloat() / stepPx }
    }
    val nearest by remember(position, systems.size) {
        derivedStateOf { position.value.roundToInt().coerceIn(systems.indices) }
    }
    val scope = rememberCoroutineScope()
    val onSelect by rememberUpdatedState(select)

    // Restore by console identity when the favorite changes or the filter is cleared.
    // Only publish a settled row, so a fast swipe does not reload every intermediate library.
    LaunchedEffect(systems, selected) {
        if (nearest != initial) list.scrollToItem(initial)
        snapshotFlow { if (list.isScrollInProgress) null else nearest }.collect { index ->
            if (index != null && index != initial) onSelect(systems[index])
        }
    }

    BoxWithConstraints(Modifier.width(98.dp).heightIn(max = step * 7)) {
        val margin = ((maxHeight - step) / 2).coerceAtLeast(0.dp)
        LazyColumn(
            state = list,
            flingBehavior = rememberSnapFlingBehavior(list),
            contentPadding = PaddingValues(vertical = margin),
            modifier = Modifier.fillMaxSize().selectableGroup()
        ) {
            items(systems.size) { index ->
                val system = systems[index]
                val current = nearest == index
                val label = system?.skinLabel() ?: stringResource(R.string.all_systems)
                val colors = MaterialTheme.colorScheme
                // Keep full-size touch targets. Bend only the painted row toward the outer edge.
                Box(Modifier.fillMaxWidth().height(step).clip(GameShapes.pill)
                    .selectable(current, role = Role.RadioButton) {
                        scope.launch { list.animateScrollToItem(index) }
                    }, contentAlignment = Alignment.Center) {
                    Row(
                        Modifier.fillMaxWidth().height(46.dp).graphicsLayer {
                            val distance = abs(position.value - index).coerceAtMost(3f)
                            val scale = 1f - distance * .12f
                            scaleX = scale
                            scaleY = scale
                            translationX = size.width * .58f * (1f - scale)
                            alpha = 1f - distance.coerceAtMost(2f) * .19f
                        }.then(if (current) Modifier.background(GamePalette.glass, GameShapes.pill)
                            .border(.75.dp, GamePalette.edge, GameShapes.pill) else Modifier)
                            .padding(horizontal = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ConsoleFilterImage(system, current, Modifier.size(26.dp))
                        Text(label, Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = if (system != null) GameType.console else MaterialTheme.typography.labelLarge,
                            color = if (current) colors.primary else colors.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
