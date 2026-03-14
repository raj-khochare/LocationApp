package com.locationapp.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

@Composable
fun LocationAppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            background = BackgroundDark,
            surface    = SurfaceDark,
            primary    = AccentCyan,
            onBackground = TextPrimary,
            onSurface    = TextPrimary
        ),
        content = content
    )
}