package dev.kaleve.tusche.ui

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kaleve.tusche.R
import dev.kaleve.tusche.core.INK_A
import dev.kaleve.tusche.paint.Brush
import dev.kaleve.tusche.paint.Palette

val LocalPal = staticCompositionLocalOf { Palette.DAY }

@OptIn(ExperimentalTextApi::class)
private fun face(w: Int) = Font(R.font.alegreya, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
val Alegreya = FontFamily(face(400), face(500), face(700), face(800))

fun col(argb: Int) = Color(argb)

@Composable
fun T(text: String, size: TextUnit = 18.sp, modifier: Modifier = Modifier, weight: Int = 400, color: Int = LocalPal.current.text, align: TextAlign = TextAlign.Start, lines: Float = 1.25f, figures: String? = null) =
    BasicText(text, modifier, TextStyle(color = col(color), fontSize = size, fontFamily = Alegreya, fontWeight = FontWeight(weight), textAlign = align, lineHeight = size * lines, fontFeatureSettings = figures))

@Composable
fun sideName(side: Byte) = stringResource(if (side == INK_A) (if (LocalPal.current.night) R.string.side_a_night else R.string.side_a_day) else R.string.side_b)

/** Plain text you can press, at least 48 dp high. */
@Composable
fun Word(text: String, modifier: Modifier = Modifier, size: TextUnit = 19.sp, weight: Int = 500, color: Int = LocalPal.current.text, enabled: Boolean = true, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    Box(modifier.heightIn(min = 48.dp).clickable(src, null, enabled, role = Role.Button, onClick = onClick), Alignment.CenterStart) {
        T(text, size, weight = weight, color = if (enabled) color else (color and 0xFFFFFF) or 0x55000000)
    }
}

/** The main action: words on one broad stroke of ink. */
@Composable
fun Slab(text: String, modifier: Modifier = Modifier, color: Int = LocalPal.current.a, enabled: Boolean = true, onClick: () -> Unit) {
    val pal = LocalPal.current; val src = remember { MutableInteractionSource() }
    Box(modifier.heightIn(min = 58.dp).widthIn(min = 150.dp).clickable(src, null, enabled, role = Role.Button, onClick = onClick)
        .drawWithCache {
            val h = size.height; val u = h * .98f
            val b = Brush(listOf(PointF(h * .40f, h * .52f), PointF(size.width * .36f, h * .48f), PointF(size.width * .68f, h * .52f), PointF(size.width - h * .62f, h * .49f)), u, 41L + text.length, true, 1.5f, .55f, 25)
            onDrawBehind { drawIntoCanvas { b.draw(it.nativeCanvas, color, 1f, false, if (enabled) 255 else 70) } }
        }.padding(horizontal = 30.dp), Alignment.Center) {
        T(text, 20.sp, weight = 700, color = if (pal.night && color == pal.a) 0xFF14203A.toInt() else 0xFFF6F5EE.toInt(), align = TextAlign.Center)
    }
}

/** A heading with one thin dry stroke under it. */
@Composable
fun Head(text: String, modifier: Modifier = Modifier) {
    val pal = LocalPal.current
    Box(modifier.drawWithCache {
        val b = Brush(listOf(PointF(0f, size.height - 8.dp.toPx()), PointF(size.width * .5f, size.height - 9.dp.toPx()), PointF(size.width * .96f, size.height - 7.dp.toPx())), 13.dp.toPx(), text.hashCode().toLong(), false, .8f)
        onDrawBehind { drawIntoCanvas { b.draw(it.nativeCanvas, pal.b, 1f, false) } }
    }.padding(bottom = 14.dp).semantics { heading() }) { T(text, 24.sp, weight = 700) }
}

/** Choice mark: a short stroke in front of the line that is chosen. */
@Composable
fun Choice(text: String, note: String?, chosen: Boolean, marks: Int = 0, onClick: () -> Unit) {
    val pal = LocalPal.current; val src = remember { MutableInteractionSource() }
    val spoken = stringResource(R.string.chosen_desc, text)
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(src, null, role = Role.RadioButton, onClick = onClick).semantics { if (chosen) contentDescription = spoken }, verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(40.dp, 30.dp)) {
            val n = maxOf(1, marks); val u = 13.dp.toPx()
            for (k in 0 until n) {
                val x = 4.dp.toPx() + k * 8.dp.toPx()
                val b = Brush(if (marks > 0) listOf(PointF(x, 6.dp.toPx()), PointF(x + 1.dp.toPx(), 15.dp.toPx()), PointF(x - 1.dp.toPx(), 23.dp.toPx())) else listOf(PointF(x, 15.dp.toPx()), PointF(x + 12.dp.toPx(), 14.dp.toPx()), PointF(x + 22.dp.toPx(), 15.dp.toPx())), u, 5L + k, false, 1f)
                if (chosen || marks > 0) drawIntoCanvas { b.draw(it.nativeCanvas, if (chosen) pal.b else pal.faint, 1f, false, if (chosen) 255 else 120) }
            }
        }
        Column(Modifier.padding(start = 6.dp)) {
            T(text, 20.sp, weight = if (chosen) 700 else 500)
            if (note != null) T(note, 15.sp, color = pal.faint)
        }
    }
}

@Composable
fun Ask(title: String, text: String?, yes: String, onYes: () -> Unit, onNo: () -> Unit) {
    val pal = LocalPal.current; val src = remember { MutableInteractionSource() }
    Box(Modifier.fillMaxSize().background(Color(0x99000000)).clickable(src, null, onClick = onNo), Alignment.Center) {
        Column(Modifier.padding(28.dp).background(col(pal.paper)).clickable(src, null) {}.padding(26.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            T(title, 24.sp, weight = 700)
            if (text != null) T(text, 17.sp)
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Word(stringResource(R.string.cancel), onClick = onNo)
                Slab(yes, color = pal.b, onClick = onYes)
            }
        }
    }
}
