package uz.tvlauncher

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/** Uzbek Latin is the default; switchable in Settings (uz / ru / en). */
object LocaleHelper {
    const val UZ = "uz"
    const val RU = "ru"
    const val EN = "en"
    val supported = arrayOf(UZ, RU, EN)

    fun storedOrDefault(context: Context): String = Prefs.get(context).language ?: UZ

    fun wrap(context: Context): Context = try {
        val locale = Locale(storedOrDefault(context))
        Locale.setDefault(locale)
        val cfg = Configuration(context.resources.configuration)
        cfg.setLocale(locale)
        context.createConfigurationContext(cfg)
    } catch (t: Throwable) {
        context
    }

    fun displayName(lang: String): String = when (lang) {
        RU -> "Русский"
        EN -> "English"
        else -> "O’zbek"
    }
}