package com.joybeat.companion.data.model

import androidx.annotation.DrawableRes
import com.joybeat.companion.R

enum class AudioDeviceId(
    val displayName: String,
    val shortName: String,
    val brand: String,
    val subtitle: String,
    val transportLabel: String,
    val isWired: Boolean,
    val matchKeywords: List<String>,
    @DrawableRes val primaryDrawable: Int,
    @DrawableRes val fallbackDrawable: Int,
    val accentHex: Long
) {
    ZEB_THUNDER(
        displayName = "Zebronics Zeb-Thunder",
        shortName = "Zeb-Thunder",
        brand = "Zebronics",
        subtitle = "Over-ear wireless headphone",
        transportLabel = "Bluetooth A2DP",
        isWired = false,
        matchKeywords = listOf("zeb", "thunder", "zeb-thunder", "zebronics"),
        primaryDrawable = R.drawable.ic_device_zeb_thunder,
        fallbackDrawable = R.drawable.ic_device_zeb_thunder_fallback,
        accentHex = 0xFF2EC4B6
    ),
    NORD_BUDS_3R(
        displayName = "OnePlus Nord Buds 3r",
        shortName = "Nord Buds 3r",
        brand = "OnePlus",
        subtitle = "True wireless earbuds",
        transportLabel = "Bluetooth TWS",
        isWired = false,
        matchKeywords = listOf("nord buds", "oneplus", "3r", "buds 3r"),
        primaryDrawable = R.drawable.ic_device_nord_buds,
        fallbackDrawable = R.drawable.ic_device_nord_buds_fallback,
        accentHex = 0xFF22C55E
    ),
    MAKPOWER_WIRED(
        displayName = "Makpower",
        shortName = "Makpower",
        brand = "Makpower",
        subtitle = "3.5mm wired earphones",
        transportLabel = "3.5mm Analog",
        isWired = true,
        matchKeywords = listOf("makpower", "wired", "headset"),
        primaryDrawable = R.drawable.ic_device_makpower,
        fallbackDrawable = R.drawable.ic_device_makpower,
        accentHex = 0xFF38BDF8
    )
}

enum class JoybeatSection(val label: String) {
    DEVICES("Devices"),
    TELEMETRY("Graphs"),
    LOGS("Logs"),
    DIAGNOSTICS("Diagnostics")
}

enum class ConnectionState(val label: String) {
    CONNECTED("Connected"),
    PAIRED_IDLE("Paired · Idle"),
    DISCONNECTED("Disconnected")
}

enum class DisconnectReason(val label: String) {
    WEAK_SIGNAL("Weak Signal / Range Drop"),
    SUDDEN("Sudden / Abrupt Disconnect"),
    MANUAL("Manual")
}

/**
 * Independent per-device analytics persisted across app restarts and scoped
 * to the current 24-hour calendar day for duration metrics.
 */
data class DeviceAnalytics(
    val deviceId: AudioDeviceId,
    val dayKey: String = "",
    val connectCount: Int = 0,
    val disconnectCount: Int = 0,
    val totalSessionsCount: Int = 0,
    val firstSessionDurationMs: Long? = null,
    val total24hConnectedMs: Long = 0L,
    val activeSessionStartMs: Long? = null,
    val weakSignalDrops: Int = 0,
    val suddenDisconnects: Int = 0,
    val manualDisconnects: Int = 0,
    val lastDisconnectReason: DisconnectReason? = null
) {
    fun effective24hConnectedMs(nowMs: Long): Long {
        val activeElapsed = activeSessionStartMs?.let { (nowMs - it).coerceAtLeast(0L) } ?: 0L
        return total24hConnectedMs + activeElapsed
    }

    fun effectiveFirstSessionMs(nowMs: Long): Long? {
        return firstSessionDurationMs ?: activeSessionStartMs?.let { (nowMs - it).coerceAtLeast(0L) }
    }
}

data class DeviceTelemetry(
    val id: AudioDeviceId,
    val connectionState: ConnectionState = ConnectionState.DISCONNECTED,
    val isPrimaryOutput: Boolean = false,
    val volumePercent: Int? = null,
    val volumeSteps: String = "--",
    val batteryPercent: Int? = null,
    val rssiDbm: Int? = null,
    val signalQualityLabel: String = if (id.isWired) "Wired / N/A" else "--",
    val signalBars: Int = if (id.isWired) -1 else 0,
    val sampleRateHz: Int? = null,
    val hardwareAddress: String? = null,
    val lastSeenEpochMs: Long? = null
) {
    val isConnected: Boolean
        get() = connectionState == ConnectionState.CONNECTED

    val volumeDisplayText: String
        get() = when {
            !isConnected -> "--"
            volumePercent != null -> "$volumePercent%"
            else -> "--"
        }

    val batteryDisplayText: String
        get() = when {
            id.isWired -> "N/A"
            !isConnected -> "--"
            batteryPercent != null -> "$batteryPercent%"
            else -> "--"
        }

    val signalDisplayText: String
        get() = when {
            id.isWired -> "Wired / N/A"
            !isConnected -> "--"
            rssiDbm != null -> "$rssiDbm dBm ($signalQualityLabel)"
            else -> signalQualityLabel
        }
}

