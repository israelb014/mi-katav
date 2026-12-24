package com.ibfix.mikatav.data

import android.content.Context
import android.content.SharedPreferences
import com.ibfix.mikatav.core.AppMode
import com.ibfix.mikatav.core.Detection
import com.ibfix.mikatav.core.Packages
import com.ibfix.mikatav.core.SpokenNames
import com.ibfix.mikatav.core.TimeStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/** [spokenOverride] is the user's own spoken name; null means the default from [SpokenNames]. */
data class AppEntry(val pkg: String, val label: String, val mode: AppMode, val firstSeen: Long, val spokenOverride: String? = null) {
    val spokenName: String get() = spokenOverride?.takeIf { it.isNotBlank() } ?: SpokenNames.default(label, pkg)
}

/** One received Activity Recognition intent/event: [what] (e.g. "IN_VEHICLE ENTER"), [result], and when it happened. */
data class DriveLogEntry(val at: Long, val what: String, val result: String, val eventAt: Long = 0)

/** All settings live in one SharedPreferences file on the device. Nothing leaves the phone. */
object Store {
    private lateinit var prefs: SharedPreferences

    private val _master = MutableStateFlow(true)
    private val _whatsapp = MutableStateFlow(true)
    private val _headphonesOnly = MutableStateFlow(false)
    private val _rate = MutableStateFlow(1.0f)
    private val _onboarded = MutableStateFlow(false)
    private val _today = MutableStateFlow(0)
    private val _apps = MutableStateFlow<List<AppEntry>>(emptyList())
    private val _serviceConnected = MutableStateFlow(false)
    private val _glasses = MutableStateFlow(true)
    private val _lastDrive = MutableStateFlow(0L)
    private val _reg = MutableStateFlow(Detection.Reg())
    private val _driveLog = MutableStateFlow<List<DriveLogEntry>>(emptyList())

    val master: StateFlow<Boolean> = _master.asStateFlow()
    val whatsapp: StateFlow<Boolean> = _whatsapp.asStateFlow()
    val headphonesOnly: StateFlow<Boolean> = _headphonesOnly.asStateFlow()
    val rate: StateFlow<Float> = _rate.asStateFlow()
    val onboarded: StateFlow<Boolean> = _onboarded.asStateFlow()
    val today: StateFlow<Int> = _today.asStateFlow()
    val apps: StateFlow<List<AppEntry>> = _apps.asStateFlow()
    val serviceConnected: StateFlow<Boolean> = _serviceConnected.asStateFlow()
    /** Glasses reminder on drive start (on by default). */
    val glasses: StateFlow<Boolean> = _glasses.asStateFlow()
    /** When a drive start was last detected (0 = never). */
    val lastDrive: StateFlow<Long> = _lastDrive.asStateFlow()
    /** Activity Recognition registration state (kept on the phone only). */
    val reg: StateFlow<Detection.Reg> = _reg.asStateFlow()
    /** Last 50 received transition intents/events, newest first (kept on the phone only). */
    val driveLog: StateFlow<List<DriveLogEntry>> = _driveLog.asStateFlow()

    fun init(ctx: Context) {
        prefs = ctx.getSharedPreferences("mikatav", Context.MODE_PRIVATE)
        _master.value = prefs.getBoolean("master", true)
        _whatsapp.value = prefs.getBoolean("whatsapp", true)
        _headphonesOnly.value = prefs.getBoolean("headphones_only", false)
        _rate.value = prefs.getFloat("rate", 1.0f)
        _onboarded.value = prefs.getBoolean("onboarded", false)
        _glasses.value = prefs.getBoolean("glasses", true)
        _lastDrive.value = prefs.getLong("last_drive", 0L)
        _reg.value = Detection.Reg(
            prefs.getLong("reg_attempt", 0L), prefs.getLong("reg_success", 0L), prefs.getBoolean("reg_failed", false),
            prefs.getString("reg_error", null), prefs.getString("reg_trigger", null),
        )
        _driveLog.value = loadLog()
        _apps.value = loadApps()
        migrate()
        refreshToday()
    }

    fun setMaster(v: Boolean) { _master.value = v; prefs.edit().putBoolean("master", v).apply() }
    fun setWhatsapp(v: Boolean) { _whatsapp.value = v; prefs.edit().putBoolean("whatsapp", v).apply() }
    fun setHeadphonesOnly(v: Boolean) { _headphonesOnly.value = v; prefs.edit().putBoolean("headphones_only", v).apply() }
    fun setRate(v: Float) { _rate.value = v; prefs.edit().putFloat("rate", v).apply() }
    fun setOnboarded(v: Boolean) { _onboarded.value = v; prefs.edit().putBoolean("onboarded", v).apply() }
    fun setServiceConnected(v: Boolean) { _serviceConnected.value = v }
    fun setGlasses(v: Boolean) { _glasses.value = v; prefs.edit().putBoolean("glasses", v).apply() }
    fun setLastDrive(v: Long) { _lastDrive.value = v; prefs.edit().putLong("last_drive", v).commit() }

    @Synchronized fun regAttempt(now: Long, trigger: String) = saveReg(_reg.value.copy(lastAttempt = now, trigger = trigger))
    @Synchronized fun regResult(ok: Boolean, now: Long, error: String?) = saveReg(
        if (ok) _reg.value.copy(lastSuccess = now, lastFailed = false, error = null) else _reg.value.copy(lastFailed = true, error = error)
    )
    /** After unregistering (switch off). Keeps the last attempt time for the details screen. */
    @Synchronized fun regCleared() = saveReg(_reg.value.copy(lastSuccess = 0, lastFailed = false, error = null))

