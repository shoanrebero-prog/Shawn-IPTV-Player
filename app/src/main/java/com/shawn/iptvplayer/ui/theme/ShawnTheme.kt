package com.shawn.iptvplayer.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val ShawnBackground = Color(0xFF07131F)
private val ShawnSurface = Color(0xFF102233)
private val ShawnSurfaceElevated = Color(0xFF18354A)
private val ShawnBlue = Color(0xFF269DFF)
private val ShawnMint = Color(0xFF47D7C4)
private val ShawnText = Color(0xFFF4F8FC)
private val ShawnMuted = Color(0xFFA9BBC9)

@Composable
fun ShawnTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = ShawnBlue,
            onPrimary = Color.White,
            secondary = ShawnMint,
            onSecondary = Color(0xFF06201F),
            background = ShawnBackground,
            onBackground = ShawnText,
            surface = ShawnSurface,
            onSurface = ShawnText,
            surfaceVariant = ShawnSurfaceElevated,
            onSurfaceVariant = ShawnMuted,
            outline = Color(0xFF36546A)
        ),
        content = content
    )
}
