package com.noor.tasbih

import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val colors = if (isSystemInDarkTheme())
                darkColorScheme(primary = Color(0xFFD9B968), background = Color(0xFF071A17), surface = Color(0xFF071A17), surfaceVariant = Color(0xFF12332D))
            else lightColorScheme(primary = Color(0xFF0B5D50), background = Color(0xFFFBF8EF), surface = Color(0xFFFBF8EF), surfaceVariant = Color(0xFFE4EEE8))
            MaterialTheme(colorScheme = colors) { TasbihScreen() }
        }
    }
}

@Composable
fun TasbihScreen(vm: CounterViewModel = viewModel()) {
    val counters by vm.counters.collectAsStateWithLifecycle()
    val days by vm.days.collectAsStateWithLifecycle()
    val d = vm.dhikr
    val count = counters[d.name]?.count ?: 0
    val target = counters[d.name]?.target ?: d.target
    val inRound = if (count > 0 && count % target == 0) target else count % target
    val today = days.firstOrNull { it.date == LocalDate.now().toString() }?.total ?: 0

    val haptic = LocalHapticFeedback.current
    val tone = remember { runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 40) }.getOrNull() }
    DisposableEffect(Unit) { onDispose { tone?.release() } }
    val onCount = {
        val done = (count + 1) % target == 0
        haptic.performHapticFeedback(if (done) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove)
        if (vm.sound) tone?.startTone(ToneGenerator.TONE_PROP_BEEP, if (done) 300 else 40)
        vm.step(1)
    }
    var menu by remember { mutableStateOf(false) }
    var custom by remember { mutableStateOf<String?>(null) }
    var bead by remember { mutableStateOf(Color(0xFFD98A1F)) }

    Scaffold { pad ->
        Column(Modifier.fillMaxSize().padding(pad).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box {
                OutlinedButton({ menu = true }) { Text(d.name + " ▾") }
                DropdownMenu(menu, { menu = false }) {
                    DHIKR.forEachIndexed { i, x -> DropdownMenuItem({ Text(x.name) }, { vm.select(i); menu = false }) }
                }
            }
            Text(d.arabic, fontSize = 32.sp)
            Text("$inRound / $target  •  Total $count  •  Aaj $today")
            if (count > 0 && inRound == target) Text("Target mukammal", color = MaterialTheme.colorScheme.primary)
            Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
                key(d.name) {
                    when (vm.style) {
                        Style.DIGITAL -> DigitalCounter(count, onCount)
                        Style.FINGER -> FingerCounter(count, onCount)
                        Style.BEADS -> BeadsCounter(count, bead, onCount)
                        Style.RING -> RingCounter(count, inRound.toFloat() / target, onCount)
                    }
                }
            }
            if (vm.style == Style.BEADS) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Amber" to 0xFFD98A1F, "Emerald" to 0xFF12836F, "Wood" to 0xFF8B5A2B).forEach { (n, c) ->
                    FilterChip(bead == Color(c), { bead = Color(c) }, { Text(n) })
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Style.entries.forEach { FilterChip(vm.style == it, { vm.choose(it) }, { Text(it.label) }) }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(33, 99, 100, 1000).forEach { FilterChip(target == it, { vm.setTarget(it) }, { Text("$it") }) }
                FilterChip(target !in listOf(33, 99, 100, 1000), { custom = "" }, { Text("Custom") })
            }
            Row {
                TextButton({ vm.step(-1) }) { Text("Undo") }
                TextButton({ custom = "reset" }) { Text("Reset") }
                TextButton({ vm.toggleSound() }) { Text(if (vm.sound) "Sound on" else "Sound off") }
            }
        }
    }
    custom?.let { value ->
        val reset = value == "reset"
        AlertDialog(
            onDismissRequest = { custom = null },
            title = { Text(if (reset) "Count reset karein?" else "Custom target") },
            text = {
                if (!reset) OutlinedTextField(value, { custom = it.filter(Char::isDigit).take(6) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            },
            confirmButton = {
                TextButton({
                    if (reset) vm.reset() else value.toIntOrNull()?.takeIf { it > 0 }?.let(vm::setTarget)
                    custom = null
                }) { Text("OK") }
            },
            dismissButton = { TextButton({ custom = null }) { Text("Cancel") } }
        )
    }
}
