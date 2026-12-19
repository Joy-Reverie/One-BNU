package io.github.joyreverie.onebnu.ui.glass

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.tanh
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * 玻璃控件被按住时的手感：鼓起来一点、指尖底下亮起一团光，按着拖会朝手指方向拉长，松手弹回。
 * 只旁听触摸、从不消费，里面的点击照常生效；动画只改图层与绘制，不重组。经典风格下什么也不做。
 *
 * 轻点一下也要看得见：先把鼓起的动画走完再回弹，不会因为抬手太快而一闪而过。
 */
@Composable
fun Modifier.glassTouch(grow: Float = 1.10f, radius: Dp = 999.dp, enabled: Boolean = true): Modifier {
    val glass = LocalGlass.current ?: return this
    if (!enabled) return this
    val scope = rememberCoroutineScope()
    val press = remember { Animatable(0f) }
    val pull = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    var point by remember { mutableStateOf(Offset.Zero) }
    val light = if (glass.dark) Color.White else glass.glow
    return this
        .graphicsLayer {
            val p = press.value
            val limit = 9.dp.toPx()
            val dx = pull.value.x / limit
            val dy = pull.value.y / limit
            val base = 1f + (grow - 1f) * p
            // 往哪边拉就沿哪边伸长，另一边收一点，体积看着不变
            scaleX = base * (1f + 0.10f * abs(dx) - 0.05f * abs(dy))
            scaleY = base * (1f + 0.10f * abs(dy) - 0.05f * abs(dx))
            translationX = pull.value.x * 0.6f
            translationY = pull.value.y * 0.6f
        }
        .drawWithContent {
            drawContent()
            val p = press.value.coerceIn(0f, 1f)
            if (p > 0.01f) {
                val r = radius.toPx().coerceAtMost(size.minDimension / 2)
                val reach = (size.minDimension * 1.1f).coerceAtLeast(1f)
                drawRoundRect(
                    Brush.radialGradient(
                        listOf(light.copy(alpha = (if (glass.dark) 0.34f else 0.36f) * p), light.copy(alpha = 0f)),
                        center = point,
                        radius = reach,
                    ),
                    cornerRadius = CornerRadius(r),
                )
            }
        }
        .pointerInput(Unit) {
            var swell: Job? = null
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                point = down.position
                swell = scope.launch { press.animateTo(1f, tween(110)) }
                val limit = 9.dp.toPx()
                try {
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val now = event.changes.firstOrNull { it.id == down.id } ?: break
                        // 列表或翻页接管了这次拖动，就松开，别让格子跟着手指歪
                        val after = awaitPointerEvent(PointerEventPass.Final).changes.firstOrNull { it.id == down.id }
                        if (after != null && after.isConsumed && after.position != after.previousPosition) break
                        point = now.position
                        val d = now.position - down.position
                        scope.launch { pull.snapTo(Offset(soft(d.x, limit), soft(d.y, limit))) }
                    } while (now.pressed)
                } finally {
                    val rising = swell
                    scope.launch {
                        rising?.join()
                        press.animateTo(0f, spring(dampingRatio = 0.42f, stiffness = 320f))
                    }
                    scope.launch { pull.animateTo(Offset.Zero, spring(dampingRatio = 0.45f, stiffness = 340f)) }
                }
            }
        }
}

/** 软限位：一开始跟手，越拉越紧，永远不超过 [limit]。 */
internal fun soft(distance: Float, limit: Float): Float = limit * tanh(distance / (limit * 6f))

/** 胶囊或圆角矩形在给定短边下的实际圆角。 */
internal fun cornerOf(radius: Float, w: Float, h: Float): Float = radius.coerceAtMost(min(w, h) / 2)
