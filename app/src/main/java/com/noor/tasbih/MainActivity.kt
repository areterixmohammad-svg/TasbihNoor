package com.noor.tasbih

import android.media.AudioManager
import android.os.*
import android.view.KeyEvent
import androidx.activity.*
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    var onVolume: (() -> Unit)? = null
    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        val f = onVolume
        if (f != null && (e.keyCode == KeyEvent.KEYCODE_VOLUME_UP || e.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)) {
            if (e.action == KeyEvent.ACTION_DOWN && e.repeatCount == 0) f()
            return true
        }
        return super.dispatchKeyEvent(e)
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        enableEdgeToEdge()
        val dao = Db.get(this).dao()
        val prefs = getSharedPreferences("noor", MODE_PRIVATE)
        lifecycleScope.launch { if (dao.size() == 0) dao.insert(seed) }
        setContent {
            var theme by remember { mutableStateOf(prefs.getString("theme", "Parchment")!!) }
            var haptic by remember { mutableStateOf(prefs.getBoolean("haptic", true)) }
            var sound by remember { mutableStateOf(prefs.getBoolean("sound", false)) }
            var volume by remember { mutableStateOf(prefs.getBoolean("volume", false)) }
            var arSize by remember { mutableFloatStateOf(prefs.getFloat("ar", 34f)) }
            var active by remember { mutableLongStateOf(prefs.getLong("active", 1)) }
            var tab by rememberSaveable { mutableIntStateOf(0) }
            val items by dao.all().collectAsState(emptyList())
            val logs by dao.logs().collectAsState(emptyList())
            val colors = when (theme) {
                "Emerald" -> darkColorScheme(primary = Color(0xFFD5B66A), onPrimary = Color(0xFF14261F), background = Color(0xFF0C2B22), surface = Color(0xFF0C2B22))
                "AMOLED" -> darkColorScheme(primary = Color(0xFF6FCFA8), background = Color.Black, surface = Color.Black)
                else -> lightColorScheme(primary = Color(0xFF0F5C45), background = Color(0xFFF6EFDC), surface = Color(0xFFF6EFDC))
            }
            SideEffect {
                androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
                    .isAppearanceLightStatusBars = theme == "Parchment"
            }
            MaterialTheme(colorScheme = colors) {
                Scaffold(bottomBar = {
                    NavigationBar {
                        listOf("Counter" to "◎", "Library" to "☰", "History" to "▥", "Settings" to "⚙").forEachIndexed { i, (name, icon) ->
                            NavigationBarItem(selected = tab == i, onClick = { tab = i }, icon = { Text(icon) }, label = { Text(name) })
                        }
                    }
                }) { pad ->
                    Box(Modifier.padding(pad).fillMaxSize().padding(16.dp)) {
                        when (tab) {
                            0 -> items.find { it.id == active }?.let { Counter(it, dao, haptic, sound, volume, arSize) }
                            1 -> Library(items, dao) { active = it; prefs.edit().putLong("active", it).apply(); tab = 0 }
                            2 -> History(items, logs, dao)
                            else -> Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(12.dp)) {
                                Text("Theme")
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("Parchment", "Emerald", "AMOLED").forEach {
                                        FilterChip(theme == it, { theme = it; prefs.edit().putString("theme", it).apply() }, { Text(it) })
                                    }
                                }
                                Toggle("Vibration", haptic) { haptic = it; prefs.edit().putBoolean("haptic", it).apply() }
                                Toggle("Click sound", sound) { sound = it; prefs.edit().putBoolean("sound", it).apply() }
                                Toggle("Count with volume buttons", volume) { volume = it; prefs.edit().putBoolean("volume", it).apply() }
                                Text("Arabic text size")
                                Slider(arSize, { arSize = it; prefs.edit().putFloat("ar", it).apply() }, valueRange = 24f..52f)
                                Text("Works fully offline. No ads, no accounts, no data collection by the app.")
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable fun Toggle(label: String, on: Boolean, change: (Boolean) -> Unit) =
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f))
            Switch(on, change, Modifier.semantics { contentDescription = label })
        }

    private fun feedback(next: Int, target: Int, haptic: Boolean, sound: Boolean) {
        if (haptic) {
            val v = getSystemService(Vibrator::class.java)
            val milestone = next % target == 0 || next % 100 in listOf(0, 33, 66, 99)
            v.vibrate(if (milestone) VibrationEffect.createWaveform(longArrayOf(0, 90, 70, 90), -1)
                else VibrationEffect.createOneShot(25, VibrationEffect.DEFAULT_AMPLITUDE))
        }
        if (sound) getSystemService(AudioManager::class.java).playSoundEffect(AudioManager.FX_KEY_CLICK, 0.5f)
    }

    @Composable fun Counter(t: Tasbih, dao: TasbihDao, haptic: Boolean, sound: Boolean, volume: Boolean, arSize: Float) {
        var confirm by remember { mutableStateOf(false) }
        var edit by remember { mutableStateOf<String?>(null) }
        val current by rememberUpdatedState(t)
        var pending by remember(t.id, t.count) { mutableIntStateOf(t.count) }
        val tap = {
            pending++
            feedback(pending, current.target, haptic, sound)
            lifecycleScope.launch { dao.tap(current.id, 1) }
            Unit
        }
        DisposableEffect(volume, haptic, sound) {
            onVolume = if (volume) tap else null
            onDispose { onVolume = null }
        }
        val inRound = if (t.count > 0 && t.count % t.target == 0) t.target else t.count % t.target
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${t.title}, target ${t.target}", style = MaterialTheme.typography.titleMedium)
            Text(t.arabic, fontSize = arSize.sp, lineHeight = (arSize * 1.6f).sp, textAlign = TextAlign.Center)
            Text(t.meaning, textAlign = TextAlign.Center)
            Box(Modifier.weight(1f).fillMaxWidth()
                .clickable(onClickLabel = "Count one") { tap() }
                .semantics { stateDescription = "${t.count} counted" }, Alignment.Center) {
                CircularProgressIndicator(progress = { inRound.toFloat() / t.target }, Modifier.size(260.dp), strokeWidth = 10.dp)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${t.count}", fontSize = 72.sp)
                    Text("Round ${maxOf(t.count - 1, 0) / t.target + 1}")
                }
            }
            Row {
                TextButton({ lifecycleScope.launch { dao.tap(t.id, -1) } }, enabled = t.count > 0) { Text("Undo") }
                TextButton({ edit = t.target.toString() }) { Text("Edit target") }
                TextButton({ confirm = true }) { Text("Reset") }
            }
        }
        if (confirm) Confirm("Reset this count? History is kept.", "Reset", { confirm = false }) {
            lifecycleScope.launch { dao.reset(t.id) }
        }
        edit?.let { value ->
            val n = value.toIntOrNull() ?: 0
            AlertDialog(onDismissRequest = { edit = null },
                text = { OutlinedTextField(value, { edit = it.filter(Char::isDigit).take(6) }, label = { Text("Target") }) },
                confirmButton = { TextButton({ lifecycleScope.launch { dao.target(t.id, n) }; edit = null }, enabled = n > 0) { Text("Save") } })
        }
    }

    @Composable fun Confirm(msg: String, action: String, close: () -> Unit, run: () -> Unit) = AlertDialog(
        onDismissRequest = close, text = { Text(msg) },
        confirmButton = { TextButton({ run(); close() }) { Text(action) } },
        dismissButton = { TextButton(close) { Text("Cancel") } })

    @Composable fun Library(items: List<Tasbih>, dao: TasbihDao, pick: (Long) -> Unit) {
        var query by rememberSaveable { mutableStateOf("") }
        var cat by rememberSaveable { mutableStateOf("All") }
        var create by rememberSaveable { mutableStateOf(false) }
        Box(Modifier.fillMaxSize()) {
            Column {
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text("Search") })
                Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                    listOf("All", "Daily", "Morning/Evening", "Durood", "Istighfar", "Custom").forEach {
                        FilterChip(cat == it, { cat = it }, { Text(it) })
                    }
                }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 88.dp)) {
                    items(items.filter { (cat == "All" || it.category == cat) && it.title.contains(query, true) }, key = { it.id }) {
                        OutlinedCard({ pick(it.id) }, Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp)) {
                                Text(it.arabic, Modifier.fillMaxWidth(), fontSize = 24.sp, textAlign = TextAlign.Center)
                                Text(it.title)
                                Text("${it.count} of ${it.target}" + if (it.count >= it.target) "  ✓ Completed" else "")
                            }
                        }
                    }
                }
            }
            ExtendedFloatingActionButton({ create = true }, Modifier.align(Alignment.BottomEnd)) { Text("+ Create tasbih") }
        }
        if (create) {
            var title by rememberSaveable { mutableStateOf("") }
            var arabic by rememberSaveable { mutableStateOf("") }
            var meaning by rememberSaveable { mutableStateOf("") }
            var target by rememberSaveable { mutableStateOf("33") }
            val n = target.toIntOrNull() ?: 0
            AlertDialog(onDismissRequest = { create = false }, title = { Text("New tasbih") },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        OutlinedTextField(title, { title = it }, label = { Text("Title") })
                        OutlinedTextField(arabic, { arabic = it }, label = { Text("Arabic") })
                        OutlinedTextField(meaning, { meaning = it }, label = { Text("Meaning or notes") })
                        OutlinedTextField(target, { target = it.filter(Char::isDigit).take(6) }, label = { Text("Target") })
                        Row {
                            listOf(33, 99, 100, 1000).forEach { p -> TextButton({ target = "$p" }) { Text("$p") } }
                        }
                    }
                },
                confirmButton = {
                    TextButton({
                        lifecycleScope.launch { dao.insert(listOf(Tasbih(title = title.trim(), arabic = arabic, meaning = meaning, target = n, category = "Custom"))) }
                        create = false
                    }, enabled = title.isNotBlank() && n > 0) { Text("Create") }
                },
                dismissButton = { TextButton({ create = false }) { Text("Cancel") } })
        }
    }

    @Composable fun History(items: List<Tasbih>, logs: List<DayLog>, dao: TasbihDao) {
        var confirm by remember { mutableStateOf(false) }
        val today = LocalDate.now().toEpochDay()
        val byDay = logs.groupBy { it.day }.mapValues { e -> e.value.sumOf { it.n } }
        var d = if ((byDay[today] ?: 0) > 0) today else today - 1
        var streak = 0
        while ((byDay[d] ?: 0) > 0) { streak++; d-- }
        val week = (today - 6..today).toList()
        val max = maxOf(week.maxOf { byDay[it] ?: 0 }, 1)
        Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(10.dp)) {
            Text("Today: ${byDay[today] ?: 0}", style = MaterialTheme.typography.headlineMedium)
            Text("Current streak: $streak days")
            Row(Modifier.fillMaxWidth().height(160.dp), Arrangement.SpaceBetween, Alignment.Bottom) {
                week.forEach {
                    val n = byDay[it] ?: 0
                    val name = LocalDate.ofEpochDay(it).dayOfWeek.name.take(3)
                    Column(Modifier.clearAndSetSemantics { contentDescription = "$name: $n" }, horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$n", fontSize = 11.sp)
                        Box(Modifier.width(24.dp).height((110f * n / max).dp).background(MaterialTheme.colorScheme.primary, CircleShape))
                        Text(name, fontSize = 11.sp)
                    }
                }
            }
            logs.groupBy { it.tasbihId }.forEach { (id, l) ->
                Text("${items.find { it.id == id }?.title}: ${l.sumOf { it.n }}")
            }
            TextButton({ confirm = true }) { Text("Clear history") }
        }
        if (confirm) Confirm("Delete all history? This can't be undone.", "Delete", { confirm = false }) {
            lifecycleScope.launch { dao.clearHistory() }
        }
    }
}
