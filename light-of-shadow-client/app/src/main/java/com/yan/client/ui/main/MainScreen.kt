package com.yan.client.ui.main

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.clip
import com.yan.client.R
import com.yan.client.audio.TtsAlertManager
import com.yan.client.settings.AppSettings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.yan.client.network.HomeApi
import com.yan.client.ui.theme.*
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

private const val HISTORY_LIMIT = 100

@Composable
fun MainScreen(modifier: Modifier = Modifier, onLogout: () -> Unit = {}, onSettingsClick: () -> Unit = {},
               onStartGuide: () -> Unit = {}, onShopClick: () -> Unit = {}) {
    val context = LocalContext.current
    val tts = remember(context) { TtsAlertManager(context) }
    DisposableEffect(tts) { tts.setSpeechRate(AppSettings.speechRate); onDispose { tts.close() } }
    val scope = rememberCoroutineScope()
    val list = rememberLazyListState()
    var session by remember { mutableStateOf("") }
    val turns = remember { mutableStateListOf<JSONObject>() }
    var draft by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var key by rememberSaveable { mutableStateOf(UUID.randomUUID().toString()) }
    var photo by remember { mutableStateOf<String?>(null) }
    var capturing by remember { mutableStateOf(false) }
    val ready = photo != null


    fun load(new: Boolean = false) {
        if (busy) return
        busy=true
        scope.launch {
            try {
                val id = withContext(Dispatchers.IO) { HomeApi.current(new) }
                val history = withContext(Dispatchers.IO) { HomeApi.recentTurns(id, HISTORY_LIMIT) }
                session=id
                turns.clear()
                turns.addAll(history)
                if (new) { draft=""; photo=null; key=UUID.randomUUID().toString() }
                if (turns.isNotEmpty()) list.scrollToItem(0)
                error=""
            } catch (e: Exception) { error=e.localizedMessage ?: "加载失败" }
            finally { busy=false }
        }
    }
    LaunchedEffect(Unit) { load() }
    fun send() {
        if (busy || (draft.isBlank() && !ready)) return
        busy=true
        val text=draft.trim().ifBlank { "请描述眼前的场景" }
        scope.launch {
            try {
                val reply=withContext(Dispatchers.IO) {
                    HomeApi.send(session,text,photo,key)
                }
                if (turns.size == HISTORY_LIMIT) turns.removeAt(0)
                turns.add(reply.put("text",text))
                if (AppSettings.ttsEnabled) tts.queueScene(reply.getString("reply"))
                draft=""; photo=null
                key=UUID.randomUUID().toString(); error=""
                list.animateScrollToItem(0)
            } catch (e: Exception) { error=e.localizedMessage ?: "发送失败，可重试" }
            finally { busy=false }
        }
    }
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) capturing=true else error="拍照识物需要相机权限" }
    if (capturing) {
        CaptureScene(onCancel={capturing=false}, onFrame={bitmap ->
            capturing=false
            busy=true
            scope.launch {
                try { photo=withContext(Dispatchers.Default) { HomeApi.encode(bitmap) }; key=UUID.randomUUID().toString() }
                catch(e:Exception) { error=e.localizedMessage ?: "请重新拍摄" }
                finally { bitmap.recycle(); busy=false }
            }
        })
        return
    }
    Scaffold(modifier=modifier,containerColor=AppBg) { padding ->
        BoxWithConstraints(Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize().imePadding().padding(horizontal=16.dp)) {
          val compact = maxHeight < 540.dp
          Column(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxWidth().then(if (compact) Modifier else Modifier.weight(1f)),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                    Text("音影寻光",color=AppText,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
                    Spacer(Modifier.width(8.dp))
                    FilledTonalButton(onClick=onShopClick,
                        contentPadding=PaddingValues(horizontal=14.dp),
                        colors=ButtonDefaults.filledTonalButtonColors(containerColor=AppSurface,contentColor=AppAccentText)) {
                        Text("商城")
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick=onSettingsClick) { Text("设置",color=AppTextMuted) }
                    TextButton(onClick=onLogout) { Text("退出",color=AppTextMuted) }
                }
                if (!compact) {
                    Surface(onClick=onStartGuide, modifier=Modifier.fillMaxWidth().weight(1f),
                        shape=RoundedCornerShape(22.dp), color=AppSoftFill) {
                        Column {
                            Image(painterResource(R.drawable.guide_coast),null,
                                Modifier.fillMaxWidth().weight(1f),contentScale=ContentScale.Crop)
                            Text("开始导航",Modifier.padding(horizontal=20.dp,vertical=10.dp),
                                color=AppOnSoft,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
                        }
                    }
                }
                if (compact) TextButton(onClick=onStartGuide) { Text("开始导航",color=AppAccentText) }
                else Spacer(Modifier.height(4.dp))
            }
            HorizontalDivider(color=AppTextMuted.copy(alpha=.24f))
            Column(Modifier.weight(1f).fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment=Alignment.CenterVertically) {
                Text("AI 助手",Modifier.weight(1f),color=AppText,style=MaterialTheme.typography.titleMedium)
                TextButton(onClick={ load(new=true) },enabled=!busy) { Text("新对话",color=AppAccentText) }
            }
            LazyColumn(Modifier.weight(1f).fillMaxWidth(),state=list,reverseLayout=true,
                verticalArrangement=Arrangement.spacedBy(12.dp,Alignment.Top),contentPadding=PaddingValues(vertical=8.dp)) {
                if (turns.isEmpty()) item { Text("今天想了解什么？",color=AppTextMuted) }
                items(turns.size, key={ turns[turns.lastIndex-it].getString("clientTurnId") }) { index ->
                    val i=turns.lastIndex-index
                    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        Text(turns[i].getString("text"),Modifier.align(Alignment.End).background(AppSoftFill,RoundedCornerShape(16.dp)).padding(12.dp),color=AppOnSoft)
                        Text(turns[i].getString("reply"),Modifier.background(AppSurface,RoundedCornerShape(16.dp)).padding(12.dp),color=AppText)
                    }
                }
            }
            if (error.isNotBlank()) Row(verticalAlignment=Alignment.CenterVertically) {
                Text(error,Modifier.weight(1f),color=AppTextMuted)
                if (session.isEmpty()) TextButton(onClick={load()}) { Text("重试",color=AppAccentText) }
            }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(),color=AppAccent)
            if (ready) TextButton(enabled=!busy,onClick={
                photo=null; key=UUID.randomUUID().toString()
            }) { Text("照片已就绪 · 移除",color=AppAccentText) }
            OutlinedTextField(value=draft,onValueChange={ draft=it; key=UUID.randomUUID().toString() },
                enabled=!busy,modifier=Modifier.fillMaxWidth(),maxLines=4,shape=androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
                placeholder={Text("输入问题…",color=AppTextMuted)},
                colors=OutlinedTextFieldDefaults.colors(
                    focusedTextColor=AppText,unfocusedTextColor=AppText,cursorColor=AppAccent,
                    focusedContainerColor=AppSurface,unfocusedContainerColor=AppSurface,
                    focusedBorderColor=AppAccent,unfocusedBorderColor=AppOutline))
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                TextButton(enabled=!busy,onClick={ if (ContextCompat.checkSelfPermission(context,Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED) capturing=true else permission.launch(Manifest.permission.CAMERA) }) { Text("拍照识物",color=AppAccentText) }
                Button(enabled=!busy && session.isNotEmpty() && (draft.isNotBlank() || ready),onClick={send()}) { Text("发送") }
            }
            }
          }
        }
    }
}
