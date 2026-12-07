package com.yan.client

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.runtime.SideEffect
import androidx.core.view.WindowCompat
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.yan.client.audio.TtsAlertManager
import com.yan.client.proactive.ProactiveManager
import com.yan.client.ui.guide.GuideScreen
import com.yan.client.ui.login.ForgotPasswordScreen
import com.yan.client.ui.login.LoginScreen
import com.yan.client.ui.login.RegisterScreen
import com.yan.client.ui.main.MainScreen
import com.yan.client.network.ApiClient
import com.yan.client.network.TokenStore
import com.yan.client.settings.AppSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.yan.client.ui.settings.SettingsScreen
import com.yan.client.ui.shop.ShopScreen
import com.yan.client.ui.theme.ClientTheme

private enum class AuthRoute {
    Login,
    Register,
    ForgotPassword,
    Main,
    Guide,
    Shop,
    Settings
}

class MainActivity : ComponentActivity() {

    /** 主动提醒轮询用的低优先级 TTS 实例（导盲播报优先级更高，见 speakLowPriority） */
    private val proactiveTts: TtsAlertManager by lazy { TtsAlertManager(applicationContext) }

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        AppSettings.init(applicationContext)
        com.yan.client.ui.theme.AppThemeState.mode.value = AppSettings.themeMode
        ProactiveManager.ensureChannel(applicationContext)
        requestNotificationPermissionIfNeeded()
        startProactivePolling()
        setContent {
            ClientTheme {
                var route by remember {
                    mutableStateOf(
                        if (AppSettings.restoreSession()) AuthRoute.Main else AuthRoute.Login
                    )
                }

                var exitAction by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
                BackHandler(enabled = route == AuthRoute.Main || route == AuthRoute.Login) {
                    exitAction = "app"
                }
                if (exitAction.isNotEmpty()) {
                    val logout = exitAction == "logout"
                    androidx.compose.material3.AlertDialog(
                        onDismissRequest = { exitAction = "" },
                        title = { androidx.compose.material3.Text(if (logout) "确定退出登录吗？" else "确定退出应用吗？") },
                        confirmButton = {
                            androidx.compose.material3.TextButton(onClick = {
                                exitAction = ""
                                if (logout) {
                                    val token = TokenStore.refreshToken
                                    AppSettings.clearSession()
                                    if (!token.isNullOrBlank()) CoroutineScope(Dispatchers.IO).launch {
                                        runCatching { ApiClient.logout(token) }
                                    }
                                    route = AuthRoute.Login
                                } else finish()
                            }) { androidx.compose.material3.Text("确定退出") }
                        },
                        dismissButton = {
                            androidx.compose.material3.TextButton(onClick = { exitAction = "" }) {
                                androidx.compose.material3.Text("取消")
                            }
                        }
                    )
                }

                // 系统返回/侧滑返回：按层级往回，而不是退出 App
                val themeDark = when (com.yan.client.ui.theme.AppThemeState.mode.value) {
                    com.yan.client.ui.theme.ThemeMode.SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme()
                    com.yan.client.ui.theme.ThemeMode.LIGHT -> false
                    com.yan.client.ui.theme.ThemeMode.DARK -> true
                }
                SideEffect {
                    // 浅色主题用深色状态栏图标；导盲页取景器保持现行深色图标行为
                    WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars =
                        route == AuthRoute.Guide || !themeDark
                }

                BackHandler(enabled = route != AuthRoute.Main && route != AuthRoute.Login) {
                    route = when (route) {
                        AuthRoute.Register, AuthRoute.ForgotPassword -> AuthRoute.Login
                        AuthRoute.Guide, AuthRoute.Shop, AuthRoute.Settings -> AuthRoute.Main
                        else -> AuthRoute.Main
                    }
                }

                when (route) {
                    AuthRoute.Login -> {
                        LoginScreen(
                            modifier = Modifier.fillMaxSize(),
                            onLoginClick = { _, _ ->
                                route = AuthRoute.Main
                            },
                            onRegisterClick = {
                                route = AuthRoute.Register
                            },
                            onForgotPasswordClick = {
                                route = AuthRoute.ForgotPassword
                            }
                        )
                    }

                    AuthRoute.Register -> {
                        RegisterScreen(
                            modifier = Modifier.fillMaxSize(),
                            onBack = {
                                route = AuthRoute.Login
                            },
                            onRegisterSuccess = {
                                route = AuthRoute.Login
                            }
                        )
                    }

                    AuthRoute.ForgotPassword -> {
                        ForgotPasswordScreen(
                            modifier = Modifier.fillMaxSize(),
                            onBack = {
                                route = AuthRoute.Login
                            },
                            onResetSuccess = {
                                route = AuthRoute.Login
                            }
                        )
                    }

                    AuthRoute.Main -> {
                        MainScreen(
                            modifier = Modifier.fillMaxSize(),
                            onLogout = { exitAction = "logout" },
                            onSettingsClick = {
                                route = AuthRoute.Settings
                            },
                            onStartGuide = {
                                route = AuthRoute.Guide
                            },
                            onShopClick = {
                                route = AuthRoute.Shop
                            }
                        )
                    }

                    AuthRoute.Settings -> {
                        SettingsScreen(
                            modifier = Modifier.fillMaxSize(),
                            onBack = {
                                route = AuthRoute.Main
                            },
                            onLogout = { exitAction = "logout" }
                        )
                    }

                    AuthRoute.Guide -> {
                        GuideScreen(
                            modifier = Modifier.fillMaxSize(),
                            onBack = {
                                route = AuthRoute.Main
                            },
                            onLogout = { exitAction = "logout" }
                        )
                    }

                    AuthRoute.Shop -> {
                        ShopScreen(
                            modifier = Modifier.fillMaxSize(),
                            onBack = {
                                route = AuthRoute.Main
                            }
                        )
                    }
                }
            }
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    /**
     * 主动提醒轮询：进前台立即拉一次，之后每 5 分钟一轮。
     * 未登录直接跳过；拉取失败静默（网络波动不打扰用户）。
     */
    private fun startProactivePolling() {
        CoroutineScope(Dispatchers.IO).launch {
            while (true) {
                if (!TokenStore.accessToken.isNullOrBlank()) {
                    runCatching {
                        ProactiveManager.dispatchPending(applicationContext, proactiveTts)
                    }
                }
                delay(5 * 60 * 1000L)
            }
        }
    }

    override fun onDestroy() {
        proactiveTts.close()
        super.onDestroy()
    }
}

@Preview(showBackground = true)
@Composable
fun LoginScreenPreview() {
    ClientTheme {
        LoginScreen()
    }
}