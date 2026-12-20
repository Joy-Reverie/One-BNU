package io.github.joyreverie.onebnu.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.joyreverie.onebnu.ui.glass.LocalGlass
import io.github.joyreverie.onebnu.ui.glass.Rim
import io.github.joyreverie.onebnu.ui.glass.glassKnob
import kotlin.math.roundToInt

/** 0 到 1 的滑杆。经典风格是 Material 的，玻璃风格的滑块与开关同一种质感，按住时稍微鼓起来。 */
@Composable
fun BnuSlider(value: Float, onValueChange: (Float) -> Unit, description: String, modifier: Modifier = Modifier) {
    val glass = LocalGlass.current
    if (glass == null) {
        Slider(value, onValueChange, modifier.semantics { contentDescription = description })
        return
    }
    val change by rememberUpdatedState(onValueChange)
    var width by remember { mutableIntStateOf(0) }
    var held by remember { mutableStateOf(false) }
    val lift by animateFloatAsState(if (held) 1.14f else 1f, spring(dampingRatio = 0.55f, stiffness = 420f), label = "thumb")
    val on = MaterialTheme.colorScheme.primary
    val off = MaterialTheme.colorScheme.onSurface.copy(alpha = if (glass.dark) 0.22f else 0.17f)
    // 滑块压在轨道上，要不透明，否则轨道会从里面透出来
    val thumb = if (glass.dark) Color(0xFFE4E7EE) else Color.White
    val at = value.coerceIn(0f, 1f)
    Box(
        modifier
            .fillMaxWidth()
            .height(44.dp)
            .onSizeChanged { width = it.width }
            .semantics {
                contentDescription = description
                progressBarRangeInfo = ProgressBarRangeInfo(at, 0f..1f)
                setProgress { change(it.coerceIn(0f, 1f)); true }
            }
            .pointerInput(Unit) {
                val half = THUMB_WIDTH.toPx() / 2
                fun report(x: Float) = change(((x - half) / (size.width - half * 2).coerceAtLeast(1f)).coerceIn(0f, 1f))
                awaitEachGesture {
                    val down = awaitFirstDown()
                    held = true
                    try {
                        report(down.position.x)
                        down.consume()
                        horizontalDrag(down.id) { report(it.position.x); it.consume() }
                    } finally {
                        held = false
                    }
                }
            }
            .drawWithCache {
                val bar = Size(size.width, 8.dp.toPx())
                val round = CornerRadius(bar.height / 2)
                val groove = Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.14f), Color.Transparent), endY = bar.height * 0.6f)
                val rim = Rim(glass, bar, bar.height / 2, 1.dp.toPx())
                onDrawBehind {
                    translate(0f, (size.height - bar.height) / 2) {
                        val half = THUMB_WIDTH.toPx() / 2
                        drawRoundRect(off, size = bar, cornerRadius = round)
                        drawRoundRect(on, Offset.Zero, Size(half + (bar.width - half * 2) * at, bar.height), round)
                        drawRoundRect(groove, size = bar, cornerRadius = round)
                        rim.draw(this, bar)
                    }
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .offset { IntOffset(((width - THUMB_WIDTH.toPx()) * at).roundToInt(), 0) }
                .graphicsLayer { scaleX = lift; scaleY = lift }
                .size(THUMB_WIDTH, 26.dp)
                .glassKnob { drawRect(thumb) },
        )
    }
}

private val THUMB_WIDTH = 40.dp
