package com.joybeat.companion.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.joybeat.companion.data.AudioTelemetryEngine
import com.joybeat.companion.data.JoybeatStore
import com.joybeat.companion.data.TelemetrySnapshot
import com.joybeat.companion.data.model.AudioDeviceId
import com.joybeat.companion.data.model.DeviceAnalytics
import com.joybeat.companion.data.model.DisconnectReason
import com.joybeat.companion.data.model.JoybeatUiState
import com.joybeat.companion.data.model.LogEntry
import com.joybeat.companion.data.model.LogFilter
import com.joybeat.companion.data.model.LogSeverity
import com.joybeat.companion.data.model.UnknownDeviceAlertState
import com.joybeat.companion.data.model.formatDurationShort
import com.joybeat.companion.service.JoybeatNotificationHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.util.concurrent.atomic.AtomicLong

class JoybeatViewModel(application: Application) : AndroidViewModel(application) {

    private val store = JoybeatStore(application)
    private val nextLogId: AtomicLong
    private var previousConnected = emptySet<AudioDeviceId>()
    private var autoScanTriggered = false
    private var lastBluetoothEnabled = false

    private val _uiState = MutableStateFlow(JoybeatUiState())
    val uiState: StateFlow<JoybeatUiState> = _uiState.asStateFlow()

    private val engine = AudioTelemetryEngine(
        context = application,
        onSnapshotChanged = ::handleSnapshot,
        onDeviceEvent = ::handleDeviceEvent,
        onUnknownDeviceDetected = ::handleUnknownDevice
    )

    init {
        val nowMs = System.currentTimeMillis()
        val (retainedLogs, purgedCount) = store.loadAndPurgeLogs(nowMs)
        val maxExistingId = retainedLogs.maxOfOrNull { it.id } ?: 0L
        nextLogId = AtomicLong(maxExistingId + 1L)

        val savedAnalytics = store.loadAnalytics()
        val savedActivity = store.loadHourlyActivity()
        val nightMode = store.loadNightMode()
        val autoSlide = store.loadAutoSlide()
        val autoScan = store.loadAutoScan()

        _uiState.update {
            it.copy(
                permissions = engine.readPermissionState(),
                logs = retainedLogs,
                lastPurgedCount = purgedCount,
                analytics = savedAnalytics,
                hourlyActivity = savedActivity,
                isNightMode = nightMode,
                autoSlideEnabled = autoSlide,
                autoScanEnabled = autoScan,
                lastTickEpochMs = nowMs
            )
        }

        if (purgedCount > 0) {
            appendLog(null, LogSeverity.INFO, "Auto-deleted $purgedCount log entries older than 48h")
        }
        appendLog(null, LogSeverity.INFO, "Joybeat audio telemetry initialized")
        engine.start()
        startRealtimeTicker()
    }

    fun onPermissionsUpdated() {
        val perms = engine.readPermissionState()
        _uiState.update { it.copy(permissions = perms) }
        if (perms.hasBluetoothPermissions) {
            engine.bindBluetoothProfiles()
            appendLog(null, LogSeverity.PERMISSION, "Bluetooth permissions granted")
        } else {
            appendLog(null, LogSeverity.PERMISSION, "Bluetooth permissions missing · Showing wired & volume state")
        }
        engine.emitSnapshot()
        if (!autoScanTriggered && _uiState.value.autoScanEnabled) {
            autoScanTriggered = true
            startScan(isAuto = true)
        }
    }

    /** Called on Lifecycle.Event.ON_RESUME to sync solar arc, telemetry, and 48h retention immediately. */
    fun syncOnResume() {
        purgeExpiredLogsNow()
        engine.emitSnapshot()
        _uiState.update { it.copy(lastTickEpochMs = System.currentTimeMillis()) }
    }

    fun selectDevice(deviceId: AudioDeviceId) {
        _uiState.update { it.copy(selectedDevice = deviceId) }
    }

    fun toggleNightMode() {
        val next = !_uiState.value.isNightMode
        store.saveNightMode(next)
        _uiState.update {
            it.copy(
                isNightMode = next,
                statusMessage = if (next) "Night Mode enabled" else "Day Mode enabled"
            )
        }
    }

    fun toggleAutoSlide() {
        val next = !_uiState.value.autoSlideEnabled
        store.saveAutoSlide(next)
        _uiState.update {
            it.copy(
                autoSlideEnabled = next,
                autoSlidePausedReason = null,
                statusMessage = if (next) "Auto-slide turned on" else "Auto-slide turned off"
            )
        }
    }

    fun toggleAutoScan() {
        val next = !_uiState.value.autoScanEnabled
        store.saveAutoScan(next)
        _uiState.update {
            it.copy(
                autoScanEnabled = next,
                statusMessage = if (next) "Auto-scan on launch enabled" else "Auto-scan on launch paused"
            )
        }
    }

