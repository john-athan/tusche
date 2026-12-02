package dev.kaleve.tusche.ui

import android.content.ContentValues
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.RectF
import android.os.Environment
import android.provider.MediaStore
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import dev.kaleve.tusche.R
import dev.kaleve.tusche.Store
import dev.kaleve.tusche.core.*
import dev.kaleve.tusche.paint.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Random
import kotlin.math.ceil
import kotlin.math.hypot

@Composable
fun Modifier.felt(): Modifier {
    val pal = LocalPal.current
    return drawWithCache {
        val tile = android.graphics.Bitmap.createBitmap(220, 220, android.graphics.Bitmap.Config.ARGB_8888); val c = Canvas(tile); val r = Random(6); val p = Paint(Paint.ANTI_ALIAS_FLAG)
        c.drawColor(pal.felt)
        repeat(900) { p.color = if (r.nextBoolean()) 0xFFFFFFFF.toInt() else 0xFF000000.toInt(); p.alpha = 5 + r.nextInt(9); p.strokeWidth = 1.2f; val x = r.nextFloat() * 220; val y = r.nextFloat() * 220; c.drawLine(x, y, x + r.nextFloat() * 12 - 6, y + r.nextFloat() * 12 - 6, p) }
        val sh = android.graphics.BitmapShader(tile, android.graphics.Shader.TileMode.REPEAT, android.graphics.Shader.TileMode.REPEAT); val paint = Paint().apply { shader = sh }
        onDrawBehind { drawIntoCanvas { it.nativeCanvas.drawRect(0f, 0f, size.width, size.height, paint) } }
    }
}

/** A stroke that is only planned: thin ink, with the steps counted on it. */
fun planned(c: Canvas, pts: IntArray, fr: Frame, side: Byte, pal: Palette, seed: Long) {
    if (pts.size > 1) Brush(pts.map(fr::at), fr.unit, seed, true, .82f).draw(c, pal.ink(side), 1f, false, 150)
    val p = Paint(Paint.ANTI_ALIAS_FLAG); val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; textSize = fr.unit * .30f; color = pal.ink(side); typeface = android.graphics.Typeface.create(android.graphics.Typeface.SERIF, android.graphics.Typeface.BOLD) }
    for (k in 1 until pts.size) { val x = fr.x(pts[k]); val y = fr.y(pts[k]); p.color = pal.paper; c.drawCircle(x, y, fr.unit * .19f, p); c.drawText(k.toString(), x, y + fr.unit * .105f, t) }
}

/** The seal a painter leaves in the corner. */
fun seal(c: Canvas, fr: Frame, pal: Palette) {
    val s = fr.unit * .50f; val r = fr.rect; val x = r.right - s - fr.unit * .10f; val y = r.bottom - s - fr.unit * .10f
    val p = Paint(Paint.ANTI_ALIAS_FLAG); p.color = 0xFFC23A22.toInt()
    c.drawRoundRect(x, y, x + s, y + s, s * .10f, s * .10f, p)
    p.style = Paint.Style.STROKE; p.strokeWidth = s * .035f; p.color = 0xFFF3EDE2.toInt(); c.drawRoundRect(x + s * .08f, y + s * .08f, x + s * .92f, y + s * .92f, s * .06f, s * .06f, p)
    p.style = Paint.Style.FILL; p.textAlign = Paint.Align.CENTER; p.textSize = s * .36f; p.typeface = android.graphics.Typeface.create(android.graphics.Typeface.SERIF, android.graphics.Typeface.BOLD)
    c.drawText("TU", x + s / 2, y + s * .45f, p); p.textSize = s * .27f; c.drawText("SCHE", x + s / 2, y + s * .78f, p)
}

@Composable
fun Result(g: Game, modifier: Modifier = Modifier) {
    val pal = LocalPal.current
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        T(if (g.winner == FREE) stringResource(R.string.over_draw) else stringResource(R.string.over_win, sideName(g.winner)), 34.sp, weight = 700, color = if (g.winner == INK_B) pal.b else if (g.winner == INK_A) pal.a else pal.text)
        T("${g.score.a} : ${g.score.b}", 26.sp, weight = 500, figures = "lnum")
    }
}

