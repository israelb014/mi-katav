package com.ibfix.mikatav.core

/**
 * Activity Recognition registration and transition handling, free of Android types (unit tested).
 * Battery: only the Transition API; registration is refreshed when the app opens or when a
 * notification arrives anyway, never by an alarm, polling or a service of its own.
 */
object Detection {
    /** Re-register when a notification arrives and the last success is this old. */
    const val REFRESH_MS = 6 * 60 * 60_000L
    /** After a failure, retry on the next notification, at most once a minute. */
    const val RETRY_MS = 60_000L
    const val LOG_CAP = 50

    // DetectedActivity and ActivityTransition values (Play services API constants).
    const val IN_VEHICLE = 0
    const val STILL = 3
    const val WALKING = 7
    const val ENTER = 0
    const val EXIT = 1

    fun activityName(a: Int) = when (a) {
        IN_VEHICLE -> "IN_VEHICLE"; 1 -> "ON_BICYCLE"; 2 -> "ON_FOOT"; STILL -> "STILL"; 4 -> "UNKNOWN"
        5 -> "TILTING"; WALKING -> "WALKING"; 8 -> "RUNNING"; else -> "TYPE_$a"
    }
    fun transitionName(t: Int) = when (t) { ENTER -> "ENTER"; EXIT -> "EXIT"; else -> "T_$t" }

    /** Saved state of the registration. Times are wall-clock ms; 0 = never. */
    data class Reg(
        val lastAttempt: Long = 0, val lastSuccess: Long = 0, val lastFailed: Boolean = false, val error: String? = null,
        /** Trigger name of the last attempt. */
        val trigger: String? = null,
    )

    enum class Trigger { APP_OPEN, LISTENER, APP_UPDATE, SWITCH, PERMISSION, NOTIFICATION }

    /**
     * Whether a registration should be made now. App open, listener connect, update, switch and
     * permission grant always register (same PendingIntent, so never a duplicate). A notification
     * registers only when the last attempt failed (at most once a minute) or the last success is
     * 6 hours old or older, or from before the phone booted (a reboot drops it).
     */
    fun shouldRegister(trigger: Trigger, r: Reg, now: Long, bootTime: Long): Boolean {
        if (trigger != Trigger.NOTIFICATION) return true
        val sinceAttempt = now - r.lastAttempt
        if (r.lastAttempt > 0 && sinceAttempt in 0 until RETRY_MS) return false
        if (r.lastFailed) return true
        if (r.lastSuccess <= 0 || r.lastSuccess < bootTime || now < r.lastSuccess) return true
        return now - r.lastSuccess >= REFRESH_MS
    }

    /** Card status line: registered, or why not. */
    data class Status(val registered: Boolean, val reason: String?)

    fun status(enabled: Boolean, permitted: Boolean, r: Reg, now: Long, bootTime: Long): Status = when {
        !enabled -> Status(false, "התזכורת כבויה")
        !permitted -> Status(false, "חסרה הרשאת פעילות גופנית")
        r.lastFailed -> Status(false, "הרישום נכשל" + (r.error?.let { ": $it" } ?: ""))
        r.lastAttempt > r.lastSuccess && now - r.lastAttempt in 0 until RETRY_MS -> Status(false, "רישום בתהליך")
        r.lastSuccess <= 0 -> Status(false, "עוד לא נרשם")
        r.lastSuccess < bootTime -> Status(false, "הטלפון הופעל מחדש מאז הרישום")
        else -> Status(true, null)
    }

    /** One transition from Play services; [ageMs] = how long before delivery it happened. */
    data class Event(val activity: Int, val transition: Int, val ageMs: Long) {
        val isDriveStart get() = activity == IN_VEHICLE && transition == ENTER
        val name get() = activityName(activity) + " " + transitionName(transition)
    }

    enum class Outcome(val label: String) {
        REMINDED("תזכורת"),
        COOLDOWN("פחות מ-30 דקות מהתזכורת הקודמת"),
        STALE("אירוע ישן, בלי תזכורת"),
        OFF("התזכורת כבויה"),
        CONTROL("בקרה בלבד"),
    }

    data class Handled(val outcomes: List<Pair<Event, Outcome>>, val lastDriveAgeMs: Long?) {
        val remind get() = outcomes.any { it.second == Outcome.REMINDED }
    }

    /**
     * Only IN_VEHICLE ENTER can remind and set the last drive time; everything else is logged as
     * control. The 30-minute [gate] lets at most one reminder through.
     */
    fun handle(events: List<Event>, enabled: Boolean, gate: ReminderGate, now: Long): Handled {
        val out = events.sortedByDescending { it.ageMs }.map { e ->
            e to when {
                !e.isDriveStart -> Outcome.CONTROL
                !enabled -> Outcome.OFF
                e.ageMs > DriveReminder.MAX_EVENT_AGE_MS -> Outcome.STALE
                gate.tryAcquire(now) -> Outcome.REMINDED
                else -> Outcome.COOLDOWN
            }
        }
        return Handled(out, events.filter { it.isDriveStart }.minOfOrNull { it.ageMs.coerceAtLeast(0) })
    }

    /** Newest first, at most [cap]. */
    fun <T> append(log: List<T>, entry: T, cap: Int = LOG_CAP): List<T> = (listOf(entry) + log).take(cap)
}
