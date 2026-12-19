package com.joybeat.companion.data

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.LocationManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.joybeat.companion.data.model.AudioDeviceId
import com.joybeat.companion.data.model.ConnectionState
import com.joybeat.companion.data.model.DeviceTelemetry
import com.joybeat.companion.data.model.LogSeverity
import com.joybeat.companion.data.model.PermissionState
import com.joybeat.companion.data.model.SolarSnapshot
import java.util.Locale

data class TelemetrySnapshot(
    val devices: Map<AudioDeviceId, DeviceTelemetry>,
    val primaryDevice: AudioDeviceId?,
    val bluetoothEnabled: Boolean,
    val mediaStreamVolumePercent: Int,
    val mediaStreamStepLabel: String,
    val solar: SolarSnapshot
)

/**
 * Hardware telemetry engine reading real Android AudioManager, AudioDeviceInfo,
 * BluetoothAdapter/A2DP/Headset profiles, RSSI discovery events, and LocationManager.
 * Detects unknown Bluetooth/audio devices outside the 3 known Joybeat devices.
 *
 * Strict rule: Never fabricates "100%" volume or fake signal when disconnected.
 */
class AudioTelemetryEngine(
    private val context: Context,
    private val onSnapshotChanged: (TelemetrySnapshot) -> Unit,
    private val onDeviceEvent: (AudioDeviceId?, LogSeverity, String) -> Unit,
    private val onUnknownDeviceDetected: (String, String?, Int?) -> Unit
) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager?.adapter
    private val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

    private var a2dpProxy: BluetoothA2dp? = null
    private var headsetProxy: BluetoothHeadset? = null
    private val rssiCache = mutableMapOf<String, Int>()
    private val lastDeviceRssi = mutableMapOf<AudioDeviceId, Int>()
    private val seenCache = mutableMapOf<AudioDeviceId, Long>()
    private val alertedUnknowns = mutableSetOf<String>()
    private var registered = false

    private val profileListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            when (profile) {
                BluetoothProfile.A2DP -> a2dpProxy = proxy as BluetoothA2dp
                BluetoothProfile.HEADSET -> headsetProxy = proxy as BluetoothHeadset
            }
            emitSnapshot()
        }

        override fun onServiceDisconnected(profile: Int) {
            when (profile) {
                BluetoothProfile.A2DP -> a2dpProxy = null
                BluetoothProfile.HEADSET -> headsetProxy = null
            }
            emitSnapshot()
        }
    }

    private val audioDeviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
            addedDevices.forEach { info ->
                val isExternalAudio = info.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    info.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                    info.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                    info.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                    info.type == AudioDeviceInfo.TYPE_USB_HEADSET
                val mapped = mapAudioDeviceInfo(info)
                val productName = info.productName.toString().trim()
                if (mapped != null) {
                    onDeviceEvent(
                        mapped,
                        LogSeverity.CONNECTED,
                        "Audio route attached (${productName.ifBlank { mapped.transportLabel }})"
                    )
                } else if (isExternalAudio && productName.isNotBlank()) {
                    maybeAlertUnknown(productName, null, null)
                }
            }
            emitSnapshot()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
            removedDevices.forEach { info ->
                val mapped = mapAudioDeviceInfo(info)
                if (mapped != null) {
                    onDeviceEvent(mapped, LogSeverity.DISCONNECTED, "Audio route detached")
                }
            }
            emitSnapshot()
        }
    }

    private val systemReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            when (intent.action) {
                "android.media.VOLUME_CHANGED_ACTION" -> {
                    val stream = intent.getIntExtra("android.media.EXTRA_VOLUME_STREAM_TYPE", -1)
                    if (stream == AudioManager.STREAM_MUSIC) {
                        emitSnapshot()
                    }
                }
                Intent.ACTION_HEADSET_PLUG -> {
                    val state = intent.getIntExtra("state", 0)
                    val mic = intent.getIntExtra("microphone", 0) == 1
                    if (state == 1) {
                        onDeviceEvent(
                            AudioDeviceId.MAKPOWER_WIRED,
                            LogSeverity.CONNECTED,
                            if (mic) "3.5mm jack inserted (TRRS with mic)" else "3.5mm jack inserted (TRS)"
                        )
                    } else {
                        onDeviceEvent(AudioDeviceId.MAKPOWER_WIRED, LogSeverity.DISCONNECTED, "3.5mm jack unplugged")
                    }
                    emitSnapshot()
                }
                BluetoothDevice.ACTION_ACL_CONNECTED -> {
                    val device = extractBluetoothDevice(intent)
                    val name = safeDeviceName(device)
                    val mapped = matchDeviceByName(name)
                    if (mapped != null) {
                        onDeviceEvent(mapped, LogSeverity.CONNECTED, "ACL link active ($name)")
                    } else {
                        maybeAlertUnknown(name, safeDeviceAddress(device), device?.address?.let { rssiCache[it] })
                    }
                    emitSnapshot()
                }
                BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                    val device = extractBluetoothDevice(intent)
                    val name = safeDeviceName(device)
                    val mapped = matchDeviceByName(name)
                    if (mapped != null) {
                        onDeviceEvent(mapped, LogSeverity.DISCONNECTED, "ACL link closed ($name)")
                    }
                    emitSnapshot()
                }
                BluetoothDevice.ACTION_FOUND -> {
                    val device = extractBluetoothDevice(intent)
                    val rssi = intent.getShortExtra(BluetoothDevice.EXTRA_RSSI, Short.MIN_VALUE)
                    if (device != null && rssi != Short.MIN_VALUE) {
                        rssiCache[device.address] = rssi.toInt()
                        val name = safeDeviceName(device)
                        val mapped = matchDeviceByName(name)
                        if (mapped != null) {
                            lastDeviceRssi[mapped] = rssi.toInt()
                            onDeviceEvent(
                                mapped,
                                LogSeverity.SCAN,
                                "Measured signal $rssi dBm (${classifyRssi(rssi.toInt()).first})"
                            )
                        } else if (name != "Bluetooth Audio" && name != "Unknown device" && rssi >= -70) {
                            maybeAlertUnknown(name, safeDeviceAddress(device), rssi.toInt())
                        }
                        emitSnapshot()
                    }
                }
                BluetoothAdapter.ACTION_STATE_CHANGED -> {
                    val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                    if (state == BluetoothAdapter.STATE_ON) {
                        onDeviceEvent(null, LogSeverity.INFO, "Bluetooth adapter turned on")
                        bindBluetoothProfiles()
                    } else if (state == BluetoothAdapter.STATE_OFF) {
                        onDeviceEvent(null, LogSeverity.INFO, "Bluetooth adapter turned off")
                    }
                    emitSnapshot()
                }
                BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED -> {
                    emitSnapshot()
                }
            }
        }
    }

    fun start() {
        if (registered) return
        registered = true

        audioManager.registerAudioDeviceCallback(audioDeviceCallback, null)

        val filter = IntentFilter().apply {
            addAction("android.media.VOLUME_CHANGED_ACTION")
            addAction(Intent.ACTION_HEADSET_PLUG)
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
        }
        ContextCompat.registerReceiver(context, systemReceiver, filter, ContextCompat.RECEIVER_EXPORTED)
        bindBluetoothProfiles()
        emitSnapshot()
    }

    fun stop() {
        if (!registered) return
        registered = false
        runCatching { audioManager.unregisterAudioDeviceCallback(audioDeviceCallback) }
        runCatching { context.unregisterReceiver(systemReceiver) }
        runCatching {
            a2dpProxy?.let { bluetoothAdapter?.closeProfileProxy(BluetoothProfile.A2DP, it) }
            headsetProxy?.let { bluetoothAdapter?.closeProfileProxy(BluetoothProfile.HEADSET, it) }
        }
        a2dpProxy = null
        headsetProxy = null
    }

    fun getLastKnownRssi(deviceId: AudioDeviceId): Int? = lastDeviceRssi[deviceId]

    fun clearUnknownAlertCache() {
        alertedUnknowns.clear()
    }

    fun readPermissionState(): PermissionState {
        val btConnect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            hasPermission(Manifest.permission.BLUETOOTH_CONNECT)
        } else true
        val btScan = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            hasPermission(Manifest.permission.BLUETOOTH_SCAN)
        } else true
        val notif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            hasPermission(Manifest.permission.POST_NOTIFICATIONS)
        } else true
        val location = hasPermission(Manifest.permission.ACCESS_COARSE_LOCATION)

        return PermissionState(
            bluetoothConnectGranted = btConnect,
            bluetoothScanGranted = btScan,
            notificationsGranted = notif,
            coarseLocationGranted = location
        )
    }

    fun bindBluetoothProfiles() {
        val adapter = bluetoothAdapter ?: return
        if (!adapter.isEnabled) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !hasPermission(Manifest.permission.BLUETOOTH_CONNECT)) {
            return
        }
        runCatching {
            if (a2dpProxy == null) {
                adapter.getProfileProxy(context, profileListener, BluetoothProfile.A2DP)
            }
            if (headsetProxy == null) {
                adapter.getProfileProxy(context, profileListener, BluetoothProfile.HEADSET)
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun triggerScan(): String {
        val permissions = readPermissionState()
        alertedUnknowns.clear()
        val snapshot = collectSnapshot()
        onSnapshotChanged(snapshot)

        val adapter = bluetoothAdapter
        if (adapter == null) {
            return "Bluetooth hardware unavailable · Refreshed wired audio state"
        }
        if (!permissions.bluetoothScanGranted || !permissions.bluetoothConnectGranted) {
            return "Grant Bluetooth permissions to discover RSSI and wireless headsets"
        }
        if (!adapter.isEnabled) {
            return "Bluetooth is off · Checked wired 3.5mm port"
        }

        return try {
            if (adapter.isDiscovering) {
                adapter.cancelDiscovery()
            }
            val started = adapter.startDiscovery()
            if (started) {
                "Scanning nearby audio links & active routes"
            } else {
                "Refreshed connected audio profiles"
            }
        } catch (_: SecurityException) {
            "Bluetooth scan permission required"
        }
    }

    fun emitSnapshot() {
        onSnapshotChanged(collectSnapshot())
    }

    @SuppressLint("MissingPermission")
    fun collectSnapshot(): TelemetrySnapshot {
        val perms = readPermissionState()
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, maxVol)
        val volumePercent = ((curVol.toFloat() / maxVol.toFloat()) * 100f).toInt()
        val stepLabel = "$curVol/$maxVol"

        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val wiredInfo = outputs.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                it.type == AudioDeviceInfo.TYPE_USB_HEADSET
        }
        val btOutputInfos = outputs.filter {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    (it.type == AudioDeviceInfo.TYPE_BLE_HEADSET || it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER))
        }

        val btEnabled = bluetoothAdapter?.isEnabled == true
        val connectedBtDevices = mutableListOf<BluetoothDevice>()
        val bondedBtDevices = mutableListOf<BluetoothDevice>()

        if (btEnabled && perms.bluetoothConnectGranted) {
            runCatching { bondedBtDevices.addAll(bluetoothAdapter?.bondedDevices.orEmpty()) }
            runCatching { a2dpProxy?.connectedDevices?.let { connectedBtDevices.addAll(it) } }
            runCatching { headsetProxy?.connectedDevices?.let { connectedBtDevices.addAll(it) } }

            // Check any currently connected Bluetooth audio device outside the 3 known devices
            connectedBtDevices.forEach { btDev ->
                val name = safeDeviceName(btDev)
                if (matchDeviceByName(name) == null && name != "Unknown device") {
                    maybeAlertUnknown(name, safeDeviceAddress(btDev), rssiCache[btDev.address])
                }
            }
        }

        val nowMs = System.currentTimeMillis()
        val telemetryMap = mutableMapOf<AudioDeviceId, DeviceTelemetry>()
        var detectedPrimary: AudioDeviceId? = null

        for (deviceId in AudioDeviceId.entries) {
            if (deviceId.isWired) {
                val isPlugged = wiredInfo != null
                if (isPlugged) {
                    seenCache[deviceId] = nowMs
                    if (detectedPrimary == null) detectedPrimary = deviceId
                }
                val sampleRate = wiredInfo?.sampleRates?.maxOrNull()?.takeIf { it > 0 }
                telemetryMap[deviceId] = DeviceTelemetry(
                    id = deviceId,
                    connectionState = if (isPlugged) ConnectionState.CONNECTED else ConnectionState.DISCONNECTED,
                    isPrimaryOutput = false,
                    volumePercent = if (isPlugged) volumePercent else null,
                    volumeSteps = if (isPlugged) stepLabel else "--",
                    batteryPercent = null,
                    rssiDbm = null,
                    signalQualityLabel = "Wired / N/A",
                    signalBars = -1,
                    sampleRateHz = if (isPlugged) sampleRate else null,
                    hardwareAddress = null,
                    lastSeenEpochMs = seenCache[deviceId]
                )
            } else {
                val matchedConnectedBt = connectedBtDevices.firstOrNull {
                    matchDeviceByName(safeDeviceName(it)) == deviceId
                }
                val matchedOutputInfo = btOutputInfos.firstOrNull {
                    matchDeviceByName(it.productName.toString()) == deviceId
                }
                val matchedBondedBt = bondedBtDevices.firstOrNull {
                    matchDeviceByName(safeDeviceName(it)) == deviceId
                }

                val isConnected = matchedConnectedBt != null || matchedOutputInfo != null
                val btRef = matchedConnectedBt ?: matchedBondedBt
                val rssi = btRef?.address?.let { rssiCache[it] }
                if (rssi != null) lastDeviceRssi[deviceId] = rssi
                val battery = if (isConnected) readBluetoothBatteryLevel(btRef) else null

                if (isConnected) {
                    seenCache[deviceId] = nowMs
                    if (detectedPrimary == null) detectedPrimary = deviceId
                }

                val (sigLabel, sigBars) = when {
                    !isConnected -> "--" to 0
                    rssi != null -> classifyRssi(rssi)
                    else -> "Link active" to 3
                }

                val state = when {
                    isConnected -> ConnectionState.CONNECTED
                    matchedBondedBt != null -> ConnectionState.PAIRED_IDLE
                    else -> ConnectionState.DISCONNECTED
                }

                val sampleRate = matchedOutputInfo?.sampleRates?.maxOrNull()?.takeIf { it > 0 }

                telemetryMap[deviceId] = DeviceTelemetry(
                    id = deviceId,
                    connectionState = state,
                    isPrimaryOutput = false,
                    volumePercent = if (isConnected) volumePercent else null,
                    volumeSteps = if (isConnected) stepLabel else "--",
                    batteryPercent = battery,
                    rssiDbm = if (isConnected) rssi else null,
                    signalQualityLabel = sigLabel,
                    signalBars = sigBars,
                    sampleRateHz = if (isConnected) sampleRate else null,
                    hardwareAddress = if (perms.bluetoothConnectGranted) btRef?.address else null,
                    lastSeenEpochMs = seenCache[deviceId]
                )
            }
        }

        if (detectedPrimary != null) {
            telemetryMap[detectedPrimary]?.let { current ->
                telemetryMap[detectedPrimary] = current.copy(isPrimaryOutput = true)
            }
        }

        val solar = computeSolarWithLocation(perms.coarseLocationGranted)

        return TelemetrySnapshot(
            devices = telemetryMap,
            primaryDevice = detectedPrimary,
            bluetoothEnabled = btEnabled,
            mediaStreamVolumePercent = volumePercent,
            mediaStreamStepLabel = stepLabel,
            solar = solar
        )
    }

    private fun maybeAlertUnknown(name: String, address: String?, rssi: Int?) {
        val key = address ?: name.lowercase(Locale.ROOT)
        if (alertedUnknowns.add(key)) {
            onUnknownDeviceDetected(name, address, rssi)
        }
    }

    @SuppressLint("MissingPermission")
    private fun computeSolarWithLocation(hasLocationPermission: Boolean): SolarSnapshot {
        if (!hasLocationPermission || locationManager == null) {
            return SolarCalculator.compute()
        }
        val bestLocation = runCatching {
            val providers = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
            providers.mapNotNull { provider ->
                if (locationManager.isProviderEnabled(provider)) {
                    locationManager.getLastKnownLocation(provider)
                } else null
            }.maxByOrNull { it.time }
        }.getOrNull()

        return if (bestLocation != null) {
            SolarCalculator.compute(
                latitude = bestLocation.latitude,
                longitude = bestLocation.longitude,
                locationLabel = String.format(Locale.US, "%.2f°, %.2f°", bestLocation.latitude, bestLocation.longitude)
            )
        } else {
            SolarCalculator.compute()
        }
    }

    private fun mapAudioDeviceInfo(info: AudioDeviceInfo): AudioDeviceId? {
        return when (info.type) {
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_USB_HEADSET -> AudioDeviceId.MAKPOWER_WIRED
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> matchDeviceByName(info.productName.toString())
            else -> null
        }
    }

    private fun matchDeviceByName(rawName: String?): AudioDeviceId? {
        if (rawName.isNullOrBlank()) return null
        val normalized = rawName.lowercase(Locale.ROOT)
        return AudioDeviceId.entries.firstOrNull { device ->
            !device.isWired && device.matchKeywords.any { kw -> normalized.contains(kw) }
        }
    }

    @SuppressLint("MissingPermission")
    private fun safeDeviceName(device: BluetoothDevice?): String {
        if (device == null) return "Unknown device"
        return try {
            device.name ?: "Bluetooth Audio"
        } catch (_: SecurityException) {
            "Bluetooth Audio"
        }
    }

    @SuppressLint("MissingPermission")
    private fun safeDeviceAddress(device: BluetoothDevice?): String? {
        if (device == null) return null
        return try {
            device.address
        } catch (_: SecurityException) {
            null
        }
    }

    private fun readBluetoothBatteryLevel(device: BluetoothDevice?): Int? {
        if (device == null) return null
        return runCatching {
            val method = device.javaClass.getMethod("getBatteryLevel")
            val result = method.invoke(device) as? Int
            result?.takeIf { it in 0..100 }
        }.getOrNull()
    }

    private fun classifyRssi(rssiDbm: Int): Pair<String, Int> = when {
        rssiDbm >= -55 -> "Strong" to 4
        rssiDbm >= -67 -> "Good" to 3
        rssiDbm >= -78 -> "Fair" to 2
        else -> "Weak" to 1
    }

    private fun extractBluetoothDevice(intent: Intent): BluetoothDevice? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }
    }

    private fun hasPermission(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }
}
In AudioTelemetryEngine.kt, find EVERY occurrence of LocationManager? (not just lines 460-461) and replace unsafe calls with safe calls (?.), return the complete updated AudioTelemetryEngine.kt file only.
