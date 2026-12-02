package dev.kaleve.tusche.core

import java.util.Random
import kotlin.math.max

enum class Level { APPRENTICE, JOURNEYMAN, MASTER, GRANDMASTER }

/**
 * Both sides plan blind, so the best answer is a mix of plans and never a single one. The two strong levels lay their
 * own good plans against the opponent's good plans, play every pair out, and solve that table by regret matching.
 * The bot never sees the plan it plays against.
 */
class Bot(private val level: Level, private val rnd: Random) {

    fun plan(s: Sheet, side: Byte): IntArray = when (level) {
        Level.APPRENTICE -> rank(s, side, 3, 1, noise = 2.5)[0].let { if (it.size > 3 && rnd.nextInt(3) == 0) it.copyOf(it.size - 1) else it }
        Level.JOURNEYMAN -> rank(s, side, 160, 4, noise = 0.6).random()
        Level.MASTER -> mixed(s, side, 1200, 16)
        Level.GRANDMASTER -> counter(s, side)
    }

    private fun List<IntArray>.random() = this[rnd.nextInt(size)]

    private fun mixed(s: Sheet, side: Byte, pool: Int, keep: Int): IntArray {
        val mine = rank(s, side, pool, keep, 0.01); val theirs = rank(s, other(side), pool, keep, 0.01)
        return pick(mine, solve(Array(mine.size) { i -> DoubleArray(theirs.size) { j -> outcome(s, side, mine[i], theirs[j]) } }))
    }

    /** Double oracle: solve the table, then add each side's best answer to the other's mix, and solve again. */
    private fun counter(s: Sheet, side: Byte): IntArray {
        val foe = other(side)
        val mine = ArrayList(rank(s, side, 4000, 8, 0.01)); val theirs = ArrayList(rank(s, foe, 4000, 8, 0.01))
        val poolA = rank(s, side, 4000, 260, 0.01); val poolB = rank(s, foe, 4000, 260, 0.01)
        var x = doubleArrayOf(1.0)
        for (turn in 0..9) {
            val u = Array(mine.size) { i -> DoubleArray(theirs.size) { j -> outcome(s, side, mine[i], theirs[j]) } }
            x = solve(u)
            if (turn == 9) break
            val y = solve(Array(theirs.size) { j -> DoubleArray(mine.size) { i -> -u[i][j] } })
            val sx = x.sum(); val sy = y.sum()
            fun best(pool: List<IntArray>, against: List<IntArray>, w: DoubleArray, total: Double, who: Byte) = pool.maxBy { p ->
                var v = 0.0
                for (k in against.indices) if (w[k] > total * .02) v += w[k] * outcome(s, who, p, against[k])
                v
            }
            val a = best(poolA, theirs, y, sy, side); val b = best(poolB, mine, x, sx, foe)
            var grew = false
            if (mine.none { it.contentEquals(a) }) { mine += a; grew = true }
            if (theirs.none { it.contentEquals(b) }) { theirs += b; grew = true }
            if (!grew) break
        }
        return pick(mine, x)
    }

    private fun outcome(s: Sheet, side: Byte, mine: IntArray, theirs: IntArray): Double {
        val t = s.copy()
        if (side == INK_A) t.play(mine, theirs) else t.play(theirs, mine)
        return if (side == INK_A) influence(t) else -influence(t)
    }

    private fun pick(of: List<IntArray>, weight: DoubleArray): IntArray {
        var z = rnd.nextDouble() * weight.sum()
        for (i in weight.indices) { z -= weight[i]; if (z <= 0) return of[i] }
        return of[0]
    }

