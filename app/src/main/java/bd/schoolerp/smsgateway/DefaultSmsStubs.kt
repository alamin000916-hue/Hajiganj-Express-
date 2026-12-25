package bd.schoolerp.smsgateway

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.provider.Telephony

class SmsDeliverReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_DELIVER_ACTION) return
        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isEmpty()) return

        val sender = messages[0].originatingAddress ?: "Unknown"
        val body = messages.joinToString("") { it.messageBody ?: "" }
        val timestamp = System.currentTimeMillis()
        val displayTitle = SmsHelper.lookupContactName(context, sender) ?: sender

        runCatching {
            val values = ContentValues().apply {
                put(Telephony.Sms.Inbox.ADDRESS, sender)
                put(Telephony.Sms.Inbox.BODY, body)
                put(Telephony.Sms.Inbox.DATE, timestamp)
                put(Telephony.Sms.Inbox.READ, 0)
                put(Telephony.Sms.Inbox.SEEN, 0)
            }
            context.contentResolver.insert(Telephony.Sms.Inbox.CONTENT_URI, values)
        }

        runCatching {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            if (Build.VERSION.SDK_INT >= 26) {
                nm.createNotificationChannel(
                    NotificationChannel("sms_inbox", "হাজীগঞ্জ এক্সপ্রেস মেসেজ", NotificationManager.IMPORTANCE_HIGH)
                )
            }
            val openIntent = Intent(context, ConversationActivity::class.java).apply {
                putExtra("address", sender)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val noteId = (timestamp % 100000).toInt()
            val pending = PendingIntent.getActivity(
                context, noteId, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val note = Notification.Builder(context, "sms_inbox")
                .setContentTitle(displayTitle)
                .setContentText(body)
                .setSmallIcon(android.R.drawable.sym_action_email)
                .setContentIntent(pending)
                .setAutoCancel(true)
                .build()
            nm.notify(noteId, note)
        }
    }
}

class MmsDeliverReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // Required for Android Default SMS App eligibility
    }
}

class RespondViaMessageService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null
}
