package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

enum class AppTheme(val displayName: String) {
    LAL_KHATA("Traditional Crimson & Cream"),
    LAL_KHATA_DARK("Lal Khata High-Contrast Dark"),
    NAVY_VYAPAAR("Royal Business Blue"),
    HARI_GADDI("Emerald Prosperity Green"),
    CYBER_KHATA("Cyber Eye-Safe Dark")
}

@Composable
fun MyApplicationTheme(
    themeStyle: AppTheme = AppTheme.LAL_KHATA,
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeStyle) {
        AppTheme.LAL_KHATA -> lightColorScheme(
            primary = RedLedgerPrimary,
            onPrimary = Color.White,
            secondary = GoldAccent,
            onSecondary = Color.White,
            background = TraditionCreamBg,
            onBackground = DeepDarkGray,
            surface = SoftSurfaceCream,
            onSurface = DeepDarkGray,
            surfaceVariant = Color(0xFFF0EBE3),
            onSurfaceVariant = MutedSlate,
            error = LedgerGivenRed
        )
        AppTheme.LAL_KHATA_DARK -> darkColorScheme(
            primary = Color(0xFFFF7E7E), // Vibrant crimson red on dark background
            onPrimary = Color(0xFF1B0303), // Highly visible dark text
            secondary = Color(0xFFFFC107), // Golden accent for beautiful Khata details
            onSecondary = Color(0xFF1B0303),
            background = Color(0xFF140808), // Low-light eye-safe crimson black
            onBackground = Color(0xFFFFF2F2), // Maximum legible paper-like soft white
            surface = Color(0xFF221111), // Elevated dark crimson-gray
            onSurface = Color(0xFFFFF2F2),
            surfaceVariant = Color(0xFF381B1B), // Slightly brighter red-slate
            onSurfaceVariant = Color(0xFFFFCDCD),
            error = Color(0xFFFF5252)
        )
        AppTheme.NAVY_VYAPAAR -> lightColorScheme(
            primary = NavyPrimary,
            onPrimary = Color.White,
            secondary = NavyAccent,
            onSecondary = Color.White,
            background = NavyBackdrop,
            onBackground = DeepDarkGray,
            surface = NavySurface,
            onSurface = DeepDarkGray,
            surfaceVariant = NavyAccentLight,
            onSurfaceVariant = MutedSlate,
            error = LedgerGivenRed
        )
        AppTheme.HARI_GADDI -> lightColorScheme(
            primary = EmeraldPrimary,
            onPrimary = Color.White,
            secondary = EmeraldAccent,
            onSecondary = Color.White,
            background = EmeraldBackdrop,
            onBackground = DeepDarkGray,
            surface = EmeraldSurface,
            onSurface = DeepDarkGray,
            surfaceVariant = EmeraldAccentLight,
            onSurfaceVariant = MutedSlate,
            error = LedgerGivenRed
        )
        AppTheme.CYBER_KHATA -> darkColorScheme(
            primary = CyberPrimary,
            onPrimary = Color.Black,
            secondary = CyberLight,
            onSecondary = Color.Black,
            background = CyberBg,
            onBackground = Color(0xFFF8FAFC),
            surface = CyberSurface,
            onSurface = Color(0xFFF8FAFC),
            surfaceVariant = CyberSurfaceVariant,
            onSurfaceVariant = Color(0xFF94A3B8),
            error = LedgerGivenRed
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}

