package com.ibfix.mikatav.glasses

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ibfix.mikatav.core.Detection.Trigger

/**
 * Receives the Activity Recognition transition PendingIntent (not exported; only our PendingIntent
 * reaches it). Every intent is logged, also one that arrives without a result.
 */
class DriveReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = Glasses.onReceive(context, intent)
}

/** After an app update Play services drops the registration; register again. Needs no permission. */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) Glasses.sync(context, Trigger.APP_UPDATE)
    }
}
