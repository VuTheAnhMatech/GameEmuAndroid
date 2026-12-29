package com.vutheanh.gameemuandroid

import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.vutheanh.gameemuandroid.core.network.SessionEvent
import com.vutheanh.gameemuandroid.core.network.SessionEvents
import com.vutheanh.gameemuandroid.presentation.navigation.AppNavHost
import com.vutheanh.gameemuandroid.presentation.splash.SplashViewModel
import com.vutheanh.gameemuandroid.presentation.theme.BaseTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

// AppCompatActivity applies the per-app language on Android 12 and lower.
@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    @Inject lateinit var sessionEvents: SessionEvents
    private val splashViewModel: SplashViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        // Must run before super.onCreate. The system splash stays until startup work is done.
        installSplashScreen().setKeepOnScreenCondition { !splashViewModel.uiState.value.isReady }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        observeSession()
        setContent {
            BaseTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AppNavHost()
                }
            }
        }
    }

    private fun observeSession() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                sessionEvents.events.collect { event ->
                    when (event) {
                        // Navigate to the sign-in route here once the product has one.
                        SessionEvent.Expired ->
                            Toast.makeText(this@MainActivity, R.string.session_expired, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }
}
