package dev.kaleve.tusche.paint

/**
 * Day is soot ink and cinnabar on grey-white Xuan paper over a writing felt. Night is konshi: the indigo-dyed paper
 * of the old sutras, where the first colour is gold. Jade marks the points that count four times.
 */
class Palette(
    val night: Boolean, val felt: Int, val paper: Int, val fibre: Int, val text: Int, val faint: Int, val line: Int,
    val a: Int, val b: Int, val washA: Int, val washB: Int, val jade: Int, val rock: Int, val rockDark: Int, val dot: Int,
) {
    fun ink(side: Byte) = if (side.toInt() == 1) a else b
    companion object {
        val DAY = Palette(false, 0xFFC9CFCB.toInt(), 0xFFEDEFEA.toInt(), 0xFF8D968F.toInt(), 0xFF1D2024.toInt(), 0xFF565F60.toInt(), 0x33202428,
            0xFF1B1D22.toInt(), 0xFFC23A22.toInt(), 0xFF39424E.toInt(), 0xFFD9694A.toInt(), 0xFF3C7D69.toInt(), 0xFF9AA5A5.toInt(), 0xFF49555A.toInt(), 0x8A4B5557.toInt())
        val NIGHT = Palette(true, 0xFF0B1324.toInt(), 0xFF17284A.toInt(), 0xFF6F88B8.toInt(), 0xFFE9E4D2.toInt(), 0xFF9FADC8.toInt(), 0x33D6E0F5,
            0xFFE3CD8F.toInt(), 0xFFE0543A.toInt(), 0xFFCDB26A.toInt(), 0xFFD2503A.toInt(), 0xFF6CC2A4.toInt(), 0xFF51658C.toInt(), 0xFF2A3C61.toInt(), 0x8A93A8D2.toInt())
    }
}
