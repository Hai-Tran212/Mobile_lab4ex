package com.example.healthmeasureapp.presentation.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.MaterialTheme

// Bảng màu Cam và Đen chuyên nghiệp
private val OrangePrimary = Color(0xFFFF5722) // Cam đậm (Deep Orange)
private val BlackBackground = Color(0xFF000000) // Đen tuyệt đối cho màn OLED
private val WhiteText = Color(0xFFFFFFFF)

private val WearAppColorScheme = ColorScheme(
    primary = OrangePrimary,
    onPrimary = BlackBackground,
    primaryContainer = OrangePrimary.copy(alpha = 0.3f),
    onPrimaryContainer = OrangePrimary,
    secondary = Color.DarkGray,
    onSecondary = WhiteText,
    background = BlackBackground,
    onBackground = WhiteText,
    surfaceContainer = Color(0xFF1A1A1A), // Xám đen cho các thành phần nổi
    onSurface = WhiteText,
    error = Color(0xFFFF5252),
    onError = BlackBackground
)

@Composable
fun HealthMeasureAppTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = WearAppColorScheme,
        content = content
    )
}
