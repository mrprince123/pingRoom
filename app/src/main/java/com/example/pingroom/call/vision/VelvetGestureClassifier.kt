package com.example.pingroom.call.vision

import com.google.mediapipe.tasks.components.containers.NormalizedLandmark
import com.google.mediapipe.tasks.vision.gesturerecognizer.GestureRecognizerResult
import kotlin.math.hypot

/**
 * Classifies both single-hand canned MediaPipe gestures and two-hand / landmark-based
 * Velvet gestures (Two thumbs up/down, Double peace, Heart hands, Clapping, Both hands open,
 * Rock on, Fingers crossed).
 */
object VelvetGestureClassifier {

    fun classify(result: GestureRecognizerResult, minConfidence: Float): RecognizedHandGesture? {
        val handGestures = result.gestures()
        val handLandmarks = result.landmarks()

        // 1. Check 2-hand combinations first when 2 hands are visible
        if (handLandmarks.size >= 2) {
            val g0 = handGestures.getOrNull(0)?.firstOrNull()
            val g1 = handGestures.getOrNull(1)?.firstOrNull()
            val c0 = g0?.categoryName().orEmpty()
            val c1 = g1?.categoryName().orEmpty()
            val s0 = g0?.score() ?: 0f
            val s1 = g1?.score() ?: 0f

            if (s0 >= minConfidence && s1 >= minConfidence) {
                when {
                    c0 == "Thumb_Up" && c1 == "Thumb_Up" -> return RecognizedHandGesture.TWO_THUMBS_UP
                    c0 == "Thumb_Down" && c1 == "Thumb_Down" -> return RecognizedHandGesture.TWO_THUMBS_DOWN
                    c0 == "Victory" && c1 == "Victory" -> return RecognizedHandGesture.DOUBLE_PEACE
                    c0 == "Open_Palm" && c1 == "Open_Palm" -> {
                        val wristDist = distance(handLandmarks[0][0], handLandmarks[1][0])
                        val palmDist = distance(handLandmarks[0][9], handLandmarks[1][9])
                        return if (wristDist < 0.24f || palmDist < 0.18f) {
                            RecognizedHandGesture.CLAPPING_HANDS
                        } else {
                            RecognizedHandGesture.BOTH_HANDS_OPEN
                        }
                    }
                }
            }

            // Heart hands: two curved hands meeting at thumb tips (4) & index tips (8)
            val l0 = handLandmarks[0]
            val l1 = handLandmarks[1]
            if (l0.size >= 21 && l1.size >= 21) {
                val indexTipDist = distance(l0[8], l1[8])
                val thumbTipDist = distance(l0[4], l1[4])
                if (indexTipDist < 0.11f && thumbTipDist < 0.12f && l0[8].y() < l0[4].y() && l1[8].y() < l1[4].y()) {
                    return RecognizedHandGesture.HEART_HANDS
                }
            }
        }

        // 2. Check single-hand canned MediaPipe gestures
        val topCategory = handGestures.firstOrNull()?.firstOrNull()
        if (topCategory != null && topCategory.score() >= minConfidence) {
            val mapped = RecognizedHandGesture.fromMediaPipe(topCategory.categoryName())
            if (mapped != null) return mapped
        }

        // 3. Custom single-hand landmark geometry (Rock On 🤘, Fingers Crossed 🤞)
        val firstHand = handLandmarks.firstOrNull()
        if (firstHand != null && firstHand.size >= 21) {
            val indexUp = isFingerExtended(firstHand, 5, 6, 8)
            val middleUp = isFingerExtended(firstHand, 9, 10, 12)
            val ringDown = !isFingerExtended(firstHand, 13, 14, 16)
            val pinkyUp = isFingerExtended(firstHand, 17, 18, 20)
            val pinkyDown = !pinkyUp

            // Rock on: index + pinky extended, middle + ring curled
            if (indexUp && !middleUp && ringDown && pinkyUp) {
                return RecognizedHandGesture.ROCK_ON
            }
            // Fingers crossed: index + middle extended & tips very close or crossed, ring + pinky curled
            if (indexUp && middleUp && ringDown && pinkyDown) {
                val tipDist = distance(firstHand[8], firstHand[12])
                if (tipDist < 0.045f) {
                    return RecognizedHandGesture.FINGERS_CROSSED
                }
            }
        }

        return null
    }

    private fun isFingerExtended(lm: List<NormalizedLandmark>, mcpIdx: Int, pipIdx: Int, tipIdx: Int): Boolean {
        val wrist = lm[0]
        val dTip = distance(wrist, lm[tipIdx])
        val dPip = distance(wrist, lm[pipIdx])
        val dMcp = distance(wrist, lm[mcpIdx])
        return dTip > dPip * 1.08f && dPip > dMcp * 0.9f
    }

    private fun distance(a: NormalizedLandmark, b: NormalizedLandmark): Float {
        return hypot(a.x() - b.x(), a.y() - b.y())
    }
}
