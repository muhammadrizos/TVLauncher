package uz.tvlauncher

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.SystemClock
import android.view.Choreographer
import android.view.View
import kotlin.math.min
import kotlin.math.sin

/**
 * Animated wallpaper: 3 slow radial-gradient blobs, max ~20 fps, zero per-frame allocations
 * (shaders are cached, only the matrix moves). Stops on detach / hidden / screen-off.
 * On low-RAM devices it draws one static frame.
 */
class AuroraView(context: Context) : View(context) {

    private class Blob(val color: Int, val radiusFactor: Float, val speedX: Float, val speedY: Float, val phase: Float)

    private val blobs = arrayOf(
        Blob(0xFF14B8A6.toInt(), 0.55f, 0.017f, 0.011f, 0.0f),
        Blob(0xFF7C3AED.toInt(), 0.50f, -0.013f, 0.019f, 2.1f),
        Blob(0xFF2563EB.toInt(), 0.62f, 0.011f, -0.015f, 4.2f)
    )

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shaders: Array<RadialGradient?> = arrayOfNulls(blobs.size)
    private val matrix = Matrix()

    private var running = false
    private var screenOn = true
    private var lastFrame = 0L
    private val frameIntervalMs = 50L // <= 20 fps

    private val lowRam = try {
        (context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)?.isLowRamDevice ?: false
    } catch (t: Throwable) {
        false
    }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) {
            screenOn = i?.action != Intent.ACTION_SCREEN_OFF
            if (screenOn) start() else stop()
        }
    }

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            val t = frameTimeNanos / 1_000_000L
            if (t - lastFrame >= frameIntervalMs) {
                lastFrame = t
                invalidate()
            }
            if (running) Choreographer.getInstance().postFrameCallback(this)
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        buildShaders(min(w, h).coerceAtLeast(1))
    }

    private fun buildShaders(minDim: Int) {
        for (i in blobs.indices) {
            val b = blobs[i]
            val r = minDim * b.radiusFactor
            val c = b.color and 0x00FFFFFF
            shaders[i] = RadialGradient(
                0f, 0f, r,
                intArrayOf((0x66 shl 24) or c, (0x22 shl 24) or c, 0x00000000),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0 || h <= 0) return
        canvas.drawColor(0xFF05070D.toInt())
        val t = if (lowRam) 10f else SystemClock.uptimeMillis() / 1000f
        val minDim = min(w, h)
        for (i in blobs.indices) {
            val s = shaders[i] ?: continue
            val b = blobs[i]
            val cx = w * (0.5f + 0.30f * sin(t * b.speedX + b.phase))
            val cy = h * (0.5f + 0.30f * sin(t * b.speedY + b.phase * 1.7f))
            matrix.setTranslate(cx, cy)
            s.setLocalMatrix(matrix)
            paint.shader = s
            canvas.drawCircle(cx, cy, minDim * b.radiusFactor, paint)
        }
        paint.shader = null
    }

    private fun start() {
        if (running || lowRam || !screenOn) return
        running = true
        Choreographer.getInstance().postFrameCallback(frameCallback)
    }

    private fun stop() {
        running = false
        Choreographer.getInstance().removeFrameCallback(frameCallback)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        try {
            context.registerReceiver(
                screenReceiver,
                IntentFilter(Intent.ACTION_SCREEN_OFF).apply { addAction(Intent.ACTION_SCREEN_ON) }
            )
        } catch (t: Throwable) {
            // ignore
        }
        start()
    }

    override fun onDetachedFromWindow() {
        stop()
        try {
            context.unregisterReceiver(screenReceiver)
        } catch (t: Throwable) {
            // ignore
        }
        super.onDetachedFromWindow()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE) start() else stop()
    }
}