@Composable
fun SaveWord(g: Game) {
    val ctx = LocalContext.current; val scope = rememberCoroutineScope(); val pal = LocalPal.current
    val ok = stringResource(R.string.saved); val no = stringResource(R.string.save_failed)
    Word(stringResource(R.string.save_image)) { scope.launch {
        val done = withContext(Dispatchers.Default) { runCatching { saveImage(ctx, g, pal) }.isSuccess }
        android.widget.Toast.makeText(ctx, if (done) ok else no, android.widget.Toast.LENGTH_LONG).show()
    } }
}

private fun saveImage(ctx: Context, g: Game, pal: Palette) {
    val lat = Lattice(g.format.w, g.format.h); val w = 1800
    val h = (w * (lat.height + 2 * Frame.MARGIN + .6f) / (lat.width + 2 * Frame.MARGIN + .6f)).toInt()
    val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888); val c = Canvas(bmp)
    c.drawColor(pal.felt)
    val inner = render(g, w - 60, h - 60, pal); c.drawBitmap(inner, 30f, 30f, null)
    val v = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, "Tusche_${g.began}.png"); put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Tusche")
    }
    val uri = checkNotNull(ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v))
    // a failed write would leave an empty picture in the gallery of the phone
    try { checkNotNull(ctx.contentResolver.openOutputStream(uri)).use { check(bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)) } }
    catch (e: Exception) { ctx.contentResolver.delete(uri, null, null); throw e }
}

/** What is being shown while two strokes are painted. [t] counts in steps, [fade] brings in the new washes. */
private class Show(val before: Picture, val drawn: List<Drawn>, val round: Int, val blot: Int, val blotStep: Int) {
    var t by mutableFloatStateOf(0f); var fade by mutableFloatStateOf(0f); var after by mutableStateOf<Picture?>(null)
    val brushes = drawn.map { before.brush(round, it) }
}

