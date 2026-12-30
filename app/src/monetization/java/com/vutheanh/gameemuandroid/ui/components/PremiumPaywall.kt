package com.vutheanh.gameemuandroid.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vutheanh.gameemuandroid.BuildConfig
import com.vutheanh.gameemuandroid.R
import com.vutheanh.gameemuandroid.domain.PaywallSession
import com.vutheanh.gameemuandroid.domain.ProductChoice
import com.vutheanh.gameemuandroid.domain.PurchaseLabel
import com.vutheanh.gameemuandroid.ui.theme.GamePalette
import com.vutheanh.gameemuandroid.ui.theme.GameShapes
import com.vutheanh.gameemuandroid.ui.theme.PremiumStyle
import kotlinx.coroutines.launch

internal enum class PremiumLayout { IAP01, IAP02 }

private enum class LegalPage(val title: Int, val body: Int) {
    Terms(R.string.terms_heading, R.string.terms_body),
    Privacy(R.string.privacy_heading, R.string.privacy_body)
}

@Composable
internal fun PremiumPaywall(layout: PremiumLayout, session: PaywallSession) {
    val busy by session.busy.collectAsStateWithLifecycle()
    val pending by session.pending.collectAsStateWithLifecycle()
    val error by session.error.collectAsStateWithLifecycle()
    val canClose by session.canClose.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var products by remember(session) { mutableStateOf<List<ProductChoice>?>(null) }
    var selected by rememberSaveable(session) { mutableStateOf(session.selectedId) }
    var expanded by rememberSaveable(session) { mutableStateOf(false) }
    var attempt by remember(session) { mutableIntStateOf(0) }
    var restored by remember(session) { mutableStateOf(false) }
    var legal by rememberSaveable(session) { mutableStateOf<LegalPage?>(null) }
    LaunchedEffect(session, attempt) {
        products = null
        val available = session.products()
        if (available.none { it.id == selected }) selected = available.firstOrNull()?.id
        products = available
    }
    val plans = products.orEmpty()
    val current = plans.firstOrNull { it.id == selected }
    val enabled = !busy && !pending
    val first = layout == PremiumLayout.IAP01
    val select: (String) -> Unit = { selected = it }
    val offers: @Composable () -> Unit = {
        when {
            products == null -> CircularProgressIndicator()
            current == null -> TextButton({ attempt++ }, enabled = enabled) { Text(stringResource(R.string.pay_retry)) }
            first -> Iap01Plans(plans, current, enabled, select)
            else -> Iap02Plans(plans, current, enabled, expanded, { expanded = !expanded }, select)
        }
        if (current?.recurring == true) {
            Text(stringResource(if (BuildConfig.DEBUG) R.string.iap_sandbox_renewal else R.string.iap_renewal),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center)
        }
        when {
            pending -> Text(stringResource(R.string.pay_pending), textAlign = TextAlign.Center)
            error != null -> Text(stringResource(R.string.pay_error), color = MaterialTheme.colorScheme.error)
            restored -> Text(stringResource(R.string.pay_none), textAlign = TextAlign.Center)
        }
    }
    val footer: @Composable () -> Unit = {
        val trial = current?.trialDays != null
        PurchaseButton(if (trial) session.trialButton else session.button, session.buttonColors,
            trial, enabled && current != null, busy) {
            if (current != null && !session.busy.value && !session.pending.value) {
                restored = false
                scope.launch { session.purchase(current.id) }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            LegalAction(R.string.iap_terms, !busy) { legal = LegalPage.Terms }
            LegalAction(R.string.iap_restore, !busy) {
                scope.launch {
                    session.restore()
                    restored = true
                }
            }
            LegalAction(R.string.iap_privacy, !busy) { legal = LegalPage.Privacy }
        }
    }

    Surface(Modifier.fillMaxSize(), color = PremiumStyle.background, contentColor = MaterialTheme.colorScheme.onSurface) {
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
            val wide = maxWidth >= 640.dp && maxWidth > maxHeight
            val short = maxHeight < 480.dp
            val gap = if (maxHeight < 740.dp) 10.dp else 16.dp
            val hero = if (wide) Modifier.fillMaxHeight().fillMaxWidth(.48f) else Modifier.fillMaxSize()
            PremiumBackdrop(first, legal == null, wide, hero)
            val overview: @Composable () -> Unit = {
                PremiumOverview(first, session, expanded && !wide)
            }
            if (wide) {
                Box(hero.padding(horizontal = 14.dp).padding(top = 58.dp, bottom = 12.dp), contentAlignment = Alignment.BottomCenter) {
                    Column(Modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                        overview()
                    }
                }
            }
            Box(Modifier.align(if (wide) Alignment.CenterEnd else Alignment.Center)
                .fillMaxWidth(if (wide) .52f else 1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                Column(Modifier.widthIn(max = 430.dp).fillMaxSize().padding(horizontal = 20.dp)
                    .padding(top = if (wide) 12.dp else 56.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = gap),
                        verticalArrangement = Arrangement.spacedBy(gap, if (wide) Alignment.CenterVertically else Alignment.Bottom),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        if (!wide) overview()
                        offers()
                        if (short) footer()
                    }
                    if (!short) footer()
                }
            }
            Row(Modifier.align(Alignment.TopStart).padding(start = 16.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (canClose) {
                    IconButton({ if (session.canClose.value && !session.busy.value) session.close() },
                        enabled = !busy, modifier = Modifier.background(Color.Black.copy(.36f), GameShapes.pill)) {
                        Image(painterResource(R.drawable.img_iap_close), stringResource(R.string.pay_close), Modifier.size(18.dp))
                    }
                } else Spacer(Modifier.size(48.dp))
                if (BuildConfig.DEBUG) Text(stringResource(R.string.pay_test),
                    Modifier.background(Color.Black.copy(.6f), GameShapes.pill).padding(horizontal = 10.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelSmall)
            }
        }
    }
    legal?.let { page ->
        AlertDialog(onDismissRequest = { legal = null },
            title = { Text(stringResource(page.title)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.draft_notice), color = MaterialTheme.colorScheme.primary)
                    Text(stringResource(page.body))
                }
            },
            confirmButton = { TextButton({ legal = null }) { Text(stringResource(R.string.pay_close)) } })
    }
}

