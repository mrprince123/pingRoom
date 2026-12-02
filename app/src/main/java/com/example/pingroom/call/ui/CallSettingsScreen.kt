package com.example.pingroom.call.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.WavingHand
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.pingroom.call.data.CallPreferencesStore
import com.example.pingroom.call.vision.GesturePackManager
import com.example.pingroom.data.model.AudioRouteType
import com.example.pingroom.data.model.CallQualityPreset
import com.example.pingroom.data.model.RingtoneMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallSettingsScreen(
    onNavigateBack: () -> Unit,
    onOpenGestureReactions: () -> Unit,
    onAllowAddedToCallsChanged: ((Boolean) -> Unit)? = null
) {
    val context = LocalContext.current
    val store = remember { CallPreferencesStore.get(context) }
    val state by store.state.collectAsState()
    val gesturePack by GesturePackManager.state.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Call settings") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Video Quality Presets
            SectionCard(title = "Video Quality & Bandwidth") {
                CallQualityPreset.entries.forEach { preset ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                store.update {
                                    it.copy(
                                        qualityPreset = preset,
                                        lowDataMode = (preset == CallQualityPreset.SAVER)
                                    )
                                }
                            }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = state.qualityPreset == preset,
                            onClick = {
                                store.update {
                                    it.copy(
                                        qualityPreset = preset,
                                        lowDataMode = (preset == CallQualityPreset.SAVER)
                                    )
                                }
                            }
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(preset.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(preset.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                ToggleRow(
                    title = "Adaptive quality",
                    subtitle = "Lower resolution on a poor network automatically",
                    checked = state.adaptiveQuality,
                    onCheckedChange = { v -> store.update { it.copy(adaptiveQuality = v) } }
                )
                ToggleRow(
                    title = "Save battery and data",
                    subtitle = "Caps calls at 480p, 15 fps, 48 kbps",
                    checked = state.lowDataMode,
                    onCheckedChange = { v -> store.update { it.copy(lowDataMode = v) } }
                )
            }

            // Gesture Reactions Entry
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                    .clickable(onClick = onOpenGestureReactions)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.WavingHand, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Gesture reactions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = if (gesturePack.isInstalled) {
                            if (state.gestureReactionsEnabled) "Active · camera hand reactions on" else "Pack installed · currently off"
                        } else {
                            "Download gesture pack (~8 MB) & test camera gestures"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(Icons.Default.ChevronRight, contentDescription = null)
            }

            // Audio & Camera Defaults
            SectionCard(title = "Audio & Camera") {
                Text("Default voice-call audio output", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                listOf(AudioRouteType.EARPIECE, AudioRouteType.SPEAKER, AudioRouteType.BLUETOOTH).forEach { route ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { store.update { it.copy(defaultAudioRoute = route) } }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = state.defaultAudioRoute == route,
                            onClick = { store.update { it.copy(defaultAudioRoute = route) } }
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(route.label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                ToggleRow(
                    title = "Echo cancellation",
                    subtitle = "Hardware/WebRTC acoustic echo canceller",
                    checked = state.echoCancellation,
                    onCheckedChange = { v -> store.update { it.copy(echoCancellation = v) } }
                )
                ToggleRow(
                    title = "Noise suppression",
                    subtitle = "Reduce background noise during calls",
                    checked = state.noiseSuppression,
                    onCheckedChange = { v -> store.update { it.copy(noiseSuppression = v) } }
                )
                ToggleRow(
                    title = "Start video calls with background blur",
                    subtitle = "Uses on-device selfie segmentation",
                    checked = state.backgroundBlurDefault,
                    onCheckedChange = { v -> store.update { it.copy(backgroundBlurDefault = v) } }
                )
                ToggleRow(
                    title = "Mirror self-view",
                    subtitle = "Flip front camera preview horizontally",
                    checked = state.mirrorSelfView,
                    onCheckedChange = { v -> store.update { it.copy(mirrorSelfView = v) } }
                )
                ToggleRow(
                    title = "Auto Picture-in-Picture",
                    subtitle = "Minimise active call to floating window when leaving",
                    checked = state.autoPipOnLeave,
                    onCheckedChange = { v -> store.update { it.copy(autoPipOnLeave = v) } }
                )
            }

            // Ringing & Privacy
            SectionCard(title = "Ringing, Recording & Privacy") {
                Text("Ringtone & sound", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                RingtoneMode.entries.forEach { mode ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { store.update { it.copy(ringtoneMode = mode) } }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = state.ringtoneMode == mode,
                            onClick = { store.update { it.copy(ringtoneMode = mode) } }
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(mode.label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                Text("Ring timeout (${state.ringTimeoutSec}s)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                    listOf(30, 45, 60).forEach { sec ->
                        val selected = state.ringTimeoutSec == sec
                        Text(
                            text = "${sec}s",
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
                                .clickable { store.update { it.copy(ringTimeoutSec = sec) } }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                ToggleRow(
                    title = "Allow call recording (with consent)",
                    subtitle = "Requires approval from everyone in the call",
                    checked = state.allowCallRecordingWithConsent,
                    onCheckedChange = { v -> store.update { it.copy(allowCallRecordingWithConsent = v) } }
                )
                ToggleRow(
                    title = "My contacts can add me to calls",
                    subtitle = "Turn off to stop contacts adding you mid-call",
                    checked = state.allowAddedToCalls,
                    onCheckedChange = { v ->
                        store.update { it.copy(allowAddedToCalls = v) }
                        onAllowAddedToCallsChanged?.invoke(v)
                    }
                )
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 6.dp))
        content()
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
