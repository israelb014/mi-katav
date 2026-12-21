package com.ibfix.mikatav.data

import android.content.Context
import android.content.SharedPreferences
import com.ibfix.mikatav.core.AppMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.time.LocalDate

data class AppEntry(val pkg: String, val label: String, val mode: AppMode, val firstSeen: Long)

/** All settings live in one SharedPreferences file on the device. Nothing leaves the phone. */
object Store {
    private lateinit var prefs: SharedPreferences

    private val _master = MutableStateFlow(true)
    private val _whatsapp = MutableStateFlow(true)
    private val _gmail = MutableStateFlow(true)
    private val _headphonesOnly = MutableStateFlow(false)
    private val _rate = MutableStateFlow(1.0f)
    private val _onboarded = MutableStateFlow(false)
    private val _today = MutableStateFlow(0)
    private val _apps = MutableStateFlow<List<AppEntry>>(emptyList())
    private val _serviceConnected = MutableStateFlow(false)

    val master: StateFlow<Boolean> = _master.asStateFlow()
    val whatsapp: StateFlow<Boolean> = _whatsapp.asStateFlow()
    val gmail: StateFlow<Boolean> = _gmail.asStateFlow()
    val headphonesOnly: StateFlow<Boolean> = _headphonesOnly.asStateFlow()
    val rate: StateFlow<Float> = _rate.asStateFlow()
    val onboarded: StateFlow<Boolean> = _onboarded.asStateFlow()
    val today: StateFlow<Int> = _today.asStateFlow()
    val apps: StateFlow<List<AppEntry>> = _apps.asStateFlow()
    val serviceConnected: StateFlow<Boolean> = _serviceConnected.asStateFlow()

    fun init(ctx: Context) {
        prefs = ctx.getSharedPreferences("mikatav", Context.MODE_PRIVATE)
        _master.value = prefs.getBoolean("master", true)
        _whatsapp.value = prefs.getBoolean("whatsapp", true)
        _gmail.value = prefs.getBoolean("gmail", true)
        _headphonesOnly.value = prefs.getBoolean("headphones_only", false)
        _rate.value = prefs.getFloat("rate", 1.0f)
        _onboarded.value = prefs.getBoolean("onboarded", false)
        _apps.value = loadApps()
        refreshToday()
    }

    fun setMaster(v: Boolean) { _master.value = v; prefs.edit().putBoolean("master", v).apply() }
    fun setWhatsapp(v: Boolean) { _whatsapp.value = v; prefs.edit().putBoolean("whatsapp", v).apply() }
    fun setGmail(v: Boolean) { _gmail.value = v; prefs.edit().putBoolean("gmail", v).apply() }
    fun setHeadphonesOnly(v: Boolean) { _headphonesOnly.value = v; prefs.edit().putBoolean("headphones_only", v).apply() }
    fun setRate(v: Float) { _rate.value = v; prefs.edit().putFloat("rate", v).apply() }
    fun setOnboarded(v: Boolean) { _onboarded.value = v; prefs.edit().putBoolean("onboarded", v).apply() }
    fun setServiceConnected(v: Boolean) { _serviceConnected.value = v }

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

    fun modeOf(pkg: String): AppMode = _apps.value.firstOrNull { it.pkg == pkg }?.mode ?: AppMode.SILENT

    /** Returns true when the app was not known before. */
    @Synchronized fun registerApp(pkg: String, label: String): Boolean {
        val cur = _apps.value
        val existing = cur.firstOrNull { it.pkg == pkg }
        if (existing != null) {
            if (existing.label == label || label.isBlank()) return false
            save(cur.map { if (it.pkg == pkg) it.copy(label = label) else it })
            return false
        }
        save(cur + AppEntry(pkg, label.ifBlank { pkg }, AppMode.SILENT, System.currentTimeMillis()))
        return true
    }

    @Synchronized fun setMode(pkg: String, mode: AppMode) {
        save(_apps.value.map { if (it.pkg == pkg) it.copy(mode = mode) else it })
    }

    private fun save(list: List<AppEntry>) {
        val sorted = list.sortedBy { it.label.lowercase() }
        _apps.value = sorted
        val o = JSONObject()
        sorted.forEach { o.put(it.pkg, JSONObject().put("l", it.label).put("m", it.mode.name).put("t", it.firstSeen)) }
        prefs.edit().putString("apps", o.toString()).apply()
    }

    private fun loadApps(): List<AppEntry> {
        val raw = prefs.getString("apps", null) ?: return emptyList()
        return runCatching {
            val o = JSONObject(raw)
            o.keys().asSequence().map { k ->
                val e = o.getJSONObject(k)
                AppEntry(k, e.optString("l", k), runCatching { AppMode.valueOf(e.optString("m")) }.getOrDefault(AppMode.SILENT), e.optLong("t"))
            }.sortedBy { it.label.lowercase() }.toList()
        }.getOrDefault(emptyList())
    }
}
