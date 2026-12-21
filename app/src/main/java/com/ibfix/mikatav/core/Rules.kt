package com.ibfix.mikatav.core

/** One message from a MessagingStyle notification. sender == null means the device owner sent it. */
data class Msg(val sender: String?, val text: String?, val time: Long)

/** Platform-free snapshot of a notification, so the rules can be unit-tested on the JVM. */
data class NotifData(
    val pkg: String,
    val key: String,
    val title: String? = null,
    val text: String? = null,
    val bigText: String? = null,
    val category: String? = null,
    val whenTime: Long = 0L,
    val groupSummary: Boolean = false,
    val ongoing: Boolean = false,
    val foregroundService: Boolean = false,
    val fullScreen: Boolean = false,
    val isGroupConversation: Boolean = false,
    val conversationTitle: String? = null,
    val messages: List<Msg> = emptyList(),
    val selfName: String? = null,
    val shortcutId: String? = null,
)

enum class AppMode { SILENT, NAME, NAME_TITLE }

data class RuleConfig(
    val whatsappOn: Boolean = true,
    val gmailOn: Boolean = true,
    val appLabel: String = "",
    val otherMode: AppMode = AppMode.SILENT,
)

enum class Kind { WHATSAPP, WHATSAPP_CALL, GMAIL, OTHER }

data class Announcement(val text: String, val kind: Kind, val chatId: String)

object Packages {
    const val WHATSAPP = "com.whatsapp"
    const val WHATSAPP_BUSINESS = "com.whatsapp.w4b"
    const val GMAIL = "com.google.android.gm"
    val whatsapp = setOf(WHATSAPP, WHATSAPP_BUSINESS)
    fun isSpecial(pkg: String) = pkg in whatsapp || pkg == GMAIL
}

object Text {
    private val bidi = Regex("[\\u200B-\\u200F\\u202A-\\u202E\\u2066-\\u2069\\uFEFF]")
    private val countSuffix = Regex("\\s*\\(\\s*\\d+\\s*[^)]*\\)\\s*$")
    private val phone = Regex("^\\+?[\\d\\s\\-().]+$")

    fun clean(s: String?): String = s?.replace(bidi, "")?.replace(Regex("\\s+"), " ")?.trim() ?: ""

    /** "Dana (3 messages)" -> "Dana". */
    fun stripCount(s: String): String = s.replace(countSuffix, "").trim()

    fun isPhoneNumber(s: String): Boolean {
        val c = clean(s)
        return c.isNotEmpty() && phone.matches(c) && c.count { it.isDigit() } >= 7
    }

    private val summaries = listOf(
        Regex("(?i)^\\d+\\s+(new\\s+)?(messages?|emails?|notifications?)\\b"),
        Regex("(?i)\\b\\d+\\s+messages?\\s+from\\s+\\d+\\s+(chats?|conversations?)"),
        Regex("(?i)\\bnew\\s+messages?$"),
        Regex("^\\d+\\s+הודעות"),
        Regex("הודעות\\s+חדשות"),
        Regex("\\d+\\s+הודעות\\s+מ-?\\s*\\d+\\s+צ'?אטים"),
        Regex("^\\d+\\s+(מיילים|אימיילים)"),
    )

    fun isSummary(s: String): Boolean = s.isNotEmpty() && summaries.any { it.containsMatchIn(s) }

    /** Hebrew "from" prefix: "מ" glued to a Hebrew word, "מ-" before Latin letters or digits. */
    fun from(name: String): String {
        val first = name.firstOrNull() ?: return "מ"
        return if (first in '֐'..'׿') "מ$name" else "מ-$name"
    }
}

/**
 * Decides what (if anything) to say for a posted notification.
 * Keeps per-key signatures (dedupe of updates) and per-chat timing (3-second burst rule).
 */
