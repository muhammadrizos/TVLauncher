package uz.tvlauncher

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Builds and stores a diagnostic report (device, RAM, storage, roles, last crash). */
object Diagnostics {

    fun buildReport(context: Context): String {
        val sb = StringBuilder()
        try {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val mem = ActivityManager.MemoryInfo().also { am?.getMemoryInfo(it) }
            val pm = context.packageManager
            val version = try {
                val pi = pm.getPackageInfo("uz.tvlauncher", 0)
                "${pi.versionName} (${pi.versionCode})"
            } catch (t: Throwable) {
                "?"
            }
            val home = try {
                val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
                    ?.activityInfo?.packageName ?: "?"
            } catch (t: Throwable) {
                "?"
            }
            val a11y = try {
                Settings.Secure.getString(
                    context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
                ) ?: "-"
            } catch (t: Throwable) {
                "-"
            }
            val freeDiskMb = try {
                StatFs(context.filesDir.absolutePath).availableBytes / (1024 * 1024)
            } catch (t: Throwable) {
                -1L
            }
            val launchables = try {
                val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                pm.queryIntentActivities(intent, 0).size
            } catch (t: Throwable) {
                -1
            }
            sb.append("TV Launcher Diagnostika\n")
                .append("Model: ").append(Build.MODEL).append('\n')
                .append("Ishlab chiqaruvchi: ").append(Build.MANUFACTURER).append('\n')
                .append("Android: ").append(Build.VERSION.RELEASE)
                .append(" (API ").append(Build.VERSION.SDK_INT).append(")\n")
                .append("Build: ").append(Build.DISPLAY).append('\n')
                .append("RAM (jami): ").append(mem.totalMem / (1024 * 1024)).append(" MB\n")
                .append("RAM (bosh): ").append(mem.availMem / (1024 * 1024)).append(" MB\n")
                .append("Low-RAM: ").append(am?.isLowRamDevice).append('\n')
                .append("Heap limiti: ").append(Runtime.getRuntime().maxMemory() / (1024 * 1024)).append(" MB\n")
                .append("Disk (bosh): ").append(freeDiskMb).append(" MB\n")
                .append("Ekran: ").append(context.resources.displayMetrics.widthPixels).append('x')
                .append(context.resources.displayMetrics.heightPixels).append(" @")
                .append(context.resources.displayMetrics.densityDpi).append("dpi\n")
                .append("Launcher versiya: ").append(version).append('\n')
                .append("Home ilova: ").append(home)
                .append(if (home == "uz.tvlauncher") "  [OK]" else "  [!]").append('\n')
                .append("Accessibility: ")
                .append(if (a11y.contains("uz.tvlauncher")) "yoqilgan" else "o'chiq").append('\n')
                .append("Ko'rinadigan ilovalar: ").append(launchables).append('\n')
                .append("Yashirilgan: ").append(Prefs.get(context).hiddenSet().size).append('\n')
                .append("Uptime: ").append(android.os.SystemClock.elapsedRealtime() / 1000).append(" sek\n")
                .append("Sana: ")
                .append(SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())).append('\n')
                .append("---\nOxirgi xato:\n").append(lastCrash(context) ?: "yo'q")
        } catch (t: Throwable) {
            sb.append("Diagnostika xatosi: ").append(t.message)
        }
        return sb.toString()
    }

    private fun lastCrash(context: Context): String? = try {
        val f = File(context.filesDir, "crash.log")
        if (f.exists()) f.readText().take(600) else null
    } catch (t: Throwable) {
        null
    }

    /** Saves the report somewhere X-plore (port 1111) can reach. Returns human-readable paths. */
    fun saveReport(context: Context, text: String): String {
        val paths = ArrayList<String>()
        // 1) Public Downloads via MediaStore (Android 10+)
        if (Build.VERSION.SDK_INT >= 29) {
            try {
                val values = android.content.ContentValues().apply {
                    put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, "TVLauncher-diagnostika.txt")
                    put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "text/plain")
                    put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
                val uri = context.contentResolver.insert(
                    android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values
                )
                if (uri != null) {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
                    paths.add("Download/TVLauncher-diagnostika.txt")
                }
            } catch (t: Throwable) {
                // ignore
            }
        }
        // 2) Direct public file (Android 9 and older)
        try {
            val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            dir.mkdirs()
            val f = File(dir, "TVLauncher-diagnostika.txt")
            f.writeText(text)
            paths.add(f.absolutePath)
        } catch (t: Throwable) {
            // ignore
        }
        // 3) App-specific external dir
        try {
            val dir = context.getExternalFilesDir(null) ?: context.filesDir
            val f = File(dir, "diagnostics.txt")
            f.writeText(text)
            paths.add(f.absolutePath)
        } catch (t: Throwable) {
            // ignore
        }
        return if (paths.isEmpty()) "-" else paths.joinToString(" | ")
    }
}