package com.example.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.PDLockScreenApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Restarts the companion lock screen listener after device restart
 * only if the user explicitly enabled Active Mode.
 */
class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        val app = context.applicationContext as? PDLockScreenApplication ?: return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val cfg = app.container.preferencesRepository.configFlow.first()
                if (cfg.activeCompanionEnabled) {
                    LockScreenCompanionService.start(context)
                }
            } catch (_: Exception) {
                // Fail gracefully on restricted boot conditions
            } finally {
                pendingResult.finish()
            }
        }
    }
}
