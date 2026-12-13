package com.yan.client.ui.main

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.yan.client.R
import com.yan.client.audio.TtsAlertManager
import com.yan.client.network.HomeApi
import com.yan.client.settings.AppSettings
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
        BoxWithConstraints(Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize().imePadding()) {
          val compact = maxHeight < 540.dp
          Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
            MainTopBar(onShopClick = onShopClick, onSettingsClick = onSettingsClick, onLogout = onLogout)
            Spacer(Modifier.height(8.dp))
            if (!compact) {
                GuideHeroCard(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    onClick = onStartGuide
                )
                Spacer(Modifier.height(12.dp))
            } else {
                PillButton(
                    text = "开始导航",
                    icon = AppIcons.Navigate,
                    onClick = onStartGuide,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(AppIcons.Chat, null, tint = AppAccentText, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("AI 助手", color = AppText, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                AssistTextChip(text = "新对话", icon = AppIcons.Add, enabled = !busy, onClick = { load(new = true) })
            }
            ChatList(modifier = Modifier.weight(1f).fillMaxWidth(), list = list, turns = turns)
            if (error.isNotBlank()) Row(verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 4.dp)) {
                Icon(AppIcons.Close, null, tint = AppTextMuted, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
                Text(error, Modifier.weight(1f), color = AppTextMuted, style = MaterialTheme.typography.bodySmall)
                if (session.isEmpty()) AssistTextChip(text = "重试", icon = AppIcons.Refresh, enabled = true, onClick = { load() })
            }
            if (busy) LinearProgressIndicator(
                Modifier.fillMaxWidth().padding(vertical = 6.dp).clip(RoundedCornerShape(4.dp)),
                color = AppAccent, trackColor = AppSurfacePressed
            )
            if (ready) Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(top = 6.dp)
                    .background(AppSoftFill, RoundedCornerShape(12.dp))
                    .clickable(enabled = !busy) { photo = null; key = UUID.randomUUID().toString() }
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Icon(AppIcons.Photo, null, tint = AppOnSoft, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text("照片已就绪 · 点按移除", color = AppOnSoft, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.weight(1f))
                Icon(AppIcons.Close, null, tint = AppOnSoft, modifier = Modifier.size(14.dp))
            }
            Spacer(Modifier.height(8.dp))
            Composer(
                draft = draft,
                busy = busy,
                session = session,
                ready = ready,
                onDraftChange = { draft = it; key = UUID.randomUUID().toString() },
                onCameraClick = {
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) capturing = true
                    else permission.launch(Manifest.permission.CAMERA)
                },
                onSend = { send() }
            )
            Spacer(Modifier.height(10.dp))
          }
        }
    }
}

@Composable
private fun MainTopBar(onShopClick: () -> Unit, onSettingsClick: () -> Unit, onLogout: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Icon(AppIcons.Brand, null, tint = AppAccentText, modifier = Modifier.size(30.dp))
        Spacer(Modifier.width(10.dp))
        Text("音影寻光", color = AppText, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.weight(1f))
        PillButton(text = "商城", icon = AppIcons.Shop, onClick = onShopClick)
        Spacer(Modifier.width(6.dp))
        IconCircle(icon = AppIcons.Settings, onClick = onSettingsClick)
        Spacer(Modifier.width(6.dp))
        IconCircle(icon = AppIcons.Logout, onClick = onLogout)
    }
}

/** 圆形图标按钮（设置/退出） */
@Composable
private fun IconCircle(icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .background(AppSurface, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = AppTextMuted, modifier = Modifier.size(19.dp))
    }
}

/** 带图标的胶囊按钮（商城） */
@Composable
private fun PillButton(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier = modifier
            .height(40.dp)
            .background(AppSoftFill, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(icon, null, tint = AppOnSoft, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, color = AppOnSoft, style = MaterialTheme.typography.titleSmall)
    }
}

/** 描边胶囊文字按钮（新对话/重试） */
@Composable
private fun AssistTextChip(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .height(34.dp)
            .background(AppSurface, RoundedCornerShape(17.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = AppAccentText, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(5.dp))
        Text(text, color = AppAccentText, style = MaterialTheme.typography.titleSmall)
    }
}

