package com.mlbbopt.a55.core

import android.content.Context

class PrefsStore(context: Context) {

    private val prefs = context.getSharedPreferences("mlbb_opt_prefs", Context.MODE_PRIVATE)

    var downscale: String
        get() = prefs.getString("downscale", "0.85") ?: "0.85"
        set(value) = prefs.edit().putString("downscale", value).apply()

    var fps: Int
        get() = prefs.getInt("fps", 120)
        set(value) = prefs.edit().putInt("fps", value).apply()

    var overlayEnabled: Boolean
        get() = prefs.getBoolean("overlay_enabled", false)
        set(value) = prefs.edit().putBoolean("overlay_enabled", value).apply()
}
