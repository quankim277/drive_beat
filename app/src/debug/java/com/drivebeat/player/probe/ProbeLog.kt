package com.drivebeat.player.probe

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Append-only probe log: logcat (tag DBProbe) + files/probe.log + in-memory tail for the UI.
 * Pull with: adb exec-out run-as com.drivebeat.player cat files/probe.log
 */
object ProbeLog {
    private const val TAG = "DBProbe"
    private const val MAX_UI_LINES = 300
    private val fmt = SimpleDateFormat("MM-dd HH:mm:ss", Locale.US)
    private var file: File? = null
    private val _lines = MutableStateFlow<List<String>>(emptyList())
    val lines: StateFlow<List<String>> = _lines.asStateFlow()

    @Synchronized
    fun init(context: Context) {
        if (file == null) file = File(context.applicationContext.filesDir, "probe.log")
    }

    @Synchronized
    fun log(tag: String, msg: String) {
        val up = SystemClock.elapsedRealtime() / 1000
        val line = "${fmt.format(Date())} up=${up}s [$tag] $msg"
        Log.i(TAG, line)
        _lines.value = (_lines.value + line).takeLast(MAX_UI_LINES)
        runCatching { file?.appendText(line + "\n") }
    }
}

object ProbePrefs {
    private fun prefs(c: Context): SharedPreferences =
        c.applicationContext.getSharedPreferences("probe", Context.MODE_PRIVATE)

    fun overlayOnBoot(c: Context) = prefs(c).getBoolean("overlay_on_boot", false)
    fun setOverlayOnBoot(c: Context, v: Boolean) = prefs(c).edit().putBoolean("overlay_on_boot", v).apply()
}
