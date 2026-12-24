package com.ibfix.mikatav.core

/** Glasses reminder rules, free of Android types so they can be unit tested. */
object DriveReminder {
    const val TEXT = "ישראל, שים משקפיים"
    /** One reminder per drive: nothing again within 30 minutes of the last one. */
    const val COOLDOWN_MS = 30 * 60_000L
    /** Play services may deliver a batched transition late; an old one is not "starting a drive now". */
    const val MAX_EVENT_AGE_MS = 10 * 60_000L
}

/** Where the time of the last reminder is kept. On the device this is SharedPreferences (survives app close). */
interface TimeStore {
    fun get(): Long
    /** Must persist synchronously, so a second event right after sees the new value. */
    fun set(v: Long)
}

/**
 * Lets exactly one reminder through per [cooldownMs]. Synchronized, so two events delivered at
 * the same moment (a duplicate broadcast, an ENTER repeated in one batch) never both pass.
 */
class ReminderGate(private val store: TimeStore, private val cooldownMs: Long = DriveReminder.COOLDOWN_MS) {
    @Synchronized fun tryAcquire(now: Long): Boolean {
        val last = store.get()
        // A clock set backwards (now < last) must not silence reminders until it catches up.
        if (last > 0 && now >= last && now - last < cooldownMs) return false
        store.set(now)
        return true
    }
}
