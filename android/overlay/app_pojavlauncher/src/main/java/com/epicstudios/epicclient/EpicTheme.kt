package com.epicstudios.epicclient

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import net.kdt.pojavlaunch.R

/** The accents of the Epic Client menu on PC. */
val EPIC_ACCENTS = listOf(
    Color(0xFF8B5CF6), Color(0xFFEF4444), Color(0xFF3B82F6), Color(0xFF10B981),
    Color(0xFFF59E0B), Color(0xFFEC4899), Color(0xFF9AA1AD),
)

private val Body = FontFamily(Font(R.font.epic_body), Font(R.font.epic_body_semibold, FontWeight.SemiBold))
private val Head = FontFamily(Font(R.font.epic_head, FontWeight.Bold))

private val EpicTypography = Typography().run {
    fun TextStyle.body() = copy(fontFamily = Body)
    fun TextStyle.head() = copy(fontFamily = Head, fontWeight = FontWeight.Bold)
    Typography(
        displayLarge.head(), displayMedium.head(), displaySmall.head(),
        headlineLarge.head(), headlineMedium.head(), headlineSmall.head(),
        titleLarge.head(), titleMedium.body(), titleSmall.body(),
        bodyLarge.body(), bodyMedium.body(), bodySmall.body(),
        labelLarge.body(), labelMedium.body(), labelSmall.body(),
    )
}

/** The colors follow src/renderer/styles.css on PC. */
@Composable
fun EpicTheme(content: @Composable () -> Unit) {
    val accent = Color(EpicPrefs.accent.value)
    val dark = EpicPrefs.dark.value
    val colors = remember(accent, dark) {
        if (dark) darkColorScheme(
            primary = accent, onPrimary = Color.White, secondary = EpicOrange, error = Color(0xFFEF4444),
            primaryContainer = accent.copy(alpha = 0.3f), onPrimaryContainer = Color.White,
            background = Color(0xFF0F1115), onBackground = Color(0xFFE8EAED),
            surface = Color(0xFF0F1115), onSurface = Color(0xFFE8EAED), onSurfaceVariant = Color(0xFF9AA1AD),
            surfaceContainerLow = Color(0xFF15171C), surfaceContainer = Color(0xFF181B20),
            surfaceContainerHigh = Color(0xFF1B1E24), surfaceContainerHighest = Color(0xFF22262E),
            outline = Color(0xFF4A515E), outlineVariant = Color(0xFF2C313A),
        ) else lightColorScheme(
            primary = accent, onPrimary = Color.White, secondary = EpicOrange, error = Color(0xFFDC2626),
            primaryContainer = accent.copy(alpha = 0.2f), onPrimaryContainer = Color(0xFF14161A),
            background = Color(0xFFF4F5F8), onBackground = Color(0xFF14161A),
            surface = Color(0xFFF4F5F8), onSurface = Color(0xFF14161A), onSurfaceVariant = Color(0xFF5B6270),
            surfaceContainerLow = Color(0xFFFFFFFF), surfaceContainer = Color(0xFFFAFBFC),
            surfaceContainerHigh = Color(0xFFFFFFFF), surfaceContainerHighest = Color(0xFFECEEF2),
            outline = Color(0xFFB3B9C4), outlineVariant = Color(0xFFDDE0E6),
        )
    }
    MaterialTheme(colorScheme = colors, typography = EpicTypography, content = content)
}
