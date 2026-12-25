package bd.schoolerp.smsgateway

import android.content.Context

object GatewayPrefs {
    private const val FILE = "gateway_config"
    fun baseUrl(c: Context) = c.getSharedPreferences(FILE, 0).getString("base_url", "")!!.trim().trimEnd('/')
    fun token(c: Context) = c.getSharedPreferences(FILE, 0).getString("token", "")!!.trim()
    fun isRunning(c: Context) = c.getSharedPreferences(FILE, 0).getBoolean("is_running", false)
    fun setRunning(c: Context, running: Boolean) {
        c.getSharedPreferences(FILE, 0).edit().putBoolean("is_running", running).apply()
    }
    fun save(c: Context, base: String, token: String) {
        c.getSharedPreferences(FILE, 0).edit()
            .putString("base_url", base.trim().trimEnd('/'))
            .putString("token", token.trim())
            .apply()
    }
    fun ready(c: Context) = baseUrl(c).startsWith("https://") && token(c).length >= 32
}
