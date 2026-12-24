package com.ibfix.mikatav.glasses

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.location.ActivityRecognition
import com.google.android.gms.location.ActivityTransition
import com.google.android.gms.location.ActivityTransitionRequest
import com.google.android.gms.location.ActivityTransitionResult
import com.google.android.gms.location.DetectedActivity
import com.ibfix.mikatav.BuildConfig
import com.ibfix.mikatav.MainActivity
import com.ibfix.mikatav.R
import com.ibfix.mikatav.core.DriveReminder
import com.ibfix.mikatav.core.ReminderGate
import com.ibfix.mikatav.data.Store
import com.ibfix.mikatav.speech.Speaker

/**
 * "ישראל, שים משקפיים" when a car drive starts. Detection is Play services' Activity Recognition
 * Transition API (IN_VEHICLE ENTER) only: no location, GPS or Bluetooth. Speech goes through the
 * same [Speaker] the notification listener uses.
 */
object Glasses {
    private const val TAG = "MiKatav"
    const val ACTION_TRANSITION = BuildConfig.APPLICATION_ID + ".DRIVE_TRANSITION"
    private const val REQUEST_CODE = 4317
    private const val CHANNEL = "glasses"
    private const val NOTIFICATION_ID = 4317

    private val gate by lazy { ReminderGate(Store.lastReminder) }

    /** Permissions the reminder needs right now (empty = all granted). */
    fun missingPermissions(ctx: Context): List<String> = buildList {
        if (Build.VERSION.SDK_INT >= 29 && !granted(ctx, Manifest.permission.ACTIVITY_RECOGNITION)) add(Manifest.permission.ACTIVITY_RECOGNITION)
        if (Build.VERSION.SDK_INT >= 33 && !granted(ctx, Manifest.permission.POST_NOTIFICATIONS)) add(Manifest.permission.POST_NOTIFICATIONS)
    }

    fun canDetect(ctx: Context) = Build.VERSION.SDK_INT < 29 || granted(ctx, Manifest.permission.ACTIVITY_RECOGNITION)

    private fun granted(ctx: Context, p: String) = ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED

    /**
     * The one registration. Always the same explicit PendingIntent (same receiver, action and
     * request code), and Play services identifies a transition request by its PendingIntent, so
     * calling this again replaces the previous request instead of adding a second one.
     */
    private fun pendingIntent(ctx: Context): PendingIntent = PendingIntent.getBroadcast(
        ctx.applicationContext, REQUEST_CODE,
        Intent(ctx.applicationContext, DriveReceiver::class.java).setAction(ACTION_TRANSITION),
        // Mutable: Play services adds the ActivityTransitionResult extras to it.
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
    )

    /** Registers or unregisters to match the switch and the permission. Safe to call any number of times. */
    fun sync(ctx: Context, why: String) {
        val app = ctx.applicationContext
        if (!Store.glasses.value || !canDetect(app)) { unregister(app, why); return }
        val request = ActivityTransitionRequest(
            listOf(
                ActivityTransition.Builder()
                    .setActivityType(DetectedActivity.IN_VEHICLE)
                    .setActivityTransition(ActivityTransition.ACTIVITY_TRANSITION_ENTER)
                    .build(),
            ),
        )
        try {
            ActivityRecognition.getClient(app).requestActivityTransitionUpdates(request, pendingIntent(app))
                .addOnSuccessListener { if (BuildConfig.DEBUG) Log.i(TAG, "GLASSES registered ($why)") }
                .addOnFailureListener { Log.w(TAG, "GLASSES register failed ($why): $it") }
        } catch (e: SecurityException) {
            Log.w(TAG, "GLASSES register denied ($why): $e")
        }
    }

    private fun unregister(app: Context, why: String) {
        try {
            ActivityRecognition.getClient(app).removeActivityTransitionUpdates(pendingIntent(app))
                .addOnSuccessListener { if (BuildConfig.DEBUG) Log.i(TAG, "GLASSES unregistered ($why)") }
        } catch (_: SecurityException) { }
    }

    fun setEnabled(ctx: Context, on: Boolean) {
        Store.setGlasses(on)
        sync(ctx, if (on) "switch on" else "switch off")
    }

    /** Called by [DriveReceiver] with the transition intent from Play services. */
    fun onTransitionIntent(ctx: Context, intent: Intent) {
        if (!ActivityTransitionResult.hasResult(intent)) return
        val result = ActivityTransitionResult.extractResult(intent) ?: return
        val nowNanos = SystemClock.elapsedRealtimeNanos()
        val events = result.transitionEvents.map {
            DriveReminder.Event(
                activity = if (it.activityType == DetectedActivity.IN_VEHICLE) DriveReminder.IN_VEHICLE else -1,
                transition = if (it.transitionType == ActivityTransition.ACTIVITY_TRANSITION_ENTER) DriveReminder.ENTER else -1,
                ageMs = (nowNanos - it.elapsedRealTimeNanos) / 1_000_000,
            )
        }
        val age = DriveReminder.driveStartAge(events) ?: return
        onDriveStart(ctx, System.currentTimeMillis() - age, fresh = age <= DriveReminder.MAX_EVENT_AGE_MS)
    }

    /** A drive start at [at]. Reminds at most once per 30 minutes; the gate keeps the time on disk. */
    fun onDriveStart(ctx: Context, at: Long, fresh: Boolean = true) {
        Store.setLastDrive(at)
        if (!Store.glasses.value || !fresh) {
            if (BuildConfig.DEBUG) Log.i(TAG, "GLASSES drive, no reminder (on=${Store.glasses.value} fresh=$fresh)")
            return
        }
        if (!gate.tryAcquire(System.currentTimeMillis())) {
            if (BuildConfig.DEBUG) Log.i(TAG, "GLASSES drive, within 30 minutes of the last reminder")
            return
        }
        remind(ctx, test = false)
    }

    /** "נסה עכשיו": right away, no 30-minute limit, and it does not count as a drive's reminder. */
    fun tryNow(ctx: Context) = remind(ctx, test = true)

    private fun remind(ctx: Context, test: Boolean) {
        val app = ctx.applicationContext
        notify(app)
        // Spoken by the running listener's Speaker; it queues behind anything being read now.
        // Without the service there is still the notification.
        val block = when {
            test -> null
            !Store.serviceConnected.value -> "service not connected"
            else -> Speaker.blockReason(ignoreMaster = true)
        }
        if (block != null) {
            if (BuildConfig.DEBUG) Log.i(TAG, "SKIP ($block) ${DriveReminder.TEXT}")
            return
        }
        Speaker.speak(DriveReminder.TEXT)
    }

    private fun notify(app: Context) {
        val nm = app.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "תזכורת משקפיים", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "בתחילת נסיעה ברכב"
                    // The reminder is spoken; a notification sound would talk over it.
                    setSound(null, null)
                },
            )
        }
        if (!NotificationManagerCompat.from(app).areNotificationsEnabled()) {
            if (BuildConfig.DEBUG) Log.i(TAG, "GLASSES notifications not allowed")
            return
        }
        val open = PendingIntent.getActivity(
            app, 0, Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(app, CHANNEL)
            .setSmallIcon(R.drawable.ic_glasses)
            .setContentTitle(DriveReminder.TEXT)
            .setContentText("תזכורת משקפיים")
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setColor(0xFF9A8CFF.toInt())
            .setContentIntent(open)
            .setAutoCancel(true)
            .setTimeoutAfter(DriveReminder.COOLDOWN_MS)
            .build()
        try { NotificationManagerCompat.from(app).notify(NOTIFICATION_ID, n) } catch (_: SecurityException) { }
    }
}
