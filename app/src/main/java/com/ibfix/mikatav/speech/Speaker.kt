package com.ibfix.mikatav.speech

import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import com.ibfix.mikatav.BuildConfig
import com.ibfix.mikatav.data.Store
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

enum class VoiceState { CHECKING, READY, NO_ENGINE, NO_HEBREW }

/**
 * Hebrew speech through Google's TTS engine (Samsung's engine has no Hebrew).
 * Transient focus with ducking is held only while something is being spoken.
 */
object Speaker {
    const val GOOGLE_TTS = "com.google.android.tts"
    private const val TAG = "MiKatav"
    private val HEBREW = Locale.forLanguageTag("he-IL")

    private lateinit var app: Context
    private var tts: TextToSpeech? = null
    private var ready = false
    private val pending = ArrayList<String>()
    private val active = AtomicInteger(0)
    private var focus: AudioFocusRequest? = null
    private val main = Handler(Looper.getMainLooper())
    private var onDoneOnce: (() -> Unit)? = null

    private val _state = MutableStateFlow(VoiceState.CHECKING)
    val state: StateFlow<VoiceState> = _state.asStateFlow()

    private val attrs: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANT)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    fun init(ctx: Context) {
        app = ctx.applicationContext
        start()
    }

    /** Re-create the engine, e.g. after the user installed Google TTS or the Hebrew voice. */
    fun recheck() {
        main.post {
            tts?.shutdown(); tts = null; ready = false
            start()
        }
    }

    fun googleInstalled(): Boolean = try {
        app.packageManager.getPackageInfo(GOOGLE_TTS, 0); true
    } catch (_: PackageManager.NameNotFoundException) { false }

    private fun start() {
        _state.value = VoiceState.CHECKING
        if (!googleInstalled()) { _state.value = VoiceState.NO_ENGINE; return }
        var engine: TextToSpeech? = null
        engine = TextToSpeech(app, { status ->
            main.post {
                if (tts !== engine) return@post
                if (status != TextToSpeech.SUCCESS) { _state.value = VoiceState.NO_ENGINE; return@post }
                configure(engine!!)
            }
        }, GOOGLE_TTS)
        tts = engine
    }

    private fun isHebrew(l: Locale) = l.language == "he" || l.language == "iw"

    private fun configure(t: TextToSpeech) {
        t.setAudioAttributes(attrs)
        val res = t.setLanguage(HEBREW)
        val local: Voice? = runCatching {
            t.voices.orEmpty()
                .filter { isHebrew(it.locale) }
                .filter { TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features }
                .filter { !it.isNetworkConnectionRequired }
                .maxByOrNull { it.quality }
        }.getOrNull()
        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED || local == null) {
            _state.value = VoiceState.NO_HEBREW
            return
        }
        t.voice = local
        t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) = finished()
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) = finished()
            override fun onError(utteranceId: String?, errorCode: Int) = finished()
        })
        ready = true
        _state.value = VoiceState.READY
        val queued = pending.toList(); pending.clear()
        queued.forEach { speakNow(it) }
    }

    private fun finished() {
        if (active.decrementAndGet() <= 0) {
            active.set(0)
            main.post {
                if (active.get() == 0) {
                    abandonFocus()
                    onDoneOnce?.let { onDoneOnce = null; it() }
                }
            }
        }
    }

    /** Speak now (already gated by the caller). [onDone] runs after the queue drains. */
    fun speak(text: String, onDone: (() -> Unit)? = null) {
        main.post {
            if (onDone != null) onDoneOnce = onDone
            if (BuildConfig.DEBUG) Log.i(TAG, "SPEAK $text")
            if (!ready) {
                if (_state.value == VoiceState.CHECKING) pending += text
                else onDoneOnce?.let { onDoneOnce = null; it() }
                return@post
            }
            speakNow(text)
        }
    }

    private fun speakNow(text: String) {
        val t = tts ?: return
        requestFocus()
        t.setSpeechRate(Store.rate.value)
        active.incrementAndGet()
        val r = t.speak(text, TextToSpeech.QUEUE_ADD, null, "mk-" + System.nanoTime())
        if (r != TextToSpeech.SUCCESS) finished()
    }

    private fun requestFocus() {
        if (focus != null) return
        val am = app.getSystemService(AudioManager::class.java)
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(attrs)
            .setOnAudioFocusChangeListener { }
            .build()
        am.requestAudioFocus(req)
        focus = req
    }

    private fun abandonFocus() {
        val f = focus ?: return
        app.getSystemService(AudioManager::class.java).abandonAudioFocusRequest(f)
        focus = null
    }

    /**
     * Why speaking is not allowed right now, or null when it is. Uses only AudioManager and
     * NotificationManager state, which needs no runtime permission. The glasses reminder has its own
     * switch, so it passes [ignoreMaster].
     */
    fun blockReason(isCallAnnouncement: Boolean = false, ignoreMaster: Boolean = false): String? {
        if (!ignoreMaster && !Store.master.value) return "master off"
        val am = app.getSystemService(AudioManager::class.java)
        if (am.ringerMode != AudioManager.RINGER_MODE_NORMAL) return "ringer silent/vibrate"
        val nm = app.getSystemService(NotificationManager::class.java)
        val filter = nm.currentInterruptionFilter
        if (filter != NotificationManager.INTERRUPTION_FILTER_ALL && filter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN) return "dnd"
        val mode = am.mode
        if (mode == AudioManager.MODE_IN_CALL) return "in call"
        if (Build.VERSION.SDK_INT >= 31 && mode == AudioManager.MODE_CALL_SCREENING) return "in call"
        // A ringing VoIP call may already switch the mode to IN_COMMUNICATION; only its own announcement may pass.
        if (mode == AudioManager.MODE_IN_COMMUNICATION && !isCallAnnouncement) return "in call"
        if (Store.headphonesOnly.value && !headphonesConnected(am)) return "no headphones"
        return null
    }

    private fun headphonesConnected(am: AudioManager): Boolean {
        val types = mutableSetOf(
            AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
            AudioDeviceInfo.TYPE_USB_HEADSET,
        )
        if (Build.VERSION.SDK_INT >= 31) { types += AudioDeviceInfo.TYPE_BLE_HEADSET; types += AudioDeviceInfo.TYPE_BLE_SPEAKER }
        return am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { it.type in types }
    }

    /** Opens the screen that fixes the current voice problem. */
    fun openFix(ctx: Context) {
        val intent = when (_state.value) {
            VoiceState.NO_ENGINE -> Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$GOOGLE_TTS"))
            else -> Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).setPackage(GOOGLE_TTS)
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try { ctx.startActivity(intent) } catch (_: ActivityNotFoundException) {
            val web = Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$GOOGLE_TTS"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { ctx.startActivity(web) }
        }
    }
}
