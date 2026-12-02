package dev.kaleve.tusche.core

import java.util.Random

/** What lies on a point. [BLOT] and [STONE] block both sides and count as the edge of the paper. */
const val FREE: Byte = 0
const val INK_A: Byte = 1
const val INK_B: Byte = 2
const val BLOT: Byte = 3
const val STONE: Byte = 4

private const val TIE: Byte = 9

const val STROKE = 4        // points per stroke
const val JADE_VALUE = 4

/**
 * The paper: a triangular lattice in offset rows. Six neighbours per point, so a closed line is always a wall and
 * nothing slips through diagonally.
 *
 * The number of rows is odd, which makes a flip top to bottom an exact symmetry of the lattice. Start points, stones
 * and jade rings are all placed under that flip with the colours exchanged, so neither colour is favoured.
 */
class Lattice(val w: Int, val h: Int) {
    init { require(h % 2 == 1) }
    val size = w * h
    val near: Array<IntArray> = Array(size) { i ->
        val x = i % w; val y = i / w; val o = y and 1
        val dx = intArrayOf(1, o, o - 1, -1, o - 1, o); val dy = intArrayOf(0, 1, 1, 0, -1, -1)
        (0 until 6).mapNotNull { k ->
            val a = x + dx[k]; val b = y + dy[k]
            if (a in 0 until w && b in 0 until h) b * w + a else null
        }.toIntArray()
    }
    fun flip(i: Int) = (h - 1 - i / w) * w + i % w
    fun x(i: Int) = i % w + 0.5f * ((i / w) and 1)
    fun y(i: Int) = (i / w) * ROW
    val width get() = w - 0.5f
    val height get() = (h - 1) * ROW
    companion object { const val ROW = 0.8660254f }
}

enum class Format(val w: Int, val h: Int, val stones: Int, val jade: Int) {
    CARD(6, 9, 1, 1), SHEET(7, 13, 2, 2), SCROLL(9, 15, 3, 3)
}

/** How one stroke ended up on the paper. [points] starts with the origin, which was already inked. */
class Drawn(val side: Byte, val points: IntArray, val stopped: Boolean, val blot: Int)

/** A point that changed hands in one round's capture: ink of the other side flipped to [side], or a free point [side] won. */
class Taken(val point: Int, val side: Byte)

class Score(val a: Int, val b: Int, val open: Int)

class Sheet private constructor(val lat: Lattice, val own: ByteArray, val value: ByteArray, var round: Int) {
    constructor(lat: Lattice, own: ByteArray, value: ByteArray) : this(lat, own, value, 0)
    /** Free points that an enclosure has won, see [settle]. They stay free, so either side may still draw on them. */
    val won = ByteArray(lat.size)
    /** What the last [settle] took, in point order. Empty almost always, so a bot's copies pay nothing for it. */
    var taken: List<Taken> = emptyList(); private set
    fun copy() = Sheet(lat, own.copyOf(), value, round).also { won.copyInto(it.won) }

    /** Whether [plan] is something a player could have drawn: it starts at the side's own ink and walks from point to point. */
    fun legal(plan: IntArray, side: Byte): Boolean {
        if (plan.size < 2) return true
        if (plan.size > STROKE + 1 || plan.any { it !in 0 until lat.size } || own[plan[0]] != side) return false
        return (1 until plan.size).all { lat.near[plan[it - 1]].contains(plan[it]) }
    }

    /** Plays both plans at once. A plan is the origin followed by up to [STROKE] points. */
    fun play(a: IntArray, b: IntArray): List<Drawn> {
        round++
        var ea = 1; var eb = 1; var la = a.size > 1; var lb = b.size > 1; var sa = false; var sb = false; var blot = -1
        for (k in 1..STROKE) {
            var p = if (la && k < a.size) a[k] else -1
            var q = if (lb && k < b.size) b[k] else -1
            if (p >= 0 && own[p] != FREE) { la = false; sa = true; p = -1 }
            if (q >= 0 && own[q] != FREE) { lb = false; sb = true; q = -1 }
            if (p >= 0 && p == q) { own[p] = BLOT; blot = p; la = false; lb = false; sa = true; sb = true; continue }
            if (p >= 0) { own[p] = INK_A; ea = k + 1 }
            if (q >= 0) { own[q] = INK_B; eb = k + 1 }
        }
        settle()
        return buildList {
            if (a.size > 1) add(Drawn(INK_A, a.copyOf(ea), sa, blot))
            if (b.size > 1) add(Drawn(INK_B, b.copyOf(eb), sb, blot))
        }
    }

