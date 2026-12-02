package dev.kaleve.tusche.paint

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.RectF
import dev.kaleve.tusche.core.BLOT
import dev.kaleve.tusche.core.Drawn
import dev.kaleve.tusche.core.FREE
import dev.kaleve.tusche.core.Game
import dev.kaleve.tusche.core.INK_A
import dev.kaleve.tusche.core.INK_B
import dev.kaleve.tusche.core.Lattice
import dev.kaleve.tusche.core.STONE
import dev.kaleve.tusche.core.Sheet

/** Where the points of a sheet lie in pixels: the paper fills [width] x [height] as far as its shape allows. */
class Frame(val lat: Lattice, val width: Float, val height: Float) {
    val unit: Float = minOf(width / (lat.width + 2 * MARGIN + 2 * EDGE), height / (lat.height + 2 * MARGIN + 2 * EDGE))
    val paperW = unit * (lat.width + 2 * MARGIN); val paperH = unit * (lat.height + 2 * MARGIN)
    val left = (width - paperW) / 2; val top = (height - paperH) / 2
    val rect get() = RectF(left, top, left + paperW, top + paperH)
    fun x(i: Int) = left + (lat.x(i) + MARGIN) * unit
    fun y(i: Int) = top + (lat.y(i) + MARGIN) * unit
    fun at(i: Int) = PointF(x(i), y(i))
    companion object { const val MARGIN = .72f; const val EDGE = .14f }
}

/** Everything on one sheet, painted once per round into bitmaps. The same game always gives the same picture. */
class Picture(val game: Game, val frame: Frame, val pal: Palette) {
    private val lat = frame.lat
    val areas: ByteArray = game.sheet.areas()
    private val w = frame.width.toInt().coerceAtLeast(1); private val h = frame.height.toInt().coerceAtLeast(1)

    fun seed(round: Int, side: Byte) = game.seed * 1000003 + round * 31 + side

    fun brush(round: Int, d: Drawn): Brush = Brush(d.points.map(frame::at), frame.unit, seed(round, d.side), d.stopped)

    val ground: Bitmap by lazy {
        Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { b ->
            val c = Canvas(b); val p = Paint(Paint.ANTI_ALIAS_FLAG)
            Paper.sheet(c, frame.rect, frame.unit, pal, game.seed)
            p.color = pal.dot
            for (i in 0 until lat.size) if (game.sheet.own[i] != STONE) c.drawCircle(frame.x(i), frame.y(i), frame.unit * .042f, p)
        }
    }

    val inkLayer: Bitmap by lazy {
        Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { b ->
            val c = Canvas(b)
            val start = Sheet.start(game.format, game.seed)
            for (i in 0 until lat.size) if (game.sheet.own[i] == STONE) Marks.stone(c, frame.x(i), frame.y(i), frame.unit, pal, game.seed + i)
            for (i in 0 until lat.size) if (start.own[i] == INK_A || start.own[i] == INK_B) Marks.drop(c, frame.x(i), frame.y(i), frame.unit, pal.ink(start.own[i]), game.seed + i)
            game.drawn.forEachIndexed { r, two -> two.forEach { d -> if (d.points.size > 1) brush(r, d).draw(c, pal.ink(d.side)) } }
            for (i in 0 until lat.size) if (game.sheet.own[i] == BLOT) Marks.blot(c, frame.x(i), frame.y(i), frame.unit, pal, game.seed + i)
            for (i in 0 until lat.size) if (game.sheet.value[i] > 1) Marks.ring(c, frame.x(i), frame.y(i), frame.unit, pal, game.sheet.own[i] != FREE)
        }
    }

    val wash: Bitmap by lazy { Wash.bitmap(lat, areas, game.sheet.own, { 1f }, pal, (frame.unit / 3f).toInt().coerceIn(8, 40), Frame.MARGIN) }

    private val filter = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)

    fun drawWash(c: Canvas, alpha: Float) { filter.alpha = (alpha * 255).toInt(); c.drawBitmap(wash, null, frame.rect, filter); filter.alpha = 255 }
    fun draw(c: Canvas, washAlpha: Float = 1f) {
        c.drawBitmap(ground, 0f, 0f, null); drawWash(c, washAlpha); c.drawBitmap(inkLayer, 0f, 0f, null)
    }

    /** Forces the slow parts; call it off the main thread. */
    fun prepare(): Picture { ground; inkLayer; wash; return this }
}
