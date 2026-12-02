package dev.kaleve.tusche.core

import org.junit.Assert.*
import org.junit.Test
import java.util.Random

class CoreTest {
    private fun blank(w: Int = 5, h: Int = 5) = Lattice(w, h).let { Sheet(it, ByteArray(it.size), ByteArray(it.size) { 1 }) }

    @Test fun neighboursAreMutual() { for (f in Format.entries) { val l = Lattice(f.w, f.h)
        for (i in 0 until l.size) for (n in l.near[i]) assertTrue(l.near[n].contains(i)) } }

    @Test fun flipKeepsNeighbours() { for (f in Format.entries) { val l = Lattice(f.w, f.h)
        for (i in 0 until l.size) assertEquals(l.near[i].map(l::flip).toSet(), l.near[l.flip(i)].toSet()) } }

    @Test fun theStartIsTheSameForBothColours() { for (f in Format.entries) for (seed in 1L..200L) { val s = Sheet.start(f, seed)
        var jade = 0
        for (i in 0 until s.lat.size) { val j = s.lat.flip(i)
            val swapped: Byte = when (s.own[i]) { INK_A -> INK_B; INK_B -> INK_A; else -> s.own[i] }
            assertEquals(swapped, s.own[j]); assertEquals(s.value[i], s.value[j]); if (s.value[i] > 1) jade++ }
        assertEquals(2 * f.jade + 1, jade); assertEquals(2 * f.stones, s.own.count { it == STONE }) } }

    @Test fun samePointSameStepIsABlot() { val s = blank(); s.own[10] = INK_A; s.own[14] = INK_B
        val d = s.play(intArrayOf(10, 11, 12, 7), intArrayOf(14, 13, 12, 17))
        assertEquals(BLOT, s.own[12]); assertEquals(FREE, s.own[7]); assertEquals(FREE, s.own[17])
        assertTrue(d.all { it.stopped && it.blot == 12 }); assertArrayEquals(intArrayOf(10, 11), d[0].points) }

    @Test fun inkDrawnAStepEarlierStopsTheOther() { val s = blank(); s.own[10] = INK_A; s.own[14] = INK_B
        s.play(intArrayOf(10, 11, 12), intArrayOf(14, 13, 8, 12, 17))
        assertEquals(INK_A, s.own[12]); assertEquals(INK_B, s.own[8]); assertEquals(FREE, s.own[17]) }

    @Test fun anAreaBelongsToTheOnlyColourAroundIt() { val s = blank()
        for (x in 0 until 5) s.own[2 * 5 + x] = INK_A
        s.own[24] = INK_B
        val a = s.areas(); assertEquals(INK_A, a[0]); assertEquals(FREE, a[15])
        val sc = s.score(a); assertEquals(15, sc.a); assertEquals(1, sc.b); assertEquals(9, sc.open) }

    @Test fun gamesSurviveSaving() { val g = botGame(Level.APPRENTICE, Level.APPRENTICE, Format.CARD, 7)
        val k = Game.decode(g.encode())!!
        assertArrayEquals(g.sheet.own, k.sheet.own); assertEquals(g.score.a, k.score.a); assertEquals(g.rounds.size, k.rounds.size)
        assertNull(Game.decode("nonsense")) }

    @Test fun everyGameEnds() { for (f in Format.entries) for (sd in 1..6) { val g = botGame(Level.JOURNEYMAN, Level.APPRENTICE, f, sd)
        assertTrue(g.over) } }

    @Test fun roundsPerFormat() { for (f in Format.entries) println("LADDER rounds $f ${(1..30).map { botGame(Level.MASTER, Level.MASTER, f, it).rounds.size }.average()} draws ${(31..90).count { botGame(Level.MASTER, Level.MASTER, f, it).winner == FREE }}/60") }

    @Test fun strongerLevelsWin() {
        for ((hi, lo, n) in listOf(Triple(Level.JOURNEYMAN, Level.APPRENTICE, 40), Triple(Level.MASTER, Level.JOURNEYMAN, 30), Triple(Level.GRANDMASTER, Level.MASTER, 16))) {
            var w = 0.0; var rounds = 0; var slow = 0L
            for (sd in 1..n) { val sw = sd % 2 == 0
                val t = System.nanoTime(); val g = if (sw) botGame(lo, hi, Format.SHEET, sd) else botGame(hi, lo, Format.SHEET, sd)
                slow = maxOf(slow, (System.nanoTime() - t) / 1_000_000 / g.rounds.size); rounds += g.rounds.size
                w += when (g.winner) { FREE -> .5; INK_A -> if (sw) 0.0 else 1.0; else -> if (sw) 1.0 else 0.0 } }
            println("LADDER $hi v $lo: ${(100 * w / n).toInt()}%  rounds ${rounds / n}  slowest round ${slow}ms")
            assertTrue("$hi v $lo $w/$n", w > n * 0.5) } }

    private fun botGame(a: Level, b: Level, f: Format, sd: Int): Game {
        val r = Random(sd.toLong()); val x = Bot(a, r); val y = Bot(b, r)
        var g = Game(f, Mode.BOT, a, sd.toLong(), 0)
        while (!g.over && g.rounds.size < 80) g = g.with(x.plan(g.sheet, INK_A), y.plan(g.sheet, INK_B))
        return g
    }
}
