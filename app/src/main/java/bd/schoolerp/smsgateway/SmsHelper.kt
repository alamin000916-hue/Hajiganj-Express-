package bd.schoolerp.smsgateway

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import android.provider.Telephony
import android.telephony.SmsManager
import android.telephony.SubscriptionManager
import android.view.View
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object SmsHelper {
    val PRIMARY = Color.parseColor("#0B6E4F")
    val PRIMARY_DARK = Color.parseColor("#08543C")
    val PRIMARY_SOFT = Color.parseColor("#E3F4EC")
    val ACCENT = Color.parseColor("#138A63")
    val BG_WHITE = Color.WHITE
    val BG_LIST = Color.WHITE
    val BG_CHAT = Color.parseColor("#ECF2EF")
    val BG_SETTINGS = Color.parseColor("#F3F6F4")
    val BUBBLE_OUT = Color.parseColor("#D5F2E3")
    val BUBBLE_IN = Color.WHITE
    val TEXT_PRIMARY = Color.parseColor("#111C18")
    val TEXT_SECONDARY = Color.parseColor("#60726B")
    val DIVIDER = Color.parseColor("#EBF0EE")
    val CHIP_BG = Color.parseColor("#F0F4F2")
    val DANGER = Color.parseColor("#C62828")
    val AMBER = Color.parseColor("#B26A00")
    val AMBER_SOFT = Color.parseColor("#FFF4E0")

    private val AVATAR_COLORS = intArrayOf(
        Color.parseColor("#0B6E4F"),
        Color.parseColor("#1E6FA8"),
        Color.parseColor("#7A49A5"),
        Color.parseColor("#0D7C86"),
        Color.parseColor("#C44536"),
        Color.parseColor("#D47A1E"),
        Color.parseColor("#2E7D32"),
        Color.parseColor("#4F5D95")
    )

    fun dp(context: Context, value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt()

    fun roundedBg(
        color: Int,
        radiusDp: Float,
        strokeColor: Int = Color.TRANSPARENT,
        strokePx: Int = 0,
        context: Context
    ): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = radiusDp * context.resources.displayMetrics.density
            if (strokePx > 0) setStroke(strokePx, strokeColor)
        }
    }

    fun bubbleBg(isSent: Boolean, context: Context): GradientDrawable {
        val d = context.resources.displayMetrics.density
        val r = 18f * d
        val tail = 4f * d
        return GradientDrawable().apply {
            setColor(if (isSent) BUBBLE_OUT else BUBBLE_IN)
            // topLeft, topRight, bottomRight, bottomLeft
            cornerRadii = if (isSent) {
                floatArrayOf(r, r, r, r, tail, tail, r, r)
            } else {
                floatArrayOf(tail, tail, r, r, r, r, r, r)
            }
            if (!isSent) setStroke((1 * d).toInt(), Color.parseColor("#E1E8E4"))
        }
    }

    fun applyRipple(view: View, bgColor: Int, radiusDp: Float, context: Context) {
        val base = roundedBg(bgColor, radiusDp, context = context)
        view.background = RippleDrawable(ColorStateList.valueOf(Color.parseColor("#220B6E4F")), base, base)
    }

    fun avatarColor(seed: String): Int {
        val hash = kotlin.math.abs(seed.hashCode())
        return AVATAR_COLORS[hash % AVATAR_COLORS.size]
    }

    fun normalizeNumber(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return when {
            digits.length >= 11 && digits.startsWith("880") -> digits.takeLast(10)
            digits.length == 11 && digits.startsWith("01") -> digits.takeLast(10)
            digits.length > 10 -> digits.takeLast(10)
            else -> raw.trim()
        }
    }

    fun lookupContactName(context: Context, phone: String): String? {
        if (context.checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) return null
        if (phone.isBlank()) return null
        return runCatching {
            val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(phone))
            context.contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                null, null, null
            )?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
    }

    fun formatTime(timestamp: Long): String {
        if (timestamp <= 0L) return ""
        val now = Calendar.getInstance()
        val msg = Calendar.getInstance().apply { timeInMillis = timestamp }
        return if (now.get(Calendar.YEAR) == msg.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == msg.get(Calendar.DAY_OF_YEAR)
        ) {
            SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(timestamp))
        } else {
            SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date(timestamp))
        }
    }

    fun formatBubbleTime(timestamp: Long): String {
        if (timestamp <= 0L) return ""
        return SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(timestamp))
    }

    fun formatDateLabel(timestamp: Long): String {
        if (timestamp <= 0L) return ""
        val now = Calendar.getInstance()
        val msg = Calendar.getInstance().apply { timeInMillis = timestamp }
        val sameYear = now.get(Calendar.YEAR) == msg.get(Calendar.YEAR)
        return when {
            sameYear && now.get(Calendar.DAY_OF_YEAR) == msg.get(Calendar.DAY_OF_YEAR) -> "আজ"
            sameYear && now.get(Calendar.DAY_OF_YEAR) - msg.get(Calendar.DAY_OF_YEAR) == 1 -> "গতকাল"
            else -> SimpleDateFormat("dd MMMM yyyy", Locale.getDefault()).format(Date(timestamp))
        }
    }

    fun dayKey(timestamp: Long): String {
        val c = Calendar.getInstance().apply { timeInMillis = timestamp }
        return "${c.get(Calendar.YEAR)}-${c.get(Calendar.DAY_OF_YEAR)}"
    }

    @Suppress("DEPRECATION", "MissingPermission")
    fun smsManager(context: Context): SmsManager {
        val base = if (Build.VERSION.SDK_INT >= 31) {
            context.getSystemService(SmsManager::class.java)
        } else {
            SmsManager.getDefault()
        }
        if (Build.VERSION.SDK_INT >= 31) {
            var subId = SubscriptionManager.getDefaultSmsSubscriptionId()
            if (subId == SubscriptionManager.INVALID_SUBSCRIPTION_ID) {
                val subMgr = context.getSystemService(SubscriptionManager::class.java)
                val firstActive = runCatching { subMgr?.activeSubscriptionInfoList?.firstOrNull() }.getOrNull()
                if (firstActive != null) subId = firstActive.subscriptionId
            }
            if (subId != SubscriptionManager.INVALID_SUBSCRIPTION_ID) {
                return base.createForSubscriptionId(subId)
            }
        }
        return base
    }

    fun saveSentMessage(context: Context, to: String, body: String) {
        runCatching {
            val values = ContentValues().apply {
                put(Telephony.Sms.Sent.ADDRESS, to)
                put(Telephony.Sms.Sent.BODY, body)
                put(Telephony.Sms.Sent.DATE, System.currentTimeMillis())
                put(Telephony.Sms.Sent.READ, 1)
                put(Telephony.Sms.Sent.SEEN, 1)
            }
            context.contentResolver.insert(Telephony.Sms.Sent.CONTENT_URI, values)
        }
    }

    fun isDefaultSmsApp(context: Context): Boolean {
        return Telephony.Sms.getDefaultSmsPackage(context) == context.packageName
    }
}
