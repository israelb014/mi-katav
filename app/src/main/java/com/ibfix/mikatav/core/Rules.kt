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
    /** Channel importance from the listener ranking (NotificationManager.IMPORTANCE_*). 3 = DEFAULT. */
    val importance: Int = 3,
    /** Ranked as silent/ambient by the system, or posted with NotificationCompat.setSilent. */
    val silent: Boolean = false,
    /** Media playback (MediaStyle or a media session attached). */
    val media: Boolean = false,
    val onlyAlertOnce: Boolean = false,
)

/** SENDER_SUBJECT is offered for Gmail only. The default for every non-WhatsApp app is NAME. */
enum class AppMode { SILENT, NAME, NAME_TITLE, SENDER_SUBJECT }

data class RuleConfig(
    val whatsappOn: Boolean = true,
    /** What to say for this app (Hebrew spoken name, user-editable). */
    val spokenName: String = "",
    val mode: AppMode = AppMode.NAME,
)

enum class Kind { WHATSAPP, WHATSAPP_CALL, OTHER }

data class Announcement(val text: String, val kind: Kind, val chatId: String)

object Packages {
    const val WHATSAPP = "com.whatsapp"
    const val WHATSAPP_BUSINESS = "com.whatsapp.w4b"
    const val GMAIL = "com.google.android.gm"
    val whatsapp = setOf(WHATSAPP, WHATSAPP_BUSINESS)
    /** Apps with their own rules that are not in the per-app list. */
    fun isSpecial(pkg: String) = pkg in whatsapp
    /** Never announced and never listed. */
    val system = setOf("android", "com.android.systemui", "com.android.system", "com.samsung.android.app.aodservice")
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
        return if (n.pkg in Packages.whatsapp) decideWhatsapp(n, cfg, now) else decideOther(n, cfg, now)
    }

    /** WhatsApp rules (unchanged since 1.0.0). */
    private fun decideWhatsapp(n: NotifData, cfg: RuleConfig, now: Long): Announcement? {
        if (n.category == CATEGORY_CALL) return decideCall(n, cfg)
        if (n.ongoing || n.foregroundService) return null

        val sig = signature(n)
        if (seen[n.key] == sig) return null
        seen[n.key] = sig

        val latest = n.messages.maxByOrNull { it.time }
        if (isFromMe(n, latest)) return null

        val title = Text.clean(n.title)
        val text = Text.clean(n.text)
        if (Text.isSummary(title) || (latest == null && Text.isSummary(text))) return null

        val a = whatsapp(n, cfg, title, latest) ?: return null
        return throttle(a, now)
    }

    /** Every other app, Gmail included: noise filter, then the app's mode. */
    private fun decideOther(n: NotifData, cfg: RuleConfig, now: Long): Announcement? {
        if (n.pkg in Packages.system) return null
        if (n.ongoing || n.foregroundService) return null
        if (n.importance in 1..2 || n.silent) return null
        if (n.media || n.category in skippedCategories) return null

        // Updates: a key that was already handled speaks again only for a genuinely new item
        // (a newer MessagingStyle message, or a new "when"), never for alert-once refreshes.
        val sig = otherSignature(n)
        val prev = seen[n.key]
        if (prev != null && (prev == sig || n.onlyAlertOnce)) return null
        seen[n.key] = sig

        val latest = n.messages.maxByOrNull { it.time }
        if (isFromMe(n, latest)) return null

        val title = Text.clean(n.title)
        val text = Text.clean(n.text)
        if (Text.isSummary(title) || (latest == null && Text.isSummary(text))) return null

        val name = cfg.spokenName.trim()
        val a = when (cfg.mode) {
            AppMode.SILENT -> null
            AppMode.NAME -> name.takeIf { it.isNotEmpty() }?.let { Announcement(it, Kind.OTHER, n.pkg) }
            AppMode.NAME_TITLE -> name.takeIf { it.isNotEmpty() }?.let {
                Announcement(if (title.isEmpty()) it else "$it. $title", Kind.OTHER, n.pkg)
            }
            AppMode.SENDER_SUBJECT ->
                if (n.pkg == Packages.GMAIL) gmail(n, title, text)
                else name.takeIf { it.isNotEmpty() }?.let { Announcement(it, Kind.OTHER, n.pkg) }
        } ?: return null
        return throttle(a, now)
    }

    private fun isFromMe(n: NotifData, latest: Msg?): Boolean {
        if (latest == null) return false
        val s = Text.clean(latest.sender)
        return s.isEmpty() || (n.selfName != null && s == Text.clean(n.selfName))
    }

    private fun otherSignature(n: NotifData): String {
        val last = n.messages.maxByOrNull { it.time }
        return if (last != null) "m:${last.time}" else "w:${n.whenTime}"
    }

    /** Several notifications from the same chat (WhatsApp) or app (others) within the burst window: speak once. */
    private fun throttle(a: Announcement, now: Long): Announcement? {
        val prev = lastChat[a.chatId]
        lastChat[a.chatId] = now
        if (lastChat.size > 400) lastChat.entries.removeAll { now - it.value > 60_000 }
        if (prev != null && now - prev < burstMs) return null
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

    private fun gmail(n: NotifData, sender: String, subject: String): Announcement? {
        if (sender.isEmpty()) return null
        val subj = subject.lineSequence().firstOrNull()?.trim().orEmpty()
        val say = if (subj.isEmpty()) "מייל " + Text.from(sender) else "מייל ${Text.from(sender)}. $subj"
        return Announcement(say, Kind.OTHER, "${n.pkg}|$sender")
    }

    companion object {
        const val CATEGORY_CALL = "call"
        const val CATEGORY_MESSAGE = "msg"
        private val skippedCategories = setOf("progress", "transport", "service", "sys", "status")
    }
}
