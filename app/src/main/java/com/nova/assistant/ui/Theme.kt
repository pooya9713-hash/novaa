package com.nova.assistant.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection

object NovaColors {
    val DeepBlack = Color(0xFF000000)
    val DarkNavy = Color(0xFF050B1E)
    val Navy2 = Color(0xFF0A1633)
    val ElectricBlue = Color(0xFF2979FF)
    val NeonCyan = Color(0xFF00E5FF)
    val White = Color(0xFFFFFFFF)
    val Muted = Color(0xFF8A9BC2)
}

val LocalLang = compositionLocalOf { "fa" }

@Composable
fun tr(fa: String, en: String): String = if (LocalLang.current == "en") en else fa

fun eyeColorOf(name: String): Color = when (name) {
    "blue" -> NovaColors.ElectricBlue
    "white" -> NovaColors.White
    else -> NovaColors.NeonCyan
}

@Composable
fun NovaTheme(lang: String, content: @Composable () -> Unit) {
    val scheme = darkColorScheme(
        primary = NovaColors.NeonCyan, onPrimary = NovaColors.DeepBlack,
        secondary = NovaColors.ElectricBlue, background = NovaColors.DeepBlack, onBackground = NovaColors.White,
        surface = NovaColors.Navy2, onSurface = NovaColors.White, surfaceVariant = NovaColors.DarkNavy,
    )
    CompositionLocalProvider(
        LocalLang provides lang,
        LocalLayoutDirection provides if (lang == "en") LayoutDirection.Ltr else LayoutDirection.Rtl,
    ) { MaterialTheme(colorScheme = scheme, content = content) }
}
