package com.nova.assistant.service

import android.Manifest
import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.nova.assistant.NovaApp
import com.nova.assistant.R
import com.nova.assistant.ui.MainActivity
import kotlinx.coroutines.flow.MutableStateFlow

/** Microphone foreground service that keeps the wake-word loop alive, with a persistent, clear notification. */
class ListeningService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) { stopListening(); return START_NOT_STICKY }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            stopSelf(); return START_NOT_STICKY
        }
        createChannel()
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(
            this, 1, Intent(this, ListeningService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_nova)
            .setContentTitle("NOVA — میکروفون فعال است / Microphone active")
            .setContentText("منتظر «سلام نوا» · برای توقف شنود لمس کنید دکمه توقف")
            .setOngoing(true).setContentIntent(open)
            .addAction(0, "توقف شنود / Stop", stop)
            .build()
        if (Build.VERSION.SDK_INT >= 29) startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        else startForeground(NOTIF_ID, n)
        running.value = true
        (application as NovaApp).brain.startWakeLoop()
        return START_STICKY
    }

    private fun stopListening() {
        (application as NovaApp).brain.stopWakeLoop()
        running.value = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        running.value = false
        super.onDestroy()
    }

    private fun createChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "NOVA listening", NotificationManager.IMPORTANCE_LOW))
    }

    companion object {
        const val CHANNEL = "nova_listen"
        const val NOTIF_ID = 42
        const val ACTION_STOP = "com.nova.assistant.STOP"
        val running = MutableStateFlow(false)

        fun start(ctx: Context) = ContextCompat.startForegroundService(ctx, Intent(ctx, ListeningService::class.java))
        fun stop(ctx: Context) { ctx.startService(Intent(ctx, ListeningService::class.java).setAction(ACTION_STOP)) }
    }
}
