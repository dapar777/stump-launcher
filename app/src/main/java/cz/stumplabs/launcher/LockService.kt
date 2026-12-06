package cz.stumplabs.launcher

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.provider.Settings

/**
 * Služba na popředí: po rozsvícení displeje (a zamčeném telefonu) ukáže LockActivity.
 * Aktivitu smí spustit z pozadí díky oprávnění „Zobrazení přes jiné aplikace“.
 */
class LockService : Service() {
    companion object {
        private const val CHANNEL = "stump"
        private const val NOTIF_ID = 7

        fun ensure(ctx: Context) {
            val i = Intent(ctx, LockService::class.java)
            if (Prefs.lockEnabled(ctx) && Settings.canDrawOverlays(ctx)) {
                try {
                    ctx.startForegroundService(i)
                } catch (e: Exception) {
                }
            } else {
                ctx.stopService(i)
            }
        }
    }

    private var registered = false

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, intent: Intent) {
            if (intent.action != Intent.ACTION_SCREEN_ON) return
            if (!Prefs.lockEnabled(c)) return
            val km = c.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
            if (!km.isKeyguardLocked) return
            // nepřekrývat zvonící nebo probíhající hovor
            val am = c.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            if (am.mode == AudioManager.MODE_RINGTONE || am.mode == AudioManager.MODE_IN_CALL ||
                am.mode == AudioManager.MODE_IN_COMMUNICATION
            ) return
            val i = Intent(c, LockActivity::class.java)
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            try {
                c.startActivity(i)
            } catch (e: Exception) {
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)!!
        if (nm.getNotificationChannel(CHANNEL) == null) {
            val ch = NotificationChannel(CHANNEL, "Zamknutá obrazovka", NotificationManager.IMPORTANCE_MIN)
            ch.setShowBadge(false)
            nm.createNotificationChannel(ch)
        }
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, SetupActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n: Notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_lock)
            .setContentTitle("Stump Launcher")
            .setContentText("Hlídá velkou zamknutou obrazovku")
            .setContentIntent(open)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, n)
        }
        if (!registered) {
            val f = IntentFilter(Intent.ACTION_SCREEN_ON)
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(screenReceiver, f, Context.RECEIVER_EXPORTED)
            else registerReceiver(screenReceiver, f)
            registered = true
        }
        return START_STICKY
    }

    override fun onDestroy() {
        if (registered) {
            try { unregisterReceiver(screenReceiver) } catch (e: Exception) {}
            registered = false
        }
        super.onDestroy()
    }
}
