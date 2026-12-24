package dev.kaleve.tusche.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.kaleve.tusche.R
import dev.kaleve.tusche.Store
import dev.kaleve.tusche.core.*
import dev.kaleve.tusche.paint.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date
import androidx.compose.ui.platform.LocalLocale

val levelName = intArrayOf(R.string.level_1, R.string.level_2, R.string.level_3, R.string.level_4)
private val levelNote = intArrayOf(R.string.level_1_note, R.string.level_2_note, R.string.level_3_note, R.string.level_4_note)
val formatName = intArrayOf(R.string.format_card, R.string.format_sheet, R.string.format_scroll)
private val formatRounds = intArrayOf(9, 14, 19)

@Composable
fun Page(title: String, back: () -> Unit, scroll: Boolean = true, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().paperGround().safeDrawingPadding().padding(horizontal = 28.dp)) {
        Word(stringResource(R.string.back), color = LocalPal.current.faint, onClick = back)
        T(title, 40.sp, Modifier.padding(bottom = 18.dp), weight = 500, lines = 1.1f)
        Column(if (scroll) Modifier.weight(1f).verticalScroll(rememberScrollState()) else Modifier.weight(1f)) { content(); if (scroll) Spacer(Modifier.height(32.dp)) }
    }
}

@Composable
fun SetupScreen(mode: Mode, replaces: Boolean, back: () -> Unit, begin: (Format, Level) -> Unit) {
    val pal = LocalPal.current
    var f by remember { mutableStateOf(Format.SHEET) }; var l by remember { mutableStateOf(Level.JOURNEYMAN) }
    Page(stringResource(if (mode == Mode.BOT) R.string.title_bot else R.string.title_two), back) {
        Head(stringResource(R.string.setup_format))
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), Arrangement.spacedBy(8.dp), Alignment.Bottom) {
            for (x in Format.entries) {
                val src = remember { MutableInteractionSource() }; val on = x == f
                Column(Modifier.weight(1f).clickable(src, null, role = Role.RadioButton) { f = x }.semantics { selected = on }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.fillMaxWidth().height(148.dp).drawWithCache {
                        val lat = Lattice(x.w, x.h); val u = 148.dp.toPx() / (14 * .866f + 2.2f)
                        val w = u * (lat.width + 1.4f); val h = u * (lat.height + 1.4f); val r = RectF((size.width - w) / 2, size.height - h - u * .4f, (size.width + w) / 2, size.height - u * .4f)
                        val s = Sheet.start(x, 5)
                        onDrawBehind { drawIntoCanvas { cv -> val c = cv.nativeCanvas
                            Paper.sheet(c, r, u, pal, 3L + x.ordinal)
                            val p = Paint(Paint.ANTI_ALIAS_FLAG)
                            for (i in 0 until lat.size) { val px = r.left + (lat.x(i) + .7f) * u; val py = r.top + (lat.y(i) + .7f) * u
                                when (s.own[i]) { INK_A, INK_B -> Marks.drop(c, px, py, u * 1.15f, pal.ink(s.own[i]), i.toLong()); STONE -> Marks.stone(c, px, py, u, pal, i.toLong()); else -> { p.color = pal.dot; c.drawCircle(px, py, u * .07f, p) } }
                                if (s.value[i] > 1) Marks.ring(c, px, py, u, pal, false) }
                        } }
                    })
                    T(stringResource(formatName[x.ordinal]), 18.sp, Modifier.padding(top = 4.dp), weight = if (on) 700 else 400, color = if (on) pal.b else pal.text)
                    T(stringResource(R.string.format_rounds, formatRounds[x.ordinal]), 14.sp, color = pal.faint)
                }
            }
        }
        Spacer(Modifier.height(26.dp))
        if (mode == Mode.BOT) {
            Head(stringResource(R.string.setup_level))
            for (x in Level.entries) Choice(stringResource(levelName[x.ordinal]), stringResource(levelNote[x.ordinal]), x == l, x.ordinal + 1) { l = x }
        } else T(stringResource(R.string.setup_two_note), 18.sp)
        Spacer(Modifier.height(18.dp))
        if (replaces) T(stringResource(R.string.setup_replaces), 15.sp, Modifier.padding(bottom = 8.dp), color = pal.faint)
        Slab(stringResource(R.string.begin), Modifier.fillMaxWidth()) { begin(f, l) }
    }
}