@Composable
private fun PremiumBackdrop(first: Boolean, visible: Boolean, wide: Boolean, modifier: Modifier) {
    BoxWithConstraints(modifier.clipToBounds(), contentAlignment = Alignment.TopCenter) {
        // iOS artwork is 952 x 670. Keep TextureView at the source aspect and crop at the sides.
        val height = maxOf(maxHeight * .86f, maxWidth * (670f / 952))
        IntroVideo(if (first) R.raw.iap_01 else R.raw.iap_02,
            if (first) R.drawable.img_iap_01 else R.drawable.img_iap_02, visible,
            Modifier.requiredSize(height * (952f / 670), height))
        // Leave the title readable when a short display or large text pushes it over the artwork.
        val compact = maxHeight.value / LocalDensity.current.fontScale < 760f
        val fade = when {
            wide -> .34f
            compact -> .20f
            else -> .36f
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
            0f to Color.Transparent, fade * .4f to Color.Transparent,
            fade to PremiumStyle.background.copy(.75f), fade + .2f to PremiumStyle.background)))
    }
}

@Composable
private fun PremiumOverview(first: Boolean, session: PaywallSession, expanded: Boolean) {
    val title = session.title?.takeIf(String::isNotBlank)
        ?: stringResource(if (first) R.string.iap_title_one else R.string.iap_title_two)
    val accent = listOf(if (first) "PREMIUM" else "FEATURES", "PREMIUM")
        .firstOrNull { title.contains(it, ignoreCase = true) }
    val highlight = MaterialTheme.colorScheme.primary
    Text(buildAnnotatedString {
        append(title)
        if (accent != null) {
            val index = title.indexOf(accent, ignoreCase = true)
            addStyle(SpanStyle(color = highlight), index, index + accent.length)
        }
    }, style = PremiumStyle.title(title), textAlign = TextAlign.Center)
    AnimatedVisibility(!expanded) {
        val icons = if (first) listOf(R.drawable.img_iap_gameplay, R.drawable.img_iap_speed, R.drawable.img_iap_save)
            else listOf(R.drawable.img_iap_gameplay, R.drawable.img_iap_speed, R.drawable.img_iap_skin, R.drawable.img_iap_noads)
        val defaults = if (first) listOf(R.string.iap_gameplay, R.string.iap_speed, R.string.iap_save)
            else listOf(R.string.iap_gameplay, R.string.iap_speed, R.string.iap_skins, R.string.iap_noads)
        val benefits = session.benefits.filter(String::isNotBlank).ifEmpty { defaults.map { stringResource(it) } }
        Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            benefits.forEachIndexed { index, benefit ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Image(painterResource(icons.getOrElse(index) { icons.first() }), null, Modifier.size(22.dp))
                    Text(benefit, color = MaterialTheme.colorScheme.onSurface.copy(.86f), style = PremiumStyle.benefit(benefit))
                }
            }
        }
    }
}

