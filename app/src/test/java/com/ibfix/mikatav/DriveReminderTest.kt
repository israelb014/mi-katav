package com.ibfix.mikatav

import com.ibfix.mikatav.core.Announcer
import com.ibfix.mikatav.core.DriveReminder
import com.ibfix.mikatav.core.Detection
import com.ibfix.mikatav.core.Detection.Event
import com.ibfix.mikatav.core.Detection.Outcome
import com.ibfix.mikatav.core.Detection.Reg
import com.ibfix.mikatav.core.Detection.Status
import com.ibfix.mikatav.core.Detection.Trigger
import com.ibfix.mikatav.core.NotifData
import com.ibfix.mikatav.core.ReminderGate
import com.ibfix.mikatav.core.RuleConfig
import com.ibfix.mikatav.core.TimeStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class DriveReminderTest {
    private class MemStore(var v: Long = 0) : TimeStore {
        override fun get() = v
        override fun set(v: Long) { this.v = v }
    }

    private val min = 60_000L
    private val t0 = 1_800_000_000_000L

    @Test fun firstDriveReminds() {
        assertTrue(ReminderGate(MemStore()).tryAcquire(t0))
    }

    @Test fun noRepeatWithin30Minutes() {
        val g = ReminderGate(MemStore())
        assertTrue(g.tryAcquire(t0))
        assertFalse(g.tryAcquire(t0 + 1))
        assertFalse(g.tryAcquire(t0 + 10 * min))
        assertFalse(g.tryAcquire(t0 + 30 * min - 1))
    }

    @Test fun remindsAgainAfter30Minutes() {
        val g = ReminderGate(MemStore())
        assertTrue(g.tryAcquire(t0))
        assertTrue(g.tryAcquire(t0 + 30 * min))
        assertFalse(g.tryAcquire(t0 + 45 * min))
        assertTrue(g.tryAcquire(t0 + 60 * min))
    }

    @Test fun limitSurvivesRestart() {
        // A new gate over the same store = the app was closed and started again by the next event.
        val s = MemStore()
        assertTrue(ReminderGate(s).tryAcquire(t0))
        assertEquals(t0, s.v)
        assertFalse(ReminderGate(s).tryAcquire(t0 + 5 * min))
        assertTrue(ReminderGate(s).tryAcquire(t0 + 31 * min))
    }

    @Test fun blockedAttemptDoesNotExtendTheWindow() {
        val s = MemStore()
        val g = ReminderGate(s)
        assertTrue(g.tryAcquire(t0))
        assertFalse(g.tryAcquire(t0 + 20 * min))
        assertEquals(t0, s.v)
        assertTrue(g.tryAcquire(t0 + 30 * min))
    }

    @Test fun clockSetBackwardsStillReminds() {
        val g = ReminderGate(MemStore(t0))
        assertTrue(g.tryAcquire(t0 - 24 * 60 * min))
    }

    @Test fun simultaneousEventsAnnounceOnce() {
        val g = ReminderGate(MemStore())
        val passed = AtomicInteger()
        val start = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(8)
        repeat(64) { pool.execute { start.await(); if (g.tryAcquire(t0)) passed.incrementAndGet() } }
        start.countDown()
        pool.shutdown(); pool.awaitTermination(5, TimeUnit.SECONDS)
        assertEquals(1, passed.get())
    }

    private fun ev(a: Int, t: Int, age: Long = 0) = Event(a, t, age)
    private val enter = ev(Detection.IN_VEHICLE, Detection.ENTER)

    @Test fun repeatedEnterInOneBatchIsOneReminder() {
        val h = Detection.handle(listOf(ev(0, 0, 3_000), ev(0, 0, 1_000)), true, ReminderGate(MemStore()), t0)
        assertEquals(1, h.outcomes.count { it.second == Outcome.REMINDED })
        assertEquals(Outcome.COOLDOWN, h.outcomes.last().second)
        assertEquals(1_000L, h.lastDriveAgeMs)
    }

    @Test fun controlEventsNeverRemindNorSetLastDrive() {
        val s = MemStore()
        val control = listOf(
            ev(Detection.IN_VEHICLE, Detection.EXIT), ev(Detection.WALKING, Detection.ENTER), ev(Detection.STILL, Detection.ENTER),
        )
        val h = Detection.handle(control, true, ReminderGate(s), t0)
        assertFalse(h.remind)
        assertNull(h.lastDriveAgeMs)
        assertTrue(h.outcomes.all { it.second == Outcome.CONTROL })
        assertEquals(0L, s.v) // the 30-minute window was not used up
        assertTrue(Detection.handle(listOf(enter), true, ReminderGate(s), t0).remind)
    }

    @Test fun controlEventsMixedWithDriveStart() {
        val h = Detection.handle(listOf(ev(Detection.STILL, Detection.ENTER, 5_000), enter, ev(Detection.WALKING, Detection.ENTER)), true, ReminderGate(MemStore()), t0)
        assertTrue(h.remind)
        assertEquals(listOf(Outcome.CONTROL, Outcome.REMINDED, Outcome.CONTROL), h.outcomes.map { it.second })
    }

    @Test fun thirtyMinuteLimitThroughHandle() {
        val g = ReminderGate(MemStore())
        assertTrue(Detection.handle(listOf(enter), true, g, t0).remind)
        assertEquals(Outcome.COOLDOWN, Detection.handle(listOf(enter), true, g, t0 + 29 * min).outcomes.single().second)
        assertTrue(Detection.handle(listOf(enter), true, g, t0 + 30 * min).remind)
    }

    @Test fun staleOrSwitchedOffDriveStartSetsLastDriveOnly() {
        val s = MemStore()
        val stale = Detection.handle(listOf(ev(0, 0, 11 * min)), true, ReminderGate(s), t0)
        assertEquals(Outcome.STALE, stale.outcomes.single().second)
        assertEquals(11 * min, stale.lastDriveAgeMs)
        val off = Detection.handle(listOf(enter), false, ReminderGate(s), t0)
        assertEquals(Outcome.OFF, off.outcomes.single().second)
        assertEquals(0L, off.lastDriveAgeMs)
        assertEquals(0L, s.v)
    }

    // ---- registration policy ----
    private val boot = t0 - 24 * 60 * min
    private val h6 = 6 * 60 * min

    @Test fun notificationRegistersOnlyAfterSixHours() {
        val r = Reg(lastAttempt = t0, lastSuccess = t0)
        assertFalse(Detection.shouldRegister(Trigger.NOTIFICATION, r, t0 + min, boot))
        assertFalse(Detection.shouldRegister(Trigger.NOTIFICATION, r, t0 + h6 - 1, boot))
        assertTrue(Detection.shouldRegister(Trigger.NOTIFICATION, r, t0 + h6, boot))
    }

    @Test fun appOpenAndOtherTriggersAlwaysRegister() {
        val r = Reg(lastAttempt = t0, lastSuccess = t0)
        for (t in Trigger.values().filter { it != Trigger.NOTIFICATION }) assertTrue(t.name, Detection.shouldRegister(t, r, t0 + 1, boot))
    }

    @Test fun failureRetriesOnNextNotificationAtMostOncePerMinute() {
        val r = Reg(lastAttempt = t0, lastSuccess = t0 - min * 90, lastFailed = true, error = "1000")
        assertFalse(Detection.shouldRegister(Trigger.NOTIFICATION, r, t0 + 1_000, boot))
        assertFalse(Detection.shouldRegister(Trigger.NOTIFICATION, r, t0 + 59_999, boot))
        assertTrue(Detection.shouldRegister(Trigger.NOTIFICATION, r, t0 + 60_000, boot))
    }

    @Test fun inFlightAttemptIsNotRepeated() {
        val r = Reg(lastAttempt = t0, lastSuccess = 0)
        assertFalse(Detection.shouldRegister(Trigger.NOTIFICATION, r, t0 + 5_000, boot))
        assertTrue(Detection.shouldRegister(Trigger.NOTIFICATION, r, t0 + 61_000, boot))
    }

    @Test fun neverRegisteredOrBeforeBootRegisters() {
        assertTrue(Detection.shouldRegister(Trigger.NOTIFICATION, Reg(), t0, boot))
        val old = Reg(lastAttempt = boot - min, lastSuccess = boot - min)
        assertTrue(Detection.shouldRegister(Trigger.NOTIFICATION, old, t0, boot))
    }

    @Test fun statusLine() {
        val ok = Reg(lastAttempt = t0, lastSuccess = t0)
        assertEquals(Status(true, null), Detection.status(true, true, ok, t0 + min, boot))
        assertEquals("התזכורת כבויה", Detection.status(false, true, ok, t0, boot).reason)
        assertEquals("חסרה הרשאת פעילות גופנית", Detection.status(true, false, ok, t0, boot).reason)
        assertEquals("הרישום נכשל: 1000", Detection.status(true, true, ok.copy(lastFailed = true, error = "1000"), t0, boot).reason)
        assertEquals("עוד לא נרשם", Detection.status(true, true, Reg(), t0, boot).reason)
        assertEquals("רישום בתהליך", Detection.status(true, true, Reg(lastAttempt = t0), t0 + 1_000, boot).reason)
        assertEquals("הטלפון הופעל מחדש מאז הרישום", Detection.status(true, true, Reg(boot - 1, boot - 1), t0, boot).reason)
    }

    @Test fun logKeepsNewest50() {
        var log = emptyList<Int>()
        repeat(60) { log = Detection.append(log, it) }
        assertEquals(50, log.size)
        assertEquals(59, log.first())
        assertEquals(10, log.last())
    }

    @Test fun ownReminderNotificationIsNeverAnnounced() {
        val own = NotifData(pkg = "com.ibfix.mikatav", key = "glasses", title = DriveReminder.TEXT, text = DriveReminder.TEXT, category = "reminder")
        assertNull(Announcer("com.ibfix.mikatav").decide(own, RuleConfig(), t0))
    }
}
