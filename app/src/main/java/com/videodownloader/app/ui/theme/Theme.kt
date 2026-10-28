package com.videodownloader.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFFFB7299),
    onPrimary = Color.White,
    secondary = Color(0xFF00A1D6),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFB7299),
    secondary = Color(0xFF00A1D6),
)

@Composable
fun BiliDownTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}