/** A painted example for the rules: a small sheet, strokes given by points, and what came of them. */
@Composable
private fun Example(a: List<IntArray>, b: List<IntArray>, blots: List<Int> = emptyList(), stones: List<Int> = emptyList(), jade: List<Int> = emptyList(), stopped: Set<Int> = emptySet(), plan: Set<Int> = emptySet(), joined: Set<Int> = emptySet(), wash: Boolean = false, capture: Boolean = false) {
    val pal = LocalPal.current
    Box(Modifier.fillMaxWidth().aspectRatio(1.62f).drawWithCache {
        val lat = Lattice(7, 5); val fr = Frame(lat, size.width, size.height)
        val bmp = Bitmap.createBitmap(size.width.toInt(), size.height.toInt(), Bitmap.Config.ARGB_8888); val c = Canvas(bmp); val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val own = ByteArray(lat.size); a.flatMap { it.toList() }.forEach { own[it] = INK_A }; b.flatMap { it.toList() }.forEach { own[it] = INK_B }; blots.forEach { own[it] = BLOT }; stones.forEach { own[it] = STONE }
        val sheet = Sheet(lat, own, ByteArray(lat.size) { 1 }); if (capture) sheet.settle()
        Paper.sheet(c, fr.rect, fr.unit, pal, a.size * 7L + b.size)
        p.color = pal.dot; for (i in 0 until lat.size) if (own[i] != STONE) c.drawCircle(fr.x(i), fr.y(i), fr.unit * .042f, p)
        if (wash) { val w = Wash.bitmap(lat, sheet.areas(), own, { 1f }, pal, 22, Frame.MARGIN); c.drawBitmap(w, null, fr.rect, Paint(Paint.FILTER_BITMAP_FLAG)) }
        stones.forEach { Marks.stone(c, fr.x(it), fr.y(it), fr.unit, pal, it.toLong()) }
        (a.map { it to INK_A } + b.map { it to INK_B }).forEachIndexed { k, (pts, was) ->
            val side = own[pts.last()].let { if (it == INK_A || it == INK_B) it else was } // a captured stroke has changed hands
            if (k !in joined) Marks.drop(c, fr.x(pts[0]), fr.y(pts[0]), fr.unit, pal.ink(side), k.toLong())
            if (pts.size > 1) {
                if (k in plan) planned(c, pts, fr, side, pal, k.toLong()) else Brush(pts.map(fr::at), fr.unit, 11L + k, k in stopped).draw(c, pal.ink(side))
            }
        }
        blots.forEach { Marks.blot(c, fr.x(it), fr.y(it), fr.unit, pal, it.toLong()) }
        jade.forEach { Marks.ring(c, fr.x(it), fr.y(it), fr.unit, pal, true) }
        val img = bmp.asImageBitmap(); onDrawBehind { drawImage(img) }
    })
}

@Composable
fun RulesScreen(back: () -> Unit, backText: String? = null) = Page(stringResource(R.string.title_rules), back) {
    @Composable fun step(h: Int, t: Int, pic: @Composable () -> Unit) { Head(stringResource(h)); T(stringResource(t), 18.sp, Modifier.padding(bottom = 10.dp)); pic(); Spacer(Modifier.height(30.dp)) }
    step(R.string.rules_h1, R.string.rules_1) { Example(listOf(intArrayOf(15, 16, 10, 11, 18)), emptyList(), plan = setOf(0)) }
    step(R.string.rules_h2, R.string.rules_2) { Example(listOf(intArrayOf(14, 15, 16, 17, 18)), listOf(intArrayOf(33, 26, 25)), stopped = setOf(1)) }
    step(R.string.rules_h3, R.string.rules_3) { Example(listOf(intArrayOf(14, 15, 16)), listOf(intArrayOf(20, 19, 18)), blots = listOf(17), stopped = setOf(0, 1)) }
    step(R.string.rules_h4, R.string.rules_4) { Example(listOf(intArrayOf(31, 24), intArrayOf(2, 9)), listOf(intArrayOf(34, 26, 19, 12, 5)), stones = listOf(17), wash = true) }
    step(R.string.rules_h_capture, R.string.rules_capture) { Example(listOf(intArrayOf(9, 10, 11, 19, 25), intArrayOf(25, 32, 31, 23, 16)), listOf(intArrayOf(17, 18)), joined = setOf(1), wash = true, capture = true) }
    step(R.string.rules_h5, R.string.rules_5) { Example(listOf(intArrayOf(29, 22, 16, 9, 2)), listOf(intArrayOf(20, 19, 18)), jade = listOf(8, 16), wash = true) }
    T(stringResource(R.string.rules_6), 18.sp)
    if (backText != null) { Spacer(Modifier.height(20.dp)); Slab(backText, Modifier.fillMaxWidth(), onClick = back) }
}

@Composable
fun thumb(code: String, width: Int, height: Int): Bitmap? {
    val pal = LocalPal.current
    val v by produceState<Bitmap?>(null, code, pal, width, height) { if (width > 0) value = withContext(Dispatchers.Default) { Game.decode(code)?.let { render(it, width, height, pal) } } }
    return v
}

fun render(g: Game, width: Int, height: Int, pal: Palette): Bitmap {
    val fr = Frame(Lattice(g.format.w, g.format.h), width.toFloat(), height.toFloat())
    return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { val c = Canvas(it); Picture(g, fr, pal).draw(c); seal(c, fr, pal) }
}

