package bd.schoolerp.smsgateway

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.provider.Telephony
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    data class ThreadItem(
        val key: String,
        val address: String,
        val displayName: String,
        val lastBody: String,
        val lastDate: Long,
        val lastIsSent: Boolean,
        var unreadCount: Int
    )

    private lateinit var listContainer: LinearLayout
    private lateinit var statusChip: TextView
    private lateinit var searchBar: EditText
    private lateinit var chipAll: TextView
    private lateinit var chipUnread: TextView
    private lateinit var chipSent: TextView

    private var activeFilter = "all"
    private var allThreads: List<ThreadItem> = emptyList()
    private val contactCache = HashMap<String, String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val rootFrame = FrameLayout(this).apply {
            setBackgroundColor(SmsHelper.BG_LIST)
        }

        val mainCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        // Modern White App Bar (clean Google Messages feel)
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(SmsHelper.BG_WHITE)
            setPadding(
                SmsHelper.dp(this@MainActivity, 18),
                SmsHelper.dp(this@MainActivity, 16),
                SmsHelper.dp(this@MainActivity, 12),
                SmsHelper.dp(this@MainActivity, 8)
            )
        }

        val brandCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        brandCol.addView(TextView(this).apply {
            text = "হাজীগঞ্জ এক্সপ্রেস"
            textSize = 22f
            setTypeface(null, Typeface.BOLD)
            setTextColor(SmsHelper.PRIMARY)
        })
        header.addView(brandCol)

        statusChip = TextView(this).apply {
            text = "○ বন্ধ"
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            setPadding(
                SmsHelper.dp(this@MainActivity, 10),
                SmsHelper.dp(this@MainActivity, 5),
                SmsHelper.dp(this@MainActivity, 10),
                SmsHelper.dp(this@MainActivity, 5)
            )
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { rightMargin = SmsHelper.dp(this@MainActivity, 8) }
            setOnClickListener { startActivity(Intent(this@MainActivity, SettingsActivity::class.java)) }
        }
        header.addView(statusChip)

        val settingsBtn = TextView(this).apply {
            text = "⚙"
            textSize = 20f
            setTextColor(SmsHelper.TEXT_PRIMARY)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(SmsHelper.dp(this@MainActivity, 40), SmsHelper.dp(this@MainActivity, 40))
            SmsHelper.applyRipple(this, SmsHelper.CHIP_BG, 20f, this@MainActivity)
            setOnClickListener { startActivity(Intent(this@MainActivity, SettingsActivity::class.java)) }
        }
        header.addView(settingsBtn)
        mainCol.addView(header)

        // Pill Search Bar (always visible, crisp like Google Messages)
        val searchWrap = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = SmsHelper.roundedBg(SmsHelper.CHIP_BG, 26f, context = this@MainActivity)
            setPadding(
                SmsHelper.dp(this@MainActivity, 14),
                SmsHelper.dp(this@MainActivity, 2),
                SmsHelper.dp(this@MainActivity, 14),
                SmsHelper.dp(this@MainActivity, 2)
            )
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                SmsHelper.dp(this@MainActivity, 46)
            ).apply {
                setMargins(
                    SmsHelper.dp(this@MainActivity, 16),
                    SmsHelper.dp(this@MainActivity, 6),
                    SmsHelper.dp(this@MainActivity, 16),
                    SmsHelper.dp(this@MainActivity, 10)
                )
            }
        }
        searchWrap.addView(TextView(this).apply {
            text = "🔍"
            textSize = 14f
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { rightMargin = SmsHelper.dp(this@MainActivity, 8) }
        })
        searchBar = EditText(this).apply {
            hint = "নাম, নম্বর বা মেসেজ খুঁজুন"
            textSize = 15f
            setSingleLine(true)
            setBackgroundColor(Color.TRANSPARENT)
            setTextColor(SmsHelper.TEXT_PRIMARY)
            setHintTextColor(SmsHelper.TEXT_SECONDARY)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    renderThreads(s?.toString().orEmpty())
                }
                override fun afterTextChanged(s: Editable?) {}
            })
        }
        searchWrap.addView(searchBar)
        mainCol.addView(searchWrap)

        // Filter Chips Row
        val chipRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(
                SmsHelper.dp(this@MainActivity, 16),
                0,
                SmsHelper.dp(this@MainActivity, 16),
                SmsHelper.dp(this@MainActivity, 8)
            )
        }
        chipAll = makeFilterChip("সব") { activeFilter = "all"; updateChips(); renderThreads(searchBar.text.toString()) }
        chipUnread = makeFilterChip("অপঠিত") { activeFilter = "unread"; updateChips(); renderThreads(searchBar.text.toString()) }
        chipSent = makeFilterChip("প্রেরিত") { activeFilter = "sent"; updateChips(); renderThreads(searchBar.text.toString()) }
        chipRow.addView(chipAll)
        chipRow.addView(chipUnread)
        chipRow.addView(chipSent)
        mainCol.addView(chipRow)
        updateChips()

        // Thin hairline divider
        mainCol.addView(View(this).apply {
            setBackgroundColor(SmsHelper.DIVIDER)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, SmsHelper.dp(this@MainActivity, 1))
        })

        // Scrollable conversation list
        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        listContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, SmsHelper.dp(this@MainActivity, 4), 0, SmsHelper.dp(this@MainActivity, 92))
        }
        scroll.addView(listContainer)
        mainCol.addView(scroll)
        rootFrame.addView(mainCol)

        // Elevated Rounded Pill FAB
        val fab = Button(this).apply {
            text = "✎  নতুন মেসেজ"
            textSize = 14.5f
            isAllCaps = false
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            elevation = SmsHelper.dp(this@MainActivity, 6).toFloat()
            SmsHelper.applyRipple(this, SmsHelper.PRIMARY, 18f, this@MainActivity)
            setPadding(
                SmsHelper.dp(this@MainActivity, 20),
                SmsHelper.dp(this@MainActivity, 14),
                SmsHelper.dp(this@MainActivity, 20),
                SmsHelper.dp(this@MainActivity, 14)
            )
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.END
            ).apply {
                setMargins(0, 0, SmsHelper.dp(this@MainActivity, 18), SmsHelper.dp(this@MainActivity, 24))
            }
            setOnClickListener {
                startActivity(Intent(this@MainActivity, ConversationActivity::class.java))
            }
        }
        rootFrame.addView(fab)

        setContentView(rootFrame)
        requestCorePermissionsIfNeeded()
    }

    private fun makeFilterChip(label: String, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            setPadding(
                SmsHelper.dp(this@MainActivity, 15),
                SmsHelper.dp(this@MainActivity, 7),
                SmsHelper.dp(this@MainActivity, 15),
                SmsHelper.dp(this@MainActivity, 7)
            )
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { rightMargin = SmsHelper.dp(this@MainActivity, 8) }
            setOnClickListener { onClick() }
        }
    }

    private fun updateChips() {
        val map = listOf(chipAll to "all", chipUnread to "unread", chipSent to "sent")
        for ((tv, id) in map) {
            val active = activeFilter == id
            tv.setTextColor(if (active) SmsHelper.PRIMARY else SmsHelper.TEXT_SECONDARY)
            tv.background = SmsHelper.roundedBg(
                if (active) SmsHelper.PRIMARY_SOFT else SmsHelper.CHIP_BG,
                18f,
                if (active) Color.parseColor("#B5E2CD") else Color.TRANSPARENT,
                if (active) SmsHelper.dp(this, 1) else 0,
                this
            )
        }
    }

    override fun onResume() {
        super.onResume()
        updateGatewayStatus()
        if (checkSelfPermission(Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED) {
            loadThreads()
        } else {
            showPermissionPrompt()
        }
    }

    private fun updateGatewayStatus() {
        val running = GatewayPrefs.isRunning(this)
        statusChip.text = if (running) "● গেটওয়ে চালু" else "○ গেটওয়ে বন্ধ"
        statusChip.setTextColor(if (running) SmsHelper.PRIMARY else SmsHelper.TEXT_SECONDARY)
        statusChip.background = SmsHelper.roundedBg(
            if (running) SmsHelper.PRIMARY_SOFT else SmsHelper.CHIP_BG,
            16f, context = this
        )
    }

    private fun requestCorePermissionsIfNeeded() {
        val needed = mutableListOf(
            Manifest.permission.READ_SMS,
            Manifest.permission.SEND_SMS,
            Manifest.permission.RECEIVE_SMS,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.READ_CONTACTS
        )
        if (Build.VERSION.SDK_INT >= 33) needed.add(Manifest.permission.POST_NOTIFICATIONS)
        val missing = needed.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) requestPermissions(missing.toTypedArray(), 100)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (checkSelfPermission(Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED) {
            loadThreads()
        } else {
            Toast.makeText(this, "ইনবক্স দেখতে SMS পারমিশন দিন", Toast.LENGTH_LONG).show()
            showPermissionPrompt()
        }
    }

    private fun showPermissionPrompt() {
        listContainer.removeAllViews()
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(SmsHelper.dp(this@MainActivity, 24), SmsHelper.dp(this@MainActivity, 32), SmsHelper.dp(this@MainActivity, 24), SmsHelper.dp(this@MainActivity, 32))
            background = SmsHelper.roundedBg(SmsHelper.CHIP_BG, 20f, context = this@MainActivity)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(SmsHelper.dp(this@MainActivity, 20), SmsHelper.dp(this@MainActivity, 24), SmsHelper.dp(this@MainActivity, 20), 0) }
        }
        card.addView(TextView(this).apply {
            text = "💬"
            textSize = 36f
            gravity = Gravity.CENTER
        })
        card.addView(TextView(this).apply {
            text = "ইনবক্স চালু করতে SMS পারমিশন দিন"
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            setTextColor(SmsHelper.TEXT_PRIMARY)
            setPadding(0, SmsHelper.dp(this@MainActivity, 10), 0, SmsHelper.dp(this@MainActivity, 16))
        })
        card.addView(Button(this).apply {
            text = "পারমিশন দিন"
            isAllCaps = false
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            SmsHelper.applyRipple(this, SmsHelper.PRIMARY, 22f, this@MainActivity)
            setPadding(SmsHelper.dp(this@MainActivity, 24), SmsHelper.dp(this@MainActivity, 10), SmsHelper.dp(this@MainActivity, 24), SmsHelper.dp(this@MainActivity, 10))
            setOnClickListener { requestCorePermissionsIfNeeded() }
        })
        listContainer.addView(card)
    }

    private fun loadThreads() {
        val grouped = LinkedHashMap<String, ThreadItem>()
        try {
            val cursor = contentResolver.query(
                Telephony.Sms.CONTENT_URI,
                arrayOf("_id", "address", "body", "date", "type", "read"),
                null, null, "date DESC"
            )
            cursor?.use {
                val addrIdx = it.getColumnIndex("address")
                val bodyIdx = it.getColumnIndex("body")
                val dateIdx = it.getColumnIndex("date")
                val typeIdx = it.getColumnIndex("type")
                val readIdx = it.getColumnIndex("read")
                var scanned = 0
                while (it.moveToNext() && scanned < 600) {
                    val address = if (addrIdx >= 0) it.getString(addrIdx) ?: "Unknown" else "Unknown"
                    val body = if (bodyIdx >= 0) it.getString(bodyIdx) ?: "" else ""
                    val date = if (dateIdx >= 0) it.getLong(dateIdx) else 0L
                    val type = if (typeIdx >= 0) it.getInt(typeIdx) else 1
                    val isRead = if (readIdx >= 0) it.getInt(readIdx) == 1 else true
                    val key = SmsHelper.normalizeNumber(address)

                    val existing = grouped[key]
                    if (existing == null) {
                        val name = contactCache.getOrPut(key) {
                            SmsHelper.lookupContactName(this, address) ?: address
                        }
                        grouped[key] = ThreadItem(
                            key = key,
                            address = address,
                            displayName = name,
                            lastBody = body,
                            lastDate = date,
                            lastIsSent = type == Telephony.Sms.MESSAGE_TYPE_SENT,
                            unreadCount = if (!isRead && type != Telephony.Sms.MESSAGE_TYPE_SENT) 1 else 0
                        )
                    } else if (!isRead && type != Telephony.Sms.MESSAGE_TYPE_SENT) {
                        existing.unreadCount++
                    }
                    scanned++
                }
            }
        } catch (_: Exception) {
        }
        allThreads = grouped.values.toList()
        renderThreads(searchBar.text?.toString().orEmpty())
    }

    private fun renderThreads(query: String) {
        listContainer.removeAllViews()
        val q = query.trim().lowercase()
        val filtered = allThreads.filter { item ->
            val matchFilter = when (activeFilter) {
                "unread" -> item.unreadCount > 0
                "sent" -> item.lastIsSent
                else -> true
            }
            val matchQuery = q.isEmpty() ||
                item.displayName.lowercase().contains(q) ||
                item.address.lowercase().contains(q) ||
                item.lastBody.lowercase().contains(q)
            matchFilter && matchQuery
        }

        if (filtered.isEmpty()) {
            listContainer.addView(TextView(this).apply {
                text = when {
                    q.isNotEmpty() -> "খুঁজে পাওয়া যায়নি"
                    activeFilter == "unread" -> "কোনো অপঠিত মেসেজ নেই 🎉"
                    else -> "এখনো কোনো মেসেজ নেই।\nনিচের 'নতুন মেসেজ' বাটনে চাপুন।"
                }
                textSize = 15f
                gravity = Gravity.CENTER
                setTextColor(SmsHelper.TEXT_SECONDARY)
                setPadding(
                    SmsHelper.dp(this@MainActivity, 20),
                    SmsHelper.dp(this@MainActivity, 64),
                    SmsHelper.dp(this@MainActivity, 20),
                    SmsHelper.dp(this@MainActivity, 20)
                )
            })
            return
        }

        for (item in filtered) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(
                    SmsHelper.dp(this@MainActivity, 16),
                    SmsHelper.dp(this@MainActivity, 12),
                    SmsHelper.dp(this@MainActivity, 16),
                    SmsHelper.dp(this@MainActivity, 12)
                )
                SmsHelper.applyRipple(this, SmsHelper.BG_LIST, 0f, this@MainActivity)
                setOnClickListener {
                    startActivity(Intent(this@MainActivity, ConversationActivity::class.java).apply {
                        putExtra("address", item.address)
                        putExtra("display_name", item.displayName)
                    })
                }
            }

            // 48dp Circular Avatar
            val initial = item.displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "#"
            val avatar = TextView(this).apply {
                text = initial
                textSize = 19f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                background = SmsHelper.roundedBg(SmsHelper.avatarColor(item.key), 24f, context = this@MainActivity)
                layoutParams = LinearLayout.LayoutParams(
                    SmsHelper.dp(this@MainActivity, 48),
                    SmsHelper.dp(this@MainActivity, 48)
                ).apply { rightMargin = SmsHelper.dp(this@MainActivity, 14) }
            }
            row.addView(avatar)

            // Middle content
            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }

            val topLine = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            topLine.addView(TextView(this).apply {
                text = item.displayName
                textSize = 16f
                setTypeface(null, if (item.unreadCount > 0) Typeface.BOLD else Typeface.BOLD)
                setTextColor(SmsHelper.TEXT_PRIMARY)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            topLine.addView(TextView(this).apply {
                text = SmsHelper.formatTime(item.lastDate)
                textSize = 11.5f
                setTextColor(if (item.unreadCount > 0) SmsHelper.PRIMARY else SmsHelper.TEXT_SECONDARY)
                setTypeface(null, if (item.unreadCount > 0) Typeface.BOLD else Typeface.NORMAL)
            })
            col.addView(topLine)

            val bottomLine = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = SmsHelper.dp(this@MainActivity, 4) }
            }
            val prefix = if (item.lastIsSent) "আপনি: " else ""
            bottomLine.addView(TextView(this).apply {
                text = prefix + item.lastBody.replace("\n", " ")
                textSize = 13.5f
                setTypeface(null, if (item.unreadCount > 0) Typeface.BOLD else Typeface.NORMAL)
                setTextColor(if (item.unreadCount > 0) SmsHelper.TEXT_PRIMARY else SmsHelper.TEXT_SECONDARY)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            if (item.unreadCount > 0) {
                bottomLine.addView(TextView(this).apply {
                    text = item.unreadCount.toString()
                    textSize = 11f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.WHITE)
                    gravity = Gravity.CENTER
                    minWidth = SmsHelper.dp(this@MainActivity, 20)
                    background = SmsHelper.roundedBg(SmsHelper.PRIMARY, 10f, context = this@MainActivity)
                    setPadding(
                        SmsHelper.dp(this@MainActivity, 6),
                        SmsHelper.dp(this@MainActivity, 2),
                        SmsHelper.dp(this@MainActivity, 6),
                        SmsHelper.dp(this@MainActivity, 2)
                    )
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { leftMargin = SmsHelper.dp(this@MainActivity, 8) }
                })
            }
            col.addView(bottomLine)
            row.addView(col)
            listContainer.addView(row)

            // Indented hairline divider (starts after avatar, like WhatsApp)
            listContainer.addView(View(this).apply {
                setBackgroundColor(SmsHelper.DIVIDER)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    SmsHelper.dp(this@MainActivity, 1)
                ).apply { leftMargin = SmsHelper.dp(this@MainActivity, 78) }
            })
        }
    }
}
