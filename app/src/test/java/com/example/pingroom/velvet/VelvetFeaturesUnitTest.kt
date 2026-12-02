package com.example.pingroom.velvet

import com.example.pingroom.call.ui.formatDuration
import com.example.pingroom.call.vision.ReactionEffectType
import com.example.pingroom.call.vision.RecognizedHandGesture
import com.example.pingroom.data.model.CallQualityPreset
import com.example.pingroom.data.model.CallSessionStatus
import com.example.pingroom.data.model.CallSignaling
import com.example.pingroom.data.model.GestureSensitivity
import com.example.pingroom.data.model.Message
import com.example.pingroom.data.model.MessageType
import com.example.pingroom.settings.data.AppearanceState
import com.example.pingroom.settings.data.ChatFontOption
import com.example.pingroom.settings.data.ChatPatternOption
import com.example.pingroom.settings.data.ThemePresetId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VelvetFeaturesUnitTest {

    @Test
    fun lookCodeRoundTripPreservesCustomization() {
        val original = AppearanceState(
            isDark = true,
            preset = ThemePresetId.VELVET_ROSE,
            customAccentHex = ThemePresetId.VELVET_ROSE.accentHex,
            gradientBubbles = false,
            bubbleCornerDp = 22,
            chatFont = ChatFontOption.MONOSPACE,
            textScale = 1.15f,
            chatPattern = ChatPatternOption.STARS
        )
        val code = original.toLookCode()
        assertTrue(code.startsWith("PRL-"))
        val decoded = AppearanceState.fromLookCode(code)
        assertNotNull(decoded)
        assertEquals(ThemePresetId.VELVET_ROSE, decoded!!.preset)
        assertEquals(false, decoded.gradientBubbles)
        assertEquals(22, decoded.bubbleCornerDp)
        assertEquals(ChatFontOption.MONOSPACE, decoded.chatFont)
        assertEquals(1.15f, decoded.textScale, 0.01f)
        assertEquals(ChatPatternOption.STARS, decoded.chatPattern)
    }

    @Test
    fun invalidLookCodeReturnsNull() {
        assertNull(AppearanceState.fromLookCode("not-a-valid-code"))
        assertNull(AppearanceState.fromLookCode(""))
    }

    @Test
    fun gestureMappingResolvesAllSupportedMediaPipeLabels() {
        assertEquals(RecognizedHandGesture.THUMBS_UP, RecognizedHandGesture.fromMediaPipe("Thumb_Up"))
        assertEquals(RecognizedHandGesture.PEACE, RecognizedHandGesture.fromMediaPipe("victory"))
        assertEquals(RecognizedHandGesture.LOVE, RecognizedHandGesture.fromMediaPipe("ILoveYou"))
        assertEquals(RecognizedHandGesture.WAVE, RecognizedHandGesture.fromMediaPipe("Open_Palm"))
        assertEquals(RecognizedHandGesture.TWO_THUMBS_UP, RecognizedHandGesture.fromMediaPipe("Two_Thumbs_Up"))
        assertEquals(RecognizedHandGesture.HEART_HANDS, RecognizedHandGesture.fromMediaPipe("Heart_Hands"))
        assertEquals(RecognizedHandGesture.ROCK_ON, RecognizedHandGesture.fromMediaPipe("Rock_On"))
        assertEquals(ReactionEffectType.THUMBS_CELEBRATION, RecognizedHandGesture.TWO_THUMBS_UP.effect)
        assertEquals(ReactionEffectType.FLOATING_HEARTS, RecognizedHandGesture.HEART_HANDS.effect)
        assertNull(RecognizedHandGesture.fromMediaPipe("Unknown_Gesture"))
    }

    @Test
    fun qualityPresetsHaveIncreasingBitrates() {
        assertTrue(CallQualityPreset.SAVER.maxVideoBitrateKbps < CallQualityPreset.AUTO.maxVideoBitrateKbps)
        assertTrue(CallQualityPreset.AUTO.maxVideoBitrateKbps < CallQualityPreset.HD.maxVideoBitrateKbps)
        assertTrue(CallQualityPreset.HD.maxVideoBitrateKbps < CallQualityPreset.BEST_1080P.maxVideoBitrateKbps)
        assertTrue(CallQualityPreset.BEST_1080P.maxVideoBitrateKbps < CallQualityPreset.ULTRA_4K.maxVideoBitrateKbps)
    }

    @Test
    fun gestureSensitivityThresholdsAreOrdered() {
        assertTrue(GestureSensitivity.HIGH.minConfidence < GestureSensitivity.MEDIUM.minConfidence)
        assertTrue(GestureSensitivity.MEDIUM.minConfidence < GestureSensitivity.LOW.minConfidence)
    }

    @Test
    fun callDurationFormatsReadableStrings() {
        assertEquals("0s", formatDuration(0))
        assertEquals("45s", formatDuration(45))
        assertEquals("2m 05s", formatDuration(125))
        assertEquals("1h 01m 01s", formatDuration(3661))
    }

    @Test
    fun callSignalingAndMessageSupportVelvetFields() {
        val call = CallSignaling(
            callId = "c1",
            status = CallSessionStatus.MISSED,
            avgBitrateKbps = 2400,
            rttMs = 38,
            packetLossPct = 0.25f,
            resolution = "1280x720",
            fps = 30,
            codec = "H264"
        )
        assertEquals(CallSessionStatus.MISSED, call.status)
        assertEquals(2400, call.avgBitrateKbps)

        val poll = Message(
            id = "m1",
            type = MessageType.POLL,
            pollQuestion = "Lunch?",
            pollOptions = listOf("Pizza", "Tacos"),
            pollMultiSelect = true,
            viewOnce = false
        )
        assertEquals(MessageType.POLL, poll.type)
        assertEquals(2, poll.pollOptions.size)
    }
}
