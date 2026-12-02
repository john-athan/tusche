package dev.kaleve.tusche

import android.content.Context
import androidx.core.content.edit
import dev.kaleve.tusche.core.Game
import dev.kaleve.tusche.core.INK_A
import dev.kaleve.tusche.core.INK_B
import dev.kaleve.tusche.core.Level
import dev.kaleve.tusche.core.Mode

class Store(c: Context) {
    private val p = c.getSharedPreferences("tusche", Context.MODE_PRIVATE)
    var current: Game?
        get() = p.getString("current", null)?.let(Game::decode)
        set(g) = p.edit { putString("current", g?.encode()) }
    var gallery: List<String>
        get() = p.getString("gallery", "")!!.lines().filter { it.isNotEmpty() }
        private set(l) = p.edit { putString("gallery", l.joinToString("\n")) }
    var look: Int get() = p.getInt("look", 0); set(v) = p.edit { putInt("look", v) }
    var touch: Boolean get() = p.getBoolean("touch", true); set(v) = p.edit { putBoolean("touch", v) }
    var readRules: Boolean get() = p.getBoolean("rules", false); set(v) = p.edit { putBoolean("rules", v) }

    fun record(l: Level) = IntArray(3) { p.getInt("${l.name}$it", 0) }

    fun finish(g: Game) {
        current = null
        if (g.encode() in gallery) return
        gallery = listOf(g.encode()) + gallery
        if (g.mode == Mode.BOT) {
            val k = g.level.name + when (g.winner) { INK_A -> 0; INK_B -> 1; else -> 2 }
            p.edit { putInt(k, p.getInt(k, 0) + 1) }
        }
    }
    fun remove(s: String) { gallery = gallery - s }
}
