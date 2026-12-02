package com.example.pingroom.call.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.pingroom.call.audio.CallRinger
import com.example.pingroom.call.data.CallPreferencesStore
import com.example.pingroom.call.service.ActiveCallBridge
import com.example.pingroom.call.vision.GesturePackManager
import com.example.pingroom.call.vision.RecognizedHandGesture
import com.example.pingroom.call.vision.VelvetGestureClassifier
import com.example.pingroom.data.model.GestureSensitivity
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.gesturerecognizer.GestureRecognizer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.Executors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GestureReactionsScreen(
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { CallPreferencesStore.get(context) }
    val settings by store.state.collectAsState()
    val packState by GesturePackManager.state.collectAsState()
    val activeCall by ActiveCallBridge.summary.collectAsState()
    val ringer = remember { CallRinger(context) }

    var showTestCamera by remember { mutableStateOf(false) }
    var lastDetected by remember { mutableStateOf<RecognizedHandGesture?>(null) }
    var lastTriggerMs by remember { mutableLongStateOf(0L) }
    val previewBursts = remember { mutableStateListOf<ActiveReactionBurst>() }

    fun triggerPreviewBurst(gesture: RecognizedHandGesture) {
        lastDetected = gesture
        if (settings.reactionAnimationsEnabled) {
            previewBursts.add(
                ActiveReactionBurst(
                    emoji = gesture.emoji,
                    label = gesture.label,
                    effect = gesture.effect
                )
            )
        }
        if (settings.reactionSoundsEnabled) {
            ringer.playReactionChime()
        }
    }

    LaunchedEffect(previewBursts.size) {
        if (previewBursts.isNotEmpty()) {
            delay(2400)
            if (previewBursts.isNotEmpty()) previewBursts.removeAt(0)
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) showTestCamera = true
        else Toast.makeText(context, "Camera permission is needed to try gestures.", Toast.LENGTH_SHORT).show()
    }

    LaunchedEffect(Unit) {
        GesturePackManager.refreshStatus(context)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Gesture reactions") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Gesture Pack Card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Gesture pack", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Gesture reactions need a small download (about 8 MB). Your camera picture stays on this phone: it is not uploaded, saved or shown to anyone.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (packState.isDownloading) {
                        LinearProgressIndicator(
                            progress = { packState.progress },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            "Downloading gesture pack… ${(packState.progress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium
                        )
                    } else if (packState.isInstalled) {
                        val mb = packState.sizeBytes / (1024f * 1024f)
                        Text(
                            String.format("Gesture pack installed (%.1f MB) · Ready to recognise gestures on this phone", mb),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    if (activeCall.isActive) {
                                        Toast.makeText(context, "Gesture practice is not available during a call.", Toast.LENGTH_SHORT).show()
                                    } else if (showTestCamera) {
                                        showTestCamera = false
                                    } else {
                                        val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                                        if (ok) showTestCamera = true
                                        else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (showTestCamera) "Close camera test" else "Test gestures")
                            }
                            OutlinedButton(onClick = {
                                showTestCamera = false
                                GesturePackManager.removePack(context)
                            }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Remove")
                            }
                        }
                    } else {
                        packState.error?.let {
                            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                        Button(
                            onClick = { scope.launch { GesturePackManager.downloadPack(context) } },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Download gesture pack (~8 MB)")
                        }
                    }
                }

                // Live Camera Test Preview
                if (showTestCamera && packState.isInstalled) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color.Black)
                    ) {
                        GestureTestCameraPreview(
                            sensitivity = settings.gestureSensitivity,
                            onDetected = { g ->
                                val now = System.currentTimeMillis()
                                if (now - lastTriggerMs >= settings.gestureCooldownSec * 1000L) {
                                    lastTriggerMs = now
                                    triggerPreviewBurst(g)
                                }
                            }
                        )
                        Text(
                            text = "Make a gesture to your front camera",
                            color = Color.White,
                            fontSize = 12.sp,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(10.dp)
                                .clip(RoundedCornerShape(9999.dp))
                                .background(Color.Black.copy(alpha = 0.6f))
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                        lastDetected?.let { g ->
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(12.dp)
                                    .clip(RoundedCornerShape(9999.dp))
                                    .background(Color.Black.copy(alpha = 0.72f))
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(g.emoji, fontSize = 24.sp)
                                Text(g.label, color = Color.White, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                // Test a reaction (Plays on this screen only, no hand needed)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Test a reaction", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Plays on this screen only. No hand needed.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            RecognizedHandGesture.THUMBS_UP,
                            RecognizedHandGesture.TWO_THUMBS_UP,
                            RecognizedHandGesture.THUMBS_DOWN,
                            RecognizedHandGesture.PEACE,
                            RecognizedHandGesture.LOVE,
                            RecognizedHandGesture.ROCK_ON,
                            RecognizedHandGesture.CLAPPING_HANDS
                        ).forEach { g ->
                            OutlinedButton(onClick = { triggerPreviewBurst(g) }) {
                                Text("${g.emoji} ${g.label}")
                            }
                        }
                    }
                }

                // Controls Card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Reaction Controls", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    GestureToggleRow(
                        title = "Automatic gesture reactions",
                        subtitle = if (packState.isInstalled) "Trigger reactions automatically during video calls" else "Turning this on downloads the gesture pack first",
                        checked = settings.gestureReactionsEnabled,
                        onCheckedChange = { enable ->
                            store.update { it.copy(gestureReactionsEnabled = enable) }
                            if (enable && !packState.isInstalled && !packState.isDownloading) {
                                scope.launch { GesturePackManager.downloadPack(context) }
                            }
                        }
                    )
                    GestureToggleRow(
                        title = "Reaction animations",
                        subtitle = "Draw reactions on screen, yours and other people's",
                        checked = settings.reactionAnimationsEnabled,
                        onCheckedChange = { v -> store.update { it.copy(reactionAnimationsEnabled = v) } }
                    )
                    GestureToggleRow(
                        title = "Reaction sound effects",
                        subtitle = "A short, soft sound plays with each reaction",
                        checked = settings.reactionSoundsEnabled,
                        onCheckedChange = { v -> store.update { it.copy(reactionSoundsEnabled = v) } }
                    )

                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                    Text("Sensitivity", style = MaterialTheme.typography.labelLarge)
                    Text(
                        "Low needs a clearer, longer gesture. High reacts faster but may react by mistake.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    GestureSensitivity.entries.forEach { sens ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { store.update { it.copy(gestureSensitivity = sens) } }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = settings.gestureSensitivity == sens,
                                onClick = { store.update { it.copy(gestureSensitivity = sens) } }
                            )
                            Text(sens.label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }

                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                    Text("Time between reactions (${settings.gestureCooldownSec}s)", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf(2, 3, 5).forEach { sec ->
                            val selected = settings.gestureCooldownSec == sec
                            Text(
                                text = "${sec}s",
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
                                    .clickable { store.update { it.copy(gestureCooldownSec = sec) } }
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                // Supported Gestures Legend
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Supported Camera Gestures (1 & 2 Hands)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    RecognizedHandGesture.entries.forEach { g ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(g.label, style = MaterialTheme.typography.bodyMedium)
                            Text(g.emoji, fontSize = 22.sp)
                        }
                    }
                }
            }

            // Live Reaction Particle Overlay on top of the screen
            ReactionEffectsOverlay(reactions = previewBursts)
        }
    }
}

