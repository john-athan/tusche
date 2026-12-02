package dev.kaleve.tusche.paint

import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/** Smooth value noise in one dimension, the same for the same seed. */
class Noise(seed: Long) {
    private val v = Random(seed).let { r -> FloatArray(256) { r.nextFloat() * 2 - 1 } }
    fun at(x: Float): Float {
        val i = floor(x).toInt(); val f = x - i; val u = f * f * (3 - 2 * f)
        return v[i and 255] * (1 - u) + v[(i + 1) and 255] * u
    }
}

/**
 * One brush stroke. It presses down at the start, swells and thins as it runs, and lifts into a dry tail: the bristles
 * part there and the paper shows between them. A stroke that ran into other ink ends in a pool instead.
 */
class Brush(points: List<PointF>, private val unit: Float, seed: Long, private val pooled: Boolean, private val bold: Float = 1f, private val rag: Float = 1f, private val hairs: Int = 17) {
    private class S(val x: Float, val y: Float, val nx: Float, val ny: Float, val t: Float, val len: Float)
    private val rnd = Random(seed)
    private val wobble = Noise(seed * 31 + 7); private val rough = Noise(seed * 17 + 3)
    private val samples: List<S>
    private val total: Float

    init {
        val pts = points.toMutableList()
        if (!pooled && pts.size > 1) { // the flick after the last point
            val p = pts[pts.size - 1]; val q = pts[pts.size - 2]; val d = hypot(p.x - q.x, p.y - q.y).coerceAtLeast(1f)
            pts += PointF(p.x + (p.x - q.x) / d * unit * .20f + (rnd.nextFloat() - .5f) * unit * .10f, p.y + (p.y - q.y) / d * unit * .20f + (rnd.nextFloat() - .5f) * unit * .10f)
        }
        // a lattice path is too straight to be a hand
        val bent = pts.mapIndexed { i, p -> if (i == 0) p else PointF(p.x + (rnd.nextFloat() - .5f) * unit * .09f, p.y + (rnd.nextFloat() - .5f) * unit * .09f) }
        val raw = ArrayList<PointF>(); val n = 18
        for (i in 0 until bent.size - 1) {
            val p0 = bent[maxOf(0, i - 1)]; val p1 = bent[i]; val p2 = bent[i + 1]; val p3 = bent[min(bent.size - 1, i + 2)]
            for (k in 0 until n) { val t = k / n.toFloat(); raw += PointF(cr(p0.x, p1.x, p2.x, p3.x, t), cr(p0.y, p1.y, p2.y, p3.y, t)) }
        }
        raw += bent.last()
        var len = 0f
        val lens = FloatArray(raw.size); for (i in 1 until raw.size) { len += hypot(raw[i].x - raw[i - 1].x, raw[i].y - raw[i - 1].y); lens[i] = len }
        total = len.coerceAtLeast(1f)
        samples = raw.mapIndexed { i, p ->
            val a = raw[maxOf(0, i - 1)]; val b = raw[min(raw.size - 1, i + 1)]
            val dx = b.x - a.x; val dy = b.y - a.y; val d = hypot(dx, dy).coerceAtLeast(.001f)
            S(p.x, p.y, -dy / d, dx / d, lens[i] / total, lens[i])
        }
    }

