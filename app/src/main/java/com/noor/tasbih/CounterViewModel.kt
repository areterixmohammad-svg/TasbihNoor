package com.noor.tasbih

import android.app.Application
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.LocalDate

data class Dhikr(val name: String, val arabic: String, val target: Int)

val DHIKR = listOf(
    Dhikr("SubhanAllah", "سُبْحَانَ اللَّهِ", 33),
    Dhikr("Alhamdulillah", "الْحَمْدُ لِلَّهِ", 33),
    Dhikr("Allahu Akbar", "اللَّهُ أَكْبَرُ", 34),
    Dhikr("La ilaha illallah", "لَا إِلَٰهَ إِلَّا اللَّهُ", 100),
    Dhikr("Astaghfirullah", "أَسْتَغْفِرُ اللَّهَ", 100),
)

enum class Style(val label: String) { DIGITAL("Digital"), FINGER("Clicker"), BEADS("Beads"), RING("Ring") }

class CounterViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = AppDb.get(app).dao()
    private val prefs = app.getSharedPreferences("ui", 0)

    var index by mutableIntStateOf(prefs.getInt("index", 0).coerceIn(DHIKR.indices))
        private set
    var style by mutableStateOf(Style.entries[prefs.getInt("style", 0).coerceIn(Style.entries.indices)])
        private set
    var sound by mutableStateOf(prefs.getBoolean("sound", false))
        private set
    val dhikr get() = DHIKR[index]

    val counters = dao.counters().map { list -> list.associateBy { it.name } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())
    val days = dao.days().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun select(i: Int) { index = i; prefs.edit().putInt("index", i).apply() }
    fun choose(s: Style) { style = s; prefs.edit().putInt("style", s.ordinal).apply() }
    fun toggleSound() { sound = !sound; prefs.edit().putBoolean("sound", sound).apply() }

    fun step(by: Int) {
        val d = dhikr
        viewModelScope.launch { dao.step(d.name, d.target, LocalDate.now().toString(), by) }
    }
    fun reset() { val d = dhikr; viewModelScope.launch { dao.reset(d.name) } }
    fun setTarget(t: Int) {
        val d = dhikr
        viewModelScope.launch { dao.create(Counter(d.name, target = d.target)); dao.target(d.name, t) }
    }
}
