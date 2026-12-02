package dev.kaleve.tusche.paint

import android.graphics.Bitmap
import dev.kaleve.tusche.core.INK_A
import dev.kaleve.tusche.core.INK_B
import dev.kaleve.tusche.core.Lattice
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * The thin ink inside a closed area. Every point of the area pours out a soft drop; where the drops add up to enough,
 * the paper is wet. The pigment gathers in the rim and settles in grains, as watercolour does.
 */
object Wash {
    private val table = java.util.Random(99).let { r -> FloatArray(4096) { r.nextFloat() } }
    private fun v(x: Int, y: Int) = table[(x * 73 + y * 151) and 4095]
    private fun noise(x: Float, y: Float): Float {
        val i = floor(x).toInt(); val j = floor(y).toInt(); val f = x - i; val g = y - j; val u = f * f * (3 - 2 * f); val w = g * g * (3 - 2 * g)
        return (v(i, j) * (1 - u) + v(i + 1, j) * u) * (1 - w) + (v(i, j + 1) * (1 - u) + v(i + 1, j + 1) * u) * w
    }

    /** [weight] per point, 0..1, so that a new area can soak in. Covers the paper with [margin] units around the points. */
    fun bitmap(lat: Lattice, areas: ByteArray, own: ByteArray, weight: (Int) -> Float, pal: Palette, px: Int, margin: Float): Bitmap {
        val w = ((lat.width + 2 * margin) * px).toInt(); val h = ((lat.height + 2 * margin) * px).toInt()
        val fa = FloatArray(w * h); val fb = FloatArray(w * h); val reach = 1.35f
        for (i in 0 until lat.size) {
            var side = areas[i]; var s = 1f
            if (side.toInt() == 0) { // ink beside its own area is wet too, so the wash runs under the stroke
                if (own[i] != INK_A && own[i] != INK_B) continue
                if (lat.near[i].none { areas[it] == own[i] }) continue
                side = own[i]; s = .42f * lat.near[i].filter { areas[it] == own[i] }.maxOf(weight)
            } else s = weight(i)
            if (s <= 0f) continue
            val cx = (lat.x(i) + margin) * px; val cy = (lat.y(i) + margin) * px; val r = reach * px
            val f = if (side == INK_A) fa else fb
            for (y in max(0, (cy - r).toInt())..min(h - 1, (cy + r).toInt())) for (x in max(0, (cx - r).toInt())..min(w - 1, (cx + r).toInt())) {
                val d = ((x - cx) * (x - cx) + (y - cy) * (y - cy)) / (px * px)
                if (d < reach * reach) f[y * w + x] += s * exp(-d * 2.6f)
            }
        }
        val out = IntArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            val k = y * w + x; val a = fa[k]; val b = fb[k]
            if (a < .2f && b < .2f) continue
            val u = x / px.toFloat(); val t = y / px.toFloat()
            val big = noise(u * 1.4f, t * 1.4f) - .5f; val mid = noise(u * 4.5f + 9, t * 4.5f) - .5f; val fine = noise(u * 17f, t * 17f + 5) - .5f
            val f = max(a, b) + big * .22f + mid * .16f + fine * .05f
            val th = .58f
            val body = smooth(th - .06f, th + .05f, f); if (body <= 0f) continue
            val rim = smooth(th - .06f, th + .04f, f) * (1 - smooth(th + .06f, th + .30f, f))
            val al = body * (.25f + .10f * big * 2 + .07f * mid + .06f * fine * 2) + rim * .22f
            out[k] = ((al.coerceIn(0f, .62f) * 255).toInt() shl 24) or ((if (a >= b) pal.washA else pal.washB) and 0xFFFFFF)
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun smooth(a: Float, b: Float, x: Float): Float { val t = ((x - a) / (b - a)).coerceIn(0f, 1f); return t * t * (3 - 2 * t) }
}
