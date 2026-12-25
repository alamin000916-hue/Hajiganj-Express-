package bd.schoolerp.smsgateway

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.provider.Telephony
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class ConversationActivity : Activity() {
    private var currentAddress: String = ""
    private var displayName: String = ""
    private lateinit var messagesContainer: LinearLayout
    private lateinit var scrollView: ScrollView
    private lateinit var toInput: EditText
    private lateinit var msgInput: EditText
    private lateinit var titleText: TextView
    private lateinit var subtitleText: TextView
    private lateinit var avatarView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        currentAddress = intent.getStringExtra("address") ?: extractSchemeNumber(intent)
        displayName = intent.getStringExtra("display_name")
            ?: (if (currentAddress.isNotBlank()) SmsHelper.lookupContactName(this, currentAddress) ?: currentAddress else "নতুন মেসেজ")

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(SmsHelper.BG_CHAT)
        }

        // Modern Chat App Bar
        val appBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(SmsHelper.BG_WHITE)
            setPadding(
                SmsHelper.dp(this@ConversationActivity, 6),
                SmsHelper.dp(this@ConversationActivity, 10),
                SmsHelper.dp(this@ConversationActivity, 8),
                SmsHelper.dp(this@ConversationActivity, 10)
            )
            elevation = SmsHelper.dp(this@ConversationActivity, 3).toFloat()
        }

        val backBtn = TextView(this).apply {
            text = "←"
            textSize = 24f
            setTextColor(SmsHelper.TEXT_PRIMARY)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(SmsHelper.dp(this@ConversationActivity, 40), SmsHelper.dp(this@ConversationActivity, 40))
            SmsHelper.applyRipple(this, Color.TRANSPARENT, 20f, this@ConversationActivity)
            setOnClickListener { finish() }
        }
        appBar.addView(backBtn)

        avatarView = TextView(this).apply {
            text = if (currentAddress.isNotBlank()) displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "#" else "✎"
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = SmsHelper.roundedBg(
                SmsHelper.avatarColor(if (currentAddress.isNotBlank()) SmsHelper.normalizeNumber(currentAddress) else "new"),
                19f, context = this@ConversationActivity
            )
            layoutParams = LinearLayout.LayoutParams(SmsHelper.dp(this@ConversationActivity, 38), SmsHelper.dp(this@ConversationActivity, 38)).apply {
                leftMargin = SmsHelper.dp(this@ConversationActivity, 4)
                rightMargin = SmsHelper.dp(this@ConversationActivity, 10)
            }
        }
        appBar.addView(avatarView)

        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        titleText = TextView(this).apply {
            text = displayName
            textSize = 16.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(SmsHelper.TEXT_PRIMARY)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        subtitleText = TextView(this).apply {
            text = if (currentAddress.isNotBlank() && displayName != currentAddress) currentAddress else "SMS চ্যাট"
            textSize = 12f
            setTextColor(SmsHelper.TEXT_SECONDARY)
            maxLines = 1
        }
        titleCol.addView(titleText)
        titleCol.addView(subtitleText)
        appBar.addView(titleCol)

        if (currentAddress.isNotBlank()) {
            val callBtn = TextView(this).apply {
                text = "📞"
                textSize = 16f
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(SmsHelper.dp(this@ConversationActivity, 38), SmsHelper.dp(this@ConversationActivity, 38)).apply {
                    rightMargin = SmsHelper.dp(this@ConversationActivity, 4)
                }
                SmsHelper.applyRipple(this, SmsHelper.CHIP_BG, 19f, this@ConversationActivity)
                setOnClickListener {
                    runCatching { startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$currentAddress"))) }
                }
            }
            appBar.addView(callBtn)

            val delBtn = TextView(this).apply {
                text = "🗑"
                textSize = 16f
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(SmsHelper.dp(this@ConversationActivity, 38), SmsHelper.dp(this@ConversationActivity, 38))
                SmsHelper.applyRipple(this, SmsHelper.CHIP_BG, 19f, this@ConversationActivity)
                setOnClickListener { confirmDeleteThread() }
            }
            appBar.addView(delBtn)
        }
        root.addView(appBar)

        // Recipient input (only for new message)
        toInput = EditText(this).apply {
            hint = "প্রাপকের নম্বর লিখুন (যেমন 018xxxxxxxx)"
            setSingleLine(true)
            textSize = 15f
            setTextColor(SmsHelper.TEXT_PRIMARY)
            setHintTextColor(SmsHelper.TEXT_SECONDARY)
            background = SmsHelper.roundedBg(Color.WHITE, 14f, SmsHelper.DIVIDER, SmsHelper.dp(this@ConversationActivity, 1), this@ConversationActivity)
            setPadding(SmsHelper.dp(this@ConversationActivity, 16), SmsHelper.dp(this@ConversationActivity, 12), SmsHelper.dp(this@ConversationActivity, 16), SmsHelper.dp(this@ConversationActivity, 12))
            visibility = if (currentAddress.isBlank()) View.VISIBLE else View.GONE
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(SmsHelper.dp(this@ConversationActivity, 12), SmsHelper.dp(this@ConversationActivity, 10), SmsHelper.dp(this@ConversationActivity, 12), 0)
            }
        }
        root.addView(toInput)

        // Messages scroll area
        scrollView = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        messagesContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(
                SmsHelper.dp(this@ConversationActivity, 12),
                SmsHelper.dp(this@ConversationActivity, 12),
                SmsHelper.dp(this@ConversationActivity, 12),
                SmsHelper.dp(this@ConversationActivity, 12)
            )
        }
        scrollView.addView(messagesContainer)
        root.addView(scrollView)

        // Floating Pill Compose Bar + Circular Send Button
        val composeBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.BOTTOM
            setPadding(
                SmsHelper.dp(this@ConversationActivity, 10),
                SmsHelper.dp(this@ConversationActivity, 6),
                SmsHelper.dp(this@ConversationActivity, 10),
                SmsHelper.dp(this@ConversationActivity, 12)
            )
        }

        msgInput = EditText(this).apply {
            hint = "মেসেজ লিখুন..."
            textSize = 15.5f
            maxLines = 5
            setTextColor(SmsHelper.TEXT_PRIMARY)
            setHintTextColor(SmsHelper.TEXT_SECONDARY)
            background = SmsHelper.roundedBg(Color.WHITE, 24f, Color.parseColor("#DCE5E1"), SmsHelper.dp(this@ConversationActivity, 1), this@ConversationActivity)
            elevation = SmsHelper.dp(this@ConversationActivity, 1).toFloat()
            setPadding(
                SmsHelper.dp(this@ConversationActivity, 18),
                SmsHelper.dp(this@ConversationActivity, 11),
                SmsHelper.dp(this@ConversationActivity, 18),
                SmsHelper.dp(this@ConversationActivity, 11)
            )
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                rightMargin = SmsHelper.dp(this@ConversationActivity, 8)
            }
        }
        composeBar.addView(msgInput)

        val sendBtn = TextView(this).apply {
            text = "➤"
            textSize = 19f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            elevation = SmsHelper.dp(this@ConversationActivity, 3).toFloat()
            SmsHelper.applyRipple(this, SmsHelper.PRIMARY, 24f, this@ConversationActivity)
            layoutParams = LinearLayout.LayoutParams(SmsHelper.dp(this@ConversationActivity, 48), SmsHelper.dp(this@ConversationActivity, 48))
            setOnClickListener { sendMessage() }
        }
        composeBar.addView(sendBtn)
        root.addView(composeBar)

        setContentView(root)
        if (currentAddress.isNotBlank()) {
            markThreadRead()
            loadMessages()
        }
    }

    private fun extractSchemeNumber(intent: Intent): String {
        val data = intent.data ?: return ""
        return (data.schemeSpecificPart ?: "").substringBefore("?").trim()
    }

    private fun markThreadRead() {
        if (!SmsHelper.isDefaultSmsApp(this)) return
        val key = SmsHelper.normalizeNumber(currentAddress)
        runCatching {
            val values = ContentValues().apply {
                put(Telephony.Sms.Inbox.READ, 1)
                put(Telephony.Sms.Inbox.SEEN, 1)
            }
            contentResolver.update(Telephony.Sms.Inbox.CONTENT_URI, values, "address LIKE ?", arrayOf("%$key%"))
        }
    }

    private fun loadMessages() {
        messagesContainer.removeAllViews()
        if (checkSelfPermission(Manifest.permission.READ_SMS) != PackageManager.PERMISSION_GRANTED) return
        val targetKey = SmsHelper.normalizeNumber(currentAddress)
        data class Msg(val body: String, val date: Long, val isSent: Boolean)
        val list = ArrayList<Msg>()
        try {
            contentResolver.query(
                Telephony.Sms.CONTENT_URI,
                arrayOf("address", "body", "date", "type"),
                "address LIKE ?",
                arrayOf("%$targetKey%"),
                "date ASC"
            )?.use { c ->
                val addrIdx = c.getColumnIndex("address")
                val bodyIdx = c.getColumnIndex("body")
                val dateIdx = c.getColumnIndex("date")
                val typeIdx = c.getColumnIndex("type")
                while (c.moveToNext()) {
                    val addr = if (addrIdx >= 0) c.getString(addrIdx) ?: "" else ""
                    if (SmsHelper.normalizeNumber(addr) != targetKey) continue
                    val body = if (bodyIdx >= 0) c.getString(bodyIdx) ?: "" else ""
                    val date = if (dateIdx >= 0) c.getLong(dateIdx) else 0L
                    val type = if (typeIdx >= 0) c.getInt(typeIdx) else 1
                    list.add(Msg(body, date, type == Telephony.Sms.MESSAGE_TYPE_SENT))
                }
            }
        } catch (_: Exception) {
        }

        val maxBubbleWidth = (resources.displayMetrics.widthPixels * 0.78).toInt()
        var lastDay = ""
        for (m in list.takeLast(150)) {
            val dk = SmsHelper.dayKey(m.date)
            if (dk != lastDay) {
                lastDay = dk
                val dayWrap = LinearLayout(this).apply {
                    gravity = Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        topMargin = SmsHelper.dp(this@ConversationActivity, 6)
                        bottomMargin = SmsHelper.dp(this@ConversationActivity, 10)
                    }
                }
                dayWrap.addView(TextView(this).apply {
                    text = SmsHelper.formatDateLabel(m.date)
                    textSize = 11.5f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(SmsHelper.TEXT_SECONDARY)
                    background = SmsHelper.roundedBg(Color.parseColor("#DFE8E4"), 12f, context = this@ConversationActivity)
                    setPadding(
                        SmsHelper.dp(this@ConversationActivity, 12),
                        SmsHelper.dp(this@ConversationActivity, 4),
                        SmsHelper.dp(this@ConversationActivity, 12),
                        SmsHelper.dp(this@ConversationActivity, 4)
                    )
                })
                messagesContainer.addView(dayWrap)
            }

            val wrapper = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = if (m.isSent) Gravity.END else Gravity.START
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = SmsHelper.dp(this@ConversationActivity, 6) }
            }
            val bubble = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = SmsHelper.bubbleBg(m.isSent, this@ConversationActivity)
                setPadding(
                    SmsHelper.dp(this@ConversationActivity, 14),
                    SmsHelper.dp(this@ConversationActivity, 9),
                    SmsHelper.dp(this@ConversationActivity, 14),
                    SmsHelper.dp(this@ConversationActivity, 6)
                )
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            }
            bubble.addView(TextView(this).apply {
                text = m.body
                textSize = 15f
                maxWidth = maxBubbleWidth
                setLineSpacing(SmsHelper.dp(this@ConversationActivity, 2).toFloat(), 1f)
                setTextColor(SmsHelper.TEXT_PRIMARY)
            })
            val meta = TextView(this).apply {
                text = SmsHelper.formatBubbleTime(m.date) + (if (m.isSent) "  ✓" else "")
                textSize = 10.5f
                setTextColor(if (m.isSent) SmsHelper.PRIMARY else SmsHelper.TEXT_SECONDARY)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = SmsHelper.dp(this@ConversationActivity, 3)
                    gravity = Gravity.END
                }
            }
            bubble.addView(meta)
            wrapper.addView(bubble)
            messagesContainer.addView(wrapper)
        }
        scrollView.post { scrollView.fullScroll(View.FOCUS_DOWN) }
    }

    private fun sendMessage() {
        val to = if (currentAddress.isNotBlank()) currentAddress else toInput.text.toString().trim()
        val body = msgInput.text.toString().trim()
        if (to.isEmpty() || body.isEmpty()) {
            Toast.makeText(this, "নম্বর ও মেসেজ লিখুন", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val sms = SmsHelper.smsManager(this)
            val parts = sms.divideMessage(body)
            if (parts.size == 1) sms.sendTextMessage(to, null, body, null, null)
            else sms.sendMultipartTextMessage(to, null, parts, null, null)
            SmsHelper.saveSentMessage(this, to, body)
            msgInput.setText("")
            if (currentAddress.isBlank()) {
                currentAddress = to
                displayName = SmsHelper.lookupContactName(this, to) ?: to
                titleText.text = displayName
                subtitleText.text = if (displayName != to) to else "SMS চ্যাট"
                avatarView.text = displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "#"
                toInput.visibility = View.GONE
            }
            loadMessages()
        } catch (e: Exception) {
            Toast.makeText(this, "পাঠানো যায়নি: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun confirmDeleteThread() {
        if (!SmsHelper.isDefaultSmsApp(this)) {
            Toast.makeText(this, "মেসেজ ডিলিট করতে অ্যাপটি Default SMS App হতে হবে", Toast.LENGTH_LONG).show()
            return
        }
        AlertDialog.Builder(this)
            .setTitle("চ্যাট ডিলিট করবেন?")
            .setMessage("$displayName-এর সব SMS মুছে যাবে।")
            .setPositiveButton("ডিলিট") { _, _ ->
                val key = SmsHelper.normalizeNumber(currentAddress)
                runCatching {
                    contentResolver.delete(Telephony.Sms.CONTENT_URI, "address LIKE ?", arrayOf("%$key%"))
                }
                Toast.makeText(this, "ডিলিট হয়েছে", Toast.LENGTH_SHORT).show()
                finish()
            }
            .setNegativeButton("বাতিল", null)
            .show()
    }
}
