package e2e.poster

import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.os.Bundle
import androidx.core.app.NotificationCompat
import androidx.core.app.Person

/** am start -n <pkg>/e2e.poster.Post --es type msg|group|self|call|outcall|gmail|summary|other|cancel --es name X --es text Y --es id Z */
class Post : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("c", "c", NotificationManager.IMPORTANCE_HIGH))
        val type = intent.getStringExtra("type") ?: "msg"
        val name = intent.getStringExtra("name") ?: "דנה"
        val text = intent.getStringExtra("text") ?: "שלום"
        val id = (intent.getStringExtra("id") ?: name).hashCode()
        val pi = PendingIntent.getActivity(this, 0, Intent(this, Post::class.java), PendingIntent.FLAG_IMMUTABLE)
        val me = Person.Builder().setName("אני").build()
        val b = NotificationCompat.Builder(this, "c").setSmallIcon(android.R.drawable.sym_action_chat).setContentIntent(pi)
        when (type) {
            "cancel" -> { nm.cancel(id); finish(); return }
            "msg", "self", "group" -> {
                val style = NotificationCompat.MessagingStyle(me)
                if (type == "group") style.setConversationTitle(intent.getStringExtra("group") ?: "משפחה").setGroupConversation(true)
                val sender = if (type == "self") null else Person.Builder().setName(name).build()
                style.addMessage(text, System.currentTimeMillis(), sender)
                b.setStyle(style).setContentTitle(name).setContentText(text).setCategory(NotificationCompat.CATEGORY_MESSAGE)
                    .setShortcutId("chat-$id")
            }
            "call", "outcall" -> b.setContentTitle(name).setContentText(if (type == "call") "שיחה קולית נכנסת" else "מתקשר/ת…")
                .setCategory(NotificationCompat.CATEGORY_CALL).setOngoing(true)
                .also { if (type == "call") it.setFullScreenIntent(pi, true) }
            "gmail" -> b.setContentTitle(name).setContentText(text).setCategory(NotificationCompat.CATEGORY_EMAIL)
            "summary" -> b.setContentTitle("WhatsApp").setContentText(text).setCategory(NotificationCompat.CATEGORY_MESSAGE)
            else -> b.setContentTitle(name).setContentText(text)
        }
        nm.notify(id, b.build())
        finish()
    }
}
