package com.ibfix.mikatav

import com.ibfix.mikatav.core.AppMode
import com.ibfix.mikatav.core.Announcer
import com.ibfix.mikatav.core.Msg
import com.ibfix.mikatav.core.NotifData
import com.ibfix.mikatav.core.RuleConfig
import com.ibfix.mikatav.core.Text
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RulesTest {
    private val cfg = RuleConfig()
    private fun a() = Announcer("com.ibfix.mikatav")
    private fun wa(title: String, key: String = "k1", t: Long = 1000, sender: String? = title, group: Boolean = false, conv: String? = null, pkg: String = "com.whatsapp") =
        NotifData(pkg = pkg, key = key, title = title, text = "hi", category = "msg", isGroupConversation = group, conversationTitle = conv,
            messages = listOf(Msg(sender, "hi", t)), shortcutId = key)

    @Test fun privateMessageSaysContactName() {
        assertEquals("דנה כהן", a().decide(wa("דנה כהן"), cfg, 0)?.text)
    }

    @Test fun businessAppToo() {
        assertEquals("Dana", a().decide(wa("Dana", pkg = "com.whatsapp.w4b"), cfg, 0)?.text)
    }

    @Test fun countSuffixStripped() {
        assertEquals("דנה", a().decide(wa("דנה (3 הודעות)"), cfg, 0)?.text)
        assertEquals("Dana", a().decide(wa("Dana (2 messages)"), cfg, 0)?.text)
    }

    @Test fun unsavedNumber() {
        assertEquals("מספר לא שמור", a().decide(wa("‎+972 52-123-4567‎"), cfg, 0)?.text)
    }

    @Test fun groupByFlagOrConversationTitle() {
        assertEquals("קבוצה", a().decide(wa("משפחה: אמא", group = true), cfg, 0)?.text)
        assertEquals("קבוצה", a().decide(wa("אמא", conv = "משפחה"), cfg, 0)?.text)
    }

    @Test fun sameMessageUpdateIgnoredNewMessageAnnounced() {
        val x = a()
        assertEquals("דנה", x.decide(wa("דנה", t = 1000), cfg, 0)?.text)
        assertNull(x.decide(wa("דנה", t = 1000), cfg, 10_000))
        assertEquals("דנה", x.decide(wa("דנה", t = 2000), cfg, 10_000)?.text)
    }

    @Test fun burstWithinThreeSecondsAnnouncedOnce() {
        val x = a()
        assertEquals("דנה", x.decide(wa("דנה", t = 1), cfg, 0)?.text)
        assertNull(x.decide(wa("דנה", t = 2), cfg, 1500))
        assertNull(x.decide(wa("דנה", t = 3), cfg, 2900))
        assertEquals("דנה", x.decide(wa("דנה", t = 4), cfg, 7000)?.text)
        // A different chat is not affected.
        assertEquals("יוסי", x.decide(wa("יוסי", key = "k2", t = 5), cfg, 7100)?.text)
    }

    @Test fun mySentMessageIgnored() {
        assertNull(a().decide(wa("דנה", sender = null), cfg, 0))
        val self = wa("דנה", sender = "אני").copy(selfName = "אני")
        assertNull(a().decide(self, cfg, 0))
    }

    @Test fun summariesAndGroupSummaryIgnored() {
        assertNull(a().decide(wa("דנה").copy(groupSummary = true), cfg, 0))
        val s = NotifData(pkg = "com.whatsapp", key = "s", title = "WhatsApp", text = "5 messages from 3 chats", category = "msg")
        assertNull(a().decide(s, cfg, 0))
        val h = NotifData(pkg = "com.whatsapp", key = "s2", title = "‏4 הודעות חדשות", text = "", category = "msg")
        assertNull(a().decide(h, cfg, 0))
        assertTrue(Text.isSummary("3 new messages"))
    }

    @Test fun ongoingAndOwnIgnored() {
        assertNull(a().decide(wa("דנה").copy(ongoing = true), cfg, 0))
        assertNull(a().decide(wa("דנה").copy(pkg = "com.ibfix.mikatav"), cfg, 0))
    }

    @Test fun whatsappOff() {
        assertNull(a().decide(wa("דנה"), cfg.copy(whatsappOn = false), 0))
    }

    @Test fun calls() {
        fun call(title: String, text: String, key: String = "c") =
            NotifData(pkg = "com.whatsapp", key = key, title = title, text = text, category = "call", ongoing = true, fullScreen = true)
        val x = a()
        assertEquals("שיחה מדנה", x.decide(call("דנה", "שיחה קולית נכנסת"), cfg, 0)?.text)
        assertNull(x.decide(call("דנה", "שיחה קולית נכנסת"), cfg, 100)) // update of the same call
        assertEquals("שיחה מ-Dana", a().decide(call("Dana", "Incoming voice call"), cfg, 0)?.text)
        assertEquals("שיחה בקבוצה", a().decide(call("משפחה", "Incoming group voice call"), cfg, 0)?.text)
        assertEquals("שיחה ממספר לא שמור", a().decide(call("+972 52 123 4567", "Incoming video call"), cfg, 0)?.text)
        assertNull(a().decide(call("דנה", "Ongoing voice call").copy(fullScreen = false), cfg, 0))
        assertNull(a().decide(call("דנה", "Calling…").copy(fullScreen = false), cfg, 0))
    }

    @Test fun callKeyReusedAfterRemoval() {
        val c = NotifData(pkg = "com.whatsapp", key = "c", title = "דנה", text = "Incoming voice call", category = "call", ongoing = true)
        val x = a()
        assertEquals("שיחה מדנה", x.decide(c, cfg, 0)?.text)
        x.removed(c)
        assertEquals("שיחה מדנה", x.decide(c, cfg, 60_000)?.text)
    }

    @Test fun gmail() {
        val g = NotifData(pkg = "com.google.android.gm", key = "g1", title = "יוסי לוי", text = "פגישה מחר", category = "email", whenTime = 5)
        assertEquals("מייל מיוסי לוי. פגישה מחר", a().decide(g, cfg, 0)?.text)
        val e = g.copy(key = "g2", title = "Amazon", text = "Your order")
        assertEquals("מייל מ-Amazon. Your order", a().decide(e, cfg, 0)?.text)
        assertNull(a().decide(g.copy(title = "2 new messages"), cfg, 0))
        assertNull(a().decide(g, cfg.copy(gmailOn = false), 0))
    }

    @Test fun otherAppsModes() {
        val n = NotifData(pkg = "com.example", key = "o1", title = "חבילה בדרך", text = "x", whenTime = 1)
        assertNull(a().decide(n, cfg.copy(appLabel = "דואר"), 0))
        assertEquals("דואר", a().decide(n, cfg.copy(appLabel = "דואר", otherMode = AppMode.NAME), 0)?.text)
        assertEquals("דואר. חבילה בדרך", a().decide(n, cfg.copy(appLabel = "דואר", otherMode = AppMode.NAME_TITLE), 0)?.text)
    }

    @Test fun primedNotificationNotRepeated() {
        val x = a()
        val n = wa("דנה")
        x.prime(n)
        assertNull(x.decide(n, cfg, 0))
    }
}
