package com.example.pingroom.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pingroom.ui.theme.OnlineGreen

@Composable
fun PingRoomLogoMark(
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val cornerRadius = size * 0.28f
    val iconSize = size * 0.52f
    val pingDotSize = size * 0.22f

    Box(modifier = modifier.size(size)) {
        // Main gradient container
        Box(
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(cornerRadius))
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary,
                            Color(0xFF003B4C)
                        )
                    )
                )
                .border(
                    width = 1.dp,
                    color = Color.White.copy(alpha = 0.25f),
                    shape = RoundedCornerShape(cornerRadius)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Videocam,
                contentDescription = "PingRoom Logo",
                tint = Color.White,
                modifier = Modifier.size(iconSize)
            )
        }

        // Active glowing pulse dot on top right
        Box(
            modifier = Modifier
                .size(pingDotSize)
                .clip(CircleShape)
                .background(OnlineGreen)
                .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                .align(Alignment.TopEnd)
        )
    }
}

@Composable
fun PingRoomBrandHeader(
    modifier: Modifier = Modifier,
    markSize: Dp = 40.dp,
    fontSize: TextUnit = 22.sp
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        PingRoomLogoMark(size = markSize)
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = "PingRoom",
            fontSize = fontSize,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            letterSpacing = (-0.5).sp
        )
    }
}
