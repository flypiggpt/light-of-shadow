package com.yan.client.ui.main

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat

@Composable
internal fun CaptureScene(onCancel: () -> Unit, onFrame: (Bitmap) -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val view = remember { PreviewView(context) }
    var message by remember { mutableStateOf("") }
    DisposableEffect(owner, view) {
        val future = ProcessCameraProvider.getInstance(context)
        val preview = Preview.Builder().build()
        var provider: ProcessCameraProvider? = null
        var disposed = false
        future.addListener({
            if (!disposed) try {
                provider = future.get()
                preview.setSurfaceProvider(view.surfaceProvider)
                provider?.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview)
            } catch (e: Exception) { message = "相机暂时不可用" }
        }, ContextCompat.getMainExecutor(context))
        onDispose { disposed = true; provider?.unbind(preview) }
    }
    BackHandler(onBack = onCancel)
    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        AndroidView({view}, Modifier.fillMaxWidth().weight(1f))
        if (message.isNotEmpty()) Text(message)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            TextButton(onClick=onCancel) { Text("取消") }
            Button(onClick={ val frame=view.bitmap; if(frame!=null) onFrame(frame) else message="相机还没准备好" }) { Text("拍摄") }
        }
    }
}