@Composable
private fun GestureToggleRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun GestureTestCameraPreview(
    sensitivity: GestureSensitivity,
    onDetected: (RecognizedHandGesture) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val executor = remember { Executors.newSingleThreadExecutor() }
    val recognizer = remember {
        runCatching {
            val baseOptions = BaseOptions.builder()
                .setModelAssetPath(GesturePackManager.modelFile(context).absolutePath)
                .build()
            val opts = GestureRecognizer.GestureRecognizerOptions.builder()
                .setBaseOptions(baseOptions)
                .setRunningMode(RunningMode.IMAGE)
                .setNumHands(2)
                .build()
            GestureRecognizer.createFromOptions(context, opts)
        }.getOrNull()
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { recognizer?.close() }
            executor.shutdownNow()
        }
    }

    var lastAnalyzedMs by remember { mutableLongStateOf(0L) }

    AndroidView(
        factory = { ctx ->
            val previewView = PreviewView(ctx)
            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
            cameraProviderFuture.addListener({
                val cameraProvider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                analysis.setAnalyzer(executor) { imageProxy ->
                    try {
                        val now = System.currentTimeMillis()
                        if (recognizer != null && now - lastAnalyzedMs >= 220L) {
                            lastAnalyzedMs = now
                            val bmp = imageProxy.toBitmap()
                            val rot = imageProxy.imageInfo.rotationDegrees
                            val rotated = if (rot != 0) {
                                val m = Matrix().apply { postRotate(rot.toFloat()) }
                                Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true).also { bmp.recycle() }
                            } else {
                                bmp
                            }
                            val result = recognizer.recognize(BitmapImageBuilder(rotated).build())
                            rotated.recycle()
                            val detected = VelvetGestureClassifier.classify(result, sensitivity.minConfidence)
                            if (detected != null) onDetected(detected)
                        }
                    } catch (_: Exception) {
                    } finally {
                        imageProxy.close()
                    }
                }
                val selector = if (runCatching { cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) }.getOrDefault(true)) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }
                runCatching {
                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, analysis)
                }
            }, ContextCompat.getMainExecutor(ctx))
            previewView
        },
        modifier = Modifier.fillMaxSize()
    )
}
