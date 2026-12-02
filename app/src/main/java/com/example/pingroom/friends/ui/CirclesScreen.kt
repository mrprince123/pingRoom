package com.example.pingroom.friends.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.pingroom.data.model.User
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.UUID

data class FriendCircle(
    val id: String = "",
    val name: String = "",
    val inviteCode: String = "",
    val creatorUid: String = "",
    val memberUids: List<String> = emptyList(),
    val memberNames: Map<String, String> = emptyMap(),
    val createdAt: Long = System.currentTimeMillis()
)

class CirclesRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    fun observeMyCircles(uid: String): Flow<List<FriendCircle>> = callbackFlow {
        if (uid.isBlank()) {
            trySend(emptyList())
            awaitClose {}
            return@callbackFlow
        }
        val reg = firestore.collection("circles")
            .whereArrayContains("memberUids", uid)
            .addSnapshotListener { snap, _ ->
                val list = snap?.documents?.mapNotNull { it.toObject(FriendCircle::class.java) }
                    ?.sortedByDescending { it.createdAt }
                    ?: emptyList()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun createCircle(name: String, creator: User): Result<FriendCircle> {
        return try {
            val id = UUID.randomUUID().toString().take(12)
            val code = "CIR-" + UUID.randomUUID().toString().replace("-", "").take(6).uppercase()
            val circle = FriendCircle(
                id = id,
                name = name.trim(),
                inviteCode = code,
                creatorUid = creator.uid,
                memberUids = listOf(creator.uid),
                memberNames = mapOf(creator.uid to creator.name.ifBlank { "Member" })
            )
            firestore.collection("circles").document(id).set(circle).await()
            Result.success(circle)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun joinCircleByCode(code: String, user: User): Result<FriendCircle> {
        return try {
            val normalized = code.trim().uppercase()
            val snap = firestore.collection("circles")
                .whereEqualTo("inviteCode", normalized)
                .limit(1)
                .get()
                .await()
            val doc = snap.documents.firstOrNull()
                ?: return Result.failure(Exception("No circle found with code $normalized"))
            val circle = doc.toObject(FriendCircle::class.java)
                ?: return Result.failure(Exception("Invalid circle"))
            if (circle.memberUids.contains(user.uid)) {
                return Result.failure(Exception("You are already in this circle."))
            }
            doc.reference.update(
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(user.uid),
                    "memberNames.${user.uid}" to user.name.ifBlank { "Member" }
                )
            ).await()
            Result.success(circle)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun leaveCircle(circleId: String, uid: String) {
        runCatching {
            firestore.collection("circles").document(circleId)
                .update("memberUids", FieldValue.arrayRemove(uid))
                .await()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CirclesScreen(
    currentUser: User,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { CirclesRepository() }
    var circles by remember { mutableStateOf<List<FriendCircle>>(emptyList()) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showJoinDialog by remember { mutableStateOf(false) }
    var circleNameInput by remember { mutableStateOf("") }
    var joinCodeInput by remember { mutableStateOf("") }

    LaunchedEffect(currentUser.uid) {
        repo.observeMyCircles(currentUser.uid).collect { circles = it }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Circles") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(onClick = {
                        joinCodeInput = ""
                        showJoinDialog = true
                    }) { Text("Join code") }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = {
                circleNameInput = ""
                showCreateDialog = true
            }) {
                Icon(Icons.Default.Add, contentDescription = "New circle")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "A circle is a group of friends who can all connect through one code.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (circles.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Groups, contentDescription = null, modifier = Modifier.height(48.dp), tint = MaterialTheme.colorScheme.outline)
                        Text("No circles yet", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = { showCreateDialog = true }) { Text("New circle") }
                            OutlinedButton(onClick = { showJoinDialog = true }) { Text("Join with code") }
                        }
                    }
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(circles, key = { it.id }) { circle ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(circle.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("${circle.memberUids.size} members", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(circle.inviteCode, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                IconButton(onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Circle Code", circle.inviteCode))
                                    Toast.makeText(context, "Circle code copied", Toast.LENGTH_SHORT).show()
                                }) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy code")
                                }
                                Spacer(Modifier.weight(1f))
                                TextButton(onClick = {
                                    scope.launch { repo.leaveCircle(circle.id, currentUser.uid) }
                                }) { Text("Leave", color = MaterialTheme.colorScheme.error) }
                            }
                            if (circle.memberNames.isNotEmpty()) {
                                Text(
                                    circle.memberNames.values.joinToString(", "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("New circle") },
            text = {
                OutlinedTextField(
                    value = circleNameInput,
                    onValueChange = { circleNameInput = it },
                    placeholder = { Text("Circle name, like Our family") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(enabled = circleNameInput.isNotBlank(), onClick = {
                    scope.launch {
                        repo.createCircle(circleNameInput, currentUser)
                            .onSuccess {
                                showCreateDialog = false
                                Toast.makeText(context, "You made this circle (${it.inviteCode})", Toast.LENGTH_SHORT).show()
                            }
                            .onFailure { Toast.makeText(context, it.message ?: "Failed", Toast.LENGTH_SHORT).show() }
                    }
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") } }
        )
    }

    if (showJoinDialog) {
        AlertDialog(
            onDismissRequest = { showJoinDialog = false },
            title = { Text("Join circle") },
            text = {
                OutlinedTextField(
                    value = joinCodeInput,
                    onValueChange = { joinCodeInput = it },
                    placeholder = { Text("Enter CIR-XXXXXX") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(enabled = joinCodeInput.isNotBlank(), onClick = {
                    scope.launch {
                        repo.joinCircleByCode(joinCodeInput, currentUser)
                            .onSuccess {
                                showJoinDialog = false
                                Toast.makeText(context, "You joined ${it.name}.", Toast.LENGTH_SHORT).show()
                            }
                            .onFailure { Toast.makeText(context, it.message ?: "Could not join", Toast.LENGTH_SHORT).show() }
                    }
                }) { Text("Join") }
            },
            dismissButton = { TextButton(onClick = { showJoinDialog = false }) { Text("Cancel") } }
        )
    }
}
