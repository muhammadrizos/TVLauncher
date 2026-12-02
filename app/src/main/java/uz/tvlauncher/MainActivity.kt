package uz.tvlauncher

import android.app.Activity
import android.app.ActivityManager
import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.AbsListView
import android.widget.AdapterView
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.GridView
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextClock
import android.widget.TextView
import android.widget.Toast

/** The home screen: clock header, Featured row, all-apps grid, tvOS-style glass cards. */
class MainActivity : Activity() {

    private val prefs get() = Prefs.get(this)
    private lateinit var repo: AppRepository
    private val appsAdapter = AppsAdapter()

    private var auroraView: AuroraView? = null
    private var featuredRow: LinearLayout? = null
    private var apps: List<AppRepository.AppEntry> = emptyList()
    private var firstFocusDone = false

    private val uiHandler = Handler(Looper.getMainLooper())
    private var backDown = false
    private var centerDown = false
    private var escapePending = false

    private var packageReceiver: BroadcastReceiver? = null

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repo = AppRepository(this)
        hideSystemUi()
        setContentView(buildContent())
        registerPackageReceiver()
    }

    override fun onResume() {
        super.onResume()
        (application as? TvApp)?.launcherVisible = true
        loadApps()
    }

    override fun onStop() {
        (application as? TvApp)?.launcherVisible = false
        super.onStop()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemUi()
    }

    override fun onDestroy() {
        try {
            packageReceiver?.let { unregisterReceiver(it) }
        } catch (t: Throwable) {
            // ignore
        }
        super.onDestroy()
    }

    // ---------- UI construction ----------

    private fun buildContent(): View {
        val root = FrameLayout(this)
        setupBackground(root)

        val pad = dp(28)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, dp(20), pad, dp(16))
        }
        root.addView(
            content,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

        val clock = TextClock(this).apply {
            format24Hour = "HH:mm"
            format12Hour = null
            textSize = 54f
            setTextColor(0xFFFFFFFF.toInt())
            setTypeface(typeface, Typeface.BOLD)
            includeFontPadding = false
        }
        val date = TextClock(this).apply {
            format24Hour = "EEEE, d MMMM"
            format12Hour = null
            textSize = 15f
            setTextColor(0xB3FFFFFF.toInt())
        }
        content.addView(clock)
        content.addView(date)

        content.addView(sectionLabel(getString(R.string.featured)))

        val hs = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            setPadding(0, dp(6), 0, dp(10))
        }
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        hs.addView(
            row,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        content.addView(hs)
        featuredRow = row

        content.addView(sectionLabel(getString(R.string.all_apps)))

        val grid = GridView(this).apply {
            numColumns = GridView.AUTO_FIT
            columnWidth = dp(150)
            horizontalSpacing = dp(12)
            verticalSpacing = dp(12)
            selector = GradientDrawable()
            adapter = appsAdapter
        }
        grid.onItemClickListener = AdapterView.OnItemClickListener { _, _, position, _ ->
            openApp(appsAdapter.getItem(position))
        }
        grid.onItemLongClickListener = AdapterView.OnItemLongClickListener { _, _, position, _ ->
            showAppMenu(appsAdapter.getItem(position))
            true
        }
        content.addView(
            grid,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        )

        entryAnimation(listOf(clock, date, hs, grid))
        return root
    }

    private fun sectionLabel(text: String): TextView = TextView(this).apply {
        this.text = text
        textSize = 14f
        setTextColor(0x99FFFFFF.toInt())
        setPadding(0, dp(12), 0, dp(4))
    }

    private fun entryAnimation(views: List<View>) {
        if (prefs.wallpaperMode == Prefs.WALLPAPER_STATIC) return
        try {
            views.forEachIndexed { i, v ->
                v.alpha = 0f
                v.translationY = dp(16).toFloat()
                v.animate().alpha(1f).translationY(0f).setDuration(220).setStartDelay(i * 45L).start()
            }
        } catch (t: Throwable) {
            // ignore
        }
    }

    private fun setupBackground(root: FrameLayout) {
        try {
            when (prefs.wallpaperMode) {
                Prefs.WALLPAPER_IMAGE -> applyWallpaperImage(root)
                Prefs.WALLPAPER_STATIC -> root.setBackgroundResource(R.drawable.wall_static)
                else -> {
                    val am = getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                    if (am?.isLowRamDevice == true) {
                        root.setBackgroundResource(R.drawable.wall_static)
                    } else {
                        val av = AuroraView(this)
                        root.addView(
                            av,
                            FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        )
                        auroraView = av
                    }
                }
            }
        } catch (t: Throwable) {
            root.setBackgroundResource(R.drawable.wall_static)
        }
    }

    private fun applyWallpaperImage(root: FrameLayout) {
        val path = prefs.wallpaperPath
        if (path == null) {
            root.setBackgroundResource(R.drawable.wall_static)
            return
        }
        Thread {
            try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(path, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IllegalStateException("bad image")
                val target = maxOf(resources.displayMetrics.widthPixels, resources.displayMetrics.heightPixels)
                var sample = 1
                while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= target) sample *= 2
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                val bmp = BitmapFactory.decodeFile(path, opts)
                    ?: throw IllegalStateException("decode failed")
                uiHandler.post {
                    try {
                        root.background = BitmapDrawable(resources, bmp)
                    } catch (t: Throwable) {
                        // ignore
                    }
                }
            } catch (t: Throwable) {
                uiHandler.post {
                    try {
                        root.setBackgroundResource(R.drawable.wall_static)
                    } catch (t2: Throwable) {
                        // ignore
                    }
                }
            }
        }.start()
    }

    // ---------- Data ----------

    private fun registerPackageReceiver() {
        try {
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(c: Context?, i: Intent?) {
                    uiHandler.postDelayed({ loadApps() }, 600)
                }
            }
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_PACKAGE_ADDED)
                addAction(Intent.ACTION_PACKAGE_REPLACED)
                addAction(Intent.ACTION_PACKAGE_REMOVED)
                addDataScheme("package")
            }
            registerReceiver(receiver, filter)
            packageReceiver = receiver
        } catch (t: Throwable) {
            // ignore
        }
    }

    private fun loadApps() {
        repo.loadAppsAsync { list ->
            apps = list
            maybeDefaultFeatured(list)
            appsAdapter.refresh(list.filter { it.pkg !in prefs.hiddenSet() })
            buildFeatured()
            if (!firstFocusDone) {
                firstFocusDone = true
                featuredRow?.getChildAt(0)?.requestFocus()
            }
        }
    }

    private fun maybeDefaultFeatured(list: List<AppRepository.AppEntry>) {
        if (prefs.firstRunDone) return
        try {
            val f = prefs.featuredList()
            repo.findCastApp()?.let { FeaturedStore.add(f, it.pkg) }
            repo.findXplore()?.let { FeaturedStore.add(f, it.pkg) }
            if (f.isEmpty()) list.take(3).forEach { FeaturedStore.add(f, it.pkg) }
            prefs.setFeatured(f)
        } catch (t: Throwable) {
            // ignore
        }
        prefs.firstRunDone = true
    }

    // ---------- Cards ----------

    private fun createCardView(): FrameLayout {
        val card = FrameLayout(this)
        card.background = GradientDrawable().apply {
            cornerRadius = dp(20).toFloat()
            setColor(0x24FFFFFF)
        }
        card.isFocusable = true
        val inner = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        val icon = ImageView(this).apply { scaleType = ImageView.ScaleType.FIT_CENTER }
        val label = TextView(this).apply {
            textSize = 12f
            setTextColor(0xEEFFFFFF.toInt())
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.CENTER_HORIZONTAL
        }
        inner.addView(icon, LinearLayout.LayoutParams(dp(52), dp(52)))
        inner.addView(
            label,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        )
        card.addView(
            inner,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER
            ).apply { setMargins(dp(10), dp(12), dp(10), dp(12)) }
        )
        card.onFocusChangeListener = View.OnFocusChangeListener { v, hasFocus -> animateFocus(v, hasFocus) }
        return card
    }

    private fun animateFocus(v: View, focused: Boolean) {
        try {
            if (focused) {
                v.animate().scaleX(1.10f).scaleY(1.10f).setDuration(140).start()
                (v.background as? GradientDrawable)?.setColor(0x3CFFFFFF)
                v.elevation = dp(10).toFloat()
            } else {
                v.animate().scaleX(1f).scaleY(1f).setDuration(140).start()
                (v.background as? GradientDrawable)?.setColor(0x24FFFFFF)
                v.elevation = 0f
            }
        } catch (t: Throwable) {
            // ignore
        }
    }

    private fun buildFeatured() {
        val row = featuredRow ?: return
        row.removeAllViews()
        try {
            row.addView(shellCard(getString(R.string.settings_card), R.drawable.ic_settings) { openShellSettings() })
            row.addView(shellCard(getString(R.string.cast_card), R.drawable.ic_cast) { openCast() })
            val hidden = prefs.hiddenSet()
            val added = HashSet<String>()
            fun addApp(entry: AppRepository.AppEntry) {
                if (entry.pkg !in hidden && added.add(entry.pkg)) row.addView(appCard(entry))
            }
            repo.findXplore()?.let(::addApp)
            for (pkg in prefs.featuredList()) {
                apps.firstOrNull { it.pkg == pkg }?.let(::addApp)
            }
        } catch (t: Throwable) {
            // ignore
        }
    }

    private fun shellCard(label: String, iconRes: Int, onClick: () -> Unit): FrameLayout {
        val card = createCardView()
        val inner = card.getChildAt(0) as LinearLayout
        (inner.getChildAt(0) as ImageView).setImageResource(iconRes)
        (inner.getChildAt(1) as TextView).text = label
        card.layoutParams = LinearLayout.LayoutParams(dp(148), dp(112)).apply { marginEnd = dp(12) }
        card.setOnClickListener { onClick() }
        return card
    }

    private fun appCard(entry: AppRepository.AppEntry): FrameLayout {
        val card = createCardView()
        val inner = card.getChildAt(0) as LinearLayout
        val icon = inner.getChildAt(0) as ImageView
        val label = inner.getChildAt(1) as TextView
        label.text = entry.label
        icon.setImageDrawable(LetterTile.forLabel(entry.label))
        repo.iconAsync(entry.pkg) { d ->
            if (d != null) icon.setImageDrawable(d)
        }
        card.layoutParams = LinearLayout.LayoutParams(dp(148), dp(112)).apply { marginEnd = dp(12) }
        card.setOnClickListener { openApp(entry) }
        card.setOnLongClickListener {
            showAppMenu(entry)
            true
        }
        return card
    }

    // ---------- Actions ----------

    private fun openApp(entry: AppRepository.AppEntry) {
        try {
            val intent = repo.launchIntent(entry) ?: throw IllegalStateException("no launch intent")
            startActivity(intent)
        } catch (t: Throwable) {
            toast(getString(R.string.cannot_open, entry.label))
        }
    }

    private fun openShellSettings() {
        try {
            startActivity(Intent(this, SettingsActivity::class.java))
        } catch (t: Throwable) {
            // ignore
        }
    }

    private fun openCast() {
        val app = repo.findCastApp()
        if (app != null) openApp(app) else showCastHelp()
    }

    private fun showCastHelp() {
        try {
            AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle(getString(R.string.cast_missing_title))
                .setMessage(getString(R.string.cast_missing_msg))
                .setPositiveButton(R.string.ok, null)
                .show()
        } catch (t: Throwable) {
            // ignore
        }
    }

    private fun showAppMenu(entry: AppRepository.AppEntry) {
        try {
            val featured = entry.pkg in prefs.featuredList()
            val actions = ArrayList<Pair<String, () -> Unit>>()
            actions.add(
                if (featured) getString(R.string.menu_remove_featured) to { toggleFeatured(entry) }
                else getString(R.string.menu_add_featured) to { toggleFeatured(entry) }
            )
            actions.add(
                if (entry.pkg in prefs.hiddenSet()) getString(R.string.menu_unhide) to { toggleHidden(entry) }
                else getString(R.string.menu_hide) to { toggleHidden(entry) }
            )
            if (!entry.isSystem) actions.add(getString(R.string.menu_uninstall) to { requestUninstall(entry) })
            actions.add(getString(R.string.menu_app_info) to { openAppInfo(entry) })
            AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle(entry.label)
                .setItems(actions.map { it.first }.toTypedArray()) { _, which ->
                    try {
                        actions[which].second()
                    } catch (t: Throwable) {
                        toast(getString(R.string.error_generic))
                    }
                }
                .setNegativeButton(R.string.close, null)
                .show()
        } catch (t: Throwable) {
            toast(getString(R.string.error_generic))
        }
    }

    private fun toggleFeatured(entry: AppRepository.AppEntry) {
        val list = prefs.featuredList()
        val msg = if (list.contains(entry.pkg)) {
            FeaturedStore.remove(list, entry.pkg)
            R.string.toast_featured_removed
        } else {
            FeaturedStore.add(list, entry.pkg)
            R.string.toast_featured_added
        }
        prefs.setFeatured(list)
        buildFeatured()
        toast(getString(msg))
    }

    private fun toggleHidden(entry: AppRepository.AppEntry) {
        val nowHidden = prefs.toggleHidden(entry.pkg)
        appsAdapter.refresh(apps.filter { it.pkg !in prefs.hiddenSet() })
        buildFeatured()
        toast(getString(if (nowHidden) R.string.toast_hidden else R.string.toast_shown))
    }

    private fun requestUninstall(entry: AppRepository.AppEntry) {
        try {
            startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:${entry.pkg}")))
        } catch (t: Throwable) {
            toast(getString(R.string.error_generic))
        }
    }

    private fun openAppInfo(entry: AppRepository.AppEntry) {
        try {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${entry.pkg}"))
            )
        } catch (t: Throwable) {
            toast(getString(R.string.error_generic))
        }
    }

    // ---------- Escape hatch (BACK + OK for 5 s) ----------

    private val escapeRunnable = Runnable {
        escapePending = false
        try {
            startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
            toast(getString(R.string.escape_opened))
        } catch (t: Throwable) {
            try {
                startActivity(Intent(Settings.ACTION_SETTINGS))
            } catch (t2: Throwable) {
                // ignore
            }
        }
    }

    private fun checkEscape() {
        if (!prefs.escapeEnabled || escapePending || !backDown || !centerDown) return
        escapePending = true
        uiHandler.postDelayed(escapeRunnable, 5000)
    }

    private fun cancelEscape() {
        if (escapePending) {
            escapePending = false
            uiHandler.removeCallbacks(escapeRunnable)
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_BACK -> {
                backDown = true
                checkEscape()
                return true
            }
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                centerDown = true
                checkEscape()
            }
            KeyEvent.KEYCODE_MENU -> {
                openShellSettings()
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_BACK -> {
                backDown = false
                cancelEscape()
                return true
            }
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                centerDown = false
                cancelEscape()
            }
        }
        return super.onKeyUp(keyCode, event)
    }

    override fun onBackPressed() {
        // Home screen: BACK does nothing.
    }

    // ---------- Utils ----------

    private fun hideSystemUi() {
        try {
            window.decorView.systemUiVisibility =
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_LOW_PROFILE or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        } catch (t: Throwable) {
            // ignore
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun toast(msg: String) {
        try {
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
        } catch (t: Throwable) {
            // ignore
        }
    }

    private inner class AppsAdapter : BaseAdapter() {
        private var data: List<AppRepository.AppEntry> = emptyList()

        fun refresh(list: List<AppRepository.AppEntry>) {
            data = list
            notifyDataSetChanged()
        }

        override fun getCount(): Int = data.size
        override fun getItem(position: Int): AppRepository.AppEntry = data[position]
        override fun getItemId(position: Int): Long = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val entry = getItem(position)
            val card = (convertView as? FrameLayout) ?: createCardView()
            card.tag = entry.pkg
            val inner = card.getChildAt(0) as LinearLayout
            val icon = inner.getChildAt(0) as ImageView
            val label = inner.getChildAt(1) as TextView
            label.text = entry.label
            icon.setImageDrawable(LetterTile.forLabel(entry.label))
            repo.iconAsync(entry.pkg) { d ->
                if (d != null && card.tag == entry.pkg) icon.setImageDrawable(d)
            }
            if (card.layoutParams == null) {
                card.layoutParams = AbsListView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(132)
                )
            }
            return card
        }
    }
}