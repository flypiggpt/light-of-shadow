package com.yan.client.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/** 主题模式：跟随系统 / 强制浅色 / 强制深色。持久化见 AppSettings.themeMode。 */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

/**
 * 语义色板。所有界面一律引用本文件的 App* 语义 token，禁止硬编码色值。
 * 深色 = Night/Beacon 现行视觉；浅色 = 薄荷奶白反相。相机取景器浮层用 [Cam*] token，不随主题变化。
 */
data class AppPalette(
    val background: Color,
    val surface: Color,
    val surfacePressed: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    /** 强调：描边、进度条、光标、开关轨道；也可做强按钮填充（配 onAccent） */
    val accent: Color,
    /** accent 填充上的文字/图标 */
    val onAccent: Color,
    /** 柔和强调填充：用户气泡、主 CTA、选中芯片（配 onSoft） */
    val softFill: Color,
    /** softFill 填充上的文字（两主题均为深墨色） */
    val onSoft: Color,
    /** 强调色文字/链接/价格（承载于 background/surface 之上） */
    val accentText: Color,
    val outline: Color
)

/** 深色色板 —— 保持既有 Night/Beacon 视觉原样。 */
val DarkPalette = AppPalette(
    background = Color(0xFF101C23),
    surface = Color(0xFF20323B),
    surfacePressed = Color(0xFF2A3F4A),
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0xFFBDCDD1),
    accent = Color(0xFF7DDBC0),
    onAccent = Color(0xFF101C23),
    softFill = Color(0xFFA7F0D5),
    onSoft = Color(0xFF101C23),
    accentText = Color(0xFFA7F0D5),
    outline = Color(0xFF35505C)
)

/** 浅色色板 —— 薄荷奶白，同一品牌青绿调。 */
val LightPalette = AppPalette(
    background = Color(0xFFF1F6F4),
    surface = Color(0xFFFFFFFF),
    surfacePressed = Color(0xFFE3EEEA),
    textPrimary = Color(0xFF16302B),
    textSecondary = Color(0xFF55706A),
    accent = Color(0xFF12715C),
    onAccent = Color(0xFFFFFFFF),
    softFill = Color(0xFFD3EEE3),
    onSoft = Color(0xFF142926),
    accentText = Color(0xFF12715C),
    outline = Color(0xFFB7CCC5)
)

/**
 * 相机取景器浮层专用（主题无关）：始终深蒙版 + 浅色内容，
 * 保证在任意画面上可读，浅色主题下也不跟随翻转。
 */
object Cam {
    val scrim = Color(0xCC000000)
    val text = Color(0xFFFFFFFF)
    val textDim = Color(0xE6FFFFFF)
    val accent = Color(0xFF176554)
    val pillBg = Color(0xFFDAEAE5)
    val pillText = Color(0xFF182D2B)
}

/** 主题状态：mode 由设置页写入，palette 由 ClientTheme 派生（只读派生值，勿手写）。 */
object AppThemeState {
    val mode = mutableStateOf(ThemeMode.SYSTEM)
    val palette = mutableStateOf(DarkPalette)
}

// ---- 语义 token：状态支撑的顶层 getter，在组合/绘制/任意上下文均可读取 ----
val AppBg: Color get() = AppThemeState.palette.value.background
val AppSurface: Color get() = AppThemeState.palette.value.surface
val AppSurfacePressed: Color get() = AppThemeState.palette.value.surfacePressed
val AppText: Color get() = AppThemeState.palette.value.textPrimary
val AppTextMuted: Color get() = AppThemeState.palette.value.textSecondary
val AppAccent: Color get() = AppThemeState.palette.value.accent
val AppOnAccent: Color get() = AppThemeState.palette.value.onAccent
val AppSoftFill: Color get() = AppThemeState.palette.value.softFill
val AppOnSoft: Color get() = AppThemeState.palette.value.onSoft
val AppAccentText: Color get() = AppThemeState.palette.value.accentText
val AppOutline: Color get() = AppThemeState.palette.value.outline
