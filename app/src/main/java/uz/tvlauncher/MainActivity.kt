package uz.tvlauncher

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextClock
import android.widget.TextView
import android.widget.Toast

/**
 * Yengil, Apple TV uslubidagi bosh ekran (launcher).
 * Hech qanday tashqi kutubxona ishlatilmaydi, shuning uchun 1 GB RAM'da ham tez ishlaydi.
 */
class MainActivity : Activity() {

    private data class AppItem(
        val label: String,
        val icon: Drawable,
        val launch: Intent,
        val packageName: String
    )

    private lateinit var grid: GridLayout
    private val columns = 6

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.setBackgroundDrawable(
            GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xFF0B1026.toInt(), 0xFF1B1F4B.toInt(), 0xFF05060F.toInt())
            )
        )

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
            clipToPadding = false
            setPadding(dp(56), dp(28), dp(56), dp(12))
        }
        root.addView(buildHeader())

        grid = GridLayout(this).apply {
            columnCount = columns
            clipChildren = false
            clipToPadding = false
        }
        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            clipChildren = false
            clipToPadding = false
            setPadding(0, dp(20), 0, dp(20))
            addView(grid)
        }
        root.addView(
            scroll,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        )
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        loadApps()
    }

    // Bosh ekranda "Orqaga" tugmasi hech narsa qilmasin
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
            runOnUiThread { render(items) }
        }.start()
    }

    private fun render(items: List<AppItem>) {
        grid.removeAllViews()
        for (item in items) {
            val iconView = ImageView(this).apply {
                setImageDrawable(item.icon)
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
            addCard(
                item.label, iconView,
                onClick = { launchSafely(item.launch) },
                onLong = {
                    launchSafely(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:${item.packageName}")
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            )
        }

        val gear = TextView(this).apply {
            text = "⚙"
            textSize = 44f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }
        addCard(
            "Sozlamalar", gear,
            onClick = {
                launchSafely(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            },
            onLong = {}
        )

        grid.getChildAt(0)?.requestFocus()
    }

    private fun addCard(label: String, iconView: View, onClick: () -> Unit, onLong: () -> Unit) {
        val normalBg = GradientDrawable().apply {
            cornerRadius = dp(22).toFloat()
            setColor(0x22FFFFFF)
        }
        val focusBg = GradientDrawable().apply {
            cornerRadius = dp(22).toFloat()
            setColor(0x55FFFFFF)
            setStroke(dp(3), Color.WHITE)
        }

        val iconBox = FrameLayout(this).apply {
            background = normalBg
            addView(
                iconView,
                FrameLayout.LayoutParams(dp(84), dp(84), Gravity.CENTER)
            )
        }
        val title = TextView(this).apply {
            text = label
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
            addView(
                title,
                LinearLayout.LayoutParams(dp(128), ViewGroup.LayoutParams.WRAP_CONTENT)
            )
            setOnClickListener { onClick() }
            setOnLongClickListener { onLong(); true }
            setOnFocusChangeListener { v, hasFocus ->
                val s = if (hasFocus) 1.12f else 1f
                v.animate().scaleX(s).scaleY(s).setDuration(140).start()
                iconBox.background = if (hasFocus) focusBg else normalBg
                title.setTextColor(if (hasFocus) Color.WHITE else 0xCCFFFFFF.toInt())
            }
        }

        val lp = GridLayout.LayoutParams().apply {
            width = dp(148)
            height = ViewGroup.LayoutParams.WRAP_CONTENT
            setMargins(dp(8), dp(10), dp(8), dp(10))
        }
        grid.addView(card, lp)
    }

    private fun launchSafely(intent: Intent) {
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, "Ilovani ochib bo'lmadi", Toast.LENGTH_SHORT).show()
        } catch (e: SecurityException) {
            Toast.makeText(this, "Ilovani ochib bo'lmadi", Toast.LENGTH_SHORT).show()
        }
    }
}
