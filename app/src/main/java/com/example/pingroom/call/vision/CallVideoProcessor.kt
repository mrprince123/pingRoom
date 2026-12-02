package com.example.pingroom.call.vision

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.util.Log
import androidx.core.graphics.scale
import com.example.pingroom.data.model.GestureSensitivity
import com.google.android.gms.tasks.Tasks
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.gesturerecognizer.GestureRecognizer
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.Segmenter
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import org.webrtc.JavaI420Buffer
import org.webrtc.VideoFrame
import org.webrtc.VideoProcessor
import org.webrtc.VideoSink
import java.nio.ByteBuffer
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Real-time WebRTC VideoProcessor delivering:
 * 1. On-device Background Blur via ML Kit Selfie Segmentation.
 * 2. Zero-block on-device 2-hand Gesture Reactions via MediaPipe GestureRecognizer + VelvetGestureClassifier.
 */
class CallVideoProcessor(
    context: Context,
    private val onGestureDetected: (RecognizedHandGesture) -> Unit
) : VideoProcessor {

    private val appContext = context.applicationContext
    private var sink: VideoSink? = null
    private val gestureExecutor = Executors.newSingleThreadExecutor()

    @Volatile
    var backgroundBlurEnabled: Boolean = false

    @Volatile
    var gestureReactionsEnabled: Boolean = false

    @Volatile
    var gestureSensitivity: GestureSensitivity = GestureSensitivity.MEDIUM

    @Volatile
    var gestureCooldownMs: Long = 3_000L

    private val lastGestureTriggerMs = AtomicLong(0L)
    private val lastAnalyzedMs = AtomicLong(0L)
    private val gestureBusy = AtomicBoolean(false)

    private val segmenter: Segmenter by lazy {
        val opts = SelfieSegmenterOptions.Builder()
            .setDetectorMode(SelfieSegmenterOptions.STREAM_MODE)
            .build()
        Segmentation.getClient(opts)
    }

    @Volatile
    private var gestureRecognizer: GestureRecognizer? = null

    override fun setSink(sink: VideoSink?) {
        this.sink = sink
    }

    override fun onCapturerStarted(success: Boolean) {}

    override fun onCapturerStopped() {}

    override fun onFrameCaptured(frame: VideoFrame?) {
        val targetSink = sink ?: return
        if (frame == null) return

        val blurOn = backgroundBlurEnabled
        val gestureOn = gestureReactionsEnabled

        // Fast-path: pass frame straight through when blur is off
        if (!blurOn) {
            targetSink.onFrame(frame)
            if (gestureOn) {
                val now = System.currentTimeMillis()
                if (now - lastAnalyzedMs.get() >= 220L &&
                    now - lastGestureTriggerMs.get() >= gestureCooldownMs &&
                    !gestureBusy.get()
                ) {
                    val i420 = frame.buffer.toI420()
                    if (i420 != null) {
                        lastAnalyzedMs.set(now)
                        val smallBmp = i420ToDownsampledBitmap(i420, strideStep = 2)
                        i420.release()
                        dispatchGestureBitmap(smallBmp, frame.rotation)
                    }
                }
            }
            return
        }

        // Background Blur path
        val i420 = frame.buffer.toI420()
        if (i420 == null) {
            targetSink.onFrame(frame)
            return
        }

        try {
            val blurStep = if (i420.width >= 960) 2 else 1
            val rawBitmap = i420ToDownsampledBitmap(i420, strideStep = blurStep)
            val rotatedBitmap = rotateBitmapIfNeeded(rawBitmap, frame.rotation)
            if (rotatedBitmap !== rawBitmap) rawBitmap.recycle()

            if (gestureOn) {
                val now = System.currentTimeMillis()
                if (now - lastAnalyzedMs.get() >= 220L &&
                    now - lastGestureTriggerMs.get() >= gestureCooldownMs &&
                    !gestureBusy.get()
                ) {
                    lastAnalyzedMs.set(now)
                    val copy = rotatedBitmap.scale(
                        (rotatedBitmap.width / 2).coerceAtLeast(160),
                        (rotatedBitmap.height / 2).coerceAtLeast(160)
                    )
                    dispatchGestureBitmap(copy, 0)
                }
            }

            val blurred = applyBackgroundBlur(rotatedBitmap)
            val outBitmap = if (frame.rotation != 0) {
                val unrotated = rotateBitmapIfNeeded(blurred, 360 - (frame.rotation % 360))
                if (unrotated !== blurred) blurred.recycle()
                unrotated
            } else {
                blurred
            }
            val outI420 = bitmapToI420(outBitmap)
            outBitmap.recycle()
            if (rotatedBitmap !== outBitmap) {
                runCatching { if (!rotatedBitmap.isRecycled) rotatedBitmap.recycle() }
            }
            val outFrame = VideoFrame(outI420, frame.rotation, frame.timestampNs)
            targetSink.onFrame(outFrame)
            outFrame.release()
        } catch (_: Exception) {
            targetSink.onFrame(frame)
        } finally {
            i420.release()
        }
    }

    private fun dispatchGestureBitmap(bmp: Bitmap, rotationDeg: Int) {
        if (!gestureBusy.compareAndSet(false, true)) {
            bmp.recycle()
            return
        }
        gestureExecutor.execute {
            var working = bmp
            try {
                val recognizer = ensureGestureRecognizer() ?: return@execute
                if (rotationDeg != 0) {
                    val rot = rotateBitmapIfNeeded(bmp, rotationDeg)
                    if (rot !== bmp) {
                        bmp.recycle()
                        working = rot
                    }
                }
                val mpImage = BitmapImageBuilder(working).build()
                val result = recognizer.recognize(mpImage)
                val detected = VelvetGestureClassifier.classify(result, gestureSensitivity.minConfidence)
                if (detected != null) {
                    val triggerNow = System.currentTimeMillis()
                    if (triggerNow - lastGestureTriggerMs.get() >= gestureCooldownMs) {
                        lastGestureTriggerMs.set(triggerNow)
                        onGestureDetected(detected)
                    }
                }
            } catch (t: Throwable) {
                Log.w("CallVideoProcessor", "Gesture recognition error: ${t.message}")
            } finally {
                runCatching { if (!working.isRecycled) working.recycle() }
                gestureBusy.set(false)
            }
        }
    }

    private fun ensureGestureRecognizer(): GestureRecognizer? {
        gestureRecognizer?.let { return it }
        val model = GesturePackManager.modelFile(appContext)
        if (!model.exists() || model.length() < 1_000_000L) return null
        return try {
            val baseOptions = BaseOptions.builder()
                .setModelAssetPath(model.absolutePath)
                .build()
            val options = GestureRecognizer.GestureRecognizerOptions.builder()
                .setBaseOptions(baseOptions)
                .setRunningMode(RunningMode.IMAGE)
                .setNumHands(2)
                .build()
            GestureRecognizer.createFromOptions(appContext, options).also {
                gestureRecognizer = it
            }
        } catch (t: Throwable) {
            Log.e("CallVideoProcessor", "Failed to initialize MediaPipe GestureRecognizer", t)
            null
        }
    }

    fun resetGesturePack() {
        runCatching { gestureRecognizer?.close() }
        gestureRecognizer = null
    }

    private fun applyBackgroundBlur(src: Bitmap): Bitmap {
        return try {
            val maskResult = Tasks.await(segmenter.process(InputImage.fromBitmap(src, 0)))
            val maskBuf = maskResult.buffer
            val mw = maskResult.width
            val mh = maskResult.height
            maskBuf.rewind()

            val fgMask = Bitmap.createBitmap(mw, mh, Bitmap.Config.ARGB_8888)
            val maskPixels = IntArray(mw * mh)
            for (i in maskPixels.indices) {
                val conf = maskBuf.float
                val alpha = (conf.coerceIn(0f, 1f) * 255f).toInt()
                maskPixels[i] = Color.argb(alpha, 255, 255, 255)
            }
            fgMask.setPixels(maskPixels, 0, mw, 0, 0, mw, mh)
            val scaledMask = if (mw != src.width || mh != src.height) {
                fgMask.scale(src.width, src.height).also { fgMask.recycle() }
            } else {
                fgMask
            }

            val tinyW = (src.width / 12).coerceAtLeast(16)
            val tinyH = (src.height / 12).coerceAtLeast(16)
            val tiny = src.scale(tinyW, tinyH)
            val blurredBg = tiny.scale(src.width, src.height)
            tiny.recycle()

            val fgOnly = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
            val fgCanvas = Canvas(fgOnly)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            fgCanvas.drawBitmap(src, 0f, 0f, paint)
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
            fgCanvas.drawBitmap(scaledMask, 0f, 0f, paint)
            scaledMask.recycle()

            val output = blurredBg.copy(Bitmap.Config.ARGB_8888, true)
            blurredBg.recycle()
            Canvas(output).drawBitmap(fgOnly, 0f, 0f, null)
            fgOnly.recycle()
            output
        } catch (_: Exception) {
            src
        }
    }

    fun release() {
        runCatching { segmenter.close() }
        runCatching { gestureRecognizer?.close() }
        gestureRecognizer = null
        gestureExecutor.shutdownNow()
    }

    private fun rotateBitmapIfNeeded(bmp: Bitmap, degrees: Int): Bitmap {
        val deg = ((degrees % 360) + 360) % 360
        if (deg == 0) return bmp
        val m = Matrix().apply { postRotate(deg.toFloat()) }
        return Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
    }

    private fun i420ToDownsampledBitmap(i420: VideoFrame.I420Buffer, strideStep: Int): Bitmap {
        val step = strideStep.coerceAtLeast(1)
        val outW = (i420.width / step).coerceAtLeast(1)
        val outH = (i420.height / step).coerceAtLeast(1)
        val argb = IntArray(outW * outH)
        val yBuf = i420.dataY
        val uBuf = i420.dataU
        val vBuf = i420.dataV
        val yStride = i420.strideY
        val uStride = i420.strideU
        val vStride = i420.strideV

        for (oy in 0 until outH) {
            val y = oy * step
            val yRow = y * yStride
            val uvRow = y shr 1
            for (ox in 0 until outW) {
                val x = ox * step
                val yVal = (yBuf.get(yRow + x).toInt() and 0xFF) - 16
                val uVal = (uBuf.get(uvRow * uStride + (x shr 1)).toInt() and 0xFF) - 128
                val vVal = (vBuf.get(uvRow * vStride + (x shr 1)).toInt() and 0xFF) - 128
                val c = if (yVal < 0) 0 else yVal
                val r = ((298 * c + 409 * vVal + 128) shr 8).coerceIn(0, 255)
                val g = ((298 * c - 100 * uVal - 208 * vVal + 128) shr 8).coerceIn(0, 255)
                val b = ((298 * c + 516 * uVal + 128) shr 8).coerceIn(0, 255)
                argb[oy * outW + ox] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        return Bitmap.createBitmap(argb, outW, outH, Bitmap.Config.ARGB_8888)
    }

    private fun bitmapToI420(bitmap: Bitmap): JavaI420Buffer {
        val w = bitmap.width
        val h = bitmap.height
        val i420 = JavaI420Buffer.allocate(w, h)
        val argb = IntArray(w * h)
        bitmap.getPixels(argb, 0, w, 0, 0, w, h)

        val yBuf: ByteBuffer = i420.dataY
        val uBuf: ByteBuffer = i420.dataU
        val vBuf: ByteBuffer = i420.dataV
        val yStride = i420.strideY
        val uStride = i420.strideU
        val vStride = i420.strideV

        for (y in 0 until h) {
            for (x in 0 until w) {
                val px = argb[y * w + x]
                val r = (px shr 16) and 0xFF
                val g = (px shr 8) and 0xFF
                val b = px and 0xFF
                val yVal = (((66 * r + 129 * g + 25 * b + 128) shr 8) + 16).coerceIn(0, 255)
                yBuf.put(y * yStride + x, yVal.toByte())
                if ((y and 1) == 0 && (x and 1) == 0) {
                    val uVal = (((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128).coerceIn(0, 255)
                    val vVal = (((112 * r - 94 * g - 18 * b + 128) shr 8) + 128).coerceIn(0, 255)
                    val uvIdx = (y shr 1) * uStride + (x shr 1)
                    val vIdx = (y shr 1) * vStride + (x shr 1)
                    uBuf.put(uvIdx, uVal.toByte())
                    vBuf.put(vIdx, vVal.toByte())
                }
            }
        }
        return i420
    }
}
