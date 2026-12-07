package com.yan.client.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val BrandDeep = Color(0xFF176554)

private fun AppPalette.toColorScheme(dark: Boolean) =
    if (dark) darkColorScheme(
        primary = BrandDeep,
        onPrimary = Color.White,
        primaryContainer = accent,
        onPrimaryContainer = onAccent,
        secondary = accent,
        onSecondary = onAccent,
        background = background,
        onBackground = textPrimary,
        surface = surface,
        onSurface = textPrimary,
        surfaceVariant = surfacePressed,
        onSurfaceVariant = textSecondary,
        outline = outline,
        outlineVariant = outline,
        error = Color(0xFFF28B82),
        onError = background
    ) else lightColorScheme(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = softFill,
        onPrimaryContainer = onSoft,
        secondary = accent,
        onSecondary = onAccent,
        background = background,
        onBackground = textPrimary,
        surface = surface,
        onSurface = textPrimary,
        surfaceVariant = surfacePressed,
        onSurfaceVariant = textSecondary,
        outline = outline,
        outlineVariant = outline,
        error = Color(0xFFC44E52),
        onError = Color.White
    )

/**
 * 全局主题。主题模式读 [AppThemeState.mode]（设置页即时生效），
 * 「跟随系统」时由 [isSystemInDarkTheme] 解析；派生色板写回 [AppThemeState.palette] 供语义 token 读取。
 */
@Composable
fun ClientTheme(content: @Composable () -> Unit) {
    val systemDark = isSystemInDarkTheme()
    val dark = when (AppThemeState.mode.value) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val palette = if (dark) DarkPalette else LightPalette
    // 组合期先落色板再组合内容，同帧即可生效；写入不构成读取环，无递归重组
    if (AppThemeState.palette.value != palette) AppThemeState.palette.value = palette
    MaterialTheme(
        colorScheme = palette.toColorScheme(dark),
        typography = Typography,
        content = content
    )
}
