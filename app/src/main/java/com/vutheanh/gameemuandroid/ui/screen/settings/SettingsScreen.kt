package com.vutheanh.gameemuandroid.ui.screen.settings

import android.os.Build
import android.widget.Toast
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vutheanh.gameemuandroid.R
import com.vutheanh.gameemuandroid.domain.RestoreResult
import com.vutheanh.gameemuandroid.ui.components.AppButton
import com.vutheanh.gameemuandroid.ui.components.AppButtonStyle
import com.vutheanh.gameemuandroid.ui.components.CollectMessages
import com.vutheanh.gameemuandroid.ui.components.GameRow
import com.vutheanh.gameemuandroid.ui.components.GroupPanel
import com.vutheanh.gameemuandroid.ui.components.PlayOnTvRow
import com.vutheanh.gameemuandroid.ui.components.RoundAction
import com.vutheanh.gameemuandroid.ui.components.gameBackdrop
import com.vutheanh.gameemuandroid.ui.components.profileAvatar
import com.vutheanh.gameemuandroid.ui.theme.GamePalette
import com.vutheanh.gameemuandroid.ui.theme.GameShapes
import com.vutheanh.gameemuandroid.utils.UrlHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsScreen(viewModel: SettingsViewModel, privacyOptions: @Composable () -> Unit, back: () -> Unit) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val buttonModifier = Modifier.fillMaxWidth()

    val prefs = uiState.preferences
    var panel by rememberSaveable { mutableStateOf<SettingsPanel?>(null) }
    val close = { panel = null }
    CollectMessages(viewModel.effects, Toast.LENGTH_LONG)
    panel?.let { current ->
        ModalBottomSheet(onDismissRequest = close, containerColor = GamePalette.sheet, shape = GameShapes.sheet,
            contentColor = MaterialTheme.colorScheme.onSurface,
            sheetState = rememberBottomSheetState(
                initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
            )) {
            Column(Modifier.align(Alignment.CenterHorizontally).widthIn(max = 600.dp).fillMaxWidth()
                .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(current.title), Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                    RoundAction(R.drawable.ic_close, stringResource(R.string.back), onClick = close)
                }
                when (current) {
                    SettingsPanel.Profile -> EditProfile(prefs) { name, avatar ->
                        viewModel.edit { it.copy(name = name, avatar = avatar) }
                        close()
                    }
                    SettingsPanel.Touch, SettingsPanel.Pad -> {
                        val touch = current == SettingsPanel.Touch
                        PlayerPicker(if (touch) prefs.touchPlayer else prefs.padPlayer) { player ->
                            viewModel.edit { if (touch) it.copy(touchPlayer = player) else it.copy(padPlayer = player) }
                            close()
                        }
                    }
                    SettingsPanel.Privacy, SettingsPanel.Terms -> {
                        Text(stringResource(R.string.draft_notice), color = MaterialTheme.colorScheme.primary)
                        Text(stringResource(if (current == SettingsPanel.Privacy) R.string.privacy_body else R.string.terms_body))
                        Text(SUPPORT_EMAIL, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
    Scaffold(
        modifier = Modifier.gameBackdrop(),
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        topBar = {
            Box(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center) {
                RoundAction(R.drawable.ic_back, stringResource(R.string.back), Modifier.align(Alignment.CenterStart), back)
                Text(stringResource(R.string.tab_settings), style = MaterialTheme.typography.titleLarge)
            }
        }
    ) { insets ->
        Box(
            modifier = Modifier.fillMaxSize().padding(insets).verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(onClick = { panel = SettingsPanel.Profile }, shape = GameShapes.panel,
                    color = GamePalette.glass, contentColor = MaterialTheme.colorScheme.onSurface,
                    border = BorderStroke(.75.dp, GamePalette.edge)) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Image(painterResource(profileAvatar(prefs.avatar)), null, Modifier.size(60.dp))
                        Column(Modifier.weight(1f)) {
                            Text(prefs.name, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.titleLarge)
                            Text(stringResource(R.string.profile_edit), color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.labelLarge)
                        }
                        Icon(painterResource(R.drawable.img_gem_profileedit), null, Modifier.size(24.dp))
                    }
                }
                if (uiState.enabled) {
                    if (uiState.premium) Text(stringResource(R.string.pay_active))
                    if (uiState.busy) {
                        CircularProgressIndicator()
                    } else {
                        if (!uiState.premium) {
                            PremiumBanner(viewModel::upgrade)
                        }
                        AppButton(
                            stringResource(R.string.pay_restore), viewModel::restore,
                            buttonModifier, style = AppButtonStyle.Secondary
                        )
                        uiState.restore?.let {
                            Text(stringResource(when (it) {
                                RestoreResult.Restored -> R.string.pay_restored
                                RestoreResult.NothingOwned -> R.string.pay_none
                                RestoreResult.Unavailable -> R.string.pay_error
                            }))
                        }
                    }
                }
                GameControls(prefs, viewModel::edit) { panel = it }
                GroupPanel { PlayOnTvRow(last = true) }
                Section(R.string.support_heading) {
                    val subject = stringResource(R.string.app_name)
                    val noEmail = stringResource(R.string.no_email, SUPPORT_EMAIL)
                    GameRow(R.drawable.img_gem_contact, stringResource(R.string.contact_support)) {
                        if (!UrlHelper.sendEmail(context, SUPPORT_EMAIL, subject)) {
                            Toast.makeText(context, noEmail, Toast.LENGTH_LONG).show()
                        }
                    }
                    GameRow(R.drawable.img_gem_privacy, stringResource(R.string.privacy_heading)) { panel = SettingsPanel.Privacy }
                    GameRow(R.drawable.img_gem_terms, stringResource(R.string.terms_heading), last = true) { panel = SettingsPanel.Terms }
                }
                Text(stringResource(R.string.system_settings), style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary)
                privacyOptions()
                // Ngôn ngữ riêng của app do hệ thống quản lý (Android 13+), đọc từ locale config sinh tự động.
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    AppButton(
                        text = stringResource(R.string.app_language),
                        onClick = { UrlHelper.openAppLanguageSettings(context) },
                        modifier = buttonModifier,
                        icon = R.drawable.ic_language,
                        style = AppButtonStyle.Secondary
                    )
                }
                AppButton(
                    text = stringResource(R.string.open_app_settings),
                    onClick = {
                        if (!UrlHelper.openAppSettings(context)) {
                            Toast.makeText(context, R.string.app_settings_unavailable, Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = buttonModifier,
                    icon = R.drawable.ic_settings,
                    style = AppButtonStyle.Outline
                )
                Text(
                    stringResource(R.string.app_version, uiState.appVersion),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 16.dp)
                )
            }
        }
    }
}

private const val SUPPORT_EMAIL = "feedback.vietnamtourism@gmail.com"
