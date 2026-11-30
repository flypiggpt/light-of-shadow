package com.yan.client.proactive

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.yan.client.MainActivity
import com.yan.client.R
import com.yan.client.audio.TtsAlertManager
import com.yan.client.network.ApiClient
import org.json.JSONObject

/**
 * 主动提醒（proactive）客户端协调器：
 * 轮询 pending → 系统通知（带操作按钮）+ TTS 低优先级播报 → 确认/忽略。
 *
 * 无弹窗：误操作守护（DUP_ORDER）由下单结果页的非模态卡片承载（见 ShopScreen），
 * 其余信号走通知栏；TTS 播报永远避让导盲播报（TtsAlertManager.speakLowPriority）。
 */
object ProactiveManager {
    private const val TAG = "ProactiveManager"
    const val CHANNEL_ID = "proactive_alerts"
    private const val PREFS_NAME = "proactive"
    private const val KEY_SHOWN_IDS = "shown_ids"

    data class ProactiveAction(val actionId: String, val label: String)

    data class ProactiveProposal(
        val signalId: String,
        val type: String,
        val message: String,
        val actions: List<ProactiveAction>
    )

    // ---- 通知渠道 ----

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID, "购物提醒",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "订单、购物车与降价等主动提醒"
        }
        manager.createNotificationChannel(channel)
    }

    // ---- 拉取与解析 ----

    /** 拉取未读提议；网络失败返回空列表（不打扰用户）。 */
    fun fetchPending(limit: Int = 10): List<ProactiveProposal> {
        return try {
            val resp = ApiClient.getProactivePending(limit)
            if (resp.code != 0) return emptyList()
            parseItems(resp.data)
        } catch (e: Exception) {
            Log.w(TAG, "fetchPending failed: ${e.message}")
            emptyList()
        }
    }

    private fun parseItems(data: JSONObject?): List<ProactiveProposal> {
        val items = data?.optJSONArray("items") ?: return emptyList()
        return buildList {
            for (i in 0 until items.length()) {
                val o = items.optJSONObject(i) ?: continue
                val actionsJson = o.optJSONArray("actions")
                val actions = buildList {
                    if (actionsJson != null) {
                        for (j in 0 until actionsJson.length()) {
                            val a = actionsJson.optJSONObject(j) ?: continue
                            add(ProactiveAction(a.optString("actionId"), a.optString("label")))
                        }
                    }
                }
                add(
                    ProactiveProposal(
                        signalId = o.optString("signalId"),
                        type = o.optString("type"),
                        message = o.optString("message"),
                        actions = actions
                    )
                )
            }
        }
    }

    // ---- 通知 + TTS ----

    /**
     * 派发未读提议：首次见到的信号发通知 + 低优先级 TTS。
     * 返回本轮新出现的提议（供下单页卡片等场景复用）。
     */
    fun dispatchPending(context: Context, tts: TtsAlertManager? = null): List<ProactiveProposal> {
        val proposals = fetchPending()
        val fresh = proposals.filter { !alreadyShown(context, it.signalId) }
        for (proposal in fresh) {
            markShown(context, proposal.signalId)
            notifyProposal(context, proposal)
            tts?.speakLowPriority(proposal.message, key = "proactive_${proposal.signalId}")
        }
        return fresh
    }

    fun notifyProposal(context: Context, proposal: ProactiveProposal) {
        ensureChannel(context)
        val openIntent = PendingIntent.getActivity(
            context, proposal.signalId.hashCode(),
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("购物提醒")
            .setContentText(proposal.message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(proposal.message))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(openIntent)

        // 每个动作一个按钮（含工具动作与客户端跳转），最后一个按钮是忽略
        proposal.actions.forEachIndexed { index, actionItem ->
            val intent = Intent(context, ProactiveActionReceiver::class.java).apply {
                action = ProactiveActionReceiver.ACTION_CONFIRM
                putExtra(ProactiveActionReceiver.EXTRA_SIGNAL_ID, proposal.signalId)
                putExtra(ProactiveActionReceiver.EXTRA_ACTION_ID, actionItem.actionId)
                putExtra(ProactiveActionReceiver.EXTRA_NOTIFICATION_ID, notificationId(proposal.signalId))
            }
            val pi = PendingIntent.getBroadcast(
                context, proposal.signalId.hashCode() * 31 + index, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, actionItem.label, pi)
        }
        val dismissIntent = Intent(context, ProactiveActionReceiver::class.java).apply {
            action = ProactiveActionReceiver.ACTION_DISMISS
            putExtra(ProactiveActionReceiver.EXTRA_SIGNAL_ID, proposal.signalId)
            putExtra(ProactiveActionReceiver.EXTRA_NOTIFICATION_ID, notificationId(proposal.signalId))
        }
        val dismissPi = PendingIntent.getBroadcast(
            context, proposal.signalId.hashCode(), dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        builder.addAction(0, "忽略", dismissPi)

        try {
            NotificationManagerCompat.from(context)
                .notify(notificationId(proposal.signalId), builder.build())
        } catch (e: SecurityException) {
            // 未授予通知权限：静默跳过，TTS 与应用内卡片仍然可用
            Log.w(TAG, "notify skipped (no permission): ${e.message}")
        }
    }

    fun notificationId(signalId: String): Int = signalId.hashCode() and 0x7FFFFFFF

    /** 确认后把结果话术更新到原通知上（用户能听见/看见执行结果）。 */
    fun notifyReply(context: Context, notificationId: Int, reply: String) {
        ensureChannel(context)
        val openIntent = PendingIntent.getActivity(
            context, notificationId,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("购物提醒")
            .setContentText(reply)
            .setStyle(NotificationCompat.BigTextStyle().bigText(reply))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(openIntent)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (e: SecurityException) {
            Log.w(TAG, "notifyReply skipped (no permission): ${e.message}")
        }
    }

    // ---- 确认 / 忽略 ----

    fun confirm(signalId: String, actionId: String): String {
        return try {
            val resp = ApiClient.confirmProactive(signalId, actionId)
            if (resp.code == 0) resp.data?.optString("reply") ?: "" else ""
        } catch (e: Exception) {
            Log.w(TAG, "confirm failed: ${e.message}")
            ""
        }
    }

    fun dismiss(signalId: String) {
        try {
            ApiClient.dismissProactive(signalId)
        } catch (e: Exception) {
            Log.w(TAG, "dismiss failed: ${e.message}")
        }
    }

    // ---- 已展示去重（进程内 + 持久化，重启不重复播报）----

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun alreadyShown(context: Context, signalId: String): Boolean {
        if (signalId.isBlank()) return true
        return prefs(context).getStringSet(KEY_SHOWN_IDS, emptySet())?.contains(signalId) == true
    }

    private fun markShown(context: Context, signalId: String) {
        if (signalId.isBlank()) return
        val p = prefs(context)
        val set = (p.getStringSet(KEY_SHOWN_IDS, emptySet()) ?: emptySet()).toMutableSet()
        set.add(signalId)
        // 集合过大时裁掉最旧一半（按插入序不好保留，直接截断即可，去重只需最近的）
        if (set.size > 200) {
            val trimmed = set.toList().subList(set.size / 2, set.size).toSet()
            p.edit().putStringSet(KEY_SHOWN_IDS, trimmed).apply()
        } else {
            p.edit().putStringSet(KEY_SHOWN_IDS, set).apply()
        }
    }
}
