package com.vutheanh.gameemuandroid.benchmark

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.vutheanh.gameemuandroid.domain.usecase.GameSettings
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class StartupSetupReceiver : BroadcastReceiver(), KoinComponent {
    private val settings: GameSettings by inject()

    override fun onReceive(context: Context, intent: Intent) {
        if (!intent.hasExtra("home")) return
        val home = intent.getBooleanExtra("home", false)
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                settings.update { it.copy(introComplete = home, guideComplete = home) }
                pending.resultCode = Activity.RESULT_OK
            } catch (_: IOException) {
                pending.resultCode = Activity.RESULT_CANCELED
            } finally {
                pending.finish()
            }
        }
    }
}
