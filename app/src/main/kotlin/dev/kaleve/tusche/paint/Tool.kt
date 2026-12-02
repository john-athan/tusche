package dev.kaleve.tusche.paint

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader

/** The writing brush itself, held at a slant with its tip on (x, y). */
object Tool {
    fun draw(c: Canvas, x: Float, y: Float, u: Float, color: Int, pal: Palette, lean: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        c.save(); c.translate(x, y); c.rotate(lean)
        // shadow
        p.maskFilter = android.graphics.BlurMaskFilter(u * .12f, android.graphics.BlurMaskFilter.Blur.NORMAL); p.color = 0x38000000
        c.drawRoundRect(u * .16f, -u * 3.1f, u * .32f, -u * .15f, u * .1f, u * .1f, p); p.maskFilter = null; p.color = 0xFF000000.toInt()
        // hair
        p.shader = LinearGradient(0f, -u * .95f, 0f, 0f, intArrayOf(0xFFB9A98B.toInt(), 0xFF8B7A60.toInt(), color), floatArrayOf(0f, .30f, .62f), Shader.TileMode.CLAMP)
        c.drawPath(Path().apply { moveTo(0f, 0f); cubicTo(-u * .07f, -u * .22f, -u * .21f, -u * .46f, -u * .13f, -u * .92f); lineTo(u * .13f, -u * .92f); cubicTo(u * .21f, -u * .46f, u * .07f, -u * .22f, 0f, 0f); close() }, p)
        p.shader = null; p.color = 0x55000000; p.style = Paint.Style.STROKE; p.strokeWidth = u * .012f
        for (k in -2..2) c.drawPath(Path().apply { moveTo(k * u * .05f, -u * .9f); quadTo(k * u * .075f, -u * .5f, k * u * .012f, -u * .12f) }, p)
        p.style = Paint.Style.FILL; p.color = 0xFF000000.toInt()
        // horn collar and bamboo
        p.shader = LinearGradient(-u * .15f, 0f, u * .15f, 0f, intArrayOf(0xFF14110D.toInt(), 0xFF5A4C3B.toInt(), 0xFF14110D.toInt()), null, Shader.TileMode.CLAMP)
        c.drawRoundRect(-u * .15f, -u * 1.16f, u * .15f, -u * .88f, u * .05f, u * .05f, p)
        p.shader = LinearGradient(-u * .11f, 0f, u * .11f, 0f, intArrayOf(0xFF8A6A34.toInt(), 0xFFE0C68C.toInt(), 0xFF9A7940.toInt()), null, Shader.TileMode.CLAMP)
        c.drawRect(-u * .11f, -u * 3.3f, u * .11f, -u * 1.14f, p); p.shader = null
        p.color = 0xAA6D5127.toInt()
        for (yy in floatArrayOf(1.75f, 2.55f)) c.drawRoundRect(-u * .125f, -u * yy - u * .03f, u * .125f, -u * yy + u * .03f, u * .02f, u * .02f, p)
        c.restore()
    }
}
