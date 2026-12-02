package uz.tvlauncher

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextClock
import android.widget.TextView
import android.widget.Toast

/**
 * Animatsiyali fonli, yengil, Apple TV uslubidagi bosh ekran.
 * Tashqi kutubxona yo'q. Fon 20 kadr/soniyada sekin harakatlanadi, shuning uchun 1 GB RAM'ga og'ir emas.
 */
class MainActivity : Activity() {

    private class AppItem(val label: String, val icon: Drawable, val launch: Intent, val pkg: String)

    private class Card(
        val label: String,
        val makeIcon: () -> View,
        val onClick: () -> Unit,
        val onLong: () -> Unit
    )

    // Sekin harakatlanuvchi rangli "aurora" fon
    private class AuroraView(context: Context) : View(context) {
        private class Blob(val bx: Float, val by: Float, val color: Int, val size: Float, val phase: Float) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            var radius = 0f
        }

        private val blobs = listOf(
            Blob(0.20f, 0.30f, 0xFF5B3DF5.toInt(), 0.60f, 0.00f),
            Blob(0.80f, 0.25f, 0xFFFF4F81.toInt(), 0.50f, 0.33f),
            Blob(0.55f, 0.90f, 0xFF18C8FF.toInt(), 0.55f, 0.66f)
        )
        private var t = 0f
        private val handler = Handler(Looper.getMainLooper())
        private val tick = object : Runnable {
            override fun run() {
                t = (SystemClock.uptimeMillis() % 60000L) / 60000f
                invalidate()
                handler.postDelayed(this, 50)
            }
        }

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            val base = maxOf(w, h).toFloat()
            for (b in blobs) {
                b.radius = base * b.size
                val rgb = b.color and 0x00FFFFFF
                b.paint.shader = RadialGradient(
                    0f, 0f, b.radius,
                    (0x99 shl 24) or rgb, rgb,
                    Shader.TileMode.CLAMP
                )
            }
        }

        override fun onDraw(canvas: Canvas) {
            canvas.drawColor(0xFF070913.toInt())
            val w = width.toFloat()
            val h = height.toFloat()
            for (b in blobs) {
                val a = (2.0 * Math.PI * (t + b.phase)).toFloat()
                val cx = w * (b.bx + 0.10f * kotlin.math.sin(a))
                val cy = h * (b.by + 0.10f * kotlin.math.cos(2f * a))
                canvas.save()
                canvas.translate(cx, cy)
                canvas.drawCircle(0f, 0f, b.radius, b.paint)
                canvas.restore()
            }
        }

        override fun onWindowVisibilityChanged(visibility: Int) {
            super.onWindowVisibilityChanged(visibility)
            handler.removeCallbacks(tick)
            if (visibility == VISIBLE) handler.post(tick)
        }

        override fun onDetachedFromWindow() {
            handler.removeCallbacks(tick)
            super.onDetachedFromWindow()
        }
    }

    private val match = ViewGroup.LayoutParams.MATCH_PARENT
    private val wrap = ViewGroup.LayoutParams.WRAP_CONTENT

    private lateinit var content: LinearLayout
    private lateinit var scroll: ScrollView
    private var allItems: List<AppItem> = emptyList()
    private var firstCard: View? = null
    private var animIndex = 0
    private var columns = 5
    private val prefs by lazy { getSharedPreferences("launcher", MODE_PRIVATE) }

    private val knownFavs = listOf(
        "com.google.android.youtube.tv", "com.google.android.youtube",
        "com.netflix.ninja", "com.netflix.mediaclient",
        "org.xbmc.kodi", "com.android.chrome"
    )

    private val pkgReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) {
            loadApps()
        }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun getList(key: String): MutableList<String> =
        (prefs.getString(key, "") ?: "").split("\n").filter { it.isNotBlank() }.toMutableList()

    private fun saveList(key: String, v: List<String>) {
        prefs.edit().putString(key, v.joinToString("\n")).apply()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setBackgroundDrawable(ColorDrawable(0xFF070913.toInt()))

        val availableDp = resources.configuration.screenWidthDp - 112
        columns = (availableDp / 164).coerceIn(4, 8)

        val root = FrameLayout(this)
        root.addView(AuroraView(this), FrameLayout.LayoutParams(match, match))

        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
            clipToPadding = false
            setPadding(dp(56), dp(28), dp(56), dp(12))
        }
        column.addView(buildHeader())

        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
        }
        scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            clipChildren = false
            clipToPadding = false
            setPadding(0, dp(16), 0, dp(24))
            addView(content)
        }
        column.addView(scroll, LinearLayout.LayoutParams(match, 0, 1f))
        root.addView(column, FrameLayout.LayoutParams(match, match))
        setContentView(root)

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        registerReceiver(pkgReceiver, filter)
        loadApps()
    }

    override fun onDestroy() {
        try {
            unregisterReceiver(pkgReceiver)
        } catch (e: Exception) {
        }
        super.onDestroy()
    }

    // Home tugmasi bosilganda boshiga qaytish
    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        scroll.smoothScrollTo(0, 0)
        firstCard?.requestFocus()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
    }

    private fun buildHeader(): View {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val time = TextClock(this).apply {
            format24Hour = "HH:mm"
            format12Hour = "HH:mm"
            textSize = 54f
            setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
        }
        val date = TextClock(this).apply {
            format24Hour = "EEEE, d MMMM"
            format12Hour = "EEEE, d MMMM"
            textSize = 20f
            setTextColor(0xB3FFFFFF.toInt())
        }
        box.addView(time)
        box.addView(date)
        return box
    }

    private fun loadApps() {
        Thread {
            val pm = packageManager
            val seen = HashSet<String>()
            val items = ArrayList<AppItem>()
            val categories = listOf(Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER)
            for (cat in categories) {
                val query = Intent(Intent.ACTION_MAIN).addCategory(cat)
                for (ri in pm.queryIntentActivities(query, 0)) {
                    val pkg = ri.activityInfo.packageName
                    if (pkg == packageName || !seen.add(pkg)) continue
                    val launch = Intent(Intent.ACTION_MAIN)
                        .addCategory(cat)
                        .setClassName(pkg, ri.activityInfo.name)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    items.add(AppItem(ri.loadLabel(pm).toString(), ri.loadIcon(pm), launch, pkg))
                }
            }
            items.sortBy { it.label.lowercase() }

            if (!prefs.contains("favs")) {
                val present = knownFavs.filter { p -> items.any { it.pkg == p } }
                saveList("favs", present)
            }
            runOnUiThread {
                allItems = items
                render()
            }
        }.start()
    }

    private fun appCard(item: AppItem): Card = Card(
        item.label,
        {
            ImageView(this).apply {
                setImageDrawable(item.icon)
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
        },
        { launchSafely(item.launch) },
        { showMenu(item) }
    )

    private fun glyph(s: String): View = TextView(this).apply {
        text = s
        textSize = 40f
        setTextColor(Color.WHITE)
        gravity = Gravity.CENTER
    }

    private fun render() {
        content.removeAllViews()
        firstCard = null
        animIndex = 0

        val hidden = getList("hidden")
        val favs = getList("favs")
        val byPkg = allItems.associateBy { it.pkg }
        val favItems = favs.mapNotNull { byPkg[it] }.filter { it.pkg !in hidden }
        val rest = allItems.filter { it.pkg !in hidden && it.pkg !in favs }

        if (favItems.isNotEmpty()) {
            addSection("Asosiy", favItems.map { appCard(it) })
        }

        val tail = ArrayList<Card>()
        for (item in rest) tail.add(appCard(item))
        tail.add(
            Card(
                "Sozlamalar", { glyph("⚙") },
                {
                    launchSafely(
                        Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                },
                {}
            )
        )
        if (hidden.isNotEmpty()) {
            tail.add(
                Card("Yashirilgan (${hidden.size})", { glyph("⋯") }, { showHidden() }, {})
            )
        }
        addSection(if (favItems.isNotEmpty()) "Barcha ilovalar" else "Ilovalar", tail)

        content.post { firstCard?.requestFocus() }
    }

    private fun addSection(title: String, cards: List<Card>) {
        val heading = TextView(this).apply {
            text = title
            textSize = 20f
            setTextColor(0xCCFFFFFF.toInt())
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setPadding(dp(8), dp(12), 0, dp(4))
        }
        content.addView(heading)
        val grid = GridLayout(this).apply {
            columnCount = columns
            clipChildren = false
            clipToPadding = false
        }
        for (c in cards) addCard(grid, c)
        content.addView(grid)
    }

    private fun addCard(grid: GridLayout, c: Card) {
        val normalBg = GradientDrawable().apply {
            cornerRadius = dp(24).toFloat()
            setColor(0x26FFFFFF)
        }
        val focusBg = GradientDrawable().apply {
            cornerRadius = dp(24).toFloat()
            setColor(0x55FFFFFF)
            setStroke(dp(3), Color.WHITE)
        }

        val iconBox = FrameLayout(this).apply {
            background = normalBg
            clipToOutline = true
            addView(c.makeIcon(), FrameLayout.LayoutParams(dp(84), dp(84), Gravity.CENTER))
        }
        val title = TextView(this).apply {
            text = c.label
            textSize = 15f
            setTextColor(0xCCFFFFFF.toInt())
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.CENTER
            setPadding(0, dp(10), 0, 0)
        }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            isFocusable = true
            isClickable = true
            clipChildren = false
            addView(iconBox, LinearLayout.LayoutParams(dp(128), dp(128)))
            addView(title, LinearLayout.LayoutParams(dp(128), wrap))
            setOnClickListener { c.onClick() }
            setOnLongClickListener {
                c.onLong()
                true
            }
            setOnFocusChangeListener { v, hasFocus ->
                val s = if (hasFocus) 1.12f else 1f
                v.animate().setStartDelay(0).setDuration(140).scaleX(s).scaleY(s).start()
                iconBox.background = if (hasFocus) focusBg else normalBg
                title.setTextColor(if (hasFocus) Color.WHITE else 0xCCFFFFFF.toInt())
            }
        }

        // Paydo bo'lish animatsiyasi
        card.alpha = 0f
        card.translationY = dp(20).toFloat()
        card.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(260)
            .setStartDelay(minOf(animIndex * 20L, 400L))
            .setInterpolator(DecelerateInterpolator())
            .start()
        animIndex++

        if (firstCard == null) firstCard = card

        val lp = GridLayout.LayoutParams().apply {
            width = dp(148)
            height = wrap
            setMargins(dp(8), dp(10), dp(8), dp(10))
        }
        grid.addView(card, lp)
    }

    private fun showMenu(item: AppItem) {
        val favs = getList("favs")
        val isFav = item.pkg in favs
        val options = arrayOf(
            if (isFav) "Asosiydan olib tashlash" else "Asosiyga qo'shish",
            "Yashirish",
            "O'chirish (o'zingiz o'rnatgan ilovalar)",
            "Ilova sozlamalari"
        )
        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle(item.label)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> {
                        if (isFav) favs.remove(item.pkg) else favs.add(item.pkg)
                        saveList("favs", favs)
                        render()
                    }
                    1 -> {
                        val hidden = getList("hidden")
                        hidden.add(item.pkg)
                        favs.remove(item.pkg)
                        saveList("hidden", hidden)
                        saveList("favs", favs)
                        render()
                    }
                    2 -> launchSafely(Intent(Intent.ACTION_DELETE, Uri.parse("package:${item.pkg}")))
                    3 -> launchSafely(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:${item.pkg}")
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            }
            .show()
    }

    private fun showHidden() {
        val hidden = getList("hidden")
        val list = allItems.filter { it.pkg in hidden }
        if (list.isEmpty()) {
            Toast.makeText(this, "Yashirilgan ilova yo'q", Toast.LENGTH_SHORT).show()
            return
        }
        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("Yashirilganlar (tanlasangiz qaytadi)")
            .setItems(list.map { it.label }.toTypedArray()) { _, i ->
                hidden.remove(list[i].pkg)
                saveList("hidden", hidden)
                render()
            }
            .show()
    }

    private fun launchSafely(intent: Intent) {
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, "Ochib bo'lmadi", Toast.LENGTH_SHORT).show()
        } catch (e: SecurityException) {
            Toast.makeText(this, "Ochib bo'lmadi", Toast.LENGTH_SHORT).show()
        }
    }
}
