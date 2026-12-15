package com.drivebeat.player.core.locale

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.util.Locale

/**
 * In-app language switch. Vietnamese is the default even when the system is English.
 * API 33+: platform per-app locales (LocaleManager, also applies to services/notifications).
 * API < 33: persisted tag applied through attachBaseContext().
 */
object AppLocale {
    const val VI = "vi"
    const val EN = "en"
    private const val PREFS = "app_locale"
    private const val KEY = "tag"

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun current(c: Context): String {
        if (Build.VERSION.SDK_INT >= 33) {
            val locales = c.getSystemService(LocaleManager::class.java).applicationLocales
            if (!locales.isEmpty) return locales[0].language
        }
        return prefs(c).getString(KEY, null) ?: VI
    }

    /** First launch on API 33+: pin the app to Vietnamese instead of following the system. */
    fun ensureDefault(c: Context) {
        if (Build.VERSION.SDK_INT >= 33) {
            val lm = c.getSystemService(LocaleManager::class.java)
            if (lm.applicationLocales.isEmpty) lm.applicationLocales = LocaleList.forLanguageTags(current(c))
        }
    }

    fun set(activity: Activity, tag: String) {
        if (tag == current(activity)) return
        prefs(activity).edit().putString(KEY, tag).apply()
        if (Build.VERSION.SDK_INT >= 33) {
            activity.getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.forLanguageTags(tag)
        } else {
            activity.recreate()
        }
    }

    fun wrap(base: Context): Context {
        if (Build.VERSION.SDK_INT >= 33) return base
        val locale = Locale.forLanguageTag(current(base))
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration).apply { setLocale(locale) }
        return base.createConfigurationContext(config)
    }
}