@Composable
fun GalleryScreen(store: Store, back: () -> Unit) {
    val pal = LocalPal.current
    var all by remember { mutableStateOf(store.gallery) }; var open by remember { mutableStateOf<String?>(null) }; var ask by remember { mutableStateOf(false) }
    val one = open
    if (one != null) {
        val g = remember(one) { Game.decode(one)!! }
        androidx.activity.compose.BackHandler { if (ask) ask = false else open = null }
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().felt().safeDrawingPadding().padding(horizontal = 20.dp)) {
                Word(stringResource(R.string.back), Modifier.padding(start = 8.dp), color = pal.faint) { open = null }
                androidx.compose.foundation.layout.BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                    thumb(one, constraints.maxWidth, constraints.maxHeight)?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize()) }
                }
                Result(g, Modifier.padding(top = 8.dp))
                T(caption(g), 16.sp, Modifier.fillMaxWidth(), color = pal.faint, align = TextAlign.Center)
                Row(Modifier.fillMaxWidth().padding(8.dp), Arrangement.SpaceBetween) {
                    Word(stringResource(R.string.delete)) { ask = true }
                    SaveWord(g)
                }
            }
            if (ask) Ask(stringResource(R.string.delete_title), null, stringResource(R.string.delete), { store.remove(one); all = store.gallery; ask = false; open = null }) { ask = false }
        }
        return
    }
    Page(stringResource(R.string.title_gallery), back, scroll = false) {
        if (all.isEmpty()) T(stringResource(R.string.gallery_empty), 19.sp, color = pal.faint)
        LazyVerticalGrid(GridCells.Fixed(2), horizontalArrangement = Arrangement.spacedBy(18.dp), verticalArrangement = Arrangement.spacedBy(22.dp)) {
            items(all, key = { it }) { s ->
                val g = remember(s) { Game.decode(s) } ?: return@items
                Column(Modifier.clickable(remember { MutableInteractionSource() }, null) { open = s }) {
                    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(.72f)) {
                        thumb(s, constraints.maxWidth, constraints.maxHeight)?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize()) }
                    }
                    T("${g.score.a} : ${g.score.b}", 19.sp, Modifier.padding(top = 4.dp).fillMaxWidth(), weight = 700, align = TextAlign.Center, figures = "lnum")
                    T(caption(g), 14.sp, Modifier.fillMaxWidth(), color = pal.faint, align = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
fun caption(g: Game): String {
    val d = DateFormat.getDateInstance(DateFormat.MEDIUM, LocalLocale.current.platformLocale).format(Date(g.began))
    return d + ", " + if (g.mode == Mode.BOT) stringResource(R.string.gallery_bot, stringResource(levelName[g.level.ordinal])) else stringResource(R.string.gallery_two)
}

@Composable
fun SettingsScreen(store: Store, look: Int, setLook: (Int) -> Unit, licenses: () -> Unit, back: () -> Unit) = Page(stringResource(R.string.title_settings), back) {
    val pal = LocalPal.current
    var touch by remember { mutableStateOf(store.touch) }
    Head(stringResource(R.string.settings_look))
    intArrayOf(R.string.look_system, R.string.look_day, R.string.look_night).forEachIndexed { i, s -> Choice(stringResource(s), null, look == i) { setLook(i) } }
    Spacer(Modifier.height(22.dp))
    Head(stringResource(R.string.settings_touch))
    Choice(stringResource(R.string.on), null, touch) { touch = true; store.touch = true }
    Choice(stringResource(R.string.off), null, !touch) { touch = false; store.touch = false }
    Spacer(Modifier.height(22.dp))
    Head(stringResource(R.string.settings_record))
    for (l in Level.entries) { val r = store.record(l)
        T(stringResource(levelName[l.ordinal]), 19.sp, Modifier.padding(top = 8.dp), weight = 500)
        T(if (r.sum() == 0) stringResource(R.string.record_none) else stringResource(R.string.record_line, r[0], r[1], r[2]), 16.sp, color = pal.faint) }
    Spacer(Modifier.height(26.dp))
    Word(stringResource(R.string.settings_licenses), color = pal.faint, onClick = licenses)
}

/** The Apache and OFL notices have to travel with the app, and an app without network cannot link to them. */
@Composable
fun LicensesScreen(back: () -> Unit) = Page(stringResource(R.string.licenses_title), back) {
    val res = LocalResources.current; val pal = LocalPal.current
    val text = remember { listOf(R.raw.licenses, R.raw.ofl_alegreya).joinToString("\n\n") { id -> res.openRawResource(id).bufferedReader().use { it.readText() } } }
    BasicText(text, Modifier.fillMaxWidth(), TextStyle(fontFamily = FontFamily.Monospace, fontSize = 10.sp, lineHeight = 15.sp, color = androidx.compose.ui.graphics.Color(pal.faint)))
}
