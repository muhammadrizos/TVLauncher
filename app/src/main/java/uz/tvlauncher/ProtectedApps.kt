package uz.tvlauncher

/**
 * Packages that must never be hidden, disabled or uninstalled.
 * Used both by the launcher UI and by the PC ADB helper (same rules).
 */
object ProtectedApps {
    val allowList: Set<String> = setOf(
        "android",
        "com.android.settings",
        "com.android.tv.settings",
        "com.android.systemui",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.android.permissioncontroller",
        "com.android.vending",
        "com.google.android.gms",
        "com.google.android.gsf",
        "com.android.bluetooth",
        "com.android.providers.media",
        "com.android.providers.tv",
        "com.android.externalstorage",
        "com.android.inputmethod.latin",
        "uz.tvlauncher"
    )

    fun isProtected(pkg: String): Boolean {
        if (pkg == "uz.tvlauncher") return true
        if (pkg in allowList) return true
        val p = pkg.lowercase()
        return p.endsWith("launcher") ||
            p.contains(".launcher") ||
            p.contains("systemui") ||
            p.contains("inputmethod") ||
            p.contains("packageinstaller")
    }
}

/**
 * Debloat candidates and reversible commands.
 * Commands are executed later via the PC ADB helper (an app cannot run pm as shell).
 * Idea credited to CleanYourTV (MIT); package data here is generic and conservative.
 */
object Debloat {
    val knownBloat: Map<String, String> = linkedMapOf(
        "com.google.android.videos" to "Google TV / Movies app",
        "com.amazon.amazonvideo.livingroom" to "Amazon Prime Video for TV",
        "com.google.android.play.games" to "Google Play Games (TV)"
    )

    val suspiciousPatterns = listOf("demo", "advertising")

    fun candidates(installed: Collection<String>): List<String> = installed
        .filter { !ProtectedApps.isProtected(it) }
        .filter { it in knownBloat || suspiciousPatterns.any { p -> it.lowercase().contains(p) } }
        .sorted()

    fun uninstallCommand(pkg: String): String = "adb shell pm uninstall -k --user 0 $pkg"

    fun restoreCommand(pkg: String): String = "adb shell pm install-existing $pkg"
}