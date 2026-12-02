package uz.tvlauncher

import android.content.Context
import android.content.SharedPreferences

class Prefs private constructor(context: Context) {

    private val sp: SharedPreferences =
        context.getSharedPreferences("tvlauncher", Context.MODE_PRIVATE)

    var language: String?
        get() = sp.getString(KEY_LANG, null)
        set(value) = sp.edit().putString(KEY_LANG, value).apply()

    var wallpaperMode: String
        get() = sp.getString(KEY_WALLPAPER, WALLPAPER_AURORA) ?: WALLPAPER_AURORA
        set(value) = sp.edit().putString(KEY_WALLPAPER, value).apply()

    var wallpaperPath: String?
        get() = sp.getString(KEY_WALLPAPER_PATH, null)
        set(value) = sp.edit().putString(KEY_WALLPAPER_PATH, value).apply()

    var guardEnabled: Boolean
        get() = sp.getBoolean(KEY_GUARD, false)
        set(value) = sp.edit().putBoolean(KEY_GUARD, value).apply()

    var escapeEnabled: Boolean
        get() = sp.getBoolean(KEY_ESCAPE, true)
        set(value) = sp.edit().putBoolean(KEY_ESCAPE, value).apply()

    var firstRunDone: Boolean
        get() = sp.getBoolean(KEY_FIRST_RUN, false)
        set(value) = sp.edit().putBoolean(KEY_FIRST_RUN, value).apply()

    fun hiddenSet(): MutableSet<String> = HiddenStore.parse(sp.getString(KEY_HIDDEN, null))

    fun setHidden(set: Set<String>) = sp.edit().putString(KEY_HIDDEN, HiddenStore.serialize(set)).apply()

    /** @return true if the package is now hidden */
    fun toggleHidden(pkg: String): Boolean {
        val s = hiddenSet()
        val nowHidden = HiddenStore.toggle(s, pkg)
        setHidden(s)
        return nowHidden
    }

    fun featuredList(): MutableList<String> = FeaturedStore.parse(sp.getString(KEY_FEATURED, null))

    fun setFeatured(list: List<String>) = sp.edit().putString(KEY_FEATURED, FeaturedStore.serialize(list)).apply()

    companion object {
        const val WALLPAPER_AURORA = "aurora"
        const val WALLPAPER_STATIC = "static"
        const val WALLPAPER_IMAGE = "image"

        private const val KEY_LANG = "language"
        private const val KEY_WALLPAPER = "wallpaper"
        private const val KEY_WALLPAPER_PATH = "wallpaper_path"
        private const val KEY_HIDDEN = "hidden"
        private const val KEY_FEATURED = "featured"
        private const val KEY_GUARD = "guard_enabled"
        private const val KEY_ESCAPE = "escape_enabled"
        private const val KEY_FIRST_RUN = "first_run_done"

        @Volatile private var instance: Prefs? = null

        fun get(context: Context): Prefs =
            instance ?: synchronized(this) {
                instance ?: Prefs(context.applicationContext).also { instance = it }
            }
    }
}