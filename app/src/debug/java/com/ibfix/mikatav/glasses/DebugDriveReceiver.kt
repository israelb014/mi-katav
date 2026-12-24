package com.ibfix.mikatav.glasses

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import com.google.android.gms.common.internal.safeparcel.SafeParcelableSerializer
import com.google.android.gms.location.ActivityTransition
import com.google.android.gms.location.ActivityTransitionEvent
import com.google.android.gms.location.ActivityTransitionResult
import com.google.android.gms.location.DetectedActivity
import com.ibfix.mikatav.data.Store

/**
 * E2E only (debug build). Builds the same intent Play services sends and passes it to the real path:
 *   adb shell am broadcast -n com.ibfix.mikatav/.glasses.DebugDriveReceiver --el ago_ms 0 --ei count 1 --es kind enter
 * kind: enter (IN_VEHICLE ENTER), exit (IN_VEHICLE EXIT), walk (WALKING ENTER), still (STILL ENTER),
 * noresult (the transition action with no result in it),
 * regage (pretend the last registration was ago_ms ago; with --ez fail true, that it failed).
 */
class DebugDriveReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.getStringExtra("kind") == "regage") {
            val t = System.currentTimeMillis() - intent.getLongExtra("ago_ms", 0L)
            Store.regAttempt(t, "TEST")
            Store.regResult(!intent.getBooleanExtra("fail", false), t, "test failure")
            return
        }
        if (intent.getStringExtra("kind") == "noresult") { Glasses.onReceive(context, Intent(Glasses.ACTION_TRANSITION).putExtra("x", 1)); return }
        val ago = intent.getLongExtra("ago_ms", 0L)
        val count = intent.getIntExtra("count", 1)
        val (activity, transition) = when (intent.getStringExtra("kind")) {
            "exit" -> DetectedActivity.IN_VEHICLE to ActivityTransition.ACTIVITY_TRANSITION_EXIT
            "walk" -> DetectedActivity.WALKING to ActivityTransition.ACTIVITY_TRANSITION_ENTER
            "still" -> DetectedActivity.STILL to ActivityTransition.ACTIVITY_TRANSITION_ENTER
            else -> DetectedActivity.IN_VEHICLE to ActivityTransition.ACTIVITY_TRANSITION_ENTER
        }
        val at = SystemClock.elapsedRealtimeNanos() - ago * 1_000_000
        val result = ActivityTransitionResult(List(count) { ActivityTransitionEvent(activity, transition, at) })
        val fake = Intent(Glasses.ACTION_TRANSITION)
        SafeParcelableSerializer.serializeToIntentExtra(result, fake, "com.google.android.location.internal.EXTRA_ACTIVITY_TRANSITION_RESULT")
        Glasses.onReceive(context, fake)
    }
}