@Composable
fun PlayScreen(store: Store, first: Game, exit: () -> Unit, again: (Game) -> Unit, rules: (Game) -> Unit) {
    val pal = LocalPal.current; val view = LocalView.current; val scope = rememberCoroutineScope()
    var game by remember { mutableStateOf(first) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    var picture by remember { mutableStateOf<Picture?>(null) }
    var show by remember { mutableStateOf<Show?>(null) }
    var plan by remember { mutableStateOf(IntArray(0)) }
    var held by remember { mutableStateOf<IntArray?>(null) }        // the first plan of a round for two
    var cover by remember { mutableStateOf(first.mode == Mode.TWO && !first.over) }
    var menu by remember { mutableStateOf(false) }; var ask by remember { mutableStateOf("") }; var waiting by remember { mutableStateOf(false) }

    // for two, the side that planned last in one round plans first in the next, so the phone changes hands once per round
    val firstSide = if (game.mode == Mode.BOT || game.rounds.size % 2 == 0) INK_A else INK_B
    val side = if (game.mode == Mode.BOT) INK_A else if (held == null) firstSide else Bot.other(firstSide)
    val over = game.over

    LaunchedEffect(size, pal, game) {
        if (size.width > 0 && show == null && (picture?.game !== game || picture?.pal !== pal || picture?.frame?.width != size.width.toFloat() || picture?.frame?.height != size.height.toFloat()))
            picture = withContext(Dispatchers.Default) { Picture(game, Frame(Lattice(game.format.w, game.format.h), size.width.toFloat(), size.height.toFloat()), pal).prepare() }
    }
    // the bot thinks while you do, and never sees your plan
    val bot = remember(game) { if (game.mode == Mode.BOT && !over) scope.async(Dispatchers.Default) { Bot(game.level, Random()).plan(game.sheet, INK_B) } else null }

    fun tick(k: Int) { if (store.touch) view.performHapticFeedback(k) }

    fun paint(a: IntArray, b: IntArray) {
        val before = picture ?: return
        val next = game.with(a, b); val d = next.drawn.last(); val blot = d.firstOrNull { it.blot >= 0 }
        val s = Show(before, d, game.rounds.size, blot?.blot ?: -1, blot?.points?.size ?: 0)
        plan = IntArray(0); held = null; show = s
        if (next.over) store.finish(next) else store.current = next
        scope.launch {
            val pic = async(Dispatchers.Default) { Picture(next, before.frame, before.pal).prepare() }
            val end = STROKE + .35f; var start = 0L; var last = 0
            if (d.isNotEmpty()) while (s.t < end) { withFrameNanos { n -> if (start == 0L) start = n; s.t = ((n - start) / 430e6f).coerceAtMost(end) }
                if (s.t.toInt() > last) { last = s.t.toInt(); tick(if (last == s.blotStep) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.CLOCK_TICK) } }
            s.after = pic.await(); start = 0L
            while (s.fade < 1f) withFrameNanos { n -> if (start == 0L) start = n; s.fade = ((n - start) / 800e6f).coerceAtMost(1f) }
            picture = s.after; game = next; show = null
            if (next.over) tick(HapticFeedbackConstants.CONFIRM) else cover = next.mode == Mode.TWO
        }
    }

    fun confirm() {
        val mine = if (plan.size > 1) plan else IntArray(0)
        if (game.mode == Mode.BOT) { waiting = true; scope.launch { val b = bot!!.await(); waiting = false; paint(mine, b) } }
        else if (held == null) { held = mine; plan = IntArray(0); cover = true }
        else { val h = held!!; if (firstSide == INK_A) paint(h, mine) else paint(mine, h) }
    }

    BackHandler { when { ask != "" -> ask = ""; menu -> menu = false; over -> exit(); else -> menu = true } }

    Box(Modifier.fillMaxSize().felt()) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 12.dp)) {
            val shown = show?.after?.game ?: game
            ScoreBar(shown) { menu = true }
            Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 4.dp).onSizeChanged { size = it }) {
                Board(picture, show, plan, side, enabled = !over && show == null && !cover && !waiting && !menu && ask == "", set = { if (it.size > plan.size) tick(HapticFeedbackConstants.CLOCK_TICK); plan = it })
            }
            if (over && show == null) {
                Result(game)
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(top = 6.dp, bottom = 10.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    SaveWord(game)
                    Slab(stringResource(R.string.again), color = pal.b) { again(game) }
                }
            } else Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp).height(124.dp)) {
                val can = game.sheet.canDraw(side); val left = STROKE - (plan.size - 1)
                if (show == null && !cover) {
                    Column(Modifier.fillMaxWidth().height(50.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        for ((sd, n) in game.captured.lastOrNull().orEmpty().groupingBy { it.side }.eachCount().toSortedMap())
                            T(if (n == 1) stringResource(R.string.took_one, sideName(sd)) else stringResource(R.string.took_many, sideName(sd), n), 14.sp, align = TextAlign.Center, color = pal.ink(sd))
                    T(if (waiting) stringResource(R.string.hint_wait) else if (!can) stringResource(R.string.hint_stuck) else if (plan.size < 2) stringResource(R.string.hint_start) else if (left == 0) stringResource(R.string.hint_full) else if (left == 1) stringResource(R.string.hint_one) else stringResource(R.string.hint_more, left),
                        18.sp, Modifier.fillMaxWidth(), align = TextAlign.Center, color = pal.text)
                    }
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        if (plan.size > 1) Word(stringResource(R.string.undo), enabled = !waiting) { plan = IntArray(0) } else Spacer(Modifier.width(1.dp))
                        if (plan.size > 1) Slab(stringResource(if (game.mode == Mode.TWO && held == null) R.string.done_first else R.string.done), color = pal.ink(side), enabled = !waiting) { confirm() }
                        else Word(stringResource(R.string.pass), color = pal.faint, enabled = !waiting) { if (can) ask = "pass" else confirm() }
                    }
                }
            }
        }
        if (cover && show == null && !over) Cover(side, held != null) { cover = false }
        if (menu) Menu(over, { menu = false }, { menu = false; rules(game) }, { menu = false; ask = "resign" }, exit)
        if (ask == "pass") Ask(stringResource(R.string.pass_title), stringResource(R.string.pass_text), stringResource(R.string.pass), { ask = ""; confirm() }) { ask = "" }
        if (ask == "resign") Ask(stringResource(R.string.resign_title), stringResource(R.string.resign_text), stringResource(R.string.menu_resign), { store.current = null; exit() }) { ask = "" }
    }
}

