package dev.kaleve.tusche

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import dev.kaleve.tusche.core.Format
import dev.kaleve.tusche.core.Game
import dev.kaleve.tusche.core.Level
import dev.kaleve.tusche.core.Mode
import dev.kaleve.tusche.paint.Palette
import dev.kaleve.tusche.ui.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val store = remember { Store(this) }
            var look by remember { mutableIntStateOf(store.look) }
            val night = if (look == 0) isSystemInDarkTheme() else look == 2
            LaunchedEffect(night) {
                val style = if (night) SystemBarStyle.dark(0) else SystemBarStyle.light(0, 0)
                enableEdgeToEdge(style, style)
            }
            CompositionLocalProvider(LocalPal provides if (night) Palette.NIGHT else Palette.DAY) { App(store, look) { look = it; store.look = it } }
        }
    }
}

@Composable
private fun App(store: Store, look: Int, setLook: (Int) -> Unit) {
    var at by remember { mutableStateOf("title") }
    var game by remember { mutableStateOf<Game?>(null) }
    var next by remember { mutableStateOf<Game?>(null) }       // waits behind the rules the first time
    fun start(g: Game) { store.current = g; game = g; at = "play" }
    fun fresh(f: Format, m: Mode, l: Level) = Game(f, m, l, System.nanoTime() xor System.currentTimeMillis(), System.currentTimeMillis())
    BackHandler(at != "title" && at != "play") { at = if (at == "rules" && game != null) "play" else if (at == "licenses") "settings" else "title" }
    when (at) {
        "title" -> TitleScreen(remember { store.current != null }) { to -> if (to == "continue") store.current?.let { game = it; at = "play" } else { game = null; at = to } }
        "bot", "two" -> { val m = if (at == "bot") Mode.BOT else Mode.TWO
            SetupScreen(m, remember { store.current != null }, { at = "title" }) { f, l ->
                val g = fresh(f, m, l)
                if (store.readRules) start(g) else { store.readRules = true; next = g; at = "rules" }
            } }
        "rules" -> RulesScreen({ val n = next; next = null; if (n != null) start(n) else at = if (game != null) "play" else "title" }, if (next != null) stringResource(R.string.begin) else null)
        "gallery" -> GalleryScreen(store) { at = "title" }
        "settings" -> SettingsScreen(store, look, setLook, { at = "licenses" }) { at = "title" }
        "licenses" -> LicensesScreen { at = "settings" }
        "play" -> game?.let { g -> key(g.seed) { PlayScreen(store, g, { game = null; at = "title" }, { o -> start(fresh(o.format, o.mode, o.level)) }, { game = it; at = "rules" }) } }
    }
}
