package dev.kaleve.tusche.paint

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import java.util.Random
import kotlin.math.cos
import kotlin.math.sin

object Paper {
    /** A torn sheet with long fibres, on a transparent ground so that the felt shows past its edge. */
    fun sheet(c: Canvas, r: RectF, unit: Float, pal: Palette, seed: Long) {
        val rnd = Random(seed); val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val n = Noise(seed + 1); val path = Path(); val step = unit * .10f; val amp = unit * .045f
        var k = 0f
        fun edge(x: Float, y: Float, nx: Float, ny: Float, first: Boolean = false) {
            val d = amp * n.at(k * .35f) + amp * .5f * n.at(k * 1.7f + 60); k += 1f
            if (first) path.moveTo(x + nx * d, y + ny * d) else path.lineTo(x + nx * d, y + ny * d)
        }
        var x = r.left; var y = r.top; edge(x, y, 0f, 1f, true)
        while (x < r.right) { edge(x, r.top, 0f, 1f); x += step }
        while (y < r.bottom) { edge(r.right, y, 1f, 0f); y += step }
        x = r.right; while (x > r.left) { edge(x, r.bottom, 0f, 1f); x -= step }
        y = r.bottom; while (y > r.top) { edge(r.left, y, 1f, 0f); y -= step }
        path.close()
        p.color = if (pal.night) 0xFF000000.toInt() else 0xFF20302C.toInt(); p.alpha = if (pal.night) 150 else 80
        p.maskFilter = BlurMaskFilter(unit * .16f, BlurMaskFilter.Blur.NORMAL)
        c.save(); c.translate(0f, unit * .08f); c.drawPath(path, p); c.restore(); p.maskFilter = null
        p.alpha = 255; p.color = pal.paper; c.drawPath(path, p)
        c.save(); c.clipPath(path)
        // clouds in the pulp
        repeat(34) {
            val q = (if (rnd.nextBoolean()) pal.fibre else if (pal.night) 0xFF050A18.toInt() else 0xFFFFFFFF.toInt()) and 0xFFFFFF
            val cx = r.left + rnd.nextFloat() * r.width(); val cy = r.top + rnd.nextFloat() * r.height(); val cr = unit * (1.2f + 2.4f * rnd.nextFloat()); val a = 10 + rnd.nextInt(22)
            p.shader = RadialGradient(cx, cy, cr, intArrayOf(q or (a shl 24), q or ((a / 2) shl 24), q), floatArrayOf(0f, .45f, 1f), Shader.TileMode.CLAMP); c.drawCircle(cx, cy, cr, p)
        }
        p.shader = null
        // fibres
        p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND
        repeat((r.width() * r.height() / (unit * unit) * 9).toInt()) {
            val fx = r.left + rnd.nextFloat() * r.width(); val fy = r.top + rnd.nextFloat() * r.height(); val a = rnd.nextFloat() * 6.283f; val l = unit * (.10f + .55f * rnd.nextFloat() * rnd.nextFloat())
            val b = a + (rnd.nextFloat() - .5f) * 1.8f
            p.color = if (rnd.nextInt(4) == 0 && !pal.night) 0xFFFFFFFF.toInt() else pal.fibre; p.alpha = 14 + rnd.nextInt(34); p.strokeWidth = unit * (.006f + .014f * rnd.nextFloat())
            c.drawPath(Path().apply { moveTo(fx, fy); quadTo(fx + l * .5f * cos(a), fy + l * .5f * sin(a), fx + l * .5f * (cos(a) + cos(b)), fy + l * .5f * (sin(a) + sin(b))) }, p)
        }
        p.style = Paint.Style.FILL
        if (pal.night) repeat(70) { // flecks of gold leaf caught in the dye
            p.color = pal.a; p.alpha = 22 + rnd.nextInt(70); c.drawCircle(r.left + rnd.nextFloat() * r.width(), r.top + rnd.nextFloat() * r.height(), unit * (.006f + .016f * rnd.nextFloat()), p) }
        c.restore()
        p.style = Paint.Style.STROKE; p.strokeWidth = unit * .018f; p.color = if (pal.night) pal.fibre else 0xFFFFFFFF.toInt(); p.alpha = if (pal.night) 70 else 170; c.drawPath(path, p)
    }
}
