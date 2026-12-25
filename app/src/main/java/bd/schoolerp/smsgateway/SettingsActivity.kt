package bd.schoolerp.smsgateway

import android.Manifest
import android.app.Activity
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.provider.Telephony
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class SettingsActivity : Activity() {
    private lateinit var urlInput: EditText
    private lateinit var tokenInput: EditText
    private lateinit var gatewayPill: TextView
    private lateinit var defaultSmsPill: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(SmsHelper.BG_SETTINGS)
        }

        // Top Bar
        val appBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(SmsHelper.BG_WHITE)
            setPadding(
                SmsHelper.dp(this@SettingsActivity, 8),
                SmsHelper.dp(this@SettingsActivity, 12),
                SmsHelper.dp(this@SettingsActivity, 16),
                SmsHelper.dp(this@SettingsActivity, 12)
            )
            elevation = SmsHelper.dp(this@SettingsActivity, 2).toFloat()
        }
        val backBtn = TextView(this).apply {
            text = "←"
            textSize = 24f
            setTextColor(SmsHelper.TEXT_PRIMARY)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(SmsHelper.dp(this@SettingsActivity, 40), SmsHelper.dp(this@SettingsActivity, 40))
            SmsHelper.applyRipple(this, Color.TRANSPARENT, 20f, this@SettingsActivity)
            setOnClickListener { finish() }
        }
        appBar.addView(backBtn)
        appBar.addView(TextView(this).apply {
            text = "সেটিংস ও গেটওয়ে"
            textSize = 19f
            setTypeface(null, Typeface.BOLD)
            setTextColor(SmsHelper.TEXT_PRIMARY)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { leftMargin = SmsHelper.dp(this@SettingsActivity, 6) }
        })
        root.addView(appBar)

        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(
                SmsHelper.dp(this@SettingsActivity, 16),
                SmsHelper.dp(this@SettingsActivity, 16),
                SmsHelper.dp(this@SettingsActivity, 16),
                SmsHelper.dp(this@SettingsActivity, 32)
            )
        }

        // Section 1: Gateway
        content.addView(sectionLabel("ERP SMS গেটওয়ে"))
        val gwCard = makeCard()
        gatewayPill = TextView(this).apply {
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
            setPadding(
                SmsHelper.dp(this@SettingsActivity, 12),
                SmsHelper.dp(this@SettingsActivity, 6),
                SmsHelper.dp(this@SettingsActivity, 12),
                SmsHelper.dp(this@SettingsActivity, 6)
            )
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = SmsHelper.dp(this@SettingsActivity, 14) }
        }
        gwCard.addView(gatewayPill)

        gwCard.addView(fieldLabel("স্কুলের HTTPS URL"))
        urlInput = makeInput("https://school.example.com", GatewayPrefs.baseUrl(this))
        gwCard.addView(urlInput)

        gwCard.addView(fieldLabel("Device Token"))
        tokenInput = makeInput("৩২+ অক্ষরের টোকেন বসান", GatewayPrefs.token(this))
        gwCard.addView(tokenInput)

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = SmsHelper.dp(this@SettingsActivity, 6) }
        }
        btnRow.addView(Button(this).apply {
            text = "Save & Start"
            isAllCaps = false
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            SmsHelper.applyRipple(this, SmsHelper.PRIMARY, 14f, this@SettingsActivity)
            layoutParams = LinearLayout.LayoutParams(0, SmsHelper.dp(this@SettingsActivity, 46), 1f).apply {
                rightMargin = SmsHelper.dp(this@SettingsActivity, 8)
            }
            setOnClickListener { startGateway() }
        })
        btnRow.addView(Button(this).apply {
            text = "Stop"
            isAllCaps = false
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            SmsHelper.applyRipple(this, SmsHelper.DANGER, 14f, this@SettingsActivity)
            layoutParams = LinearLayout.LayoutParams(SmsHelper.dp(this@SettingsActivity, 94), SmsHelper.dp(this@SettingsActivity, 46))
            setOnClickListener { stopGateway() }
        })
        gwCard.addView(btnRow)
        content.addView(gwCard)

        // Section 2: Default SMS & Permissions
        content.addView(sectionLabel("ডিফল্ট SMS ও পারমিশন"))
        val sysCard = makeCard()
        defaultSmsPill = TextView(this).apply {
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
            setPadding(
                SmsHelper.dp(this@SettingsActivity, 12),
                SmsHelper.dp(this@SettingsActivity, 6),
                SmsHelper.dp(this@SettingsActivity, 12),
                SmsHelper.dp(this@SettingsActivity, 6)
            )
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = SmsHelper.dp(this@SettingsActivity, 14) }
        }
        sysCard.addView(defaultSmsPill)

        sysCard.addView(makeActionButton("Default SMS App হিসেবে সেট করুন", SmsHelper.ACCENT) { requestDefaultSmsApp() })
        sysCard.addView(makeActionButton("সব পারমিশন চালু করুন", SmsHelper.PRIMARY) { requestAllPermissions() })
        sysCard.addView(makeActionButton("Battery Optimization বন্ধ করুন", Color.parseColor("#455A64")) {
            runCatching { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
                .onFailure { Toast.makeText(this, "Battery settings থেকে Unrestricted করুন", Toast.LENGTH_LONG).show() }
        })
        content.addView(sysCard)

        // Section 3: App Info
        content.addView(sectionLabel("অ্যাপ সম্পর্কে"))
        val infoCard = makeCard()
        infoCard.addView(TextView(this).apply {
            text = "হাজীগঞ্জ এক্সপ্রেস"
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            setTextColor(SmsHelper.PRIMARY)
        })
        infoCard.addView(TextView(this).apply {
            text = "মেসেজিং ও School ERP SMS Gateway\nভার্সন ২.১.০"
            textSize = 13.5f
            setTextColor(SmsHelper.TEXT_SECONDARY)
            setLineSpacing(SmsHelper.dp(this@SettingsActivity, 3).toFloat(), 1f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = SmsHelper.dp(this@SettingsActivity, 4) }
        })
        content.addView(infoCard)

        scroll.addView(content)
        root.addView(scroll)
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        refreshStatuses()
    }

    private fun refreshStatuses() {
        val running = GatewayPrefs.isRunning(this)
        gatewayPill.text = if (running) "● গেটওয়ে চালু আছে" else "○ গেটওয়ে বন্ধ আছে"
        gatewayPill.setTextColor(if (running) SmsHelper.PRIMARY else SmsHelper.TEXT_SECONDARY)
        gatewayPill.background = SmsHelper.roundedBg(if (running) SmsHelper.PRIMARY_SOFT else SmsHelper.CHIP_BG, 16f, context = this)

        val isDefault = SmsHelper.isDefaultSmsApp(this)
        defaultSmsPill.text = if (isDefault) "✓ Default SMS App সেট আছে" else "⚠ Default SMS App সেট নেই"
        defaultSmsPill.setTextColor(if (isDefault) SmsHelper.PRIMARY else SmsHelper.AMBER)
        defaultSmsPill.background = SmsHelper.roundedBg(if (isDefault) SmsHelper.PRIMARY_SOFT else SmsHelper.AMBER_SOFT, 16f, context = this)
    }

    private fun sectionLabel(title: String): TextView {
        return TextView(this).apply {
            text = title
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(SmsHelper.PRIMARY)
            setPadding(SmsHelper.dp(this@SettingsActivity, 6), SmsHelper.dp(this@SettingsActivity, 4), 0, SmsHelper.dp(this@SettingsActivity, 8))
        }
    }

    private fun fieldLabel(title: String): TextView {
        return TextView(this).apply {
            text = title
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setTextColor(SmsHelper.TEXT_SECONDARY)
            setPadding(0, 0, 0, SmsHelper.dp(this@SettingsActivity, 4))
        }
    }

    private fun makeInput(hintText: String, value: String): EditText {
        return EditText(this).apply {
            hint = hintText
            setText(value)
            setSingleLine(true)
            textSize = 14.5f
            setTextColor(SmsHelper.TEXT_PRIMARY)
            setHintTextColor(SmsHelper.TEXT_SECONDARY)
            background = SmsHelper.roundedBg(SmsHelper.BG_SETTINGS, 12f, SmsHelper.DIVIDER, SmsHelper.dp(this@SettingsActivity, 1), this@SettingsActivity)
            setPadding(SmsHelper.dp(this@SettingsActivity, 14), SmsHelper.dp(this@SettingsActivity, 11), SmsHelper.dp(this@SettingsActivity, 14), SmsHelper.dp(this@SettingsActivity, 11))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = SmsHelper.dp(this@SettingsActivity, 12) }
        }
    }

    private fun makeCard(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = SmsHelper.roundedBg(Color.WHITE, 18f, SmsHelper.DIVIDER, SmsHelper.dp(this@SettingsActivity, 1), this@SettingsActivity)
            setPadding(SmsHelper.dp(this@SettingsActivity, 16), SmsHelper.dp(this@SettingsActivity, 16), SmsHelper.dp(this@SettingsActivity, 16), SmsHelper.dp(this@SettingsActivity, 16))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = SmsHelper.dp(this@SettingsActivity, 16) }
        }
    }

    private fun makeActionButton(label: String, color: Int, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = label
            isAllCaps = false
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            SmsHelper.applyRipple(this, color, 14f, this@SettingsActivity)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                SmsHelper.dp(this@SettingsActivity, 46)
            ).apply { bottomMargin = SmsHelper.dp(this@SettingsActivity, 8) }
            setOnClickListener { onClick() }
        }
    }

    private fun requestDefaultSmsApp() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rm = getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_SMS) && !rm.isRoleHeld(RoleManager.ROLE_SMS)) {
                startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_SMS), 101)
            } else {
                Toast.makeText(this, "ইতিমধ্যেই Default SMS App হিসেবে সেট আছে", Toast.LENGTH_SHORT).show()
            }
        } else {
            val intent = Intent(Telephony.Sms.Intents.ACTION_CHANGE_DEFAULT).apply {
                putExtra(Telephony.Sms.Intents.EXTRA_PACKAGE_NAME, packageName)
            }
            startActivity(intent)
        }
    }

    private fun requestAllPermissions() {
        val perms = mutableListOf(
            Manifest.permission.SEND_SMS,
            Manifest.permission.READ_SMS,
            Manifest.permission.RECEIVE_SMS,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.READ_CONTACTS
        )
        if (Build.VERSION.SDK_INT >= 33) perms.add(Manifest.permission.POST_NOTIFICATIONS)
        requestPermissions(perms.toTypedArray(), 102)
    }

    private fun startGateway() {
        val base = urlInput.text.toString().trim().trimEnd('/')
        val secret = tokenInput.text.toString().trim()
        if (!base.startsWith("https://") || secret.length < 32) {
            Toast.makeText(this, "সঠিক HTTPS URL এবং ৩২+ অক্ষরের Device Token দিন", Toast.LENGTH_LONG).show()
            return
        }
        GatewayPrefs.save(this, base, secret)
        val required = mutableListOf(Manifest.permission.SEND_SMS, Manifest.permission.READ_PHONE_STATE)
        if (Build.VERSION.SDK_INT >= 33) required.add(Manifest.permission.POST_NOTIFICATIONS)
        val missing = required.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) {
            requestPermissions(missing.toTypedArray(), 100)
            return
        }
        val i = Intent(this, SmsGatewayService::class.java)
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
        GatewayPrefs.setRunning(this, true)
        refreshStatuses()
        Toast.makeText(this, "হাজীগঞ্জ এক্সপ্রেস গেটওয়ে চালু হয়েছে", Toast.LENGTH_SHORT).show()
    }

    private fun stopGateway() {
        stopService(Intent(this, SmsGatewayService::class.java))
        GatewayPrefs.setRunning(this, false)
        refreshStatuses()
        Toast.makeText(this, "গেটওয়ে বন্ধ করা হয়েছে", Toast.LENGTH_SHORT).show()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 100) startGateway()
        refreshStatuses()
    }
}
