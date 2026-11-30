package com.yan.client

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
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
        ProactiveManager.ensureChannel(applicationContext)
        requestNotificationPermissionIfNeeded()
        startProactivePolling()
        setContent {
            ClientTheme(darkTheme = false, dynamicColor = false) {
                var route by remember {
                    mutableStateOf(
                        if (AppSettings.restoreSession()) AuthRoute.Main else AuthRoute.Login
                    )
                }

                // 系统返回/侧滑返回：按层级往回，而不是退出 App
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
                            onLogout = {
                                val rt = TokenStore.refreshToken
                                if (!rt.isNullOrBlank()) {
                                    CoroutineScope(Dispatchers.IO).launch {
                                        runCatching { ApiClient.logout() }
                                    }
                                }
                                AppSettings.clearSession()
                                route = AuthRoute.Login
                            },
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
                            onLogout = {
                                route = AuthRoute.Login
                            }
                        )
                    }

                    AuthRoute.Guide -> {
                        GuideScreen(
                            modifier = Modifier.fillMaxSize(),
                            onBack = {
                                route = AuthRoute.Main
                            },
                            onLogout = {
                                route = AuthRoute.Login
                            }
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
    ClientTheme(darkTheme = false, dynamicColor = false) {
        LoginScreen()
    }
}