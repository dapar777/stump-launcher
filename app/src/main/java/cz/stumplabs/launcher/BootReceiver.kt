package cz.stumplabs.launcher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Po zapnutí telefonu nebo aktualizaci aplikace znovu spustí hlídání zamknuté obrazovky. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        LockService.ensure(context)
    }
}
