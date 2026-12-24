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
import androidx.core.content.pm.PackageInfoCompat
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.location.ActivityRecognition
import com.google.android.gms.location.ActivityTransition
import com.google.android.gms.location.ActivityTransitionRequest
import com.google.android.gms.location.ActivityTransitionResult
import com.google.android.gms.location.DetectedActivity
import com.ibfix.mikatav.BuildConfig
import com.ibfix.mikatav.MainActivity
import com.ibfix.mikatav.R
import com.ibfix.mikatav.core.Detection
import com.ibfix.mikatav.core.Detection.Trigger
import com.ibfix.mikatav.core.DriveReminder
import com.ibfix.mikatav.core.ReminderGate
import com.ibfix.mikatav.data.DriveLogEntry
import com.ibfix.mikatav.data.Store
import com.ibfix.mikatav.speech.Speaker
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * "ישראל, שים משקפיים" when a car drive starts. Detection is Play services' Activity Recognition
 * Transition API only: no location, GPS, Bluetooth, polling, alarms, wake locks or services of
 * its own. Speech goes through the same [Speaker] the notification listener uses.
 */
object Glasses {
    private const val TAG = "MiKatav"
    const val ACTION_TRANSITION = BuildConfig.APPLICATION_ID + ".DRIVE_TRANSITION"
    private const val REQUEST_CODE = 4317
    private const val CHANNEL = "glasses"
    private const val NOTIFICATION_ID = 4317
    const val GMS = "com.google.android.gms"

    private val gate by lazy { ReminderGate(Store.lastReminder) }

    /** Permissions the reminder needs right now (empty = all granted). */
    fun missingPermissions(ctx: Context): List<String> = buildList {
        if (Build.VERSION.SDK_INT >= 29 && !granted(ctx, Manifest.permission.ACTIVITY_RECOGNITION)) add(Manifest.permission.ACTIVITY_RECOGNITION)
        if (Build.VERSION.SDK_INT >= 33 && !granted(ctx, Manifest.permission.POST_NOTIFICATIONS)) add(Manifest.permission.POST_NOTIFICATIONS)
    }

    fun canDetect(ctx: Context) = Build.VERSION.SDK_INT < 29 || granted(ctx, Manifest.permission.ACTIVITY_RECOGNITION)

    private fun granted(ctx: Context, p: String) = ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED

    /** Wall-clock time of the last boot; a registration from before it is gone. */
    fun bootTime() = System.currentTimeMillis() - SystemClock.elapsedRealtime()

    fun status(ctx: Context): Detection.Status =
        Detection.status(Store.glasses.value, canDetect(ctx), Store.reg.value, System.currentTimeMillis(), bootTime())

    /**
     * The one registration. Always the same explicit PendingIntent (same receiver, action and
     * request code), and Play services identifies a transition request by its PendingIntent, so
     * registering again replaces the previous request instead of adding a second one.
     */
    private fun pendingIntent(ctx: Context): PendingIntent = PendingIntent.getBroadcast(
        ctx.applicationContext, REQUEST_CODE,
        Intent(ctx.applicationContext, DriveReceiver::class.java).setAction(ACTION_TRANSITION),
        // Mutable: Play services adds the ActivityTransitionResult extras to it.
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
    )

    private fun transition(activity: Int, type: Int) =
        ActivityTransition.Builder().setActivityType(activity).setActivityTransition(type).build()

    /** IN_VEHICLE ENTER reminds; the others are control events, logged only, to show detection is alive. */
    private fun request() = ActivityTransitionRequest(
        listOf(
            transition(DetectedActivity.IN_VEHICLE, ActivityTransition.ACTIVITY_TRANSITION_ENTER),
            transition(DetectedActivity.IN_VEHICLE, ActivityTransition.ACTIVITY_TRANSITION_EXIT),
            transition(DetectedActivity.WALKING, ActivityTransition.ACTIVITY_TRANSITION_ENTER),
            transition(DetectedActivity.STILL, ActivityTransition.ACTIVITY_TRANSITION_ENTER),
        ),
    )

