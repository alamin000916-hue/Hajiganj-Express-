package bd.schoolerp.smsgateway

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject

class SmsGatewayService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pollingJob: kotlinx.coroutines.Job? = null

    override fun onCreate() {
        super.onCreate()
        GatewayPrefs.setRunning(this, true)
        startForeground(7, notification())
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!GatewayPrefs.ready(this)) {
            GatewayPrefs.setRunning(this, false)
            stopSelf()
            return START_NOT_STICKY
        }
        GatewayPrefs.setRunning(this, true)
        if (pollingJob?.isActive != true) pollingJob = scope.launch {
            while (isActive) {
                try {
                    val base = GatewayPrefs.baseUrl(this@SmsGatewayService)
                    val token = GatewayPrefs.token(this@SmsGatewayService)
                    val result = ApiClient.request(base, token, "/api/sms-gateway/pull")
                    val job = result.optJSONObject("job")
                    if (job != null) {
                        sendJob(job, base, token)
                        delay(30000)
                    } else {
                        delay((result.optInt("poll_after_seconds", 15).coerceIn(5, 60) * 1000L))
                    }
                } catch (_: Exception) {
                    delay(15000)
                }
            }
        }
        return START_STICKY
    }

    private fun sendJob(job: JSONObject, base: String, token: String) {
        val id = job.getLong("id")
        val to = job.getString("to")
        val message = job.getString("message")
        try {
            val sms = SmsHelper.smsManager(this)
            val parts = sms.divideMessage(message)
            val sentIntents = ArrayList<PendingIntent>()
            parts.forEachIndexed { index, _ ->
                val intent = Intent(this, SmsSentReceiver::class.java).apply {
                    action = "bd.schoolerp.smsgateway.SMS_SENT.$id.$index"
                    putExtra("job_id", id); putExtra("part_index", index); putExtra("part_total", parts.size)
                    putExtra("base", base); putExtra("token", token)
                }
                sentIntents.add(
                    PendingIntent.getBroadcast(
                        this,
                        (id % 1000000).toInt() * 100 + index,
                        intent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                )
            }
            if (parts.size == 1) sms.sendTextMessage(to, null, message, sentIntents[0], null)
            else sms.sendMultipartTextMessage(to, null, parts, sentIntents, null)
            SmsHelper.saveSentMessage(this, to, message)
        } catch (e: Exception) {
            runCatching {
                ApiClient.request(
                    base, token, "/api/sms-gateway/report",
                    JSONObject().put("job_id", id).put("status", "failed").put("detail", e.message ?: "Android SMS send failed")
                )
            }
        }
    }

    private fun notification(): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel("sms_gateway", "হাজীগঞ্জ এক্সপ্রেস গেটওয়ে", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return Notification.Builder(this, "sms_gateway")
            .setContentTitle("হাজীগঞ্জ এক্সপ্রেস SMS গেটওয়ে")
            .setContentText("ব্যাকগ্রাউন্ডে SMS Queue চালু আছে")
            .setSmallIcon(android.R.drawable.sym_action_email)
            .setContentIntent(open)
            .build()
    }

    override fun onDestroy() {
        GatewayPrefs.setRunning(this, false)
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
