package com.ibfix.mikatav.glasses

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Receives the Activity Recognition transition PendingIntent (not exported; only our PendingIntent reaches it). */
class DriveReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Glasses.ACTION_TRANSITION) Glasses.onTransitionIntent(context, intent)
    }
}

/** After an app update Play services drops the registration; register again. Needs no permission. */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) Glasses.sync(context, "app updated")
    }
}
