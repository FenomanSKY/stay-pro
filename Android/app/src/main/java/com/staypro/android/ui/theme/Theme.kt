// [Diubah oleh Gemini - 2026-12-06] Sistem warna Warm Graphite (Dark) & Warm Paper (Light) Stay Pro Android (selaras 1:1 dengan Windows Desktop v1.5)
package com.staypro.android.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

@Immutable
data class StayProColors(
    val bgSidebar: Color,
    val bgCanvas: Color,
    val bgCard: Color,
    val bgRaised: Color,
    val border: Color,
    val borderStrong: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val accentInk: Color,
    val accentSoft: Color,
    val accentBorder: Color,
    val amber: Color,
    val amberSoft: Color,
    val amberBorder: Color,
    val frost: Color,
    val frostSoft: Color,
    val frostBorder: Color,
    val positive: Color,
    val positiveSoft: Color,
    val positiveBorder: Color,
    val negative: Color,
    val negativeSoft: Color,
    val negativeBorder: Color,
    val focus: Color,
    val focusSoft: Color,
    val focusBorder: Color,
)

val DarkStayProColors = StayProColors(
    bgSidebar = Color(0xFF0E0F11),
    bgCanvas = Color(0xFF141518),
    bgCard = Color(0xFF1A1C20),
    bgRaised = Color(0xFF22252B),
    border = Color(0x14FFFFFF),
    borderStrong = Color(0x26FFFFFF),
    textPrimary = Color(0xFFF0F0F2),
    textSecondary = Color(0xFFA4A8B2),
    textMuted = Color(0xFF787D88),
    accent = Color(0xFFE86A24),
    accentInk = Color(0xFFFFFFFF),
    accentSoft = Color(0x1FE86A24),
    accentBorder = Color(0x57E86A24),
    amber = Color(0xFFEAB308),
    amberSoft = Color(0x1CEAB308),
    amberBorder = Color(0x4DEAB308),
    frost = Color(0xFF38BDF8),
    frostSoft = Color(0x1C38BDF8),
    frostBorder = Color(0x5738BDF8),
    positive = Color(0xFF4CC38A),
    positiveSoft = Color(0x1F4CC38A),
    positiveBorder = Color(0x524CC38A),
    negative = Color(0xFFE5484D),
    negativeSoft = Color(0x1FE5484D),
    negativeBorder = Color(0x52E5484D),
    focus = Color(0xFF60A5FA),
    focusSoft = Color(0x1F60A5FA),
    focusBorder = Color(0x5760A5FA),
)

val LightStayProColors = StayProColors(
    bgSidebar = Color(0xFFF2F1ED),
    bgCanvas = Color(0xFFF8F7F4),
    bgCard = Color(0xFFFFFFFF),
    bgRaised = Color(0xFFF0EEE9),
    border = Color(0x1717181A),
    borderStrong = Color(0x2B17181A),
    textPrimary = Color(0xFF17181A),
    textSecondary = Color(0xFF52555C),
    textMuted = Color(0xFF707580),
    accent = Color(0xFFD95B16),
    accentInk = Color(0xFFFFFFFF),
    accentSoft = Color(0x1AD95B16),
    accentBorder = Color(0x57D95B16),
    amber = Color(0xFFB45309),
    amberSoft = Color(0x1AD97706),
    amberBorder = Color(0x47D97706),
    frost = Color(0xFF0284C7),
    frostSoft = Color(0x170284C7),
    frostBorder = Color(0x4D0284C7),
    positive = Color(0xFF16A34A),
    positiveSoft = Color(0x1A16A34A),
    positiveBorder = Color(0x4716A34A),
    negative = Color(0xFFDC2626),
    negativeSoft = Color(0x17DC2626),
    negativeBorder = Color(0x47DC2626),
    focus = Color(0xFF2563EB),
    focusSoft = Color(0x172563EB),
    focusBorder = Color(0x472563EB),
)

val LocalStayProColors = staticCompositionLocalOf { DarkStayProColors }

@Composable
fun StayProTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val palette = if (darkTheme) DarkStayProColors else LightStayProColors
    val m3Scheme = if (darkTheme) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.accentInk,
            primaryContainer = palette.accentSoft,
            onPrimaryContainer = palette.accent,
            secondary = palette.amber,
            onSecondary = palette.accentInk,
            secondaryContainer = palette.accentSoft,
            onSecondaryContainer = palette.accent,
            tertiary = palette.frost,
            background = palette.bgCanvas,
            onBackground = palette.textPrimary,
            surface = palette.bgCard,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.bgRaised,
            onSurfaceVariant = palette.textSecondary,
            surfaceContainer = palette.bgCard,
            surfaceContainerHigh = palette.bgRaised,
            inverseSurface = palette.bgRaised,
            inverseOnSurface = palette.textPrimary,
            outline = palette.borderStrong,
            outlineVariant = palette.border,
            error = palette.negative,
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = palette.accentInk,
            primaryContainer = palette.accentSoft,
            onPrimaryContainer = palette.accent,
            secondary = palette.amber,
            onSecondary = palette.accentInk,
            secondaryContainer = palette.accentSoft,
            onSecondaryContainer = palette.accent,
            tertiary = palette.frost,
            background = palette.bgCanvas,
            onBackground = palette.textPrimary,
            surface = palette.bgCard,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.bgRaised,
            onSurfaceVariant = palette.textSecondary,
            surfaceContainer = palette.bgCard,
            surfaceContainerHigh = palette.bgRaised,
            inverseSurface = palette.bgRaised,
            inverseOnSurface = palette.textPrimary,
            outline = palette.borderStrong,
            outlineVariant = palette.border,
            error = palette.negative,
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !darkTheme
            insetsController.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(LocalStayProColors provides palette) {
        MaterialTheme(
            colorScheme = m3Scheme,
            content = content,
        )
    }
}
