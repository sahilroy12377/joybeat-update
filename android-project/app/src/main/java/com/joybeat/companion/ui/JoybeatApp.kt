package com.joybeat.companion.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.joybeat.companion.data.model.DeviceTelemetry
import com.joybeat.companion.data.model.JoybeatSection
import com.joybeat.companion.ui.components.ActivityTimelineGraph
import com.joybeat.companion.ui.components.DevicesOverviewSection
import com.joybeat.companion.ui.components.DiagnosticsSection
import com.joybeat.companion.ui.components.FloatingDevicePopupOverlay
import com.joybeat.companion.ui.components.JoybeatWordmark
import com.joybeat.companion.ui.components.LogSection
import com.joybeat.companion.ui.components.ScanRadarButton
import com.joybeat.companion.ui.components.SunriseSunsetGraph
import com.joybeat.companion.ui.components.TelemetrySection
import com.joybeat.companion.ui.components.UnknownDeviceAlertOverlay
import com.joybeat.companion.ui.theme.JoybeatColors
import com.joybeat.companion.ui.theme.JoybeatTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun JoybeatApp(
    viewModel: JoybeatViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    JoybeatTheme(isNightMode = state.isNightMode) {
        JoybeatScreenContent(state = state, viewModel = viewModel)
    }
}

@Composable
private fun JoybeatScreenContent(
    state: com.joybeat.companion.data.model.JoybeatUiState,
    viewModel: JoybeatViewModel
) {
    val palette = JoybeatColors
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val sections = JoybeatSection.entries
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { sections.size })
    val logScrollState = rememberScrollState()
    val lifecycleOwner = LocalLifecycleOwner.current

    val requiredPermissions = remember {
        buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Manifest.permission.BLUETOOTH_CONNECT)
                add(Manifest.permission.BLUETOOTH_SCAN)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
        }.toTypedArray()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.onPermissionsUpdated()
    }

    // Sync solar arc, telemetry, and 48h retention on every ON_RESUME
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.syncOnResume()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        permissionLauncher.launch(requiredPermissions)
    }

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeStatusMessage()
        }
    }

    // Auto-Slide smoothly pauses on user touch/drag, log scrolling, floating pop-up, or unknown alert
    val pauseReason = when {
        !state.autoSlideEnabled -> null
        state.popupDevice != null -> "Paused · Overlay open"
        state.unknownDeviceAlert != null -> "Paused · Alert open"
        pagerState.isScrollInProgress -> "Paused · Touch"
        logScrollState.isScrollInProgress -> "Paused · Scrolling logs"
        else -> null
    }

    LaunchedEffect(state.autoSlideEnabled, pauseReason, pagerState.currentPage) {
        viewModel.updateAutoSlidePause(pauseReason)
        if (state.autoSlideEnabled && pauseReason == null) {
            delay(7000L)
            val next = (pagerState.currentPage + 1) % sections.size
            pagerState.animateScrollToPage(next)
        }
    }

    val selectedTelemetry = state.devices[state.selectedDevice] ?: DeviceTelemetry(state.selectedDevice)
    val popupTelemetry = state.popupDevice?.let { state.devices[it] ?: DeviceTelemetry(it) }

    Box(modifier = Modifier.fillMaxSize().background(palette.bg)) {
        Scaffold(
            containerColor = palette.bg,
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .statusBarsPadding()
            ) {
                // Top Bar: Brand + Night/Day Mode Toggle + Radar Scan Button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    JoybeatWordmark()
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(palette.surfaceElevated)
                                .border(1.dp, palette.glassBorder, CircleShape)
                                .clickable { viewModel.toggleNightMode() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (state.isNightMode) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = if (state.isNightMode) "Switch to Day Mode" else "Switch to Night Mode",
                                tint = palette.textPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        ScanRadarButton(
                            isScanning = state.isScanning,
                            onClick = { viewModel.startScan(isAuto = false) }
                        )
                    }
                }

                // 4-Section Side-Slide Tab Bar + Auto-Slide Toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    sections.forEachIndexed { idx, section ->
                        val active = pagerState.currentPage == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) palette.teal else palette.surface)
                                .border(1.dp, if (active) palette.teal else palette.glassBorder, RoundedCornerShape(10.dp))
                                .clickable { scope.launch { pagerState.animateScrollToPage(idx) } }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = section.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) palette.onTeal else palette.textSecondary,
                                maxLines = 1
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (state.autoSlideEnabled) palette.teal.copy(alpha = 0.16f) else palette.surface)
                            .border(1.dp, if (state.autoSlideEnabled) palette.teal else palette.glassBorder, RoundedCornerShape(10.dp))
                            .clickable { viewModel.toggleAutoSlide() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (state.autoSlideEnabled && pauseReason == null) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Toggle Auto-Slide",
                            tint = if (state.autoSlideEnabled) palette.teal else palette.textMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Smooth Horizontal Side-Slide Pager preserving ALL 4 separate sections
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    val sectionScroll = rememberScrollState()
                    val pageScroll = if (page == JoybeatSection.LOGS.ordinal) logScrollState else sectionScroll
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(pageScroll)
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        when (sections[page]) {
                            JoybeatSection.DEVICES -> {
                                DevicesOverviewSection(
                                    selectedDevice = state.selectedDevice,
                                    devices = state.devices,
                                    analytics = state.analytics,
                                    nowMs = state.lastTickEpochMs,
                                    onSelect = viewModel::selectDevice,
                                    onInspectOverlay = viewModel::showOverlayFor
                                )
                            }
                            JoybeatSection.TELEMETRY -> {
                                TelemetrySection(
                                    telemetry = selectedTelemetry,
                                    systemStreamVolumePercent = state.mediaStreamVolumePercent,
                                    systemStreamStepLabel = state.mediaStreamStepLabel
                                )
                                state.solar?.let { solar ->
                                    SunriseSunsetGraph(solar = solar)
                                }
                                ActivityTimelineGraph(
                                    points = state.hourlyActivity,
                                    lastTickEpochMs = state.lastTickEpochMs
                                )
                            }
                            JoybeatSection.LOGS -> {
                                LogSection(
                                    logs = state.logs,
                                    activeFilter = state.logFilter,
                                    lastPurgedCount = state.lastPurgedCount,
                                    onFilterSelected = viewModel::setLogFilter,
                                    onClearLogs = viewModel::clearLogs
                                )
                            }
                            JoybeatSection.DIAGNOSTICS -> {
                                DiagnosticsSection(
                                    permissions = state.permissions,
                                    bluetoothEnabled = state.bluetoothEnabled,
                                    autoScanEnabled = state.autoScanEnabled,
                                    autoSlideEnabled = state.autoSlideEnabled,
                                    isNightMode = state.isNightMode,
                                    retainedLogsCount = state.logs.size,
                                    purgedLogsCount = state.lastPurgedCount,
                                    onRequestPermissions = { permissionLauncher.launch(requiredPermissions) },
                                    onTriggerScan = { viewModel.startScan(isAuto = false) },
                                    onToggleAutoScan = viewModel::toggleAutoScan,
                                    onToggleAutoSlide = viewModel::toggleAutoSlide,
                                    onToggleNightMode = viewModel::toggleNightMode,
                                    onRunPurge = viewModel::purgeExpiredLogsNow
                                )
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                    }
                }
            }
        }

        FloatingDevicePopupOverlay(
            telemetry = popupTelemetry,
            onDismiss = viewModel::dismissOverlay
        )

        UnknownDeviceAlertOverlay(
            alert = state.unknownDeviceAlert,
            onDismiss = viewModel::dismissUnknownAlert
        )
    }
}