    /**
     * Registers or unregisters to match the switch and the permission. For [Trigger.NOTIFICATION]
     * (called for every posted notification) it registers only when [Detection.shouldRegister] says so.
     */
    fun sync(ctx: Context, trigger: Trigger) {
        val app = ctx.applicationContext
        if (!Store.glasses.value || !canDetect(app)) {
            if (trigger != Trigger.NOTIFICATION) unregister(app, trigger)
            return
        }
        val now = System.currentTimeMillis()
        if (!Detection.shouldRegister(trigger, Store.reg.value, now, bootTime())) return
        Store.regAttempt(now, trigger.name)
        try {
            ActivityRecognition.getClient(app).requestActivityTransitionUpdates(request(), pendingIntent(app))
                .addOnSuccessListener {
                    Store.regResult(true, System.currentTimeMillis(), null)
                    if (BuildConfig.DEBUG) Log.i(TAG, "GLASSES registered ($trigger)")
                }
                .addOnFailureListener {
                    Store.regResult(false, System.currentTimeMillis(), describe(it))
                    Log.w(TAG, "GLASSES register failed ($trigger): $it")
                }
        } catch (e: Exception) {
            Store.regResult(false, System.currentTimeMillis(), describe(e))
            Log.w(TAG, "GLASSES register failed ($trigger): $e")
        }
    }

    private fun describe(e: Exception): String = when (e) {
        is ApiException -> "קוד ${e.statusCode} ${CommonStatusCodes.getStatusCodeString(e.statusCode)}"
        else -> e.javaClass.simpleName + (e.message?.let { " $it" } ?: "")
    }.take(160)

    private fun unregister(app: Context, trigger: Trigger) {
        Store.regCleared()
        try {
            ActivityRecognition.getClient(app).removeActivityTransitionUpdates(pendingIntent(app))
                .addOnSuccessListener { if (BuildConfig.DEBUG) Log.i(TAG, "GLASSES unregistered ($trigger)") }
        } catch (_: Exception) { }
    }

    fun setEnabled(ctx: Context, on: Boolean) {
        Store.setGlasses(on)
        sync(ctx, Trigger.SWITCH)
    }

    private fun activity(t: Int) = when (t) {
        DetectedActivity.IN_VEHICLE -> Detection.IN_VEHICLE
        DetectedActivity.STILL -> Detection.STILL
        DetectedActivity.WALKING -> Detection.WALKING
        else -> 100 + t
    }

    private fun transitionType(t: Int) = when (t) {
        ActivityTransition.ACTIVITY_TRANSITION_ENTER -> Detection.ENTER
        ActivityTransition.ACTIVITY_TRANSITION_EXIT -> Detection.EXIT
        else -> 100 + t
    }