    private fun saveReg(r: Detection.Reg) {
        _reg.value = r
        prefs.edit().putLong("reg_attempt", r.lastAttempt).putLong("reg_success", r.lastSuccess).putBoolean("reg_failed", r.lastFailed)
            .putString("reg_error", r.error).putString("reg_trigger", r.trigger).commit()
    }

    @Synchronized fun appendLog(e: DriveLogEntry) {
        val list = Detection.append(_driveLog.value, e)
        _driveLog.value = list
        val a = JSONArray()
        list.forEach { a.put(JSONObject().put("t", it.at).put("w", it.what).put("r", it.result).put("e", it.eventAt)) }
        prefs.edit().putString("drive_log", a.toString()).apply()
    }

    private fun loadLog(): List<DriveLogEntry> = runCatching {
        val a = JSONArray(prefs.getString("drive_log", "[]"))
        (0 until a.length()).map { i -> a.getJSONObject(i).let { DriveLogEntry(it.optLong("t"), it.optString("w"), it.optString("r"), it.optLong("e")) } }
    }.getOrDefault(emptyList())

    /** Time of the last glasses reminder, written with commit() so it is on disk before the next event. */
    val lastReminder = object : TimeStore {
        override fun get() = prefs.getLong("last_reminder", 0L)
        override fun set(v: Long) { prefs.edit().putLong("last_reminder", v).commit() }
    }

    private fun dayKey() = "count_" + LocalDate.now().toString()

    fun refreshToday() { _today.value = prefs.getInt(dayKey(), 0) }

    @Synchronized fun countAnnounced() {
        val k = dayKey()
        val v = prefs.getInt(k, 0) + 1
        val e = prefs.edit().putInt(k, v)
        // Keep only today's counter.
        prefs.all.keys.filter { it.startsWith("count_") && it != k }.forEach { e.remove(it) }
        e.apply()
        _today.value = v
    }

    fun modeOf(pkg: String): AppMode = _apps.value.firstOrNull { it.pkg == pkg }?.mode ?: AppMode.NAME

    fun entry(pkg: String): AppEntry? = _apps.value.firstOrNull { it.pkg == pkg }

    /**
     * Schema 2 (v1.1.0): other apps default to the app name instead of silence, and Gmail joins the
     * per-app list. 1.0.0 stored SILENT as the automatic default for every app it saw, so those become
     * NAME; Gmail switched off in 1.0.0 stays silent.
     */
    private fun migrate() {
        val schema = prefs.getInt("schema", 1)
        if (schema >= 2) return
        var list = _apps.value.map { if (it.mode == AppMode.SILENT) it.copy(mode = AppMode.NAME) else it }
        if (!prefs.getBoolean("gmail", true) && list.none { it.pkg == Packages.GMAIL }) {
            list = list + AppEntry(Packages.GMAIL, "Gmail", AppMode.SILENT, System.currentTimeMillis())
        }
        save(list)
        prefs.edit().remove("gmail").putInt("schema", 2).apply()
    }

    /** Returns true when the app was not known before. */
    @Synchronized fun registerApp(pkg: String, label: String): Boolean {
        val cur = _apps.value
        val existing = cur.firstOrNull { it.pkg == pkg }
        if (existing != null) {
            if (existing.label == label || label.isBlank()) return false
            save(cur.map { if (it.pkg == pkg) it.copy(label = label) else it })
            return false
        }
        save(cur + AppEntry(pkg, label.ifBlank { pkg }, AppMode.NAME, System.currentTimeMillis()))
        return true
    }

    /** Sets the mode, creating the entry if the app has not posted yet (e.g. the Gmail card on Home). */
    @Synchronized fun setMode(pkg: String, mode: AppMode, labelIfNew: String = pkg) {
        val cur = _apps.value
        save(
            if (cur.any { it.pkg == pkg }) cur.map { if (it.pkg == pkg) it.copy(mode = mode) else it }
            else cur + AppEntry(pkg, labelIfNew, mode, System.currentTimeMillis())
        )
    }

    /** Blank resets to the default spoken name. */
    @Synchronized fun setSpokenName(pkg: String, name: String, labelIfNew: String = pkg) {
        val v = name.trim().ifEmpty { null }
        val cur = _apps.value
        save(
            if (cur.any { it.pkg == pkg }) cur.map { if (it.pkg == pkg) it.copy(spokenOverride = v) else it }
            else cur + AppEntry(pkg, labelIfNew, AppMode.NAME, System.currentTimeMillis(), v)
        )
    }

    private fun save(list: List<AppEntry>) {
        val sorted = list.sortedBy { it.label.lowercase() }
        _apps.value = sorted
        val o = JSONObject()
        sorted.forEach {
            val e = JSONObject().put("l", it.label).put("m", it.mode.name).put("t", it.firstSeen)
            if (it.spokenOverride != null) e.put("s", it.spokenOverride)
            o.put(it.pkg, e)
        }
        prefs.edit().putString("apps", o.toString()).apply()
    }

    private fun loadApps(): List<AppEntry> {
        val raw = prefs.getString("apps", null) ?: return emptyList()
        return runCatching {
            val o = JSONObject(raw)
            o.keys().asSequence().map { k ->
                val e = o.getJSONObject(k)
                AppEntry(
                    k, e.optString("l", k),
                    runCatching { AppMode.valueOf(e.optString("m")) }.getOrDefault(AppMode.NAME),
                    e.optLong("t"),
                    e.optString("s", "").ifEmpty { null },
                )
            }.sortedBy { it.label.lowercase() }.toList()
        }.getOrDefault(emptyList())
    }
}