class Announcer(private val ownPkg: String, private val burstMs: Long = 3000L) {
    private val seen = object : LinkedHashMap<String, String>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?) = size > 600
    }
    private val lastChat = HashMap<String, Long>()

    private fun signature(n: NotifData): String {
        val last = n.messages.maxByOrNull { it.time }
        return if (last != null) "m:${last.time}" else "w:${n.whenTime}|${Text.clean(n.title)}|${Text.clean(n.text)}"
    }

    /** Remember notifications that already existed when the listener connected, without speaking them. */
    @Synchronized fun prime(n: NotifData) {
        seen[n.key] = if (n.category == CATEGORY_CALL) "call" else signature(n)
    }

    /** A removed call notification may reuse its key for the next call. */
    @Synchronized fun removed(n: NotifData) {
        if (n.category == CATEGORY_CALL) seen.remove(n.key)
    }

    @Synchronized fun decide(n: NotifData, cfg: RuleConfig, now: Long): Announcement? {
        if (n.pkg == ownPkg) return null
        if (n.groupSummary) return null

        val isWa = n.pkg in Packages.whatsapp
        if (isWa && n.category == CATEGORY_CALL) return decideCall(n, cfg)
        if (n.ongoing || n.foregroundService) return null

        val sig = signature(n)
        if (seen[n.key] == sig) return null
        seen[n.key] = sig

        // Sent by me (reply from the notification, or the latest message has no sender).
        val latest = n.messages.maxByOrNull { it.time }
        if (latest != null) {
            val s = Text.clean(latest.sender)
            if (s.isEmpty() || (n.selfName != null && s == Text.clean(n.selfName))) return null
        }

        val title = Text.clean(n.title)
        val text = Text.clean(n.text)
        if (Text.isSummary(title) || (latest == null && Text.isSummary(text))) return null

        val a = when {
            isWa -> whatsapp(n, cfg, title, latest)
            n.pkg == Packages.GMAIL -> gmail(n, cfg, title, text)
            else -> other(n, cfg, title)
        } ?: return null

        val prev = lastChat[a.chatId]
        lastChat[a.chatId] = now
        if (prev != null && now - prev < burstMs) return null
        if (lastChat.size > 400) lastChat.entries.removeAll { now - it.value > 60_000 }
        return a
    }

    private fun decideCall(n: NotifData, cfg: RuleConfig): Announcement? {
        if (!cfg.whatsappOn) return null
        if (seen[n.key] == "call") return null
        val text = Text.clean(n.text)
        val outgoingOrActive = Regex("(?i)ongoing|calling|outgoing|on hold|מתקשר|מחייג|יוצאת|פעילה|בהמתנה").containsMatchIn(text)
        val incoming = Regex("(?i)incoming|נכנסת").containsMatchIn(text) || n.fullScreen
        if (outgoingOrActive || !incoming) return null
        seen[n.key] = "call"
        val group = n.isGroupConversation || Regex("(?i)group|קבוצ").containsMatchIn(text)
        val name = Text.stripCount(Text.clean(n.title))
        val say = when {
            group -> "שיחה בקבוצה"
            name.isEmpty() || Text.isPhoneNumber(name) -> "שיחה ממספר לא שמור"
            else -> "שיחה " + Text.from(name)
        }
        return Announcement(say, Kind.WHATSAPP_CALL, "${n.pkg}|call|${n.key}")
    }

    private fun whatsapp(n: NotifData, cfg: RuleConfig, title: String, latest: Msg?): Announcement? {
        if (!cfg.whatsappOn) return null
        if (n.category != null && n.category != CATEGORY_MESSAGE) return null
        if (title.isEmpty() || title.equals("WhatsApp", true) || title.equals("WhatsApp Business", true)) return null
        val convTitle = Text.clean(n.conversationTitle)
        val chat = n.shortcutId ?: convTitle.ifEmpty { title }
        val chatId = "${n.pkg}|$chat"
        if (n.isGroupConversation || convTitle.isNotEmpty()) return Announcement("קבוצה", Kind.WHATSAPP, chatId)
        val name = Text.stripCount(title).ifEmpty { Text.clean(latest?.sender) }
        if (name.isEmpty()) return null
        val say = if (Text.isPhoneNumber(name)) "מספר לא שמור" else name
        return Announcement(say, Kind.WHATSAPP, chatId)
    }

    private fun gmail(n: NotifData, cfg: RuleConfig, sender: String, subject: String): Announcement? {
        if (!cfg.gmailOn) return null
        if (sender.isEmpty()) return null
        val subj = subject.lineSequence().firstOrNull()?.trim().orEmpty()
        val say = if (subj.isEmpty()) "מייל " + Text.from(sender) else "מייל ${Text.from(sender)}. $subj"
        return Announcement(say, Kind.GMAIL, "${n.pkg}|$sender")
    }

    private fun other(n: NotifData, cfg: RuleConfig, title: String): Announcement? {
        if (n.category in skippedCategories) return null
        val label = cfg.appLabel.trim().ifEmpty { return null }
        val say = when (cfg.otherMode) {
            AppMode.SILENT -> return null
            AppMode.NAME -> label
            AppMode.NAME_TITLE -> if (title.isEmpty()) label else "$label. $title"
        }
        return Announcement(say, Kind.OTHER, "${n.pkg}|${n.key}")
    }

    companion object {
        const val CATEGORY_CALL = "call"
        const val CATEGORY_MESSAGE = "msg"
        private val skippedCategories = setOf("progress", "service", "transport", "sys", "status", "navigation", "stopwatch", "location_sharing", "missed_call")
    }
}
