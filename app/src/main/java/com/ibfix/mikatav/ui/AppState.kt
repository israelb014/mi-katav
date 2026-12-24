package com.ibfix.mikatav.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.core.app.NotificationManagerCompat
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ibfix.mikatav.core.Detection.Trigger
import com.ibfix.mikatav.data.Store
import com.ibfix.mikatav.glasses.Glasses
import com.ibfix.mikatav.speech.Speaker
import com.ibfix.mikatav.speech.VoiceState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class Screen { ONBOARDING, HOME, SETTINGS, DETECTION }

class AppState(private val ctx: Context, private val scope: CoroutineScope) {
    var listenerGranted by mutableStateOf(Sys.listenerGranted(ctx)); private set
    var batteryIgnored by mutableStateOf(Sys.batteryIgnored(ctx)); private set
    var screen by mutableStateOf(if (Store.onboarded.value) Screen.HOME else Screen.ONBOARDING)
    var onboardingStep by mutableStateOf(0)
    /** Settings scroll target: "apps" for the list header, or a package name. */
    var scrollTarget by mutableStateOf<String?>(null)
    /** Runtime permissions the glasses reminder still needs. */
    var glassesMissing by mutableStateOf(Glasses.missingPermissions(ctx)); private set
    /** Notifications for the app are switched off (no runtime permission to ask for; needs settings). */
    var notificationsOff by mutableStateOf(!NotificationManagerCompat.from(ctx).areNotificationsEnabled()); private set
    private var poll: Job? = null
    private var waitingForVoiceFix = false

    fun refresh() {
        listenerGranted = Sys.listenerGranted(ctx)
        batteryIgnored = Sys.batteryIgnored(ctx)
        Store.refreshToday()
        refreshGlasses(syncOnGrant = false)
        // Every app open registers again (same PendingIntent, so never a duplicate).
        Glasses.sync(ctx, Trigger.APP_OPEN)
        if (waitingForVoiceFix || Speaker.state.value == VoiceState.NO_ENGINE || Speaker.state.value == VoiceState.NO_HEBREW) { waitingForVoiceFix = false; Speaker.recheck() }
        if (listenerGranted && !Store.serviceConnected.value) Sys.rebind(ctx)
        advanceOnboarding()
    }

    private fun advanceOnboarding() {
        if (screen != Screen.ONBOARDING) return
        if (onboardingStep == 0 && listenerGranted) onboardingStep = 1
        if (onboardingStep == 1 && batteryIgnored) onboardingStep = 2
    }

    /** Step 1: poll while the user is in system settings, so the flow moves on the moment access is granted. */
    fun requestListener() {
        Sys.openListenerSettings(ctx)
        poll?.cancel()
        poll = scope.launch {
            while (isActive && !Sys.listenerGranted(ctx)) delay(700)
            listenerGranted = true
            advanceOnboarding()
        }
    }

    fun requestBattery() {
        Sys.openBattery(ctx)
        poll?.cancel()
        poll = scope.launch {
            while (isActive && !Sys.batteryIgnored(ctx)) delay(700)
            batteryIgnored = true
            advanceOnboarding()
        }
    }

    fun skipBattery() { onboardingStep = 2 }

    fun fixVoice() { waitingForVoiceFix = true; Speaker.openFix(ctx) }

    fun finishOnboarding() {
        var done = false
        val finish = { if (!done) { done = true; Store.setOnboarded(true); screen = Screen.HOME } }
        Speaker.speak("הכל מוכן") { finish() }
        scope.launch { delay(6000); finish() }
    }

    fun fixService() {
        if (!listenerGranted) requestListener() else { Sys.rebind(ctx); Sys.openListenerSettings(ctx) }
    }

    /** Re-reads the glasses permissions and registers the moment detection becomes allowed. */
    fun refreshGlasses(syncOnGrant: Boolean = true) {
        val couldDetect = Manifest.permission.ACTIVITY_RECOGNITION !in glassesMissing
        glassesMissing = Glasses.missingPermissions(ctx)
        notificationsOff = !NotificationManagerCompat.from(ctx).areNotificationsEnabled()
        if (syncOnGrant && !couldDetect && Manifest.permission.ACTIVITY_RECOGNITION !in glassesMissing) Glasses.sync(ctx, Trigger.PERMISSION)
    }

    fun setGlasses(on: Boolean) = Glasses.setEnabled(ctx, on)
    fun tryGlasses() = Glasses.tryNow(ctx)

    /** "העתק פרטים": the detection details as plain text on the clipboard. */
    fun copyDetails() {
        val cm = ctx.getSystemService(ClipboardManager::class.java)
        cm.setPrimaryClip(ClipData.newPlainText("פרטי זיהוי", Glasses.details(ctx, batteryIgnored, listenerGranted)))
        // Android 13+ shows its own confirmation.
        if (Build.VERSION.SDK_INT < 33) Toast.makeText(ctx, "הפרטים הועתקו", Toast.LENGTH_SHORT).show()
    }
    fun openNotificationSettings() = Sys.openNotificationSettings(ctx)

    fun test() = Speaker.speak("בדיקה. כך יישמעו ההודעות.")

    fun openAppDetails() = Sys.openAppDetails(ctx)
    fun openDownloadPage() = Sys.openDownloadPage(ctx)
}
