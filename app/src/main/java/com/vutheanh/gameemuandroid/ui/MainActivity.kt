package com.vutheanh.gameemuandroid.ui

import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.vutheanh.gameemuandroid.R
import com.vutheanh.gameemuandroid.domain.repository.SessionRepository
import com.vutheanh.gameemuandroid.ui.navigation.AppNavigation
import com.vutheanh.gameemuandroid.ui.navigation.AppPresenter
import com.vutheanh.gameemuandroid.ui.theme.AppTheme
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

private const val TAG = "AppLifecycle"

class MainActivity : ComponentActivity() {
    private val sessions: SessionRepository by inject()
    private val presenter: AppPresenter by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val systemBars = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = systemBars, navigationBarStyle = systemBars)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                sessions.expired.collect {
                    Toast.makeText(this@MainActivity, R.string.session_expired, Toast.LENGTH_LONG).show()
                }
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) { presenter.startAds() }
        }
        setContent {
            AppTheme(dark = true) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    AppNavigation { presenter.PrivacyOptions() }
                    presenter.Host()
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        Log.i(TAG, "Main activity visible")
    }

    override fun onStop() {
        super.onStop()
        Log.i(TAG, "Main activity hidden")
    }
}
