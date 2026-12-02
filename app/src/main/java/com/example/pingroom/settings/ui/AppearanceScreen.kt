package com.example.pingroom.settings.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pingroom.settings.data.AppPreferencesStore
import com.example.pingroom.settings.data.AppearanceState
import com.example.pingroom.settings.data.ChatFontOption
import com.example.pingroom.settings.data.ChatPatternOption
import com.example.pingroom.settings.data.ThemePresetId
import com.example.pingroom.ui.theme.LocalThemeController

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceScreen(
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val store = remember { AppPreferencesStore.get(context) }
    val state by store.appearance.collectAsState()
    val themeController = LocalThemeController.current
    var showImportDialog by remember { mutableStateOf(false) }
    var lookCodeInput by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Themes & Chat Look") },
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Live Bubble Preview
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(state.preset.bgHex))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp, state.bubbleCornerDp.dp, state.bubbleCornerDp.dp, state.bubbleCornerDp.dp))
                        .background(Color(state.preset.inBubbleHex))
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text("Hey! How does this new look feel?", color = Color.White, fontSize = (14 * state.textScale).sp)
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.End)
                        .clip(RoundedCornerShape(state.bubbleCornerDp.dp, 4.dp, state.bubbleCornerDp.dp, state.bubbleCornerDp.dp))
                        .then(
                            if (state.gradientBubbles) Modifier.background(Brush.linearGradient(listOf(Color(state.preset.outBubbleHex), Color(state.preset.outBubbleEndHex))))
                            else Modifier.background(Color(state.preset.outBubbleHex))
                        )
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text("Looks super clean and velvet smooth!", color = Color.White, fontSize = (14 * state.textScale).sp)
                }
            }

            // Theme Presets
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Dark mode", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Switch(checked = themeController.isDark, onCheckedChange = { themeController.toggleTheme() })
                }

                Text("Theme Presets", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ThemePresetId.entries.forEach { preset ->
                        val selected = state.preset == preset
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) Color(preset.accentHex) else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable {
                                    store.updateAppearance { it.copy(preset = preset, customAccentHex = preset.accentHex) }
                                }
                                .padding(12.dp)
                        ) {
                            Box(
                                modifier = Modifier.size(32.dp).clip(CircleShape).background(Color(preset.accentHex)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) Icon(Icons.Default.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(preset.displayName, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            // Bubble & Typography Customization
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Bubbles & Typography", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Gradient bubbles")
                    Switch(checked = state.gradientBubbles, onCheckedChange = { v -> store.updateAppearance { it.copy(gradientBubbles = v) } })
                }
                Text("Bubble corners (${state.bubbleCornerDp} dp)", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = state.bubbleCornerDp.toFloat(),
                    onValueChange = { v -> store.updateAppearance { it.copy(bubbleCornerDp = v.toInt()) } },
                    valueRange = 8f..26f
                )
                Text("Text size (${(state.textScale * 100).toInt()}%)", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = state.textScale,
                    onValueChange = { v -> store.updateAppearance { it.copy(textScale = v) } },
                    valueRange = 0.85f..1.3f
                )
                Text("Message font", style = MaterialTheme.typography.labelLarge)
                ChatFontOption.entries.forEach { font ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { store.updateAppearance { it.copy(chatFont = font) } },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = state.chatFont == font, onClick = { store.updateAppearance { it.copy(chatFont = font) } })
                        Text(font.label)
                    }
                }
            }

            // Look Code Share & Import (Velvet "Share your look" / "Use a look code")
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Share Your Look", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "A look code carries your colours, text size, bubbles and fonts.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            val code = state.toLookCode()
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("PingRoom Look Code", code))
                            Toast.makeText(context, "Look code copied.", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copy look code")
                    }
                    OutlinedButton(
                        onClick = {
                            lookCodeInput = ""
                            showImportDialog = true
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Use a look code")
                    }
                }
            }
        }
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("Use a look code") },
            text = {
                OutlinedTextField(
                    value = lookCodeInput,
                    onValueChange = { lookCodeInput = it },
                    placeholder = { Text("Paste PRL-... code") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    val parsed = AppearanceState.fromLookCode(lookCodeInput)
                    if (parsed != null) {
                        store.updateAppearance { parsed.copy(isDark = it.isDark) }
                        showImportDialog = false
                        Toast.makeText(context, "Look applied.", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "That isn't a valid look code.", Toast.LENGTH_SHORT).show()
                    }
                }) { Text("Apply") }
            },
            dismissButton = { TextButton(onClick = { showImportDialog = false }) { Text("Cancel") } }
        )
    }
}
