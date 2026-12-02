package com.itetsu.ma.engine

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.itetsu.ma.ma
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val result = goAsync()
        context.ma.jobs.launch {
            try {
                context.ma.markBootPause()
            } finally {
                result.finish()
            }
        }
    }
}
