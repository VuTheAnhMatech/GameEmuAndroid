package com.vutheanh.gameemuandroid.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vutheanh.gameemuandroid.R
import com.vutheanh.gameemuandroid.domain.ProductChoice
import com.vutheanh.gameemuandroid.ui.theme.GamePalette
import com.vutheanh.gameemuandroid.ui.theme.PremiumStyle

@Composable
internal fun Iap01Plans(products: List<ProductChoice>, current: ProductChoice, enabled: Boolean,
                        select: (String) -> Unit) {
    val trial = current.trialDays != null
    val alternative = products.firstOrNull { (it.trialDays != null) != trial }
    val shape = MaterialTheme.shapes.medium
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (trial || alternative != null) {
            val label = stringResource(if (trial) R.string.iap_trial_enabled else R.string.iap_trial)
            Row(Modifier.fillMaxWidth().clip(shape).background(GamePalette.glass).border(1.dp, GamePalette.divider, shape)
                .toggleable(trial, enabled = enabled && alternative != null, role = Role.Switch) {
                    alternative?.let { select(it.id) }
                }.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(label, Modifier.weight(1f), style = PremiumStyle.label(label))
                Switch(checked = trial, onCheckedChange = null, enabled = enabled && alternative != null)
            }
        }
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            products.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    pair.forEach { product ->
                        PlanCard(product, current.id == product.id, enabled, Modifier.weight(1f).fillMaxHeight(), select) {
                            Column(Modifier.fillMaxWidth().heightIn(min = 110.dp).padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)) {
                                PlanText(product, TextAlign.Center)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun Iap02Plans(products: List<ProductChoice>, current: ProductChoice, enabled: Boolean,
                        expanded: Boolean, toggle: () -> Unit, select: (String) -> Unit) {
    Column(Modifier.selectableGroup()) {
        products.forEach { product ->
            val selected = product.id == current.id
            AnimatedVisibility(expanded || selected) {
                PlanCard(product, selected, enabled, Modifier.fillMaxWidth().padding(vertical = 5.dp), select) {
                    Row(Modifier.fillMaxWidth().heightIn(min = if (expanded) 72.dp else 92.dp)
                        .padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            PlanText(product, TextAlign.Start)
                        }
                        if (expanded) RadioButton(selected, onClick = null, enabled = enabled)
                    }
                }
            }
        }
    }
    if (products.size > 1) {
        val angle by animateFloatAsState(if (expanded) -90f else 90f, label = "plans")
        TextButton(toggle, Modifier.fillMaxWidth(), enabled = enabled) {
            Text(stringResource(if (expanded) R.string.iap_less else R.string.iap_all),
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
            Image(painterResource(R.drawable.img_iap_expand), null, Modifier.padding(start = 8.dp).size(13.dp).rotate(angle))
        }
    }
}

@Composable
private fun PlanText(product: ProductChoice, align: TextAlign) {
    Text(product.title, style = PremiumStyle.label(product.title, 26), textAlign = align)
    val price = product.trialDays?.let { days ->
        pluralStringResource(R.plurals.iap_trial_days, days, days, product.price)
    } ?: product.price
    Text(price, style = MaterialTheme.typography.bodyMedium, textAlign = align,
        color = if (product.trialDays != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun PlanCard(product: ProductChoice, selected: Boolean, enabled: Boolean, modifier: Modifier,
                     select: (String) -> Unit, content: @Composable () -> Unit) {
    val shape = MaterialTheme.shapes.large
    val edge by animateColorAsState(if (selected) PremiumStyle.highlight else GamePalette.edge, label = "plan")
    Box(modifier.clip(shape).background(if (selected) PremiumStyle.planTint else GamePalette.glass)
        .drawWithCache {
            val light = Brush.radialGradient(listOf(PremiumStyle.highlight.copy(.29f), Color.Transparent),
                center = Offset(size.width / 2, -14.dp.toPx()), radius = 86.dp.toPx())
            onDrawBehind { if (selected) drawRect(light) }
        }.border(1.dp, edge, shape).selectable(selected, enabled = enabled, role = Role.RadioButton) { select(product.id) },
        contentAlignment = Alignment.Center) { content() }
}
