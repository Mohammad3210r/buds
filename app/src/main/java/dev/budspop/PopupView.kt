package dev.budspop

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.view.View

class PopupView(c: Context) : View(c) {
    var battery: Battery? = null
        set(v) { field = v; invalidate() }
    private var t = 0f
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val d = resources.displayMetrics.density

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 2000
            addUpdateListener { t = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    override fun onMeasure(w: Int, h: Int) =
        setMeasuredDimension(MeasureSpec.getSize(w), (300 * d).toInt())

    private fun phase(a: Float, b: Float): Float {
        val x = ((t - a) / (b - a)).coerceIn(0f, 1f)
        return x * x * (3 - 2 * x)
    }

    private fun box(cv: Canvas, l: Float, top: Float, r: Float, b: Float, rad: Float, color: Int) {
        p.color = color
        cv.drawRoundRect(l, top, r, b, rad, rad, p)
    }

    override fun onDraw(cv: Canvas) {
        box(cv, 8 * d, 0f, width - 8 * d, height.toFloat(), 36 * d, 0xFF1C1C1E.toInt())
        cv.scale(d, d)
        val mid = width / d / 2
        p.textSize = 20f; p.color = Color.WHITE
        cv.drawText("soundcore R50i", mid, 36f, p)

        val open = phase(0.05f, 0.4f)
        val rise = phase(0.35f, 0.75f)
        // lid swings open around its back-left corner
        cv.save()
        cv.rotate(-105f * open, mid - 60, 170f)
        box(cv, mid - 60, 138f, mid + 60, 170f, 24f, 0xFFDADADF.toInt())
        cv.restore()
        // buds rise out of the case, drawn before the base so it hides them
        for (side in listOf(-1, 1)) {
            val x = mid + side * (28 + 34 * rise)
            val y = 190 - 100 * rise
            box(cv, x - 7, y, x + 7, y + 48, 7f, 0xFFF2F2F7.toInt())
            p.color = Color.WHITE; cv.drawCircle(x - side * 5, y + 6, 18f, p)
            p.color = 0xFF555558.toInt(); cv.drawCircle(x - side * 9, y + 6, 7f, p)
        }
        box(cv, mid - 60, 170f, mid + 60, 236f, 30f, 0xFFF2F2F7.toInt())
        p.color = 0xFF34C759.toInt(); cv.drawCircle(mid, 196f, 3f, p)

        p.color = Color.WHITE
        p.alpha = (255 * phase(0.7f, 1f)).toInt()
        p.textSize = 18f
        cv.drawText("يسار  ${battery?.left ?: "…"}", mid - 80, 272f, p)
        cv.drawText("يمين  ${battery?.right ?: "…"}", mid + 80, 272f, p)
        p.alpha = 255
    }
}
