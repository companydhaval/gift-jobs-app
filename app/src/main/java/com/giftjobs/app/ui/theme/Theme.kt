package com.giftjobs.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Brand = Color(0xFF0B4FD8)
val GovtColor = Color(0xFF0E7C47)
val GiftColor = Color(0xFFB26A00)
val Urgent = Color(0xFFC62828)

private val Light = lightColorScheme(
    primary = Brand,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE6FF),
    onPrimaryContainer = Color(0xFF001A4D),
    secondary = Color(0xFF4A5B7C),
    background = Color(0xFFF7F8FC),
    surface = Color(0xFFF7F8FC),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFB2C6FF),
    onPrimary = Color(0xFF002A78),
    primaryContainer = Color(0xFF003DA8),
    onPrimaryContainer = Color(0xFFDCE6FF),
)

@Composable
fun GiftJobsTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
}
