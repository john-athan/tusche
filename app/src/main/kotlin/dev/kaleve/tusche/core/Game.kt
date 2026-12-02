package dev.kaleve.tusche.core

enum class Mode { BOT, TWO }

/**
 * One game: where it started and every plan since. The sheet, the picture and the result all follow from that, so a
 * saved game and a picture in the collection are the same short line of text.
 */
class Game(val format: Format, val mode: Mode, val level: Level, val seed: Long, val began: Long, val rounds: List<Pair<IntArray, IntArray>> = emptyList()) {
    val sheet: Sheet = Sheet.start(format, seed)
    // a saved line is not trusted: a stroke that starts nowhere or jumps would paint ink from nothing
    private val played = rounds.map { (a, b) ->
        require(sheet.legal(a, INK_A) && sheet.legal(b, INK_B)); sheet.play(a, b) to sheet.taken }
    val drawn: List<List<Drawn>> = played.map { it.first }
    /** Per round, what its enclosures took. The picture marks the last one and the status line names it. */
    val captured: List<List<Taken>> = played.map { it.second }
    val score: Score = sheet.score()

    val over: Boolean get() = score.open == 0
        || rounds.isNotEmpty() && rounds.last().let { it.first.size < 2 && it.second.size < 2 }
        || !sheet.canDraw(INK_A) && !sheet.canDraw(INK_B)

    /** [INK_A], [INK_B] or [FREE] for a draw. */
    val winner: Byte get() = if (score.a > score.b) INK_A else if (score.b > score.a) INK_B else FREE

    fun with(a: IntArray, b: IntArray) = Game(format, mode, level, seed, began, rounds + (a to b))

    fun encode() = listOf("1", format.name, mode.name, level.name, seed, began,
        rounds.joinToString(";") { (a, b) -> a.joinToString(",") + ":" + b.joinToString(",") }).joinToString("|")

    companion object {
        fun decode(s: String): Game? = runCatching {
            val p = s.split("|")
            require(p.size == 7 && p[0] == "1")
            fun plan(t: String) = if (t.isEmpty()) IntArray(0) else t.split(",").map { it.toInt() }.toIntArray()
            Game(Format.valueOf(p[1]), Mode.valueOf(p[2]), Level.valueOf(p[3]), p[4].toLong(), p[5].toLong(),
                if (p[6].isEmpty()) emptyList() else p[6].split(";").map { r -> r.split(":").let { plan(it[0]) to plan(it[1]) } })
        }.getOrNull()
    }
}
