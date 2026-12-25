package bd.schoolerp.smsgateway

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONObject

class SmsSentReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val smsResultCode = this.resultCode
        val jobId = intent.getLongExtra("job_id", 0)
        val index = intent.getIntExtra("part_index", 0)
        val total = intent.getIntExtra("part_total", 1)
        val base = intent.getStringExtra("base") ?: return
        val token = intent.getStringExtra("token") ?: return
        val prefs = context.getSharedPreferences("gateway_parts", 0)
        val key = "job_$jobId"
        synchronized(this) {
            val old = prefs.getString(key, "") ?: ""
            val chars = (old + "?".repeat((total - old.length).coerceAtLeast(0))).toCharArray()
            if (index in chars.indices) chars[index] = if (smsResultCode == android.app.Activity.RESULT_OK) '1' else '0'
            val state = String(chars)
            prefs.edit().putString(key, state).apply()
            if (state.length >= total && !state.contains('?')) {
                prefs.edit().remove(key).apply()
                val status = if (state.all { it == '1' }) "sent" else "failed"
                val detail = if (status == "sent") "Android modem accepted all SMS parts; carrier delivery is not confirmed" else "One or more SMS parts failed (Android result=$smsResultCode)"
                CoroutineScope(Dispatchers.IO).launch {
                    runCatching { ApiClient.request(base, token, "/api/sms-gateway/report", JSONObject().put("job_id", jobId).put("status", status).put("detail", detail)) }
                }
            }
        }
    }
}