@Composable
private fun ScoreBar(g: Game, menu: () -> Unit) {
    val pal = LocalPal.current; val src = remember { MutableInteractionSource() }; val label = stringResource(R.string.menu)
    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { T(sideName(INK_A), 15.sp, color = pal.faint); T("${g.score.a}", 32.sp, weight = 700, color = pal.a, lines = 1f, figures = "lnum") }
            T(stringResource(R.string.open, g.score.open), 16.sp, color = pal.faint, figures = "lnum")
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) { T(sideName(INK_B), 15.sp, color = pal.faint); T("${g.score.b}", 32.sp, weight = 700, color = pal.b, lines = 1f, figures = "lnum") }
            Canvas(Modifier.padding(start = 14.dp).size(48.dp).clickable(src, null, role = Role.Button, onClick = menu).semantics { contentDescription = label }) {
                val u = 13.dp.toPx()
                for (k in 0..2) { val y = (15 + 9 * k).dp.toPx(); drawIntoCanvas { Brush(listOf(PointF(12.dp.toPx(), y), PointF(24.dp.toPx(), y - 1.dp.toPx()), PointF((36 - 4 * (k % 2)).dp.toPx(), y)), u, 8L + k, false, .85f).draw(it.nativeCanvas, pal.text, 1f, false) } }
            }
        }
        Canvas(Modifier.fillMaxWidth().height(16.dp).padding(top = 4.dp)) {
            val all = (g.score.a + g.score.b + g.score.open).toFloat(); val u = 22.dp.toPx(); val m = this.size.height / 2
            drawLine(col(pal.line), Offset(0f, m), Offset(this.size.width, m), 1.dp.toPx())
            fun bar(from: Float, to: Float, c: Int, sd: Long) = drawIntoCanvas { Brush((0..4).map { k -> PointF(from + (to - from) * k / 4, m) }, u, sd, true, .8f).draw(it.nativeCanvas, c, 1f, false) }
            bar(4f, 4f + (this.size.width - 8f) * g.score.a / all, pal.a, 2); bar(this.size.width - 4f, this.size.width - 4f - (this.size.width - 8f) * g.score.b / all, pal.b, 3)
        }
    }
}

@Composable
private fun Board(picture: Picture?, show: Show?, plan: IntArray, side: Byte, enabled: Boolean, set: (IntArray) -> Unit) {
    val pal = LocalPal.current
    val live by rememberUpdatedState(plan); val put by rememberUpdatedState(set)
    val label = picture?.let { stringResource(R.string.board, it.game.score.a, it.game.score.b) } ?: ""
    Canvas(Modifier.fillMaxSize().semantics { contentDescription = label }.pointerInput(picture, side, enabled) {
        val pic = picture ?: return@pointerInput
        if (!enabled) return@pointerInput
        val s = pic.game.sheet; val fr = pic.frame; val lat = s.lat
        fun near(o: Offset, r: Float): Int { var b = -1; var bd = r * fr.unit; for (i in 0 until lat.size) { val d = hypot(fr.x(i) - o.x, fr.y(i) - o.y); if (d < bd) { bd = d; b = i } }; return b }
        fun touch(o: Offset, down: Boolean) {
            val i = near(o, if (down) .62f else .46f); if (i < 0) return
            val p = live
            val at = p.indexOf(i)
            if (at >= 0) { if (down && at in 1 until p.size - 1) put(p.copyOf(at + 1)) else if (!down && at == p.size - 2) put(p.copyOf(at + 1)); return }
            if (s.own[i] == side) { if (down || p.size <= 1) put(intArrayOf(i)); return }
            if (s.own[i] != FREE) return
            if (p.isNotEmpty() && lat.near[p.last()].contains(i)) { if (p.size <= STROKE) put(p + i); return }
            if (down) lat.near[i].filter { s.own[it] == side }.minByOrNull { hypot(fr.x(it) - o.x, fr.y(it) - o.y) }?.let { put(intArrayOf(it, i)) }
        }
        awaitEachGesture {
            val d = awaitFirstDown(); d.consume(); touch(d.position, true); var from = d.position
            while (true) {
                val e = awaitPointerEvent(); val c = e.changes.firstOrNull { it.id == d.id } ?: break
                if (!c.pressed) break
                val to = c.position; val n = ceil((to - from).getDistance() / (fr.unit * .18f)).toInt().coerceIn(1, 60)
                for (k in 1..n) touch(from + (to - from) * (k / n.toFloat()), false)
                from = to; c.consume()
            }
        }
    }) {
        val pic = picture ?: return@Canvas
        drawIntoCanvas { cv ->
            val c = cv.nativeCanvas; val fr = pic.frame
            val sh = show
            if (sh == null) {
                pic.draw(c)
                if (pic.game.over) seal(c, fr, pal)
                else if (enabled) {
                    val s = pic.game.sheet; val p = Paint(Paint.ANTI_ALIAS_FLAG)
                    // where the stroke may go next
                    val next = if (plan.isEmpty()) emptyList() else if (plan.size > STROKE) emptyList() else s.lat.near[plan.last()].filter { s.own[it] == FREE && it !in plan }
                    p.style = Paint.Style.STROKE; p.strokeWidth = fr.unit * .035f; p.color = pal.ink(side); p.alpha = 150
                    for (i in next) c.drawCircle(fr.x(i), fr.y(i), fr.unit * .15f, p)
                    if (plan.isEmpty()) { p.alpha = 85; for (i in 0 until s.lat.size) if (s.own[i] == FREE && s.lat.near[i].any { s.own[it] == side }) c.drawCircle(fr.x(i), fr.y(i), fr.unit * .12f, p) }
                    else { p.alpha = 255; c.drawCircle(fr.x(plan[0]), fr.y(plan[0]), fr.unit * .33f, p) }
                    planned(c, plan, fr, side, pal, 77)
                }
            } else {
                val after = sh.after
                if (after == null) {
                    sh.before.draw(c)
                    sh.drawn.forEachIndexed { k, d ->
                        val segs = d.points.size - 1
                        if (segs > 0) sh.brushes[k].draw(c, pal.ink(d.side), (sh.t / segs).coerceAtMost(1f), false)
                    }
                    if (sh.blot >= 0) { val g = ((sh.t - sh.blotStep + .35f) / .35f).coerceIn(0f, 1f); if (g > 0f) Marks.blot(c, fr.x(sh.blot), fr.y(sh.blot), fr.unit, pal, pic.game.seed + sh.blot, g) }
                    sh.drawn.forEachIndexed { k, d ->
                        val segs = d.points.size - 1; val stop = segs + .9f
                        if (segs > 0 && sh.t < stop) { val q = sh.brushes[k].tip((sh.t / segs).coerceAtMost(1f)); val lift = ((sh.t - segs) / .9f).coerceIn(0f, 1f) * fr.unit * 1.2f
                            Tool.draw(c, q.x + lift * .3f, q.y - lift, fr.unit, pal.ink(d.side), pal, if (d.side == INK_A) 24f else -24f) }
                    }
                } else { c.drawBitmap(after.ground, 0f, 0f, null); if (sh.fade < 1f) sh.before.drawWash(c, 1f - sh.fade); after.drawWash(c, sh.fade); c.drawBitmap(after.inkLayer, 0f, 0f, null) }
            }
        }
    }
}