    private fun cr(a: Float, b: Float, c: Float, d: Float, t: Float) =
        .5f * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t * t * t)

    private fun half(s: S): Float {
        val head = .62f + .38f * min(1f, s.len / (unit * .55f))
        val swell = 1f + .16f * wobble.at(s.len / unit * 1.3f)
        val tail = if (pooled) 1f + .14f * ((s.t - .8f) / .2f).coerceIn(0f, 1f) else 1f - .64f * ((s.t - .62f) / .38f).coerceIn(0f, 1f).pow(1.5f)
        return unit * .235f * bold * head * swell * tail
    }

    fun tip(progress: Float): PointF { val s = samples[((samples.size - 1) * progress).toInt()]; return PointF(s.x, s.y) }

    private fun outline(n: Int): Path {
        val p = Path(); val edge = unit * .030f * rag
        fun side(s: S, k: Int, sgn: Int): PointF {
            val w = half(s) + edge * rough.at(s.len / unit * 7f + sgn * 40) + edge * .55f * rough.at(s.len / unit * 23f + sgn * 90) * (.4f + s.t)
            return PointF(s.x + s.nx * w * sgn, s.y + s.ny * w * sgn)
        }
        for (i in 0 until n) { val q = side(samples[i], i, 1); if (i == 0) p.moveTo(q.x, q.y) else p.lineTo(q.x, q.y) }
        val e = samples[n - 1]; val he = half(e)
        for (k in 1..7) { val a = PI.toFloat() * k / 8; val c = cos(a); val s = sin(a); p.lineTo(e.x + e.nx * he * c + e.ny * he * s, e.y + e.ny * he * c - e.nx * he * s) }
        for (i in n - 1 downTo 0) { val q = side(samples[i], i, -1); p.lineTo(q.x, q.y) }
        val b = samples[0]; val hb = half(b)
        for (k in 1..7) { val a = PI.toFloat() * k / 8; val c = -cos(a); val s = sin(a); p.lineTo(b.x + b.nx * hb * c - b.ny * hb * s, b.y + b.ny * hb * c + b.nx * hb * s) }
        p.close(); return p
    }

    fun draw(c: Canvas, color: Int, progress: Float = 1f, bleed: Boolean = true, alpha: Int = 255) {
        val n = ((samples.size - 1) * progress).toInt() + 1
        if (n < 2) return
        val path = outline(n)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        if (bleed) { // what the paper draws in around the stroke
            paint.color = color; paint.alpha = if (luminous(color)) 30 else 64
            paint.maskFilter = BlurMaskFilter(unit * .11f, BlurMaskFilter.Blur.NORMAL); c.drawPath(path, paint); paint.maskFilter = null
        }
        val layer = c.saveLayerAlpha(null, alpha)
        paint.color = color; paint.alpha = 240; c.drawPath(path, paint)

        // bristles: long streaks that lift more and more ink off the paper towards the tail
        val r = Random(total.toLong() * 131 + samples.size)
        paint.style = Paint.Style.STROKE; paint.strokeCap = Paint.Cap.ROUND
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
        val dryFrom = if (pooled) .75f else .34f
        repeat(hairs) { k ->
            val off = (k - hairs / 2) / (hairs / 2 + .6f) + (r.nextFloat() - .5f) * .10f
            var at = dryFrom * r.nextFloat() + (if (abs(off) > .5f) 0f else .22f)
            while (at < 1f) {
                val len = .06f + .24f * r.nextFloat(); val end = min(1f, at + len)
                val i0 = (at * (samples.size - 1)).toInt(); val i1 = min(n - 1, (end * (samples.size - 1)).toInt())
                val dry = ((at - dryFrom) / (1 - dryFrom)).coerceIn(0f, 1f)
                if (i1 - i0 > 2) {
                    val sp = Path()
                    for (i in i0..i1) { val s = samples[i]; val w = half(s) * off; val x = s.x + s.nx * w; val y = s.y + s.ny * w; if (i == i0) sp.moveTo(x, y) else sp.lineTo(x, y) }
                    paint.strokeWidth = unit * 17f / hairs * (.008f + .020f * dry * r.nextFloat()); paint.alpha = (34 + 190 * dry * r.nextFloat()).toInt().coerceAtMost(220)
                    c.drawPath(sp, paint)
                }
                at = end + .03f + .25f * r.nextFloat() * (1 - dry * .6f)
            }
        }
        paint.xfermode = null

        // ink settles at the edges: a darker line where it dried last
        paint.color = shade(color); paint.alpha = 70; paint.strokeWidth = unit * .022f
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
        // the outline crosses itself in sharp bends; only its union has a rim
        if (progress >= 1f) c.drawPath(Path().apply { op(path, path, Path.Op.UNION) }, paint)
        paint.style = Paint.Style.FILL
        val h = samples[0]
        pool(c, paint, h.x, h.y, half(h) * 1.15f, shade(color), 90)
        if (n == samples.size && pooled) samples.last().let { pool(c, paint, it.x, it.y, half(it) * 1.2f, shade(color), 150) }
        c.restoreToCount(layer)
    }

    private fun pool(c: Canvas, p: Paint, x: Float, y: Float, r: Float, color: Int, a: Int) {
        p.shader = RadialGradient(x, y, r, intArrayOf((color and 0xFFFFFF) or (a shl 24), color and 0xFFFFFF), null, Shader.TileMode.CLAMP)
        p.alpha = 255; c.drawCircle(x, y, r, p); p.shader = null
    }

    companion object {
        /** Bright ink on dark paper must not look as if it shone. */
        private fun luminous(c: Int) = (c shr 8 and 255) > 70
        fun shade(c: Int): Int {
            val r = (c shr 16 and 255); val g = (c shr 8 and 255); val b = (c and 255)
            return (255 shl 24) or ((r * 62 / 100) shl 16) or ((g * 56 / 100) shl 8) or (b * 52 / 100)
        }
    }
}

