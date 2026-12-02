package uz.tvlauncher

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import java.text.Collator
import java.util.concurrent.Executors

/** Loads launchable apps off the main thread; caches icons; never throws into the UI. */
class AppRepository(private val context: Context) {

    data class AppEntry(
        val pkg: String,
        val label: String,
        val isSystem: Boolean,
        val component: ComponentName
    )

    private val pm: PackageManager = context.packageManager
    private val main = Handler(Looper.getMainLooper())
    private val pool = Executors.newSingleThreadExecutor()
    private val iconCache = LruCache<String, Drawable>(128)

    @Volatile private var allApps: List<AppEntry> = emptyList()

    fun loadAppsAsync(onDone: (List<AppEntry>) -> Unit) {
        pool.execute {
            val list: List<AppEntry> = try { queryLaunchable() } catch (t: Throwable) { emptyList() }
            allApps = list
            main.post { try { onDone(list) } catch (t: Throwable) { } }
        }
    }

    private fun queryLaunchable(): List<AppEntry> {
        val me = context.packageName
        val collator = Collator.getInstance()
        val byPackage = LinkedHashMap<String, AppEntry>()
        for (category in listOf(Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER)) {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(category)
            for (ri in pm.queryIntentActivities(intent, 0)) {
                val ai = ri.activityInfo ?: continue
                val pkg = ai.packageName ?: continue
                if (pkg == me || pkg in byPackage) continue
                val label = try { ri.loadLabel(pm)?.toString() ?: pkg } catch (t: Throwable) { pkg }
                byPackage[pkg] = AppEntry(
                    pkg = pkg,
                    label = label,
                    isSystem = ((ai.applicationInfo?.flags ?: 0) and ApplicationInfo.FLAG_SYSTEM) != 0,
                    component = ComponentName(pkg, ai.name)
                )
            }
        }
        val out = ArrayList(byPackage.values)
        out.sortWith(Comparator { a, b -> collator.compare(a.label, b.label) })
        return out
    }

    fun launchIntent(entry: AppEntry): Intent? = try {
        Intent(Intent.ACTION_MAIN).setComponent(entry.component)
    } catch (t: Throwable) {
        null
    }

    fun iconAsync(pkg: String, onLoaded: (Drawable?) -> Unit) {
        val cached = iconCache.get(pkg)
        if (cached != null) {
            onLoaded(cached)
            return
        }
        pool.execute {
            val d: Drawable? = try { pm.getApplicationIcon(pkg) } catch (t: Throwable) { null }
            if (d != null) iconCache.put(pkg, d)
            main.post { try { onLoaded(d) } catch (t: Throwable) { } }
        }
    }

    fun findFirst(predicate: (AppEntry) -> Boolean): AppEntry? =
        try { allApps.firstOrNull(predicate) } catch (t: Throwable) { null }

    fun findCastApp(): AppEntry? = findFirst {
        it.pkg.lowercase().contains("airscreen") || it.label.lowercase().contains("airscreen")
    }

    fun findXplore(): AppEntry? = findFirst {
        it.pkg.equals("com.lonelycatgames.Xplore", ignoreCase = true) ||
            it.label.lowercase().contains("x-plore")
    }
}