    /**
     * What a side encloses is its own, the other side's ink inside included, unless the other side has enclosed it
     * first. An enclosure of a side is a connected set of free points and the other side's ink that never reaches the
     * rim of the paper (a point with fewer than six neighbours): the side's own ink is the wall, stones and blots are
     * walls for everyone. It claims itself and the wall points touching it, and of two claims on one point the smaller
     * enclosure wins, so the innermost circle decides. Equal claims of both sides cancel. Both sides are read from the
     * same snapshot: captured ink changes hands for good, captured free points are remembered in [won].
     *
     * Free enclosures take part too, although they capture nothing, because a ring of the other side inside an
     * enclosure has to beat it on its own interior.
     */
    internal fun settle() {
        val n = lat.size; val best = IntArray(n) { Int.MAX_VALUE }; val owner = ByteArray(n)
        val seen = BooleanArray(n); val q = IntArray(n)
        for (side in INK_A..INK_B) {
            val me = side.toByte(); val foe = if (me == INK_A) INK_B else INK_A
            seen.fill(false)
            for (i in 0 until n) if (!seen[i] && (own[i] == FREE || own[i] == foe)) {
                var t = 0; var m = 1; var rim = false
                q[0] = i; seen[i] = true
                while (t < m) { val x = q[t++]
                    if (lat.near[x].size < 6) rim = true
                    for (v in lat.near[x]) if (!seen[v] && (own[v] == FREE || own[v] == foe)) { seen[v] = true; q[m++] = v } }
                if (rim) continue
                for (k in 0 until m) {
                    claim(q[k], m, me, best, owner)
                    for (v in lat.near[q[k]]) if (own[v] == me) claim(v, m, me, best, owner)
                }
            }
        }
        // a free point counts as taken only in the round its winner changes, not each round it stays won
        var got: ArrayList<Taken>? = null
        for (i in 0 until n) { val o = owner[i]; val old = won[i]; val mine = o == INK_A || o == INK_B
            var took = false; won[i] = FREE
            if (mine) {
                if (own[i] == FREE) { won[i] = o; took = o != old }
                else if ((own[i] == INK_A || own[i] == INK_B) && own[i] != o) { own[i] = o; took = true } }
            if (took) (got ?: ArrayList<Taken>().also { got = it }).add(Taken(i, o)) }
        taken = got ?: emptyList()
    }

    private fun claim(p: Int, weight: Int, side: Byte, best: IntArray, owner: ByteArray) {
        if (weight < best[p]) { best[p] = weight; owner[p] = side }
        else if (weight == best[p] && owner[p] != side) owner[p] = TIE
    }

    /** Per free point: the side whose ink alone surrounds its area, 0 when both or neither touch it, or the side whose enclosure won it. */
    fun areas(): ByteArray {
        val out = ByteArray(lat.size); val seen = BooleanArray(lat.size); val st = IntArray(lat.size)
        for (i in 0 until lat.size) if (own[i] == FREE && !seen[i]) {
            var n = 0; var t = 0; var m = 0
            st[n++] = i; seen[i] = true
            while (t < n) for (v in lat.near[st[t++]]) when (own[v]) {
                FREE -> if (!seen[v]) { seen[v] = true; st[n++] = v }
                INK_A -> m = m or 1
                INK_B -> m = m or 2
            }
            if (m == 1 || m == 2) for (k in 0 until n) out[st[k]] = m.toByte()
        }
        for (i in 0 until lat.size) if (won[i] != FREE && own[i] == FREE) out[i] = won[i]
        return out
    }

    fun score(areas: ByteArray = areas()): Score {
        var a = 0; var b = 0; var o = 0
        for (i in 0 until lat.size) when {
            own[i] == INK_A || areas[i] == INK_A -> a += value[i]
            own[i] == INK_B || areas[i] == INK_B -> b += value[i]
            own[i] == FREE -> o += value[i]
        }
        return Score(a, b, o)
    }

    fun canDraw(side: Byte) = (0 until lat.size).any { i -> own[i] == side && lat.near[i].any { own[it] == FREE } }

    companion object {
        fun start(f: Format, seed: Long): Sheet {
            val lat = Lattice(f.w, f.h); val r = Random(seed)
            val own = ByteArray(lat.size); val value = ByteArray(lat.size) { 1 }
            val a1 = f.w + 1; val a2 = (f.h - 2) * f.w + f.w - 2
            own[a1] = INK_A; own[a2] = INK_A; own[lat.flip(a1)] = INK_B; own[lat.flip(a2)] = INK_B
            val starts = intArrayOf(a1, a2, lat.flip(a1), lat.flip(a2))
            fun place(n: Int, edge: Boolean, put: (Int) -> Unit) {
                var left = n; var tries = 0
                while (left > 0 && tries++ < 4000) {
                    val p = r.nextInt(lat.size); val q = lat.flip(p)
                    if (own[p] != FREE || value[p] > 1 || p == q) continue
                    if (starts.any { lat.near[it].contains(p) || lat.near[it].contains(q) }) continue
                    if (lat.near[p].any { own[it] == STONE || value[it] > 1 || it == q || it == p }) continue
                    if (edge && (p % f.w == 0 || p % f.w == f.w - 1 || p / f.w == 0 || p / f.w == f.h - 1)) continue
                    put(p); put(q); left--
                }
            }
            // one ring on the middle row is equally far from both colours, so there is always something to race for
            val mid = f.h / 2 * f.w + 1 + r.nextInt(f.w - 2)
            value[mid] = JADE_VALUE.toByte()
            place(f.stones, true) { own[it] = STONE }
            place(f.jade, false) { value[it] = JADE_VALUE.toByte() }
            return Sheet(lat, own, value)
        }
    }
}