/** Shapes that are not strokes: splashes, drops, stones and rings. */
object Marks {
    private fun lump(x: Float, y: Float, r: Float, seed: Long, amp: Float, squash: Float = 1f, freq: Float = 1.1f): Path {
        val n = Noise(seed); val p = Path(); val m = 72
        for (i in 0..m) {
            val a = i / m.toFloat() * 2 * PI.toFloat()
            val q = r * (1 + amp * n.at(20 + freq * 2.2f * cos(a)) + amp * .8f * n.at(60 + freq * 2.2f * sin(a)) + amp * .35f * n.at(90 + freq * 6f * cos(a + 1)))
            val px = x + q * cos(a); val py = y + q * sin(a) * squash
            if (i == 0) p.moveTo(px, py) else p.lineTo(px, py)
        }
        p.close(); return p
    }

    fun drop(c: Canvas, x: Float, y: Float, unit: Float, color: Int, seed: Long) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG); val path = lump(x, y, unit * .33f, seed, .13f)
        p.color = color; p.alpha = 40; p.maskFilter = BlurMaskFilter(unit * .12f, BlurMaskFilter.Blur.NORMAL); c.drawPath(path, p); p.maskFilter = null
        p.alpha = 245; c.drawPath(path, p)
        p.color = Brush.shade(color); p.alpha = 90; p.style = Paint.Style.STROKE; p.strokeWidth = unit * .03f; c.drawPath(path, p)
    }

    /** Two inks that met on one point. It belongs to nobody. */
    fun blot(c: Canvas, x: Float, y: Float, unit: Float, pal: Palette, seed: Long, grow: Float = 1f) {
        val r = Random(seed); val p = Paint(Paint.ANTI_ALIAS_FLAG); val g = unit * grow
        p.color = pal.a; p.alpha = 190; c.drawPath(lump(x - g * .07f, y + g * .03f, g * .29f, seed, .30f, 1f, 2f), p)
        p.color = pal.b; p.alpha = 185; c.drawPath(lump(x + g * .07f, y - g * .04f, g * .27f, seed + 5, .32f, 1f, 2f), p)
        repeat(13) {
            val a = r.nextFloat() * 6.283f; val d = g * (.33f + .24f * r.nextFloat()); val q = g * (.012f + .045f * r.nextFloat() * r.nextFloat())
            p.color = if (r.nextBoolean()) pal.a else pal.b; p.alpha = 215; c.drawCircle(x + cos(a) * d, y + sin(a) * d, q, p)
        }
    }

    /** A stone as ink painters build one: a pale wash, a dark foot, and a few dry lines for the cracks. */
    fun stone(c: Canvas, x: Float, y: Float, unit: Float, pal: Palette, seed: Long) {
        val r = Random(seed); val p = Paint(Paint.ANTI_ALIAS_FLAG); val path = lump(x, y - unit * .02f, unit * .40f, seed, .15f, .86f, 1.4f)
        p.color = pal.rockDark; p.alpha = 80; p.maskFilter = BlurMaskFilter(unit * .10f, BlurMaskFilter.Blur.NORMAL)
        c.drawOval(x - unit * .40f, y + unit * .16f, x + unit * .42f, y + unit * .42f, p); p.maskFilter = null; p.alpha = 255
        val s = c.save(); c.clipPath(path)
        p.shader = android.graphics.LinearGradient(x - unit * .2f, y - unit * .4f, x + unit * .15f, y + unit * .42f, intArrayOf(pal.rock, pal.rock, pal.rockDark), floatArrayOf(0f, .35f, 1f), Shader.TileMode.CLAMP)
        c.drawPaint(p); p.shader = null
        p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.color = pal.rockDark
        repeat(9) {
            val sx = x + unit * (r.nextFloat() * .6f - .35f); val sy = y - unit * (.30f - r.nextFloat() * .30f)
            p.alpha = 60 + r.nextInt(110); p.strokeWidth = unit * (.012f + .022f * r.nextFloat())
            c.drawPath(Path().apply { moveTo(sx, sy); quadTo(sx + unit * .06f, sy + unit * .10f, sx + unit * (.02f + .15f * r.nextFloat()), sy + unit * (.16f + .18f * r.nextFloat())) }, p)
        }
        c.restoreToCount(s)
        p.color = pal.rockDark; p.alpha = 210; p.strokeWidth = unit * .028f; c.drawPath(path, p)
        // moss dots on the crown
        p.style = Paint.Style.FILL; p.color = pal.jade
        repeat(6) { p.alpha = 120 + r.nextInt(100); c.drawCircle(x + unit * (r.nextFloat() * .44f - .25f), y - unit * (.20f + .13f * r.nextFloat()), unit * (.013f + .02f * r.nextFloat()), p) }
    }

    /**
     * A thin ring in the captor's colour around a point that changed hands. Narrower and smaller than the jade ring, a
     * fifth of its weight, with a paper halo so it still shows on ink of its own colour.
     */
    fun taken(c: Canvas, x: Float, y: Float, unit: Float, pal: Palette, col: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG); p.style = Paint.Style.STROKE; val r = unit * .27f
        p.color = pal.paper; p.alpha = 210; p.strokeWidth = unit * .085f; c.drawCircle(x, y, r, p)
        p.color = col; p.alpha = 255; p.strokeWidth = unit * .035f; c.drawCircle(x, y, r, p)
    }

    /** A bi disc: wide jade ring with a cut rim and a scatter of raised grains. */
    fun ring(c: Canvas, x: Float, y: Float, unit: Float, pal: Palette, taken: Boolean) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG); p.style = Paint.Style.STROKE
        val r = unit * .365f
        p.color = pal.jade; p.alpha = if (taken) 255 else 215; p.strokeWidth = unit * .105f; c.drawCircle(x, y, r, p)
        p.color = Brush.shade(pal.jade); p.alpha = 190; p.strokeWidth = unit * .018f; c.drawCircle(x, y, r + unit * .052f, p); c.drawCircle(x, y, r - unit * .052f, p)
        p.style = Paint.Style.FILL; p.color = if (pal.night) 0xFFD8F3E6.toInt() else 0xFFCDE6DB.toInt()
        for (k in 0 until 18) { val a = k / 18f * 6.2832f; p.alpha = 170; c.drawCircle(x + r * cos(a), y + r * sin(a), unit * .014f, p) }
    }
}
