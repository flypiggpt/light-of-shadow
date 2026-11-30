package com.yan.client.proactive

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 通知栏操作按钮回调：确认（执行动作）/ 忽略（记负反馈）。
 * 网络请求放 IO 协程，收完结果撤掉通知；工具动作的结果话术用低优先级 TTS 播报。
 */
class ProactiveActionReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_CONFIRM = "com.yan.client.proactive.CONFIRM"
        const val ACTION_DISMISS = "com.yan.client.proactive.DISMISS"
        const val EXTRA_SIGNAL_ID = "signal_id"
        const val EXTRA_ACTION_ID = "action_id"
        const val EXTRA_NOTIFICATION_ID = "notification_id"
        private const val TAG = "ProactiveActionReceiver"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val signalId = intent.getStringExtra(EXTRA_SIGNAL_ID).orEmpty()
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, 0)
        if (signalId.isBlank()) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (intent.action) {
                    ACTION_CONFIRM -> {
                        val actionId = intent.getStringExtra(EXTRA_ACTION_ID).orEmpty()
                        val reply = ProactiveManager.confirm(signalId, actionId)
                        Log.i(TAG, "confirmed signal=$signalId action=$actionId")
                        if (reply.isNotBlank()) {
                            ProactiveManager.notifyReply(context, notificationId, reply)
                        } else {
                            NotificationManagerCompat.from(context).cancel(notificationId)
                        }
                    }
                    ACTION_DISMISS -> {
                        ProactiveManager.dismiss(signalId)
                        Log.i(TAG, "dismissed signal=$signalId")
                        NotificationManagerCompat.from(context).cancel(notificationId)
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "action failed: ${e.message}")
            } finally {
                pendingResult.finish()
            }
        }
    }
}