@Composable
private fun Cover(side: Byte, second: Boolean, ready: () -> Unit) {
    val pal = LocalPal.current; val src = remember { MutableInteractionSource() }
    Box(Modifier.fillMaxSize().paperGround().clickable(src, null) {}) {
        Canvas(Modifier.fillMaxSize()) {
            val u = size.width * .52f; val y = size.height * .34f
            drawIntoCanvas { Brush(listOf(PointF(-u * .2f, y + u * .22f), PointF(size.width * .28f, y - u * .02f), PointF(size.width * .62f, y + u * .04f), PointF(size.width * .94f, y - u * .20f)), u, 15L + side, false, 1.05f, .28f, 47).draw(it.nativeCanvas, pal.ink(side)) }
        }
        Column(Modifier.align(Alignment.BottomStart).safeDrawingPadding().padding(start = 32.dp, end = 32.dp, bottom = 60.dp)) {
            T(stringResource(R.string.cover_title, sideName(side)), 46.sp, weight = 500, lines = 1.1f)
            T(if (second) stringResource(R.string.cover_pass) else stringResource(R.string.cover_next, sideName(Bot.other(side))), 20.sp, Modifier.padding(top = 10.dp, bottom = 28.dp))
            Slab(stringResource(R.string.cover_ready), Modifier.fillMaxWidth(), color = pal.ink(side), onClick = ready)
        }
    }
}

@Composable
private fun Menu(over: Boolean, close: () -> Unit, rules: () -> Unit, resign: () -> Unit, title: () -> Unit) {
    val pal = LocalPal.current; val src = remember { MutableInteractionSource() }
    Box(Modifier.fillMaxSize().background(Color(0x99000000)).clickable(src, null, onClick = close)) {
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(col(pal.paper)).clickable(src, null) {}.navigationBarsPadding().padding(horizontal = 32.dp, vertical = 22.dp)) {
            Word(stringResource(R.string.menu_resume), size = 24.sp, weight = 700, onClick = close)
            Word(stringResource(R.string.title_rules), size = 24.sp, onClick = rules)
            if (!over) Word(stringResource(R.string.menu_resign), size = 24.sp, onClick = resign)
            Word(stringResource(R.string.menu_title), size = 24.sp, onClick = title)
        }
    }
}