    fun updateAutoSlidePause(reason: String?) {
        _uiState.update { it.copy(autoSlidePausedReason = reason) }
    }

    fun startScan(isAuto: Boolean = false) {
        if (_uiState.value.isScanning) return
        viewModelScope.launch {
            purgeExpiredLogsNow()
            _uiState.update { it.copy(isScanning = true) }
            val resultMessage = engine.triggerScan()
            appendLog(
                device = null,
                severity = LogSeverity.SCAN,
                detail = if (isAuto) "Auto-scan: $resultMessage" else "Manual scan: $resultMessage"
            )
            delay(1600L)
            engine.emitSnapshot()
            _uiState.update {
                it.copy(
                    isScanning = false,
                    lastScanEpochMs = System.currentTimeMillis(),
                    statusMessage = resultMessage
                )
            }
        }
    }

    fun showOverlayFor(deviceId: AudioDeviceId) {
        _uiState.update { it.copy(popupDevice = deviceId) }
    }

    fun dismissOverlay() {
        _uiState.update { it.copy(popupDevice = null) }
    }

    fun dismissUnknownAlert() {
        _uiState.update { it.copy(unknownDeviceAlert = null) }
    }

    fun setLogFilter(filter: LogFilter) {
        _uiState.update { it.copy(logFilter = filter) }
    }

    fun clearLogs() {
        store.saveLogs(emptyList())
        _uiState.update {
            it.copy(
                logs = emptyList(),
                statusMessage = "Activity log cleared"
            )
        }
    }

    fun purgeExpiredLogsNow() {
        val nowMs = System.currentTimeMillis()
        _uiState.update { state ->
            val retained = store.purgeOldLogs(state.logs, nowMs)
            val purged = (state.logs.size - retained.size).coerceAtLeast(0)
            if (purged > 0) {
                store.saveLogs(retained)
            }
            state.copy(
                logs = retained,
                lastPurgedCount = if (purged > 0) purged else state.lastPurgedCount
            )
        }
    }

    fun consumeStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    private fun handleUnknownDevice(name: String, address: String?, rssi: Int?) {
        val alert = UnknownDeviceAlertState(
            detectedName = name,
            address = address,
            rssiDbm = rssi,
            detectedAtMs = System.currentTimeMillis(),
            message = "Srikn, this is not your device"
        )
        _uiState.update { it.copy(unknownDeviceAlert = alert) }
        val rssiSuffix = rssi?.let { " · $it dBm" } ?: ""
        appendLog(
            device = null,
            severity = LogSeverity.UNKNOWN,
            detail = "Srikn, this is not your device ($name$rssiSuffix)"
        )
    }

