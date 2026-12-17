package com.propel.tiffin.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Cream = Color(0xFFFFF9F0)
private val Forest = Color(0xFF245B45)
private val Ink = Color(0xFF202923)
private val Sage = Color(0xFFE7EFE7)
private val Orange = Color(0xFFE78B4A)

@Composable
fun TiffinTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Forest,
            onPrimary = Color.White,
            secondary = Orange,
            background = Cream,
            surface = Color.White,
            onSurface = Ink,
            surfaceVariant = Sage
        ),
        content = content
    )
}
