package com.joybeat.companion.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.joybeat.companion.data.model.PermissionState
import com.joybeat.companion.ui.theme.JoybeatColors

@Composable
fun DiagnosticsSection(
    permissions: PermissionState,
    bluetoothEnabled: Boolean,
    autoScanEnabled: Boolean,
    autoSlideEnabled: Boolean,
    isNightMode: Boolean,
    retainedLogsCount: Int,
    purgedLogsCount: Int,
    onRequestPermissions: () -> Unit,
    onTriggerScan: () -> Unit,
    onToggleAutoScan: () -> Unit,
    onToggleAutoSlide: () -> Unit,
    onToggleNightMode: () -> Unit,
    onRunPurge: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = JoybeatColors

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Diagnostics & permissions",
            style = MaterialTheme.typography.titleMedium,
            color = palette.textPrimary
        )

        // Runtime Permissions Status Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(palette.surface)
                .border(1.dp, palette.glassBorder, RoundedCornerShape(20.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PermissionRow("BLUETOOTH_CONNECT", "Required for connected headset telemetry", permissions.bluetoothConnectGranted)
            PermissionRow("BLUETOOTH_SCAN (neverForLocation)", "Discovers RSSI & unknown devices", permissions.bluetoothScanGranted)
            PermissionRow("POST_NOTIFICATIONS", "Android 13+ connection alerts", permissions.notificationsGranted)
            PermissionRow("ACCESS_COARSE_LOCATION", "Optional local sunrise/sunset coords", permissions.coarseLocationGranted)
            PermissionRow("Bluetooth adapter", "System radio state", bluetoothEnabled)

            Button(
                onClick = onRequestPermissions,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.teal,
                    contentColor = palette.onTeal
                )
            ) {
                Text(
                    text = if (permissions.hasBluetoothPermissions) "Re-check permissions" else "Request runtime permissions",
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Controls Card: Auto-Scan, Auto-Slide, Night/Day Mode
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(palette.surface)
                .border(1.dp, palette.glassBorder, RoundedCornerShape(20.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ToggleSettingRow("Auto-scan on launch", "Scans audio links when Joybeat opens", autoScanEnabled, onToggleAutoScan)
            ToggleSettingRow("Auto-slide sections", "Pauses automatically on touch, scroll, or alerts", autoSlideEnabled, onToggleAutoSlide)
            ToggleSettingRow("Night Mode", "Dark glassmorphism vs high-contrast Day Mode", isNightMode, onToggleNightMode)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onTriggerScan,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.surfaceElevated,
                        contentColor = palette.textPrimary
                    )
                ) {
                    Text("Scan now", fontWeight = FontWeight.Medium)
                }
                Button(
                    onClick = onRunPurge,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.surfaceElevated,
                        contentColor = palette.textPrimary
                    )
                ) {
                    Text("Prune >48h", fontWeight = FontWeight.Medium)
                }
            }

            Text(
                text = "Log retention: 48 hours · $retainedLogsCount active · $purgedLogsCount auto-deleted",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textMuted
            )
        }
    }
}

@Composable
private fun PermissionRow(name: String, description: String, granted: Boolean) {
    val palette = JoybeatColors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(text = name, style = MaterialTheme.typography.labelMedium, color = palette.textPrimary)
            Text(text = description, style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
        }
        Text(
            text = if (granted) "Granted" else "Off",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (granted) palette.green else palette.amber
        )
    }
}

@Composable
private fun ToggleSettingRow(title: String, subtitle: String, checked: Boolean, onToggle: () -> Unit) {
    val palette = JoybeatColors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(text = title, style = MaterialTheme.typography.labelMedium, color = palette.textPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
        }
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onTeal,
                checkedTrackColor = palette.teal
            )
        )
    }
}
