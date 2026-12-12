package dev.svitlo

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

object Lang {
    const val SYSTEM = "system"
    const val UK = "uk"
    const val RU = "ru"

    fun code(context: Context): String = Prefs.sp(context).getString(Prefs.LANG, UK) ?: UK

    fun localized(base: Context): Context {
        val code = code(base)
        if (code == SYSTEM) return base
        val locale = Locale(code)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        return base.createConfigurationContext(config)
    }

    fun set(context: Context, code: String) {
        Prefs.sp(context).edit().putString(Prefs.LANG, code).apply()
    }

    /** Контекст с нужной локалью для виджета (он живёт вне Activity). */
    fun ui(context: Context): Context = localized(context)
}
