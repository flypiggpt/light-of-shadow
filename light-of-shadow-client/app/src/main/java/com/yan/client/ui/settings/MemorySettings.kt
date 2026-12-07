package com.yan.client.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.yan.client.network.HomeApi
import com.yan.client.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

@Composable
fun MemorySettings() {
    val scope=rememberCoroutineScope()
    var rows by remember { mutableStateOf(emptyList<JSONObject>()) }
    var open by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var value by remember { mutableStateOf("") }
    var domain by remember { mutableStateOf("shared") }
    var editing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    fun refresh(change: () -> Unit = {}) {
        busy=true
        scope.launch {
            try {
                rows=withContext(Dispatchers.IO) {
                    change()
                    val list=HomeApi.memories()
                    (0 until list.length()).map { list.getJSONObject(it) }
                }
                open=false; error=""
            } catch (e:Exception) { error=e.localizedMessage ?: "记忆服务不可用" }
            finally { busy=false }
        }
    }
    LaunchedEffect(Unit) { refresh() }
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
        for (row in rows) Row(
            Modifier.fillMaxWidth()
                .background(AppSurface, RoundedCornerShape(12.dp))
                .clickable {
                    name=row.getString("name"); value=row.getString("value"); domain=row.getString("scope")
                    editing=true; open=true
                }
                .padding(horizontal=12.dp, vertical=11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(AppIcons.Sparkle, null, tint = AppAccentText, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(9.dp))
            Text(nameText(row), color = AppText, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        }
        Row(
            Modifier.fillMaxWidth()
                .background(AppSoftFill, RoundedCornerShape(12.dp))
                .clickable(enabled=!busy) { name=""; value=""; domain="shared"; editing=false; open=true }
                .padding(horizontal=12.dp, vertical=11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(AppIcons.Add, null, tint = AppOnSoft, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(9.dp))
            Text("添加记忆", color = AppOnSoft, style = MaterialTheme.typography.bodyMedium)
        }
        if (error.isNotBlank()) Text(error,color=AppTextMuted)
    }
    if (open) AlertDialog(onDismissRequest={if (!busy) open=false},title={Text(if(editing) "编辑记忆" else "添加记忆")},
        text={ Column {
            OutlinedTextField(name,{name=it},enabled=!editing,label={Text("名称，例如饮料偏好")})
            OutlinedTextField(value,{value=it},label={Text("内容，例如无糖")})
            if(editing) TextButton(enabled=!busy,onClick={refresh {HomeApi.forget(name)} }) {Text("删除这条记忆")}
            if (error.isNotBlank()) Text(error)
        }},confirmButton={TextButton(enabled=!busy && name.isNotBlank() && value.isNotBlank(),onClick={refresh {HomeApi.save(name,value,domain)} }) { Text("保存") }},
        dismissButton={TextButton(onClick={open=false}) { Text("关闭") }})
}
private fun nameText(row:JSONObject) = row.getString("name")+" · "+row.getString("value")