    /** Everything [DriveReceiver] gets. Each intent is logged, including one that carries no result. */
    fun onReceive(ctx: Context, intent: Intent) {
        val now = System.currentTimeMillis()
        val result = if (intent.action == ACTION_TRANSITION && ActivityTransitionResult.hasResult(intent)) ActivityTransitionResult.extractResult(intent) else null
        if (result == null) {
            val keys = runCatching { intent.extras?.keySet()?.sorted()?.joinToString(",") }.getOrNull().orEmpty()
            Store.appendLog(DriveLogEntry(now, "intent בלי תוצאה", "action=${intent.action ?: "-"} extras=[${keys}]"))
            if (BuildConfig.DEBUG) Log.i(TAG, "GLASSES intent without result action=${intent.action} extras=[$keys]")
            return
        }
        val nowNanos = SystemClock.elapsedRealtimeNanos()
        val events = result.transitionEvents.map {
            Detection.Event(activity(it.activityType), transitionType(it.transitionType), (nowNanos - it.elapsedRealTimeNanos) / 1_000_000)
        }
        if (events.isEmpty()) Store.appendLog(DriveLogEntry(now, "תוצאה בלי אירועים", "-"))
        val handled = Detection.handle(events, Store.glasses.value, gate, now)
        handled.outcomes.reversed().forEach { (e, o) ->
            // Oldest first into a newest-first log, so the newest event ends up on top.
            Store.appendLog(DriveLogEntry(now, e.name, o.label, now - e.ageMs.coerceAtLeast(0)))
            if (BuildConfig.DEBUG) Log.i(TAG, "GLASSES event ${e.name} age=${e.ageMs}ms -> ${o.name}")
        }
        handled.lastDriveAgeMs?.let { Store.setLastDrive(now - it) }
        if (handled.remind) remind(ctx, test = false)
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

    // ---- details screen / clipboard ----

    fun triggerLabel(name: String?) = when (name) {
        Trigger.APP_OPEN.name -> "פתיחת האפליקציה"
        Trigger.LISTENER.name -> "חיבור שירות ההתראות"
        Trigger.APP_UPDATE.name -> "עדכון האפליקציה"
        Trigger.SWITCH.name -> "הדלקת המתג"
        Trigger.PERMISSION.name -> "אישור הרשאה"
        Trigger.NOTIFICATION.name -> "התראה שהגיעה"
        null -> "-"
        else -> name
    }

    fun gmsVersion(ctx: Context): String = try {
        val p = ctx.packageManager.getPackageInfo(GMS, 0)
        "${p.versionName} (${PackageInfoCompat.getLongVersionCode(p)})"
    } catch (_: PackageManager.NameNotFoundException) { "לא מותקן" }

    private val fmt = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss")
    fun time(t: Long): String = if (t <= 0) "-" else Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()).format(fmt)

    /** Plain text for "העתק פרטים". Everything here stays on the phone unless the user pastes it. */
    fun details(ctx: Context, batteryIgnored: Boolean, listenerGranted: Boolean): String {
        val r = Store.reg.value
        val st = status(ctx)
        fun yes(b: Boolean) = if (b) "כן" else "לא"
        return buildString {
            appendLine("מי כתב ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine("Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}), ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Google Play Services ${gmsVersion(ctx)}")
            appendLine("תזכורת פעילה: ${yes(Store.glasses.value)}")
            appendLine("הרשאת פעילות גופנית: ${yes(canDetect(ctx))}, התראות: ${yes(NotificationManagerCompat.from(ctx).areNotificationsEnabled())}")
            appendLine("סוללה ללא הגבלה: ${yes(batteryIgnored)}, גישה להתראות: ${yes(listenerGranted)}, שירות מחובר: ${yes(Store.serviceConnected.value)}")
            appendLine("מצב: " + if (st.registered) "רשום לזיהוי" else "לא רשום לזיהוי: ${st.reason}")
            appendLine("רישום אחרון: ${time(r.lastAttempt)}, ${triggerLabel(r.trigger)}, " + when {
                r.lastFailed -> "נכשל: ${r.error}"
                r.lastSuccess >= r.lastAttempt && r.lastSuccess > 0 -> "הצליח"
                r.lastAttempt > 0 -> "ממתין לתשובה"
                else -> "-"
            })
            appendLine("רישום מוצלח אחרון: ${time(r.lastSuccess)}")
            appendLine("הפעלת הטלפון: ${time(bootTime())}")
            appendLine("נסיעה אחרונה: ${time(Store.lastDrive.value)}")
            appendLine("תזכורת אחרונה: ${time(Store.lastReminder.get())}")
            val log = Store.driveLog.value
            appendLine("אירועים (${log.size}):")
            log.forEach { appendLine("${time(it.at)} | ${it.what} | ${it.result}" + if (it.eventAt > 0) " | קרה ${time(it.eventAt)}" else "") }
        }.trimEnd()
    }
}
