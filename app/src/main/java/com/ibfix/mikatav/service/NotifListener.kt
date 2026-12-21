package com.ibfix.mikatav.service

import android.app.Notification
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
import com.ibfix.mikatav.core.Announcer
import com.ibfix.mikatav.core.Kind
import com.ibfix.mikatav.core.Msg
import com.ibfix.mikatav.core.NotifData
import com.ibfix.mikatav.core.Packages
import com.ibfix.mikatav.core.RuleConfig
import com.ibfix.mikatav.data.Store
import com.ibfix.mikatav.speech.Speaker
import java.io.File
import java.util.concurrent.Executors

class NotifListener : NotificationListenerService() {

    override fun onListenerConnected() {
        Store.setServiceConnected(true)
        runCatching { activeNotifications?.forEach { announcer.prime(extract(it)) } }
    }

    override fun onListenerDisconnected() {
        Store.setServiceConnected(false)
        runCatching { requestRebind(ComponentName(this, NotifListener::class.java)) }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        runCatching { announcer.removed(extract(sbn)) }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val pkg = sbn.packageName ?: return
        if (pkg == packageName) return
        val data = runCatching { extract(sbn) }.getOrNull() ?: return

        if (!Packages.isSpecial(pkg)) rememberApp(pkg, sbn.notification)

        val cfg = RuleConfig(
            whatsappOn = Store.whatsapp.value,
            gmailOn = Store.gmail.value,
            appLabel = if (Packages.isSpecial(pkg)) "" else Store.apps.value.firstOrNull { it.pkg == pkg }?.label.orEmpty(),
            otherMode = Store.modeOf(pkg),
        )
        val a = announcer.decide(data, cfg, System.currentTimeMillis()) ?: return
        val block = Speaker.blockReason(isCallAnnouncement = a.kind == Kind.WHATSAPP_CALL)
        if (block != null) {
            if (BuildConfig.DEBUG) Log.i(TAG, "SKIP ($block) ${a.text}")
            return
        }
        Store.countAnnounced()
        Speaker.speak(a.text)
    }

    private fun rememberApp(pkg: String, n: Notification) {
        io.execute {
            val pm = packageManager
            val info: ApplicationInfo? = try { pm.getApplicationInfo(pkg, 0) } catch (_: PackageManager.NameNotFoundException) {
                @Suppress("DEPRECATION")
                n.extras.getParcelable(EXTRA_APP_INFO) as? ApplicationInfo
            }
            val label = info?.let { runCatching { pm.getApplicationLabel(it).toString() }.getOrNull() } ?: pkg
            Store.registerApp(pkg, label)
            val f = iconFile(this, pkg)
            if (!f.exists()) runCatching {
                val d = info?.let { pm.getApplicationIcon(it) } ?: n.smallIcon?.loadDrawable(this) ?: return@runCatching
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
        private val io = Executors.newSingleThreadExecutor()
        val announcer by lazy { Announcer(BuildConfig.APPLICATION_ID) }

        fun iconFile(ctx: Context, pkg: String) = File(ctx.filesDir, "icons/$pkg.png")

        fun extract(sbn: StatusBarNotification): NotifData {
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
            )
        }
    }
}