    private fun handleSnapshot(snapshot: TelemetrySnapshot) {
        val nowMs = System.currentTimeMillis()
        val today = LocalDate.now().toString()
        val currentConnected = snapshot.devices.values
            .filter { it.isConnected }
            .map { it.id }
            .toSet()

        val newlyConnected = currentConnected - previousConnected
        val newlyDisconnected = previousConnected - currentConnected
        val btJustTurnedOff = lastBluetoothEnabled && !snapshot.bluetoothEnabled
        lastBluetoothEnabled = snapshot.bluetoothEnabled
        previousConnected = currentConnected

        val updatedAnalytics = _uiState.value.analytics.toMutableMap()
        var analyticsChanged = false

        // Roll over daily analytics cleanly when midnight passes
        AudioDeviceId.entries.forEach { id ->
            val existing = updatedAnalytics[id] ?: DeviceAnalytics(deviceId = id, dayKey = today)
            if (existing.dayKey != today) {
                updatedAnalytics[id] = existing.copy(
                    dayKey = today,
                    firstSessionDurationMs = null,
                    total24hConnectedMs = 0L
                )
                analyticsChanged = true
            }
        }

        newlyConnected.forEach { id ->
            val a = updatedAnalytics[id] ?: DeviceAnalytics(deviceId = id, dayKey = today)
            updatedAnalytics[id] = a.copy(
                dayKey = today,
                connectCount = a.connectCount + 1,
                totalSessionsCount = a.totalSessionsCount + 1,
                activeSessionStartMs = nowMs
            )
            analyticsChanged = true
            appendLog(
                device = id,
                severity = LogSeverity.CONNECTED,
                detail = "Session #${a.totalSessionsCount + 1} started (${snapshot.devices[id]?.signalDisplayText ?: "--"})"
            )
        }

        newlyDisconnected.forEach { id ->
            val a = updatedAnalytics[id] ?: DeviceAnalytics(deviceId = id, dayKey = today)
            val sessionMs = a.activeSessionStartMs?.let { (nowMs - it).coerceAtLeast(1000L) }
            val lastRssi = engine.getLastKnownRssi(id)
            val reason = when {
                !id.isWired && btJustTurnedOff -> DisconnectReason.MANUAL
                !id.isWired && lastRssi != null && lastRssi < -75 -> DisconnectReason.WEAK_SIGNAL
                else -> DisconnectReason.SUDDEN
            }

            updatedAnalytics[id] = a.copy(
                dayKey = today,
                disconnectCount = a.disconnectCount + 1,
                activeSessionStartMs = null,
                firstSessionDurationMs = a.firstSessionDurationMs ?: sessionMs,
                total24hConnectedMs = a.total24hConnectedMs + (sessionMs ?: 0L),
                weakSignalDrops = a.weakSignalDrops + if (reason == DisconnectReason.WEAK_SIGNAL) 1 else 0,
                suddenDisconnects = a.suddenDisconnects + if (reason == DisconnectReason.SUDDEN) 1 else 0,
                manualDisconnects = a.manualDisconnects + if (reason == DisconnectReason.MANUAL) 1 else 0,
                lastDisconnectReason = reason
            )
            analyticsChanged = true
            appendLog(
                device = id,
                severity = LogSeverity.DISCONNECTED,
                detail = "Session ended (${formatDurationShort(sessionMs)}) · ${reason.label}",
                sessionDurationMs = sessionMs,
                disconnectReason = reason
            )
        }

        if (analyticsChanged) {
            store.saveAnalytics(updatedAnalytics)
        }

        // Record real-time hourly activity graph bucket
        val hour = LocalTime.now().hour
        val nextActivity = _uiState.value.hourlyActivity.map { point ->
            if (point.hour == hour) {
                point.copy(
                    connectedTicks = point.connectedTicks + if (currentConnected.isNotEmpty()) 1 else 0,
                    lastVolumePercent = snapshot.mediaStreamVolumePercent,
                    primaryDeviceId = snapshot.primaryDevice ?: point.primaryDeviceId
                )
            } else point
        }
        store.saveHourlyActivity(nextActivity)

        _uiState.update { state ->
            val promotedSelected = if (state.primaryDevice == null && snapshot.primaryDevice != null) {
                snapshot.primaryDevice
            } else {
                state.selectedDevice
            }
            state.copy(
                devices = snapshot.devices,
                analytics = updatedAnalytics,
                hourlyActivity = nextActivity,
                primaryDevice = snapshot.primaryDevice,
                selectedDevice = promotedSelected,
                bluetoothEnabled = snapshot.bluetoothEnabled,
                mediaStreamVolumePercent = snapshot.mediaStreamVolumePercent,
                mediaStreamStepLabel = snapshot.mediaStreamStepLabel,
                solar = snapshot.solar,
                lastTickEpochMs = nowMs,
                popupDevice = newlyConnected.firstOrNull() ?: state.popupDevice
            )
        }

        newlyConnected.firstOrNull()?.let { connectedId ->
            snapshot.devices[connectedId]?.let { telemetry ->
                JoybeatNotificationHelper.showConnectedAlert(getApplication(), telemetry)
            }
        }
    }

    private fun handleDeviceEvent(device: AudioDeviceId?, severity: LogSeverity, detail: String) {
        appendLog(device, severity, detail)
    }

    private fun appendLog(
        device: AudioDeviceId?,
        severity: LogSeverity,
        detail: String,
        sessionDurationMs: Long? = null,
        disconnectReason: DisconnectReason? = null
    ) {
        val nowMs = System.currentTimeMillis()
        val entry = LogEntry(
            id = nextLogId.getAndIncrement(),
            timestampMs = nowMs,
            severity = severity,
            deviceName = device?.displayName ?: "Joybeat System",
            detail = detail,
            sessionDurationMs = sessionDurationMs,
            disconnectReason = disconnectReason
        )
        _uiState.update { state ->
            val retained = store.purgeOldLogs(listOf(entry) + state.logs, nowMs).take(120)
            store.saveLogs(retained)
            state.copy(logs = retained)
        }
    }

    /** Real-time 15-second tick driving Solar Arc marker, 24h Activity Graph, and 48h log auto-purge. */
    private fun startRealtimeTicker() {
        viewModelScope.launch {
            while (true) {
                delay(15_000L)
                purgeExpiredLogsNow()
                engine.emitSnapshot()
                _uiState.update { it.copy(lastTickEpochMs = System.currentTimeMillis()) }
            }
        }
    }

    override fun onCleared() {
        engine.stop()
        super.onCleared()
    }
}
