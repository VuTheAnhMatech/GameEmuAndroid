package com.vutheanh.gameemuandroid.ui.screen.splash

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vutheanh.gameemuandroid.R

@Composable
internal fun SplashScreen(viewModel: SplashViewModel, onFinished: (Boolean) -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val finish by rememberUpdatedState(onFinished)
    LaunchedEffect(state.isReady) {
        if (state.isReady) finish(state.showIntro)
    }
    SplashContent()
}

@Composable
internal fun SplashContent() {
    Scaffold { padding ->
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Image(painterResource(R.drawable.img_splash_background), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Column(Modifier.padding(padding).widthIn(max = 460.dp).fillMaxWidth(.75f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(22.dp, Alignment.CenterVertically)) {
                Image(painterResource(R.drawable.img_splash_controller), null,
                    Modifier.fillMaxWidth(.8f).heightIn(max = 200.dp).aspectRatio(1.55f))
                Image(painterResource(R.drawable.img_splash_wordmark), stringResource(R.string.app_name),
                    Modifier.fillMaxWidth().aspectRatio(10f))
                LinearProgressIndicator(Modifier.fillMaxWidth(.55f))
            }
        }
    }
}
