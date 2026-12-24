package com.ibfix.mikatav

import com.ibfix.mikatav.core.Announcer
import com.ibfix.mikatav.core.DriveReminder
import com.ibfix.mikatav.core.DriveReminder.Event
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

    @Test fun repeatedEnterInOneBatchIsOneDrive() {
        val events = listOf(Event(0, 0, 3_000), Event(0, 0, 1_000))
        assertTrue(DriveReminder.isFreshDriveStart(events))
        assertEquals(1_000L, DriveReminder.driveStartAge(events))
    }

    @Test fun onlyVehicleEnterCounts() {
        assertFalse(DriveReminder.isFreshDriveStart(listOf(Event(0, 1, 0)))) // IN_VEHICLE EXIT
        assertFalse(DriveReminder.isFreshDriveStart(listOf(Event(7, 0, 0)))) // WALKING ENTER
        assertFalse(DriveReminder.isFreshDriveStart(emptyList()))
        assertTrue(DriveReminder.isFreshDriveStart(listOf(Event(7, 0, 0), Event(0, 0, 0))))
    }

    @Test fun staleDriveStartDoesNotRemind() {
        assertFalse(DriveReminder.isFreshDriveStart(listOf(Event(0, 0, 11 * min))))
        assertTrue(DriveReminder.isFreshDriveStart(listOf(Event(0, 0, 9 * min))))
    }

    @Test fun ownReminderNotificationIsNeverAnnounced() {
        val own = NotifData(pkg = "com.ibfix.mikatav", key = "glasses", title = DriveReminder.TEXT, text = DriveReminder.TEXT, category = "reminder")
        assertNull(Announcer("com.ibfix.mikatav").decide(own, RuleConfig(), t0))
    }
}