    /** The [keep] best plans if the other side stood still, at most one per set of inked points. */
    private fun rank(s: Sheet, side: Byte, pool: Int, keep: Int, noise: Double): List<IntArray> {
        val all = plans(s, side)
        if (all.isEmpty()) return listOf(NONE)
        all.shuffle(rnd)
        val some = if (all.size > pool) all.subList(0, pool) else all
        val sign = if (side == INK_A) 1 else -1
        val v = DoubleArray(some.size) { i ->
            val t = s.copy()
            if (side == INK_A) t.play(some[i], NONE) else t.play(NONE, some[i])
            sign * influence(t) + rnd.nextDouble() * noise
        }
        val out = ArrayList<IntArray>(keep); val seen = HashSet<List<Int>>()
        for (i in some.indices.sortedByDescending { v[it] }) {
            if (seen.add(some[i].drop(1).sorted())) out += some[i]
            if (out.size == keep) break
        }
        return out
    }

    private fun plans(s: Sheet, side: Byte): MutableList<IntArray> {
        val out = ArrayList<IntArray>(); val p = IntArray(STROKE + 1)
        // a first point is reached from several origins; one of them is enough
        val first = BooleanArray(s.lat.size)
        fun go(k: Int) {
            if (k > STROKE) { out += p.copyOf(); return }
            var any = false
            for (n in s.lat.near[p[k - 1]]) if (s.own[n] == FREE) {
                if ((1 until k).any { p[it] == n } || (k == 1 && first[n])) continue
                if (k == 1) first[n] = true
                any = true; p[k] = n; go(k + 1)
            }
            if (!any && k > 1) out += p.copyOf(k)
        }
        for (i in 0 until s.lat.size) if (s.own[i] == side) { p[0] = i; go(1) }
        return out
    }

    companion object {
        val NONE = IntArray(0)
        fun other(side: Byte): Byte = if (side == INK_A) INK_B else INK_A

        /** A minus B: what is certain, plus a share of every free point for the side that is nearer to it. */
        fun influence(s: Sheet): Double {
            val n = s.lat.size; val da = IntArray(n); val db = IntArray(n); val q = IntArray(n)
            reach(s, INK_A, da, q); reach(s, INK_B, db, q)
            var t = 0.0
            for (i in 0 until n) when (s.own[i]) {
                INK_A -> t += s.value[i]
                INK_B -> t -= s.value[i]
                FREE -> {
                    val x = da[i]; val y = db[i]
                    if (x == FAR && y == FAR) continue
                    t += s.value[i] * when {
                        y == FAR -> 1.0
                        x == FAR -> -1.0
                        x < y -> if (y - x > 1) .9 else .6
                        y < x -> if (x - y > 1) -.9 else -.6
                        else -> 0.0
                    }
                }
            }
            return t
        }

        private const val FAR = 99
        private fun reach(s: Sheet, side: Byte, d: IntArray, q: IntArray) {
            d.fill(FAR); var a = 0; var b = 0
            for (i in d.indices) if (s.own[i] == side) { d[i] = 0; q[b++] = i }
            while (a < b) { val x = q[a++]; for (v in s.lat.near[x]) if (s.own[v] == FREE && d[v] == FAR) { d[v] = d[x] + 1; q[b++] = v } }
        }

        /** Regret matching+ with linear averaging on the row player's payoffs. */
        fun solve(u: Array<DoubleArray>, steps: Int = 200): DoubleArray {
            val n = u.size; val m = u[0].size
            val ra = DoubleArray(n); val rb = DoubleArray(m); val sum = DoubleArray(n); val x = DoubleArray(n); val y = DoubleArray(m)
            fun norm(r: DoubleArray, o: DoubleArray) { val t = r.sum(); for (i in r.indices) o[i] = if (t > 0) r[i] / t else 1.0 / r.size }
            for (k in 1..steps) {
                norm(ra, x); norm(rb, y)
                for (i in 0 until n) sum[i] += x[i] * k
                val ua = DoubleArray(n); val ub = DoubleArray(m)
                for (i in 0 until n) for (j in 0 until m) { ua[i] += u[i][j] * y[j]; ub[j] -= u[i][j] * x[i] }
                var v = 0.0; for (i in 0 until n) v += x[i] * ua[i]
                for (i in 0 until n) ra[i] = max(0.0, ra[i] + ua[i] - v)
                for (j in 0 until m) rb[j] = max(0.0, rb[j] + ub[j] + v)
            }
            return sum
        }
    }
}