@Composable
private fun GuideHeroCard(modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = modifier.shadow(10.dp, RoundedCornerShape(24.dp), clip = true),
        shape = RoundedCornerShape(24.dp),
        color = AppSurface
    ) {
        Box(Modifier.fillMaxSize()) {
            Image(
                painterResource(R.drawable.guide_coast), null,
                Modifier.fillMaxSize(), contentScale = ContentScale.Crop
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.45f to Color.Transparent,
                            1f to Color(0xCC0B2228)
                        )
                    )
            )
            Row(
                Modifier.align(Alignment.BottomStart).padding(22.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("去哪里？", color = Color.White.copy(alpha = 0.82f), style = MaterialTheme.typography.bodyMedium)
                    Text("开始导航", color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier.size(46.dp).background(Color.White, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(AppIcons.Navigate, null, tint = Color(0xFF12715C), modifier = Modifier.size(22.dp))
                }
            }
        }
    }
}

@Composable
private fun ChatList(modifier: Modifier, list: LazyListState, turns: androidx.compose.runtime.snapshots.SnapshotStateList<JSONObject>) {
    LazyColumn(modifier, state = list, reverseLayout = true,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.Top),
        contentPadding = PaddingValues(vertical = 10.dp)) {
        if (turns.isEmpty()) item {
            Column(Modifier.fillMaxWidth().padding(top = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.size(56.dp).background(AppSoftFill, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(AppIcons.Sparkle, null, tint = AppAccentText, modifier = Modifier.size(26.dp))
                }
                Spacer(Modifier.height(12.dp))
                Text("今天想了解什么？", color = AppTextMuted, style = MaterialTheme.typography.bodyMedium)
            }
        }
        items(turns.size, key={ turns[turns.lastIndex-it].getString("clientTurnId") }) { index ->
            val i=turns.lastIndex-index
            Column(Modifier.fillMaxWidth(),verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(turns[i].getString("text"),
                    Modifier.align(Alignment.End).widthIn(max = 300.dp)
                        .shadow(2.dp, RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp), clip = true)
                        .background(AppSoftFill, RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    color = AppOnSoft, style = MaterialTheme.typography.bodyLarge)
                Text(turns[i].getString("reply"),
                    Modifier.fillMaxWidth()
                        .shadow(2.dp, RoundedCornerShape(20.dp, 20.dp, 20.dp, 6.dp), clip = true)
                        .background(AppSurface, RoundedCornerShape(20.dp, 20.dp, 20.dp, 6.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    color = AppText, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Composable
private fun Composer(
    draft: String,
    busy: Boolean,
    session: String,
    ready: Boolean,
    onDraftChange: (String) -> Unit,
    onCameraClick: () -> Unit,
    onSend: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom
    ) {
        Row(
            Modifier.weight(1f)
                .background(AppSurface, RoundedCornerShape(24.dp))
                .border(1.dp, AppOutline.copy(alpha = 0.55f), RoundedCornerShape(24.dp))
                .padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            OutlinedTextField(
                value = draft, onValueChange = onDraftChange, enabled = !busy,
                modifier = Modifier.weight(1f), maxLines = 4,
                placeholder = { Text("问点什么…", color = AppTextMuted) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = AppText, unfocusedTextColor = AppText, cursorColor = AppAccent,
                    focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                    focusedBorderColor = Color.Transparent, unfocusedBorderColor = Color.Transparent,
                    focusedPlaceholderColor = AppTextMuted, unfocusedPlaceholderColor = AppTextMuted
                )
            )
            Box(
                Modifier.size(42.dp).background(AppSoftFill, CircleShape)
                    .clickable(enabled = !busy, onClick = onCameraClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(AppIcons.Camera, null, tint = AppOnSoft, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier.size(52.dp)
                .background(
                    if (busy || session.isEmpty() || (draft.isBlank() && !ready)) AppSurfacePressed else AppAccent,
                    CircleShape
                )
                .clickable(enabled = !busy && session.isNotEmpty() && (draft.isNotBlank() || ready), onClick = onSend),
            contentAlignment = Alignment.Center
        ) {
            Icon(AppIcons.Send, null,
                tint = if (busy || session.isEmpty() || (draft.isBlank() && !ready)) AppTextMuted else AppOnAccent,
                modifier = Modifier.size(22.dp))
        }
    }
}
