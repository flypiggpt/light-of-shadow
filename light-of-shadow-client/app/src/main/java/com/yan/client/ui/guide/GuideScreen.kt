package com.yan.client.ui.guide

import android.Manifest
import android.content.pm.PackageManager
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview as CameraPreview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
// ...existing code... (removed drawing-related imports)
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.yan.client.R
import com.yan.client.audio.TtsAlertManager
import com.yan.client.settings.AppSettings
import com.yan.client.ui.theme.AppBg
import com.yan.client.ui.theme.AppSurface
import com.yan.client.ui.theme.AppText
import com.yan.client.ui.theme.AppTextMuted
import com.yan.client.ui.theme.AppAccent
import com.yan.client.ui.theme.AppOnAccent
import com.yan.client.ui.theme.AppAccentText
import com.yan.client.ui.theme.Cam
import com.yan.client.vision.ObstacleDetection
import com.yan.client.vision.ObstacleDetector
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import com.yan.client.network.HomeApi
import java.util.concurrent.Executors

@Composable
fun GuideScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onLogout: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember(context) {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    val detector = remember(context) { ObstacleDetector(context) }
    val ttsAlertManager = remember(context) { TtsAlertManager(context, voicePitch = 1.0f) }
    DisposableEffect(ttsAlertManager) {
        ttsAlertManager.setSpeechRate(AppSettings.speechRate)
        onDispose { ttsAlertManager.close() }
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var describing by remember { mutableStateOf(false) }
    var lastCapture by remember { mutableStateOf(0L) }
    var description by remember { mutableStateOf("") }
    val generation = remember { java.util.concurrent.atomic.AtomicLong() }
    var sceneJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    fun readScene(replay: Boolean = false) {
        val now = android.os.SystemClock.elapsedRealtime()
        if (describing || (!replay && now-lastCapture < 3000)) return
        val frame = if (replay) null else previewView.bitmap
        if (!replay && frame == null) {
            description = "相机还没准备好，请稍后再试"
            if (AppSettings.ttsEnabled) ttsAlertManager.queueScene(description)
            return
        }
        describing = true
        val pausedEpoch = generation.incrementAndGet() // Odd while paused; invalidate any in-flight detector result.
        ttsAlertManager.stopSpeech()
        sceneJob = scope.launch {
            try {
                if (frame != null) {
                    lastCapture = now
                    description = "让我看看眼前的景物。"
                    previewView.performHapticFeedback(android.view.HapticFeedbackConstants.CONFIRM)
                    if (AppSettings.ttsEnabled) ttsAlertManager.queueScene(description)
                    description = try {
                        withContext(Dispatchers.IO) {
                            HomeApi.send(HomeApi.current(), "请描述眼前的场景", HomeApi.encode(frame)).getString("reply")
                        }
                    } catch (cancel: kotlinx.coroutines.CancellationException) {
                        throw cancel
                    } catch (e: Exception) {
                        e.localizedMessage ?: "这次没看清，再试一次吧。"
                    }
                }
                if (AppSettings.ttsEnabled) ttsAlertManager.readDescription(description)
            } finally {
                frame?.recycle()
                if (generation.compareAndSet(pausedEpoch, pausedEpoch + 1)) describing = false
            }
        }
    }
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    var latestAlert by rememberSaveable { mutableStateOf("正在初始化导盲识别…") }
    var latestDetections by remember { mutableStateOf<List<ObstacleDetection>>(emptyList()) }
    var hasPermission by rememberSaveable {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
        if (!granted) {
            scope.launch {
                snackbarHostState.showSnackbar("需要相机权限才能开启导盲识别")
            }
        }
    }

    LaunchedEffect(Unit) {
        if (!hasPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    LaunchedEffect(hasPermission) {
        if (hasPermission) {
            scope.launch {
                snackbarHostState.showSnackbar(context.getString(R.string.guide_start_alert_sound))
            }
        }
    }

    LaunchedEffect(latestDetections) {
        if (describing) return@LaunchedEffect
        val primary = latestDetections.firstOrNull() ?: return@LaunchedEffect
        if (!primary.isObstacle) return@LaunchedEffect

        // 语音播报障碍名（设置可关）
        if (AppSettings.ttsEnabled) {
            val speechText = primary.alertText.ifBlank { "前方有${primary.displayLabel}" }
            ttsAlertManager.speakIfAllowed(
                key = "obstacle",
                text = speechText,
                cooldownMs = 3000L,
                globalCooldownMs = 1500L
            )
            ttsAlertManager.getLastSpeakError()?.let { err ->
                scope.launch { snackbarHostState.showSnackbar(err) }
            }
        }
    }

    DisposableEffect(hasPermission) {
        var cameraProvider: ProcessCameraProvider? = null
        if (hasPermission) {
            val future = ProcessCameraProvider.getInstance(context)
            val mainExecutor = ContextCompat.getMainExecutor(context)
            val bindRunnable = Runnable {
                try {
                    cameraProvider = future.get()
                    val preview = CameraPreview.Builder().build().also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }
                    val analysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .setTargetResolution(Size(320, 320))
                        .build()

                    analysis.setAnalyzer(cameraExecutor) { imageProxy ->
                        try {
                            val epoch = generation.get()
                            if (epoch % 2L != 0L) return@setAnalyzer
                            val detections = detector.detect(imageProxy)
                            val primary = detections.firstOrNull()
                            mainExecutor.execute {
                                if (generation.get() != epoch) return@execute
                                latestDetections = detections
                                latestAlert = primary?.alertText ?: "暂未识别到明显障碍"
                            }
                        } catch (t: Throwable) {
                            mainExecutor.execute {
                                latestAlert = "识别失败：${t.message ?: "未知错误"}"
                            }
                        } finally {
                            imageProxy.close()
                        }
                    }

                    cameraProvider?.unbindAll()
                    cameraProvider?.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        analysis
                    )
                } catch (t: Throwable) {
                    scope.launch {
                        snackbarHostState.showSnackbar("相机启动失败：${t.message ?: "未知错误"}")
                    }
                }
            }
            future.addListener(bindRunnable, mainExecutor)
        }

        onDispose {
            cameraProvider?.unbindAll()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            cameraExecutor.shutdown()
            detector.close()
        }
    }

    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        containerColor = AppBg
    ) { innerPadding ->
        if (!hasPermission) {
            PermissionRequestContent(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                onRequestPermission = {
                    permissionLauncher.launch(Manifest.permission.CAMERA)
                },
                onBack = onBack
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                AndroidView(
                    factory = { previewView },
                    modifier = Modifier.fillMaxSize()
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    GuideTopBar(
                        onBack = onBack,
                        onLogout = onLogout
                    )

                    Box(Modifier.fillMaxWidth().weight(1f).pointerInput(describing) {
                        detectTapGestures(onDoubleTap = { readScene() })
                    })
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                color = Cam.scrim,
                                shape = RoundedCornerShape(24.dp)
                            )
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            Button(enabled=!describing,onClick={ readScene() }) {
                                Icon(com.yan.client.ui.theme.AppIcons.Camera, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("识别眼前")
                            }
                            if (describing) TextButton(onClick={ generation.incrementAndGet(); describing = false; sceneJob?.cancel(); ttsAlertManager.stopSpeech() }) { Text("恢复避障",color=Cam.text) }
                            if (!describing && description.isNotBlank()) {
                                TextButton(onClick={readScene(replay=true)}) { Text("重听",color=Cam.text) }
                            }
                        }
                        if (description.isNotEmpty()) Text(description,color=Cam.text)
                        Text(
                            text = if (describing) "识景中 · 实时避障已暂停" else latestAlert,
                            style = MaterialTheme.typography.titleMedium,
                            color = Cam.text
                        )
                        Text(
                            text = if (describing) "结束后自动恢复，也可点「恢复避障」" else if (latestDetections.isEmpty()) {
                                "当前未发现稳定障碍"
                            } else {
                                "识别到 ${latestDetections.size} 个目标，检测到障碍时将语音播报"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = Cam.textDim
                        )
                        if (!describing) latestDetections.take(3).forEach { detection ->
                            DetectionPill(detection = detection)
                        }

                        Button(
                            enabled = !describing,
                            onClick = {
                                ttsAlertManager.speakNow("语音测试成功")
                                val err = ttsAlertManager.getInitializationError()
                                    ?: ttsAlertManager.getLastSpeakError()
                                scope.launch {
                                    snackbarHostState.showSnackbar(err ?: "已触发语音播报")
                                }
                            },
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Cam.accent,
                                contentColor = Cam.text
                            )
                        ) {
                            Icon(com.yan.client.ui.theme.AppIcons.Volume, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(text = "测试语音")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GuideTopBar(
    onBack: () -> Unit,
    onLogout: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(onClick = onBack, contentPadding = PaddingValues(0.dp)) {
            Icon(com.yan.client.ui.theme.AppIcons.Back, null, tint = Cam.text, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text(text = stringResource(R.string.back_text), color = Cam.text)
        }
        Text(
            text = stringResource(R.string.guide_title),
            style = MaterialTheme.typography.titleLarge,
            color = Cam.text
        )
        TextButton(onClick = onLogout, contentPadding = PaddingValues(0.dp)) {
            Text(text = stringResource(R.string.logout_text), color = Cam.text)
        }
    }
}

@Composable
private fun PermissionRequestContent(
    modifier: Modifier = Modifier,
    onRequestPermission: () -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = AppSurface,
            shadowElevation = 12.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.camera_permission_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = AppText
                )
                Text(
                    text = stringResource(R.string.camera_permission_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppTextMuted
                )
                Button(
                    onClick = onRequestPermission,
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AppAccent,
                        contentColor = AppOnAccent
                    )
                ) {
                    Text(text = stringResource(R.string.allow_camera_button))
                }
                TextButton(onClick = onBack) {
                    Text(text = stringResource(R.string.back_text), color = AppAccentText)
                }
            }
        }
    }
}

@Composable
private fun DetectionPill(detection: ObstacleDetection) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                color = Cam.pillBg,
                shape = RoundedCornerShape(16.dp)
            )
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(
            text = detection.alertText,
            style = MaterialTheme.typography.bodyMedium,
            color = Cam.pillText
        )
    }
}


@Preview(showBackground = true)
@Composable
private fun GuidePermissionPreview() {
    PermissionRequestContent(
        modifier = Modifier.fillMaxSize(),
        onRequestPermission = {},
        onBack = {}
    )
}