package com.example.androidapp

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.annotation.RequiresPermission
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class PomodoroService : Service() {

    private val CHANNEL_ID = "pomodoro_channel"
    private val workDuration = 20 * 60 * 1000L
    private val restDuration = 5 * 60 * 1000L

    companion object {
        val remainingTime = MutableStateFlow(0L)
    }

    private val serviceScope = CoroutineScope(Dispatchers.Default + Job())
    private var isRunning = true
    private var isServiceRunning = false

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(1, createNotification("Pomodoro запущен! Пора за работу!", workDuration, isRunning))
    }

    @RequiresPermission(Manifest.permission.POST_NOTIFICATIONS)
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when(intent?.getStringExtra("COMMAND")) {
            "PAUSE" -> isRunning = false
            "START" -> isRunning = true
            "RESET" -> stopTimer()
        }

        if (!isServiceRunning) {
            isServiceRunning = true
            serviceScope.launch {
                while (isServiceRunning) {
                    awaitPhase("Время работы", workDuration)
                    showFinishedNotification("Пора отдохнуть!")
                    awaitPhase("Время отдыха", restDuration)
                    showFinishedNotification("Пора за работу!")
                }
            }
        }

        return START_STICKY
    }

    @RequiresPermission(Manifest.permission.POST_NOTIFICATIONS)
    private suspend fun awaitPhase(title: String, durationMs: Long) {
        var timeLeft = durationMs
        remainingTime.value = timeLeft
        val manager = NotificationManagerCompat.from(this)

        while (timeLeft > 0 && isServiceRunning) {
            delay(1000)
            if (isRunning) {
                timeLeft -= 1000
                remainingTime.value = timeLeft
            }

            val notification = createNotification(title, timeLeft, isRunning)
            manager.notify(1, notification)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    fun stopTimer() {
        remainingTime.value = 0
        isServiceRunning = false
        isRunning = false
        stopSelf()
    }

    private fun createNotification(title: String, timeMillis: Long, isRunning: Boolean): Notification {
        val minutes = (timeMillis / 1000 / 60).toString().padStart(2, '0')
        val seconds = (timeMillis / 1000 % 60).toString().padStart(2, '0')
        val context = this

        val pauseIntent = Intent(context, PomodoroReceiver::class.java).apply {
            action = if (isRunning) "ACTION_PAUSE" else "ACTION_START"
        }
        val pausePendingIntent = PendingIntent.getBroadcast(
            context, 0, pauseIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val resetIntent = Intent(context, PomodoroReceiver::class.java).apply {
            action = "ACTION_RESET"
        }
        val resetPendingIntent = PendingIntent.getBroadcast(
            context, 1, resetIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText("Осталось: $minutes:$seconds")
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .addAction(R.drawable.baseline_pause_24, if (isRunning) "Пауза" else "Старт", pausePendingIntent)
            .addAction(R.drawable.baseline_pause_24, "Сброс", resetPendingIntent)
            .build()
    }

    @RequiresPermission(Manifest.permission.POST_NOTIFICATIONS)
    private fun showFinishedNotification(text: String) {
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Pomodoro")
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        NotificationManagerCompat.from(this).notify(2, notification)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Pomodoro Таймер",
                NotificationManager.IMPORTANCE_HIGH
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
