package uz.tvlauncher

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/** In-shell settings: language, wallpaper, hidden apps, debloat, diagnostics, system shortcuts. */
class SettingsActivity : Activity() {

    private val prefs get() = Prefs.get(this)
    private lateinit var rowsLayout: LinearLayout
    private lateinit var langValue: TextView
    private lateinit var guardValue: TextView
    private lateinit var escapeValue: TextView

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val pad = dp(28)
        val scroll = ScrollView(this)
        rowsLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, dp(24), pad, dp(24))
        }
        scroll.addView(rowsLayout)
        setContentView(scroll)

        rowsLayout.addView(
            TextView(this).apply {
                text = getString(R.string.settings_title)
                textSize = 24f
                setPadding(0, 0, 0, dp(14))
            }
        )

        langValue = addRow(getString(R.string.row_language), currentLangName()) { cycleLanguage() }
        addRow(getString(R.string.row_wallpaper), wallpaperName()) { showWallpaperDialog() }
        addRow(getString(R.string.row_hidden), null) { showHiddenDialog() }
        addRow(getString(R.string.row_debloat), null) { showDebloatDialog() }
        addRow(getString(R.string.row_diagnostics), null) { showDiagnostics() }
        addRow(getString(R.string.row_wifi), null) { tryOpen(Settings.ACTION_WIFI_SETTINGS) }
        addRow(getString(R.string.row_display), null) { tryOpen(Settings.ACTION_DISPLAY_SETTINGS) }
        addRow(getString(R.string.row_sound), null) { tryOpen(Settings.ACTION_SOUND_SETTINGS) }
        addRow(getString(R.string.row_apps), null) { tryOpen(Settings.ACTION_APPLICATION_SETTINGS) }
        addRow(getString(R.string.row_all_settings), null) { tryOpen(Settings.ACTION_SETTINGS) }
        addRow(getString(R.string.row_restart), null) { tryPower() }
        addRow(getString(R.string.row_pick_home), null) { tryOpen(Settings.ACTION_HOME_SETTINGS) }
        guardValue = addRow(getString(R.string.row_guard), onOff(prefs.guardEnabled)) { showGuardDialog() }
        escapeValue = addRow(getString(R.string.row_escape), onOff(prefs.escapeEnabled)) { toggleEscape() }
        addRow(getString(R.string.row_about), null) { showAbout() }
    }

    override fun onResume() {
        super.onResume()
        if (::guardValue.isInitialized) {
            guardValue.text = onOff(Prefs.get(this).guardEnabled)
        }
    }

    // ---------- Rows ----------

    private fun addRow(titleText: String, valueText: String?, onClick: () -> Unit): TextView {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(20), 0, dp(20), 0)
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(0x1FFFFFFF)
            }
            isFocusable = true
        }
        val title = TextView(this).apply {
            text = titleText
            textSize = 17f
            setTextColor(0xFFFFFFFF.toInt())
        }
        row.addView(title, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val value = TextView(this).apply {
            text = valueText ?: ""
            textSize = 14f
            setTextColor(0x99FFFFFF.toInt())
        }
        row.addView(value)
        row.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(64)
        ).apply { bottomMargin = dp(10) }
        row.onFocusChangeListener = View.OnFocusChangeListener { v, hasFocus ->
            try {
                (v.background as? GradientDrawable)?.setColor(if (hasFocus) 0x3CFFFFFF else 0x1FFFFFFF)
                v.animate()
                    .scaleX(if (hasFocus) 1.02f else 1f)
                    .scaleY(if (hasFocus) 1.02f else 1f)
                    .setDuration(120).start()
            } catch (t: Throwable) {
                // ignore
            }
        }
        row.setOnClickListener { onClick() }
        rowsLayout.addView(row)
        return value
    }

    // ---------- Language ----------

    private fun currentLangName(): String = LocaleHelper.displayName(LocaleHelper.storedOrDefault(this))

    private fun cycleLanguage() {
        val order = LocaleHelper.supported
        val current = LocaleHelper.storedOrDefault(this)
        val next = order[(order.indexOf(current) + 1) % order.size]
        prefs.language = next
        recreate()
    }

    // ---------- Wallpaper ----------

    private fun wallpaperName(): String = when (prefs.wallpaperMode) {
        Prefs.WALLPAPER_STATIC -> getString(R.string.wp_static)
        Prefs.WALLPAPER_IMAGE -> getString(R.string.wp_image)
        else -> getString(R.string.wp_aurora)
    }

    private fun showWallpaperDialog() {
        val options = arrayOf(
            getString(R.string.wp_aurora),
            getString(R.string.wp_static),
            getString(R.string.wp_image)
        )
        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle(getString(R.string.row_wallpaper))
            .setItems(options) { _, which ->
                when (which) {
                    0 -> {
                        prefs.wallpaperMode = Prefs.WALLPAPER_AURORA
                        recreate()
                    }
                    1 -> {
                        prefs.wallpaperMode = Prefs.WALLPAPER_STATIC
                        recreate()
                    }
                    else -> pickImage()
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun pickImage() {
        try {
            val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                type = "image/*"
                addCategory(Intent.CATEGORY_OPENABLE)
            }
            startActivityForResult(
                Intent.createChooser(intent, getString(R.string.pick_image_chooser)), 101
            )
        } catch (t: Throwable) {
            toast(getString(R.string.toast_wallpaper_fail))
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != 101 || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        Thread {
            try {
                val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                contentResolver.openInputStream(uri)?.use {
                    android.graphics.BitmapFactory.decodeStream(it, null, bounds)
                }
                if (bounds.outWidth <= 0) throw IllegalStateException("bad image")
                var sample = 1
                val target = maxOf(resources.displayMetrics.widthPixels, resources.displayMetrics.heightPixels)
                while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= target) sample *= 2
                val opts = android.graphics.BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = android.graphics.Bitmap.Config.RGB_565
                }
                val bmp = contentResolver.openInputStream(uri)?.use {
                    android.graphics.BitmapFactory.decodeStream(it, null, opts)
                } ?: throw IllegalStateException("open failed")
                val out = java.io.File(filesDir, "wallpaper.jpg")
                java.io.FileOutputStream(out).use {
                    bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, it)
                }
                prefs.wallpaperPath = out.absolutePath
                prefs.wallpaperMode = Prefs.WALLPAPER_IMAGE
                runOnUiThread {
                    try {
                        toast(getString(R.string.toast_wallpaper_set))
                        recreate()
                    } catch (t: Throwable) {
                        // ignore
                    }
                }
            } catch (t: Throwable) {
                runOnUiThread {
                    try {
                        toast(getString(R.string.toast_wallpaper_fail))
                    } catch (t: Throwable) {
                        // ignore
                    }
                }
            }
        }.start()
    }

    // ---------- Hidden apps ----------

    private fun showHiddenDialog() {
        val hidden = prefs.hiddenSet().toList().sorted()
        if (hidden.isEmpty()) {
            toast(getString(R.string.toast_no_hidden))
            return
        }
        val labels = hidden.map { labelFor(it) }
        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle(getString(R.string.hidden_title))
            .setItems(labels.toTypedArray()) { _, which ->
                val set = prefs.hiddenSet()
                set.remove(hidden[which])
                prefs.setHidden(set)
                toast(getString(R.string.toast_restored))
                showHiddenDialog()
            }
            .setNegativeButton(R.string.close, null)
            .show()
    }

    private fun labelFor(pkg: String): String = try {
        packageManager.getApplicationInfo(pkg, 0).loadLabel(packageManager).toString()
    } catch (t: Throwable) {
        pkg
    }

    // ---------- Debloat ----------

    private fun showDebloatDialog() {
        val installed = try {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            packageManager.queryIntentActivities(intent, 0)
                .mapNotNull { it.activityInfo?.packageName }
                .distinct()
        } catch (t: Throwable) {
            emptyList<String>()
        }
        val candidates = Debloat.candidates(installed)
        val listText = if (candidates.isEmpty()) {
            getString(R.string.debloat_empty)
        } else {
            candidates.joinToString("\n") { c ->
                "- $c  [${Debloat.knownBloat[c] ?: ""}]"
            }
        }
        val commands = candidates.joinToString("\n") { Debloat.uninstallCommand(it) }
        showTextDialog(
            getString(R.string.debloat_title),
            getString(R.string.debloat_needs_adb) + "\n\n" + listText + "\n",
            getString(R.string.debloat_copy),
            if (commands.isEmpty()) null else commands
        )
    }

    // ---------- Diagnostics ----------

    private fun showDiagnostics() {
        val report = Diagnostics.buildReport(this)
        val saved = Diagnostics.saveReport(this, report)
        val body = report + "\n" + getString(R.string.diag_saved_prefix) + " " + saved
        showTextDialog(getString(R.string.diag_title), body, getString(R.string.diag_copy), report)
    }

    // ---------- Text dialog + clipboard ----------

    private fun showTextDialog(title: String, body: String, copyLabel: String?, copyText: String?) {
        try {
            val tv = TextView(this).apply {
                text = body
                textSize = 13f
                setPadding(dp(20), dp(16), dp(20), dp(8))
                setTextIsSelectable(true)
            }
            val scroll = ScrollView(this)
            scroll.addView(
                tv,
                ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                )
            )
            val builder = AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle(title)
                .setView(scroll)
                .setPositiveButton(R.string.close, null)
            if (copyText != null && copyLabel != null) {
                builder.setNeutralButton(copyLabel) { _, _ -> copyToClipboard(copyText) }
            }
            builder.show()
        } catch (t: Throwable) {
            toast(getString(R.string.error_generic))
        }
    }

    private fun copyToClipboard(text: String) {
        try {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.setPrimaryClip(ClipData.newPlainText("tvlauncher", text))
            toast(getString(R.string.diag_copied))
        } catch (t: Throwable) {
            // ignore
        }
    }

    // ---------- System shortcuts ----------

    private fun tryOpen(action: String) {
        try {
            startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (t: Throwable) {
            try {
                startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (t2: Throwable) {
                toast(getString(R.string.error_generic))
            }
        }
    }

    private fun tryPower() {
        try {
            startActivity(
                Intent("android.intent.action.REQUEST_SHUTDOWN")
                    .putExtra("android.intent.extra.KEY_CONFIRM", true)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (t: Throwable) {
            try {
                startActivity(
                    Intent("android.intent.action.REBOOT").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (t2: Throwable) {
                toast(getString(R.string.toast_use_power))
            }
        }
    }

    // ---------- Guard + escape ----------

    private fun onOff(value: Boolean): String =
        getString(if (value) R.string.on else R.string.off)

    private fun showGuardDialog() {
        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle(getString(R.string.guard_title))
            .setMessage(getString(R.string.guard_desc))
            .setPositiveButton(R.string.guard_open) { _, _ ->
                tryOpen(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            }
            .setNegativeButton(R.string.close, null)
            .show()
    }

    private fun toggleEscape() {
        prefs.escapeEnabled = !prefs.escapeEnabled
        escapeValue.text = onOff(prefs.escapeEnabled)
    }

    // ---------- About ----------

    private fun showAbout() {
        val ver = try {
            val pi = packageManager.getPackageInfo(packageName, 0)
            getString(R.string.version_fmt, "${pi.versionName} (${pi.versionCode})")
        } catch (t: Throwable) {
            ""
        }
        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle(getString(R.string.about_title))
            .setMessage(getString(R.string.about_text) + "\n" + ver)
            .setPositiveButton(R.string.ok, null)
            .show()
    }

    // ---------- Utils ----------

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun toast(msg: String) {
        try {
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
        } catch (t: Throwable) {
            // ignore
        }
    }
}