/** Hourly telemetry bucket for the real-time 24-hour activity graph. */
data class HourlyActivityPoint(
    val hour: Int, // 0..23
    val connectedTicks: Int = 0,
    val lastVolumePercent: Int = 0,
    val primaryDeviceId: AudioDeviceId? = null
)

data class UnknownDeviceAlertState(
    val detectedName: String,
    val address: String? = null,
    val rssiDbm: Int? = null,
    val detectedAtMs: Long = System.currentTimeMillis(),
    val message: String = "Srikn, this is not your device"
)

enum class LogSeverity(val label: String) {
    INFO("Info"),
    CONNECTED("Connected"),
    DISCONNECTED("Disconnected"),
    SCAN("Scan"),
    PERMISSION("Permission"),
    UNKNOWN("Unknown")
}

data class LogEntry(
    val id: Long,
    val timestampMs: Long,
    val severity: LogSeverity,
    val deviceName: String,
    val detail: String,
    val sessionDurationMs: Long? = null,
    val disconnectReason: DisconnectReason? = null
)

enum class LogFilter(val label: String) {
    ALL("All"),
    CONNECTION("Connections"),
    SCAN("Scans"),
    UNKNOWN("Alerts"),
    SYSTEM("System")
}

data class SolarSnapshot(
    val sunriseMinutes: Int,
    val sunsetMinutes: Int,
    val noonMinutes: Int,
    val currentMinutes: Int,
    val sunriseLabel: String,
    val sunsetLabel: String,
    val solarNoonLabel: String,
    val currentLabel: String,
    val dayProgress: Float,
    val isDaytime: Boolean,
    val daylightDurationLabel: String,
    val elapsedDaylightLabel: String,
    val remainingDaylightLabel: String,
    val locationLabel: String,
    val isFallbackLocation: Boolean
)

data class PermissionState(
    val bluetoothConnectGranted: Boolean = false,
    val bluetoothScanGranted: Boolean = false,
    val notificationsGranted: Boolean = false,
    val coarseLocationGranted: Boolean = false
) {
    val hasBluetoothPermissions: Boolean
        get() = bluetoothConnectGranted && bluetoothScanGranted
}

data class JoybeatUiState(
    val devices: Map<AudioDeviceId, DeviceTelemetry> = AudioDeviceId.entries.associateWith {
        DeviceTelemetry(
            id = it,
            signalQualityLabel = if (it.isWired) "Wired / N/A" else "--",
            signalBars = if (it.isWired) -1 else 0
        )
    },
    val analytics: Map<AudioDeviceId, DeviceAnalytics> = AudioDeviceId.entries.associateWith {
        DeviceAnalytics(deviceId = it)
    },
    val hourlyActivity: List<HourlyActivityPoint> = (0..23).map { HourlyActivityPoint(hour = it) },
    val selectedDevice: AudioDeviceId = AudioDeviceId.ZEB_THUNDER,
    val primaryDevice: AudioDeviceId? = null,
    val isScanning: Boolean = false,
    val autoScanEnabled: Boolean = true,
    val autoSlideEnabled: Boolean = true,
    val autoSlidePausedReason: String? = null,
    val isNightMode: Boolean = true,
    val lastScanEpochMs: Long? = null,
    val lastTickEpochMs: Long = System.currentTimeMillis(),
    val bluetoothEnabled: Boolean = false,
    val mediaStreamVolumePercent: Int = 0,
    val mediaStreamStepLabel: String = "--",
    val solar: SolarSnapshot? = null,
    val logs: List<LogEntry> = emptyList(),
    val logFilter: LogFilter = LogFilter.ALL,
    val permissions: PermissionState = PermissionState(),
    val popupDevice: AudioDeviceId? = null,
    val unknownDeviceAlert: UnknownDeviceAlertState? = null,
    val lastPurgedCount: Int = 0,
    val statusMessage: String? = null
)

fun formatDurationShort(durationMs: Long?): String {
    if (durationMs == null || durationMs <= 0L) return "--"
    val totalSeconds = durationMs / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return when {
        hours > 0L -> "${hours}h ${minutes}m"
        minutes > 0L -> "${minutes}m ${seconds}s"
        else -> "${seconds}s"
    }
}
