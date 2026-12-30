package com.noor.tasbih

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.*

@Composable
fun DigitalCounter(count: Int, onCount: () -> Unit) = Box(
    Modifier.fillMaxSize().clip(RoundedCornerShape(28.dp))
        .background(MaterialTheme.colorScheme.surfaceVariant).clickable(onClick = onCount),
    Alignment.Center
) { Text("$count", fontSize = 96.sp) }

@Composable
fun FingerCounter(count: Int, onCount: () -> Unit) = Column(
    Modifier.width(210.dp).background(Color(0xFF0B5D50), RoundedCornerShape(90.dp)).padding(24.dp),
    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(24.dp)
) {
    Text("%05d".format(count), Modifier.background(Color(0xFFCFE8D5), RoundedCornerShape(8.dp)).padding(12.dp),
        color = Color.Black, fontSize = 34.sp)
    Box(Modifier.size(96.dp).clip(CircleShape).background(Color(0xFFF4F1E6)).clickable(onClickLabel = "Count", onClick = onCount))
}

@Composable
fun BeadsCounter(count: Int, color: Color, onCount: () -> Unit) {
    val move = remember { Animatable(0f) }
    var last by remember { mutableIntStateOf(count) }
    val tap by rememberUpdatedState(onCount)
    LaunchedEffect(count) {
        if (count > last) { move.snapTo(-1f); move.animateTo(0f, tween(180)) }
        last = count
    }
    Canvas(
        Modifier.fillMaxSize()
            .pointerInput(Unit) {
                var drag = 0f
                detectVerticalDragGestures(onDragStart = { drag = 0f }, onDragEnd = { if (drag > 40f) tap() }) { _, dy -> drag += dy }
            }
            .clickable(onClickLabel = "Count") { tap() }
    ) {
        val gap = size.height / 6
        val r = minOf(gap * 0.42f, 34.dp.toPx())
        drawLine(Color.Gray, Offset(center.x, 0f), Offset(center.x, size.height), 3.dp.toPx())
        for (i in -1..6) {
            val c = Offset(center.x, gap * (i + 0.5f + move.value))
            drawCircle(Brush.radialGradient(listOf(Color.White, color, Color.Black), c - Offset(r / 3, r / 3), r * 1.8f), r, c)
        }
    }
}

@Composable
fun RingCounter(count: Int, progress: Float, onCount: () -> Unit) {
    val p by animateFloatAsState(progress, label = "ring")
    val accent = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceVariant
    Box(Modifier.size(260.dp).clip(CircleShape).clickable(onClick = onCount), Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(10.dp)) {
            val s = Stroke(18.dp.toPx(), cap = StrokeCap.Round)
            drawArc(track, 0f, 360f, false, style = s)
            drawArc(accent, -90f, 360f * p, false, style = s)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$count", fontSize = 64.sp)
            Text("${(progress * 100).toInt()}%")
        }
    }
}