@Composable
private fun PurchaseButton(label: PurchaseLabel?, colors: List<String>, trial: Boolean,
                                       enabled: Boolean, busy: Boolean, onClick: () -> Unit) {
    val caption = label?.text?.takeIf(String::isNotBlank)
        ?: stringResource(if (trial) R.string.iap_trial_cta else R.string.iap_continue)
    val stops = colors.mapNotNull(PremiumStyle::color).ifEmpty { listOf(GamePalette.amber) }
    val ink = PremiumStyle.color(label?.color) ?: GamePalette.ink
    val phase = rememberInfiniteTransition(label = "purchase").animateFloat(
        0f, 1f, infiniteRepeatable(tween(3200, easing = LinearEasing)), label = "shine")
    Box(Modifier.fillMaxWidth().heightIn(min = 56.dp).graphicsLayer {
        val grow = if (enabled) .012f * kotlin.math.sin(phase.value * 2f * Math.PI).toFloat() else 0f
        scaleX = 1f + grow
        scaleY = scaleX
        alpha = if (enabled || busy) 1f else .55f
    }.clip(GameShapes.pill).drawWithCache {
        val base = Brush.horizontalGradient(if (stops.size == 1) stops + stops else stops)
        val light = Brush.radialGradient(listOf(PremiumStyle.shine.copy(.76f), Color.Transparent),
            Offset(size.width / 2, size.height * 1.52f), 110.dp.toPx())
        onDrawBehind {
            drawRect(base)
            if (stops.first() == GamePalette.amber) drawRect(light)
            if (enabled) {
                val x = (phase.value * 2.8f - .4f) * size.width
                drawRect(Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(.3f), Color.Transparent),
                    Offset(x, 0f), Offset(x + 58.dp.toPx(), size.height * .6f)))
            }
        }
    }.clickable(enabled, role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center) {
        if (busy) CircularProgressIndicator(Modifier.size(24.dp), color = ink, strokeWidth = 2.dp)
        else Text(caption, color = ink, textAlign = TextAlign.Center,
            style = PremiumStyle.label(caption, label?.fontSize?.coerceIn(18, 32) ?: 28))
    }
}

@Composable
private fun RowScope.LegalAction(title: Int, enabled: Boolean, onClick: () -> Unit) {
    Text(stringResource(title), Modifier.weight(1f).heightIn(min = 48.dp)
        .clickable(enabled, role = Role.Button, onClick = onClick).padding(vertical = 14.dp, horizontal = 2.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant, textDecoration = TextDecoration.Underline,
        textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall)
}
