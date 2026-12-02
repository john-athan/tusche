package dev.kaleve.tusche.ui

import android.graphics.PointF
import android.graphics.RectF
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kaleve.tusche.R
import dev.kaleve.tusche.paint.Brush
import dev.kaleve.tusche.paint.Paper
import kotlin.math.cos
import kotlin.math.sin

/** The whole screen as one sheet of paper. */
@Composable
fun Modifier.paperGround(): Modifier {
    val pal = LocalPal.current
    return drawWithCache {
        val b = android.graphics.Bitmap.createBitmap(size.width.toInt().coerceAtLeast(1), size.height.toInt().coerceAtLeast(1), android.graphics.Bitmap.Config.ARGB_8888)
        val u = 44.dp.toPx()
        Paper.sheet(android.graphics.Canvas(b), RectF(-u, -u, size.width + u, size.height + u), u, pal, 12)
        val img = b.asImageBitmap()
        onDrawBehind { drawImage(img) }
    }
}

private fun arc(cx: Float, cy: Float, r: Float, from: Float, to: Float, n: Int = 9) =
    (0..n).map { k -> val a = Math.toRadians((from + (to - from) * k / n).toDouble()).toFloat(); PointF(cx + r * cos(a), cy + r * sin(a)) }

@Composable
fun TitleScreen(hasGame: Boolean, go: (String) -> Unit) {
    val pal = LocalPal.current
    val drawn = rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    val t = remember { Animatable(if (drawn.value) 2f else 0f) }
    LaunchedEffect(Unit) { t.animateTo(2f, tween(2600, easing = FastOutSlowInEasing)); drawn.value = true }
    Box(Modifier.fillMaxSize().paperGround()) {
        Canvas(Modifier.fillMaxSize()) {
            // the circle both sides paint together; it runs off the sheet on the right
            val r = size.width * .47f; val cx = size.width * .60f; val cy = size.height * .29f; val u = size.width * .30f
            val one = Brush(arc(cx, cy, r, 160f, 338f), u, 4, false, 1.02f, .30f, 47); val two = Brush(arc(cx, cy, r, -14f, 152f), u, 21, false, .92f, .30f, 47)
            drawIntoCanvas {
                if (t.value > .02f) one.draw(it.nativeCanvas, pal.a, (t.value).coerceAtMost(1f), t.value >= 2f)
                if (t.value > .04f) two.draw(it.nativeCanvas, pal.b, (t.value * .9f).coerceAtMost(1f), t.value >= 2f)
            }
        }
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(start = 32.dp, end = 24.dp, bottom = 20.dp)) {
            androidx.compose.foundation.layout.Spacer(Modifier.weight(.37f))
            T(stringResource(R.string.app_name), 68.sp, Modifier.padding(start = 84.dp), weight = 500, lines = 1f)
            androidx.compose.foundation.layout.Spacer(Modifier.weight(.73f))
            if (hasGame) Word(stringResource(R.string.title_continue), size = 27.sp, weight = 700, color = pal.b) { go("continue") }
            Word(stringResource(R.string.title_bot), size = 27.sp) { go("bot") }
            Word(stringResource(R.string.title_two), size = 27.sp) { go("two") }
            androidx.compose.foundation.layout.Spacer(Modifier.weight(.07f))
            Word(stringResource(R.string.title_gallery), color = pal.faint) { go("gallery") }
            Word(stringResource(R.string.title_rules), color = pal.faint) { go("rules") }
            Word(stringResource(R.string.title_settings), color = pal.faint) { go("settings") }
        }
    }
}
