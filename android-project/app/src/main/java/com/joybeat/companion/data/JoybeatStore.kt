package com.joybeat.companion.data

import android.content.Context
import com.joybeat.companion.data.model.AudioDeviceId
import com.joybeat.companion.data.model.DeviceAnalytics
import com.joybeat.companion.data.model.DisconnectReason
import com.joybeat.companion.data.model.HourlyActivityPoint
import com.joybeat.companion.data.model.LogEntry
import com.joybeat.companion.data.model.LogSeverity
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * Lightweight SharedPreferences + org.json store persisting Night/Day theme,
 * auto-slide & auto-scan settings, per-device 24-hour analytics, hourly activity
 * points, and logs with automatic 48-hour retention purging.
 */
class JoybeatStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    companion object {
        private const val PREFS_NAME = "joybeat_companion_prefs"
        private const val KEY_NIGHT_MODE = "night_mode"
        private const val KEY_AUTO_SLIDE = "auto_slide"
        private const val KEY_AUTO_SCAN = "auto_scan"
        private const val KEY_LOGS_JSON = "logs_json"
        private const val KEY_ANALYTICS_JSON = "analytics_json"
        private const val KEY_ACTIVITY_JSON = "activity_json"
        private const val KEY_ACTIVITY_DAY = "activity_day"
        const val RETENTION_48H_MS = 48L * 60L * 60L * 1000L
    }

    fun loadNightMode(): Boolean = prefs.getBoolean(KEY_NIGHT_MODE, true)
    fun saveNightMode(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_NIGHT_MODE, enabled).apply()
    }

    fun loadAutoSlide(): Boolean = prefs.getBoolean(KEY_AUTO_SLIDE, true)
    fun saveAutoSlide(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_SLIDE, enabled).apply()
    }

    fun loadAutoScan(): Boolean = prefs.getBoolean(KEY_AUTO_SCAN, true)
    fun saveAutoScan(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_SCAN, enabled).apply()
    }

    fun loadAndPurgeLogs(nowMs: Long = System.currentTimeMillis()): Pair<List<LogEntry>, Int> {
        val raw = prefs.getString(KEY_LOGS_JSON, null) ?: return emptyList<LogEntry>() to 0
        val parsed = runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val sevName = obj.optString("severity", LogSeverity.INFO.name)
                    val severity = LogSeverity.entries.firstOrNull { it.name == sevName } ?: LogSeverity.INFO
                    val reasonName = obj.optString("reason", "")
                    val reason = DisconnectReason.entries.firstOrNull { it.name == reasonName }
                    val dur = if (obj.has("durationMs")) obj.optLong("durationMs") else null
                    add(
                        LogEntry(
                            id = obj.getLong("id"),
                            timestampMs = obj.getLong("timestampMs"),
                            severity = severity,
                            deviceName = obj.optString("deviceName", "Joybeat System"),
                            detail = obj.optString("detail", ""),
                            sessionDurationMs = dur?.takeIf { it > 0L },
                            disconnectReason = reason
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())

        val retained = purgeOldLogs(parsed, nowMs)
        val purgedCount = (parsed.size - retained.size).coerceAtLeast(0)
        if (purgedCount > 0) {
            saveLogs(retained)
        }
        return retained to purgedCount
    }

    fun purgeOldLogs(logs: List<LogEntry>, nowMs: Long = System.currentTimeMillis()): List<LogEntry> {
        val cutoff = nowMs - RETENTION_48H_MS
        return logs.filter { it.timestampMs >= cutoff }
    }

    fun saveLogs(logs: List<LogEntry>) {
        val arr = JSONArray()
        logs.take(120).forEach { entry ->
            val obj = JSONObject().apply {
                put("id", entry.id)
                put("timestampMs", entry.timestampMs)
                put("severity", entry.severity.name)
                put("deviceName", entry.deviceName)
                put("detail", entry.detail)
                entry.sessionDurationMs?.let { put("durationMs", it) }
                entry.disconnectReason?.let { put("reason", it.name) }
            }
            arr.put(obj)
        }
        prefs.edit().putString(KEY_LOGS_JSON, arr.toString()).apply()
    }

    fun loadAnalytics(): Map<AudioDeviceId, DeviceAnalytics> {
        val today = LocalDate.now().toString()
        val raw = prefs.getString(KEY_ANALYTICS_JSON, null)
        val defaults = AudioDeviceId.entries.associateWith { DeviceAnalytics(deviceId = it, dayKey = today) }
        if (raw.isNullOrBlank()) return defaults

        return runCatching {
            val root = JSONObject(raw)
            AudioDeviceId.entries.associateWith { id ->
                val obj = root.optJSONObject(id.name) ?: return@associateWith DeviceAnalytics(deviceId = id, dayKey = today)
                val savedDay = obj.optString("dayKey", today)
                val sameDay = savedDay == today
                val reasonName = obj.optString("lastDisconnectReason", "")
                val lastReason = DisconnectReason.entries.firstOrNull { it.name == reasonName }
                DeviceAnalytics(
                    deviceId = id,
                    dayKey = today,
                    connectCount = obj.optInt("connectCount", 0),
                    disconnectCount = obj.optInt("disconnectCount", 0),
                    totalSessionsCount = obj.optInt("totalSessionsCount", 0),
                    firstSessionDurationMs = if (sameDay && obj.has("firstSessionDurationMs")) {
                        obj.optLong("firstSessionDurationMs").takeIf { it > 0L }
                    } else null,
                    total24hConnectedMs = if (sameDay) obj.optLong("total24hConnectedMs", 0L) else 0L,
                    activeSessionStartMs = null,
                    weakSignalDrops = obj.optInt("weakSignalDrops", 0),
                    suddenDisconnects = obj.optInt("suddenDisconnects", 0),
                    manualDisconnects = obj.optInt("manualDisconnects", 0),
                    lastDisconnectReason = lastReason
                )
            }
        }.getOrDefault(defaults)
    }

    fun saveAnalytics(analytics: Map<AudioDeviceId, DeviceAnalytics>) {
        val root = JSONObject()
        analytics.forEach { (id, a) ->
            val obj = JSONObject().apply {
                put("dayKey", a.dayKey.ifBlank { LocalDate.now().toString() })
                put("connectCount", a.connectCount)
                put("disconnectCount", a.disconnectCount)
                put("totalSessionsCount", a.totalSessionsCount)
                a.firstSessionDurationMs?.let { put("firstSessionDurationMs", it) }
                put("total24hConnectedMs", a.total24hConnectedMs)
                put("weakSignalDrops", a.weakSignalDrops)
                put("suddenDisconnects", a.suddenDisconnects)
                put("manualDisconnects", a.manualDisconnects)
                a.lastDisconnectReason?.let { put("lastDisconnectReason", it.name) }
            }
            root.put(id.name, obj)
        }
        prefs.edit().putString(KEY_ANALYTICS_JSON, root.toString()).apply()
    }

    fun loadHourlyActivity(): List<HourlyActivityPoint> {
        val today = LocalDate.now().toString()
        val savedDay = prefs.getString(KEY_ACTIVITY_DAY, null)
        val raw = prefs.getString(KEY_ACTIVITY_JSON, null)
        if (savedDay != today || raw.isNullOrBlank()) {
            return (0..23).map { HourlyActivityPoint(hour = it) }
        }
        return runCatching {
            val arr = JSONArray(raw)
            val map = mutableMapOf<Int, HourlyActivityPoint>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val h = obj.getInt("hour").coerceIn(0, 23)
                val devName = obj.optString("primaryDeviceId", "")
                val dev = AudioDeviceId.entries.firstOrNull { it.name == devName }
                map[h] = HourlyActivityPoint(
                    hour = h,
                    connectedTicks = obj.optInt("connectedTicks", 0),
                    lastVolumePercent = obj.optInt("lastVolumePercent", 0),
                    primaryDeviceId = dev
                )
            }
            (0..23).map { map[it] ?: HourlyActivityPoint(hour = it) }
        }.getOrDefault((0..23).map { HourlyActivityPoint(hour = it) })
    }

    fun saveHourlyActivity(points: List<HourlyActivityPoint>) {
        val arr = JSONArray()
        points.forEach { p ->
            val obj = JSONObject().apply {
                put("hour", p.hour)
                put("connectedTicks", p.connectedTicks)
                put("lastVolumePercent", p.lastVolumePercent)
                p.primaryDeviceId?.let { put("primaryDeviceId", it.name) }
            }
            arr.put(obj)
        }
        prefs.edit()
            .putString(KEY_ACTIVITY_DAY, LocalDate.now().toString())
            .putString(KEY_ACTIVITY_JSON, arr.toString())
            .apply()
    }
}
