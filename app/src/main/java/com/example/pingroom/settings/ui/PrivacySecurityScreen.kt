package com.example.pingroom.settings.ui

import android.app.Activity
import android.view.WindowManager
import android.widget.Toast
import androidx.biometric.BiometricManager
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.pingroom.auth.data.AuthRepository
import com.example.pingroom.data.model.User
import com.example.pingroom.friends.data.FriendRepository
import com.example.pingroom.settings.data.AppPreferencesStore
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacySecurityScreen(
    currentUser: User,
    authRepository: AuthRepository,
    friendRepository: FriendRepository,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appPrefs = remember { AppPreferencesStore.get(context) }
    val security by appPrefs.security.collectAsState()

    var readReceipts by remember(currentUser.uid) { mutableStateOf(currentUser.preferences.readReceipts) }
    var lastSeenVisibility by remember(currentUser.uid) { mutableStateOf(currentUser.preferences.lastSeenVisibility) }
    var showPinDialog by remember { mutableStateOf(false) }
    var newPin by remember { mutableStateOf("") }

    fun saveUserPrefs(rr: Boolean = readReceipts, ls: String = lastSeenVisibility) {
        scope.launch {
            authRepository.updateUserPreferences(
                currentUser.uid,
                currentUser.preferences.copy(readReceipts = rr, lastSeenVisibility = ls)
            )
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Privacy & Security") },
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
            // App Lock & Screen Security
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("App Lock & Screen", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                PrivacySwitchRow(
                    title = "App lock",
                    subtitle = "Asks for your fingerprint, face or screen lock when you open PingRoom",
                    checked = security.appLockEnabled,
                    onCheckedChange = { enable ->
                        if (enable) {
                            val bm = BiometricManager.from(context)
                            val canAuth = bm.canAuthenticate(
                                BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
                            )
                            if (canAuth == BiometricManager.BIOMETRIC_SUCCESS) {
                                appPrefs.updateSecurity { it.copy(appLockEnabled = true) }
                            } else {
                                Toast.makeText(context, "App lock uses your phone's lock, and this phone doesn't have one yet.", Toast.LENGTH_LONG).show()
                            }
                        } else {
                            appPrefs.updateSecurity { it.copy(appLockEnabled = false) }
                        }
                    }
                )
                if (security.appLockEnabled) {
                    Text("Lock after", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Immediately" to 0, "1 min" to 60, "5 min" to 300).forEach { (label, sec) ->
                            val selected = security.appLockTimeoutSec == sec
                            Text(
                                text = label,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
                                    .clickable { appPrefs.updateSecurity { it.copy(appLockTimeoutSec = sec) } }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                PrivacySwitchRow(
                    title = "Block screenshots",
                    subtitle = "Blocks screenshots and screen recording, and blanks the app in recents",
                    checked = security.blockScreenshots,
                    onCheckedChange = { block ->
                        appPrefs.updateSecurity { it.copy(blockScreenshots = block) }
                        val win = (context as? Activity)?.window
                        if (block) win?.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
                        else win?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    }
                )
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            newPin = ""
                            showPinDialog = true
                        }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Hidden chats PIN", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        Text(
                            if (security.hiddenChatsPin.isNotBlank()) "PIN set · tap to change or reset" else "Not set yet · set up from here or by hiding a chat",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(if (security.hiddenChatsPin.isNotBlank()) "Change" else "Set PIN", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                }
            }

            // Presence & Read Receipts
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Presence & Read Receipts", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                PrivacySwitchRow(
                    title = "Read receipts",
                    subtitle = "When off, others don't see when you read their messages",
                    checked = readReceipts,
                    onCheckedChange = { v ->
                        readReceipts = v
                        saveUserPrefs(rr = v)
                    }
                )
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                Text("Who can see my last seen", style = MaterialTheme.typography.labelLarge)
                listOf("EVERYONE" to "Everyone", "FRIENDS" to "My contacts", "NOBODY" to "Nobody").forEach { (key, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                lastSeenVisibility = key
                                saveUserPrefs(ls = key)
                            }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = lastSeenVisibility == key, onClick = {
                            lastSeenVisibility = key
                            saveUserPrefs(ls = key)
                        })
                        Spacer(Modifier.width(8.dp))
                        Text(label)
                    }
                }
            }

            // Blocked Users
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Blocked Users (${currentUser.blockedUsers.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (currentUser.blockedUsers.isEmpty()) {
                    Text("No blocked users.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    currentUser.blockedUsers.forEach { blockedUid ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(blockedUid.take(16), style = MaterialTheme.typography.bodyMedium)
                            TextButton(onClick = {
                                scope.launch {
                                    friendRepository.unblockUser(currentUser.uid, blockedUid)
                                    Toast.makeText(context, "Unblocked user", Toast.LENGTH_SHORT).show()
                                }
                            }) { Text("Unblock") }
                        }
                    }
                }
            }
        }
    }

    if (showPinDialog) {
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text("Hidden Chats PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Choose 4 to 6 digits to lock your hidden chats.")
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { if (it.length <= 6 && it.all { ch -> ch.isDigit() }) newPin = it },
                        placeholder = { Text("4-6 digits") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = newPin.length in 4..6,
                    onClick = {
                        appPrefs.updateSecurity { it.copy(hiddenChatsPin = newPin) }
                        showPinDialog = false
                        Toast.makeText(context, "Hidden chats PIN updated", Toast.LENGTH_SHORT).show()
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                if (security.hiddenChatsPin.isNotBlank()) {
                    TextButton(onClick = {
                        appPrefs.updateSecurity { it.copy(hiddenChatsPin = "") }
                        showPinDialog = false
                        Toast.makeText(context, "Hidden chats PIN cleared", Toast.LENGTH_SHORT).show()
                    }) { Text("Reset PIN", color = MaterialTheme.colorScheme.error) }
                } else {
                    TextButton(onClick = { showPinDialog = false }) { Text("Cancel") }
                }
            }
        )
    }
}

@Composable
private fun PrivacySwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onCheckedChange(!checked) }.padding(vertical = 4.dp),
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
