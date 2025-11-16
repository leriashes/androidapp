package com.example.androidapp

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class PomodoroReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val serviceIntent = Intent(context, PomodoroService::class.java)
        when (intent.action) {
            "ACTION_PAUSE" -> {
                serviceIntent.putExtra("COMMAND", "PAUSE")
            }
            "ACTION_START" -> {
                serviceIntent.putExtra("COMMAND", "START")
            }
            "ACTION_RESET" -> {
                serviceIntent.putExtra("COMMAND", "RESET")
            }
        }
        context.startService(serviceIntent)
    }
}
