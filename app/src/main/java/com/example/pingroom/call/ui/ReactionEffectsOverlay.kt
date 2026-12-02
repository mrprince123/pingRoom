package com.example.pingroom.call.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pingroom.call.vision.ReactionEffectType
import java.util.UUID
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

data class ActiveReactionBurst(
    val id: String = UUID.randomUUID().toString(),
    val emoji: String,
    val label: String,
    val effect: ReactionEffectType = ReactionEffectType.FLOATING_THUMBS_UP,
    val seed: Int = Random.nextInt()
)

@Composable
fun ReactionEffectsOverlay(
    reactions: List<ActiveReactionBurst>,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        reactions.forEach { reaction ->
            SingleReactionBurstView(reaction = reaction)
        }
    }
}

@Composable
private fun SingleReactionBurstView(reaction: ActiveReactionBurst) {
    val progress = remember(reaction.id) { Animatable(0f) }
    LaunchedEffect(reaction.id) {
        progress.animateTo(1f, animationSpec = tween(durationMillis = 2300, easing = LinearEasing))
    }

    val p = progress.value
    val rng = remember(reaction.seed) { Random(reaction.seed) }
    val particles = remember(reaction.seed) {
        List(22) {
            ParticleSpec(
                angleRad = rng.nextFloat() * 2f * PI.toFloat(),
                speed = 0.25f + rng.nextFloat() * 0.75f,
                startX = 0.2f + rng.nextFloat() * 0.6f,
                driftX = (rng.nextFloat() - 0.5f) * 140f,
                sizeDp = 5f + rng.nextFloat() * 7f,
                color = listOf(
                    Color(0xFF38BDF8),
                    Color(0xFFF472B6),
                    Color(0xFFFBBF24),
                    Color(0xFF34D399),
                    Color(0xFFA78BFA),
                    Color(0xFFFB7185)
                )[it % 6]
            )
        }
    }

    val isDown = reaction.effect == ReactionEffectType.FLOATING_THUMBS_DOWN
    val alpha = when {
        p < 0.15f -> p / 0.15f
        p > 0.75f -> ((1f - p) / 0.25f).coerceIn(0f, 1f)
        else -> 1f
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Particle burst layer
        if (reaction.effect != ReactionEffectType.FLOATING_THUMBS_UP &&
            reaction.effect != ReactionEffectType.FLOATING_THUMBS_DOWN
        ) {
            Canvas(modifier = Modifier.fillMaxSize().alpha(alpha)) {
                val cx = size.width * 0.5f
                val cy = size.height * 0.52f
                particles.forEach { pt ->
                    val radius = p * size.minDimension * 0.45f * pt.speed
                    val x = when (reaction.effect) {
                        ReactionEffectType.FLOATING_HEARTS -> size.width * pt.startX + pt.driftX * p
                        else -> cx + cos(pt.angleRad) * radius
                    }
                    val y = when (reaction.effect) {
                        ReactionEffectType.FLOATING_HEARTS -> size.height * (0.8f - p * 0.65f * pt.speed)
                        else -> cy + sin(pt.angleRad) * radius + (p * p * 120f)
                    }
                    drawCircle(
                        color = pt.color,
                        radius = pt.sizeDp,
                        center = Offset(x, y)
                    )
                }
            }
        }

        // Main floating emoji cluster + pill label
        val startOffsetX = remember(reaction.seed) { ((rng.nextFloat() - 0.5f) * 160f) }
        val yOffset = if (isDown) (-240f + p * 340f) else (-p * 320f)
        val scale = if (p < 0.2f) 0.5f + (p / 0.2f) * 0.7f else 1.2f - (p * 0.2f)

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 140.dp)
                .offset(x = startOffsetX.dp, y = yOffset.dp)
                .scale(scale)
                .alpha(alpha)
        ) {
            val secondary = when (reaction.effect) {
                ReactionEffectType.FLOATING_HEARTS -> " ❤️"
                ReactionEffectType.THUMBS_CELEBRATION -> " 🎉"
                ReactionEffectType.PEACE_SPARKLE, ReactionEffectType.PEACE_BOTH_HANDS -> " ✨"
                ReactionEffectType.CONFETTI_BURST -> " 🎊"
                ReactionEffectType.ROCK_LIGHTNING -> " ⚡"
                else -> ""
            }
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(text = reaction.emoji + secondary, fontSize = 46.sp)
            }
            if (reaction.label.isNotBlank()) {
                Text(
                    text = reaction.label,
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(9999.dp))
                        .background(Color.Black.copy(alpha = 0.65f))
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }
        }
    }
}

private data class ParticleSpec(
    val angleRad: Float,
    val speed: Float,
    val startX: Float,
    val driftX: Float,
    val sizeDp: Float,
    val color: Color
)
