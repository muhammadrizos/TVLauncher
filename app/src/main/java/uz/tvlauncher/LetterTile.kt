package uz.tvlauncher

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable

/** Cheap placeholder icon: rounded tile with the app's first letter. */
class LetterTile(private val letter: String, private val color: Int) : Drawable() {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun draw(canvas: Canvas) {
        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()
        if (w <= 0 || h <= 0) return
        paint.color = color
        val r = w * 0.22f
        canvas.drawRoundRect(0f, 0f, w, h, r, r, paint)
        paint.color = 0xDDFFFFFF.toInt()
        paint.textSize = h * 0.42f
        paint.textAlign = Paint.Align.CENTER
        val y = h / 2f - (paint.descent() + paint.ascent()) / 2f
        canvas.drawText(letter, w / 2f, y, paint)
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    companion object {
        private val palette = intArrayOf(
            0xFF2F4560.toInt(),
            0xFF453A62.toInt(),
            0xFF1F5B57.toInt(),
            0xFF5A3A54.toInt(),
            0xFF3A5A3F.toInt()
        )

        fun forLabel(label: String): LetterTile {
            val l = if (label.isBlank()) "?" else label.trim().take(1).uppercase()
            val idx = ((l.hashCode() % palette.size) + palette.size) % palette.size
            return LetterTile(l, palette[idx])
        }
    }
}