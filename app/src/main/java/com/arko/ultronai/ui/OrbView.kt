package com.arko.ultronai.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.View
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.min
import kotlin.math.sin

enum class OrbState(val label: String, val color: Int) {
    IDLE("Idle", Color.parseColor("#00B8D4")),
    LISTENING("Listening", Color.parseColor("#69F0AE")),
    THINKING("Thinking", Color.parseColor("#B388FF")),
    SPEAKING("Speaking", Color.parseColor("#40C4FF")),
    TOOL("Running a tool", Color.parseColor("#FFD740")),
    ERROR("Error", Color.parseColor("#FF5252")),
    OFFLINE("Offline", Color.parseColor("#78909C")),
    DONE("Done", Color.parseColor("#00E676"))
}

/** The orb only shows states that are really happening. */
object OrbBus {
    @Volatile var state = OrbState.IDLE

    @Volatile private var offlineValue = false
    val offline: Boolean
        get() = offlineValue

    @Volatile var fps = 15

    private val listeners = CopyOnWriteArrayList<() -> Unit>()
    private val handler = Handler(Looper.getMainLooper())
    private val reset = Runnable { set(OrbState.IDLE) }

    fun effective(): OrbState =
        if (state == OrbState.IDLE && offlineValue) {
            OrbState.OFFLINE
        } else {
            state
        }

    fun set(s: OrbState) {
        state = s
        handler.removeCallbacks(reset)
        if (s == OrbState.DONE) handler.postDelayed(reset, 1800)
        if (s == OrbState.ERROR) handler.postDelayed(reset, 4000)
        for (l in listeners) l()
    }

    fun setOffline(o: Boolean) {
        offlineValue = o
        for (l in listeners) l()
    }

    fun add(l: () -> Unit) {
        listeners.add(l)
    }

    fun remove(l: () -> Unit) {
        listeners.remove(l)
    }
}

class OrbView(ctx: Context) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val oval = RectF()
    private val listener: () -> Unit = { postInvalidate() }
    private var glow: RadialGradient? = null
    private var glowColor = 0
    private var glowR = 0f

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        OrbBus.add(listener)
    }

    override fun onDetachedFromWindow() {
        OrbBus.remove(listener)
        super.onDetachedFromWindow()
    }

    override fun onDraw(c: Canvas) {
        super.onDraw(c)
        val st = OrbBus.effective()
        val col = st.color
        val fps = OrbBus.fps
        val t = (SystemClock.uptimeMillis() % 100000L) / 1000f

        val speed = when (st) {
            OrbState.THINKING -> 3.2f
            OrbState.LISTENING -> 4.5f
            OrbState.SPEAKING -> 5f
            OrbState.ERROR -> 6f
            else -> 1.6f
        }

        val cx = width / 2f
        val cy = height / 2f
        val r = min(width, height) / 2f * 0.92f

        if (r <= 1f) return

        val pulse = if (fps > 0) {
            0.92f + 0.08f * sin(t * speed * 2f)
        } else {
            1f
        }

        p.style = Paint.Style.FILL

        if (glow == null || glowColor != col || glowR != r) {
            glow = RadialGradient(
                cx, cy, r,
                intArrayOf(
                    withAlpha(col, 170),
                    withAlpha(col, 50),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0.25f, 0.7f, 1f),
                Shader.TileMode.CLAMP
            )
            glowColor = col
            glowR = r
        }

        p.shader = glow
        c.drawCircle(cx, cy, r, p)
        p.shader = null

        p.color = col
        c.drawCircle(cx, cy, r * 0.30f * pulse, p)

        p.style = Paint.Style.STROKE
        p.strokeWidth = r * 0.045f
        p.strokeCap = Paint.Cap.ROUND

        val a1 = if (fps > 0) t * speed * 40f else 20f

        oval.set(
            cx - r * 0.55f,
            cy - r * 0.55f,
            cx + r * 0.55f,
            cy + r * 0.55f
        )

        p.color = withAlpha(col, 230)
        c.drawArc(oval, a1, 110f, false, p)
        c.drawArc(oval, a1 + 180f, 70f, false, p)

        oval.set(
            cx - r * 0.75f,
            cy - r * 0.75f,
            cx + r * 0.75f,
            cy + r * 0.75f
        )

        p.color = withAlpha(col, 140)
        val a2 = if (fps > 0) -t * speed * 28f else 200f
        c.drawArc(oval, a2, 80f, false, p)

        if (fps >= 30) {
            oval.set(
                cx - r * 0.9f,
                cy - r * 0.9f,
                cx + r * 0.9f,
                cy + r * 0.9f
            )

            p.color = withAlpha(col, 90)
            c.drawArc(oval, a1 * 0.5f, 40f, false, p)
            c.drawArc(oval, a1 * 0.5f + 120f, 40f, false, p)
            c.drawArc(oval, a1 * 0.5f + 240f, 40f, false, p)
        }

        if (fps > 0) {
            postInvalidateDelayed(1000L / fps)
        }
    }

    private fun withAlpha(color: Int, a: Int): Int =
        Color.argb(
            a,
            Color.red(color),
            Color.green(color),
            Color.blue(color)
        )
}