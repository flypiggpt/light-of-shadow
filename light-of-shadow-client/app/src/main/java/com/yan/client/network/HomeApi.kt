package com.yan.client.network

import android.graphics.Bitmap
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.util.UUID
import org.json.JSONObject

object HomeApi {
    private val root = "/assistant/sessions"
    private fun data(response: ApiClient.ApiResponse): JSONObject {
        if (response.code != 0) error(response.message?.take(140) ?: "请求失败")
        return response.data ?: error("服务暂时不可用")
    }
    fun current(new: Boolean = false): String {
        val response = if (new) ApiClient.post(root, JSONObject(), ApiClient.getAuthHeaders())
            else ApiClient.get("$root/current", ApiClient.getAuthHeaders())
        return data(response).getString("sessionId")
    }
    /** The server pages backwards, returning each page oldest first. */
    fun recentTurns(id: String, limit: Int = 100): List<JSONObject> {
        val result = ArrayList<JSONObject>()
        var before: Long? = null
        while (result.size < limit) {
            val query = "?size=" + minOf(50, limit - result.size) + (before?.let { "&before=$it" } ?: "")
            val page = data(ApiClient.get("$root/$id/messages$query", ApiClient.getAuthHeaders()))
            val rows = page.getJSONArray("turns")
            result.addAll(0, (0 until rows.length()).map { rows.getJSONObject(it) })
            if (rows.length() == 0 || page.isNull("nextBefore")) break
            before = page.getLong("nextBefore")
        }
        return result
    }
    fun send(id: String, text: String, photo: String?, key: String = UUID.randomUUID().toString()): JSONObject {
        val body = JSONObject().put("clientTurnId", key).put("text",text)
        if (photo != null) body.put("imageBase64",photo)
        return data(ApiClient.post("$root/$id/turns",body,ApiClient.getAuthHeaders()))
    }
    fun encode(bitmap: Bitmap): String {
        val ratio = minOf(1f,1280f / maxOf(bitmap.width,bitmap.height))
        val scaled = Bitmap.createScaledBitmap(bitmap,(bitmap.width*ratio).toInt().coerceAtLeast(1),
            (bitmap.height*ratio).toInt().coerceAtLeast(1),true)
        try {
            for (quality in listOf(82,65,45,30)) {
                val bytes=ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG,quality,bytes)
                if (bytes.size()<=307200) return Base64.encodeToString(bytes.toByteArray(),Base64.NO_WRAP)
            }
            error("图片过大，请重新拍摄")
        } finally { if (scaled !== bitmap) scaled.recycle() }
    }
    fun memories() = data(ApiClient.get("/me/memories",ApiClient.getAuthHeaders())).getJSONArray("items")
    fun save(name:String,value:String,scope:String) = data(ApiClient.put("/me/memories",
        JSONObject().put("name",name).put("value",value).put("scope",scope),ApiClient.getAuthHeaders()))
    fun forget(name:String) = data(ApiClient.delete("/me/memories?name="+android.net.Uri.encode(name),ApiClient.getAuthHeaders()))
}
