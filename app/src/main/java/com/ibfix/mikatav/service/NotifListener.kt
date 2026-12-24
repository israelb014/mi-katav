package com.ibfix.mikatav.service

import android.app.Notification
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.core.app.NotificationCompat
import com.ibfix.mikatav.BuildConfig
import com.ibfix.mikatav.core.AppMode
import com.ibfix.mikatav.core.Detection.Trigger
import com.ibfix.mikatav.core.Announcer
import com.ibfix.mikatav.core.Kind
import com.ibfix.mikatav.core.Msg
import com.ibfix.mikatav.core.NotifData
import com.ibfix.mikatav.core.Packages
import com.ibfix.mikatav.core.RuleConfig
import com.ibfix.mikatav.data.Store
import com.ibfix.mikatav.glasses.Glasses
import com.ibfix.mikatav.speech.Speaker
import java.io.File
import java.util.concurrent.Executors

class NotifListener : NotificationListenerService() {

    override fun onListenerConnected() {
        Store.setServiceConnected(true)
        // Runs after every boot (the system binds the listener) and every rebind.
        Glasses.sync(this, Trigger.LISTENER)
        runCatching { activeNotifications?.forEach { announcer.prime(extract(it)) } }
    }

    override fun onListenerDisconnected() {
        Store.setServiceConnected(false)
        runCatching { requestRebind(ComponentName(this, NotifListener::class.java)) }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        runCatching { announcer.removed(extract(sbn)) }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) = onNotificationPosted(sbn, null)

    override fun onNotificationPosted(sbn: StatusBarNotification, rankingMap: RankingMap?) {
        // Any notification: re-register if the last success is 6 hours old, or retry a failure (once a minute at most).
        Glasses.sync(this, Trigger.NOTIFICATION)
        val pkg = sbn.packageName ?: return
        if (pkg == packageName) return
        val ranking = rankingMap?.let { m -> Ranking().takeIf { m.getRanking(sbn.key, it) } }
        val data = runCatching { extract(sbn, ranking) }.getOrNull() ?: return

        val cfg = if (Packages.isSpecial(pkg)) {
            RuleConfig(whatsappOn = Store.whatsapp.value)
        } else {
            if (pkg in Packages.system) return
            val entry = Store.entry(pkg) ?: run {
                // First notification from this app: register it right away so its name can be spoken now.
                Store.registerApp(pkg, labelOf(pkg, sbn.notification))
                Store.entry(pkg)
            }
            saveIcon(pkg, sbn.notification)
            RuleConfig(spokenName = entry?.spokenName.orEmpty(), mode = entry?.mode ?: AppMode.NAME)
        }
        val a = announcer.decide(data, cfg, System.currentTimeMillis())
        if (a == null) {
            if (BuildConfig.DEBUG) Log.i(TAG, "NONE ${data.pkg} imp=${data.importance} silent=${data.silent} media=${data.media} cat=${data.category} when=${data.whenTime} title=${data.title}")
            return
        }
        val block = Speaker.blockReason(isCallAnnouncement = a.kind == Kind.WHATSAPP_CALL)
        if (block != null) {
            if (BuildConfig.DEBUG) Log.i(TAG, "SKIP ($block) ${a.text}")
            return
        }
        Store.countAnnounced()
        Speaker.speak(a.text)
    }

    private fun appInfo(pkg: String, n: Notification): ApplicationInfo? = try {
        packageManager.getApplicationInfo(pkg, 0)
    } catch (_: PackageManager.NameNotFoundException) {
        @Suppress("DEPRECATION")
        n.extras.getParcelable(EXTRA_APP_INFO) as? ApplicationInfo
    }

    private fun labelOf(pkg: String, n: Notification): String =
        appInfo(pkg, n)?.let { runCatching { packageManager.getApplicationLabel(it).toString() }.getOrNull() } ?: pkg

    private fun saveIcon(pkg: String, n: Notification) {
        val f = iconFile(this, pkg)
        if (f.exists()) return
        io.execute {
            if (f.exists()) return@execute
            runCatching {
                val info = appInfo(pkg, n)
                val d = info?.let { packageManager.getApplicationIcon(it) } ?: n.smallIcon?.loadDrawable(this) ?: return@runCatching
                val size = 144
                val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                d.setBounds(0, 0, size, size); d.draw(Canvas(bmp))
                f.parentFile?.mkdirs()
                f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
    }

    companion object {
        private const val TAG = "MiKatav"
        private const val EXTRA_APP_INFO = "android.appInfo"
        /** NotificationCompat.Builder.setSilent(true) puts the notification in this group. */
        private const val COMPAT_SILENT_GROUP = "silent"
        private val io = Executors.newSingleThreadExecutor()
        val announcer by lazy { Announcer(BuildConfig.APPLICATION_ID) }

        fun iconFile(ctx: Context, pkg: String) = File(ctx.filesDir, "icons/$pkg.png")

        fun extract(sbn: StatusBarNotification, ranking: Ranking? = null): NotifData {
            val n = sbn.notification
            val e = n.extras
            fun cs(k: String) = e.getCharSequence(k)?.toString()
            val style = runCatching { NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(n) }.getOrNull()
            val selfName = style?.user?.name?.toString()
            val msgs = style?.messages.orEmpty().map { m ->
                Msg(sender = m.person?.name?.toString(), text = m.text?.toString(), time = m.timestamp)
            }
            val isGroup = (style?.isGroupConversation == true) || e.getBoolean("android.isGroupConversation", false)
            return NotifData(
                pkg = sbn.packageName,
                key = sbn.key,
                title = cs(Notification.EXTRA_TITLE) ?: cs(Notification.EXTRA_TITLE_BIG),
                text = cs(Notification.EXTRA_TEXT),
                bigText = cs(Notification.EXTRA_BIG_TEXT),
                category = n.category,
                whenTime = n.`when`,
                groupSummary = n.flags and Notification.FLAG_GROUP_SUMMARY != 0,
                ongoing = n.flags and Notification.FLAG_ONGOING_EVENT != 0,
                foregroundService = n.flags and Notification.FLAG_FOREGROUND_SERVICE != 0,
                fullScreen = n.fullScreenIntent != null,
                isGroupConversation = isGroup,
                conversationTitle = style?.conversationTitle?.toString() ?: cs(Notification.EXTRA_CONVERSATION_TITLE),
                messages = msgs,
                selfName = selfName,
                shortcutId = if (Build.VERSION.SDK_INT >= 26) n.shortcutId else null,
                importance = ranking?.importance ?: NotificationManager.IMPORTANCE_DEFAULT,
                // Silent posts: ranked ambient; NotificationCompat.setSilent (group "silent" and/or
                // GROUP_ALERT_SUMMARY on a non-summary, which the system never alerts for).
                silent = (ranking?.isAmbient == true) || n.group == COMPAT_SILENT_GROUP ||
                    (n.groupAlertBehavior == Notification.GROUP_ALERT_SUMMARY && n.flags and Notification.FLAG_GROUP_SUMMARY == 0),
                media = e.containsKey(Notification.EXTRA_MEDIA_SESSION) ||
                    (e.getString(Notification.EXTRA_TEMPLATE)?.contains("MediaStyle") == true),
                onlyAlertOnce = n.flags and Notification.FLAG_ONLY_ALERT_ONCE != 0,
            )
        }
    }
}
