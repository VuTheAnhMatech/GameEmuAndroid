package com.vutheanh.gameemuandroid.ui

import android.content.Intent
import android.net.Uri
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.IntentCompat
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

    private var pending by mutableStateOf<List<String>>(emptyList())

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val sources = intent.importSources()
        if (sources.isNotEmpty()) {
            pending = (pending + sources).distinct()
            Toast.makeText(this, R.string.import_in_library, Toast.LENGTH_SHORT).show()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putStringArrayList("incoming", ArrayList(pending))
        super.onSaveInstanceState(outState)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pending = savedInstanceState?.getStringArrayList("incoming") ?: intent.importSources()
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
                    AppNavigation(pending, { pending = emptyList() }) { presenter.PrivacyOptions() }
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

// Keep the content grant on the receiving Activity. Never accept external filesystem paths.
internal fun Intent.importSources(): List<String> {
    if (action !in setOf(Intent.ACTION_VIEW, Intent.ACTION_SEND, Intent.ACTION_SEND_MULTIPLE)) return emptyList()
    return try {
        val sources = buildList {
            if (action == Intent.ACTION_VIEW) add(data)
            if (action == Intent.ACTION_SEND) add(IntentCompat.getParcelableExtra(this@importSources, Intent.EXTRA_STREAM, Uri::class.java))
            if (action == Intent.ACTION_SEND_MULTIPLE) {
                addAll(IntentCompat.getParcelableArrayListExtra(this@importSources, Intent.EXTRA_STREAM, Uri::class.java).orEmpty())
            }
            clipData?.let { clips -> repeat(clips.itemCount) { add(clips.getItemAt(it).uri) } }
        }
        sources.filterNotNull().filter { it.scheme == "content" && !it.authority.isNullOrBlank() }
            .map { it.toString() }.distinct()
    } catch (_: RuntimeException) {
        emptyList()
    }
}
