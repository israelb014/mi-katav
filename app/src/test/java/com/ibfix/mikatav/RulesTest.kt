package com.ibfix.mikatav

import com.ibfix.mikatav.core.AppMode
import com.ibfix.mikatav.core.Announcer
import com.ibfix.mikatav.core.Msg
import com.ibfix.mikatav.core.NotifData
import com.ibfix.mikatav.core.RuleConfig
import com.ibfix.mikatav.core.SpokenNames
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

    @Test fun whatsappBusinessCalls() {
        val c = NotifData(pkg = "com.whatsapp.w4b", key = "c", title = "דנה", text = "Incoming voice call", category = "call", ongoing = true)
        assertEquals("שיחה מדנה", a().decide(c, cfg, 0)?.text)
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

    // ---- Gmail and every other app (1.1.0) ----

    private val gm = NotifData(pkg = "com.google.android.gm", key = "g1", title = "יוסי לוי", text = "פגישה מחר", category = "email", whenTime = 5)
    private fun other(key: String = "o1", w: Long = 1, pkg: String = "com.anthropic.claude", title: String = "Claude finished") =
        NotifData(pkg = pkg, key = key, title = title, text = "x", whenTime = w)

    @Test fun gmailDefaultSaysOnlyAppName() {
        assertEquals("ג'ימייל", a().decide(gm, RuleConfig(spokenName = "ג'ימייל"), 0)?.text)
    }

    @Test fun gmailSenderSubjectModeStillAvailable() {
        val c = RuleConfig(spokenName = "ג'ימייל", mode = AppMode.SENDER_SUBJECT)
        assertEquals("מייל מיוסי לוי. פגישה מחר", a().decide(gm, c, 0)?.text)
        assertEquals("מייל מ-Amazon. Your order", a().decide(gm.copy(key = "g2", title = "Amazon", text = "Your order"), c, 0)?.text)
        assertNull(a().decide(gm.copy(key = "g3", title = "2 new messages"), c, 0))
    }

    @Test fun senderSubjectOnNonGmailFallsBackToName() {
        assertEquals("קלוד", a().decide(other(), RuleConfig(spokenName = "קלוד", mode = AppMode.SENDER_SUBJECT), 0)?.text)
    }

    @Test fun otherAppsDefaultIsSpokenName() {
        assertEquals("קלוד", a().decide(other(), RuleConfig(spokenName = "קלוד"), 0)?.text)
    }

    @Test fun otherAppsModes() {
        val n = other(pkg = "com.example", title = "חבילה בדרך")
        assertNull(a().decide(n, RuleConfig(spokenName = "דואר", mode = AppMode.SILENT), 0))
        assertEquals("דואר", a().decide(n, RuleConfig(spokenName = "דואר", mode = AppMode.NAME), 0)?.text)
        assertEquals("דואר. חבילה בדרך", a().decide(n, RuleConfig(spokenName = "דואר", mode = AppMode.NAME_TITLE), 0)?.text)
        assertNull(a().decide(n, RuleConfig(spokenName = "  "), 0))
    }

    @Test fun otherNoiseFiltered() {
        val c = RuleConfig(spokenName = "קלוד")
        assertNull(a().decide(other().copy(ongoing = true), c, 0))
        assertNull(a().decide(other().copy(foregroundService = true), c, 0))
        assertNull(a().decide(other().copy(groupSummary = true), c, 0))
        assertNull(a().decide(other().copy(importance = 2), c, 0)) // LOW
        assertNull(a().decide(other().copy(importance = 1), c, 0)) // MIN
        assertNull(a().decide(other().copy(silent = true), c, 0))
        assertNull(a().decide(other().copy(media = true), c, 0))
        for (cat in listOf("progress", "transport", "service", "sys", "status")) assertNull(cat, a().decide(other().copy(category = cat), c, 0))
        assertNull(a().decide(other(pkg = "com.android.systemui"), c, 0))
        assertNull(a().decide(other(pkg = "android"), c, 0))
        assertNull(a().decide(other(pkg = "com.ibfix.mikatav"), c, 0))
        assertNull(a().decide(other(title = "3 new messages"), c, 0))
        // HIGH importance and ordinary categories pass.
        assertEquals("קלוד", a().decide(other().copy(importance = 4, category = "msg"), c, 0)?.text)
    }

    @Test fun otherUpdatesOfAnnouncedNotificationIgnored() {
        val x = a(); val c = RuleConfig(spokenName = "קלוד")
        assertEquals("קלוד", x.decide(other(w = 1), c, 0)?.text)
        assertNull(x.decide(other(w = 1, title = "Claude finished (edited)"), c, 10_000)) // same post, new text
        assertNull(x.decide(other(w = 2).copy(onlyAlertOnce = true), c, 20_000))       // alert-once refresh
        assertEquals("קלוד", x.decide(other(w = 3), c, 30_000)?.text)                  // genuinely new
    }

    @Test fun otherNewMessageInSameConversationIsNew() {
        val x = a(); val c = RuleConfig(spokenName = "טלגרם")
        fun tg(t: Long) = other(pkg = "org.telegram.messenger", key = "tg").copy(messages = listOf(Msg("דנה", "hi", t)))
        assertEquals("טלגרם", x.decide(tg(1), c, 0)?.text)
        assertNull(x.decide(tg(1), c, 10_000))
        assertEquals("טלגרם", x.decide(tg(2), c, 20_000)?.text)
        assertNull(x.decide(tg(3).copy(messages = listOf(Msg(null, "me", 3))), c, 40_000)) // I sent it
    }

    @Test fun sameAppWithinThreeSecondsAnnouncedOnce() {
        val x = a(); val c = RuleConfig(spokenName = "קלוד")
        assertEquals("קלוד", x.decide(other("k1"), c, 0)?.text)
        assertNull(x.decide(other("k2"), c, 1000))
        assertNull(x.decide(other("k3"), c, 2500))
        assertEquals("קלוד", x.decide(other("k4"), c, 6000)?.text)
        // Another app at the same moment is independent.
        assertEquals("יוטיוב", x.decide(other("y1", pkg = "com.google.android.youtube"), RuleConfig(spokenName = "יוטיוב"), 6100)?.text)
    }

    @Test fun whatsappUnaffectedByOtherAppConfig() {
        // WhatsApp ignores mode/spoken name and keeps its own rules.
        assertEquals("דנה", a().decide(wa("דנה"), RuleConfig(spokenName = "וואטסאפ", mode = AppMode.SILENT), 0)?.text)
    }

    @Test fun spokenNameDefaults() {
        assertEquals("קלוד", SpokenNames.default("Claude", "com.anthropic.claude"))
        assertEquals("ג'ימייל", SpokenNames.default("Gmail", "com.google.android.gm"))
        assertEquals("יוטיוב", SpokenNames.default("YouTube", "x"))
        assertEquals("פליי סטור", SpokenNames.default("Play Store", "x"))
        assertEquals("ביט", SpokenNames.default("bit", "x"))
        assertEquals("פייבוקס", SpokenNames.default("PayBox", "x"))
        val all = mapOf("Instagram" to "אינסטגרם", "Facebook" to "פייסבוק", "Telegram" to "טלגרם", "Chrome" to "כרום",
            "Google" to "גוגל", "Waze" to "וייז", "Spotify" to "ספוטיפיי", "Messages" to "הודעות", "Phone" to "טלפון",
            "Calendar" to "יומן", "Clock" to "שעון", "Samsung" to "סמסונג", "GitHub" to "גיטהאב", "Outlook" to "אאוטלוק",
            "Netflix" to "נטפליקס")
        all.forEach { (l, h) -> assertEquals(l, h, SpokenNames.default(l, "x")) }
        // Hebrew label is used as-is; unknown Latin label as-is; package fallback when the label is unknown.
        assertEquals("בנק הפועלים", SpokenNames.default("בנק הפועלים", "x"))
        assertEquals("Notion", SpokenNames.default("Notion", "notion.id"))
        assertEquals("קלוד", SpokenNames.default("Claude AI", "com.anthropic.claude"))
    }

    @Test fun primedNotificationNotRepeated() {
        val x = a()
        val n = wa("דנה")
        x.prime(n)
        assertNull(x.decide(n, cfg, 0))
    }
}
