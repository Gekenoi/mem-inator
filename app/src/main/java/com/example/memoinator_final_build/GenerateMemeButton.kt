package com.example.memoinator_final_build

import android.provider.Settings
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import kotlin.math.*

@Composable
fun GenerateMemeButton(enabled: Boolean = true, interval: Long = 2500, duration: Int = 400,
    amplitude: Dp = 4.dp, sparkColor: Color = Color(0xFF7BFF95), onClick: () -> Unit) {
    val phase = remember { Animatable(0f) }
    val shimmer = remember { Animatable(0f) }
    val owner = LocalLifecycleOwner.current
    val context = LocalContext.current
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(owner, enabled, visible, interval, duration) {
        phase.snapTo(0f)
        if (enabled && visible) owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            phase.snapTo(0f)
            while (true) {
                if (Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0) {
                    shimmer.snapTo(0f)
                    val sweepMillis = (interval * .75).toInt().coerceAtLeast(1)
                    shimmer.animateTo(1f,tween(sweepMillis, easing = LinearEasing))
                    delay((interval - sweepMillis).coerceAtLeast(0))
                } else delay(interval)
                if (Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0) {
                    phase.snapTo(0f)
                    phase.animateTo(1f, tween(duration, easing = LinearEasing))
                }
            }
        }
    }
    Box(Modifier.fillMaxWidth().onGloballyPositioned { visible = !it.boundsInWindow().isEmpty }.graphicsLayer { translationX = sin(phase.value * 8f * PI).toFloat() * (1-phase.value) * amplitude.toPx() }) {
        Button(onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().height(68.dp),
            shape = MaterialTheme.shapes.large, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
            Text("ϟ    Сгенерировать мем", style = MaterialTheme.typography.titleMedium)
        }
        Canvas(Modifier.matchParentSize()) {
            val sweep = shimmer.value
            if (enabled && sweep > 0f && sweep < 1f) {
                val x = size.width * (1.5f*sweep-.25f)
                drawRoundRect(androidx.compose.ui.graphics.Brush.linearGradient(
                    listOf(Color.Transparent,Color.White.copy(alpha=.15f),Color.Transparent),
                    Offset(x-size.width*.14f,0f),Offset(x+size.width*.14f,size.height*.3f)),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(24.dp.toPx()))
            }
            val p = phase.value
            if (enabled && p > 0f && p < 1f) repeat(16) {
                val a = it * PI / 8
                val origin = Offset(if (it % 2 == 0) size.width*.1f else size.width*.9f, size.height*.5f)
                val direction = Offset(cos(a).toFloat(), sin(a).toFloat())
                drawLine(sparkColor.copy(alpha = 1-p), origin + direction*(p*32.dp.toPx()), origin + direction*((p*32+4).dp.toPx()), 2.dp.toPx())
            }
        }
    }
}



