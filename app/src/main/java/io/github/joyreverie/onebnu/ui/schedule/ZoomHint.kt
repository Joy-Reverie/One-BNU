package io.github.joyreverie.onebnu.ui.schedule

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.joyreverie.onebnu.ui.glass.Backdrop
import io.github.joyreverie.onebnu.ui.glass.Capsule
import io.github.joyreverie.onebnu.ui.glass.LocalGlass
import io.github.joyreverie.onebnu.ui.glass.Rim
import io.github.joyreverie.onebnu.ui.glass.backdropSource
import io.github.joyreverie.onebnu.ui.glass.liquidGlass
import io.github.joyreverie.onebnu.ui.glass.rememberBackdrop
import kotlin.math.roundToInt

/**
 * 双指缩放课表时，在 [content] 下方正中浮出一枚只有刻度条的胶囊，条正中的小点是 100% 的位置。
 * 玻璃风格下它是真玻璃，课表从底下透过来。只用来看，不接管触摸，底下的课照常能点。
 * [bottom] 是胶囊离底边的距离。
 */
@Composable
internal fun ZoomHintHost(
    visible: Boolean,
    zoom: Float,
    bottom: Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val shown = remember { MutableTransitionState(false) }
    shown.targetState = visible
    val backdrop = rememberBackdrop()
    // 只在提示露面（含淡出）时录课表的画面，平时翻周、滚动不多花一次绘制
    val live = shown.currentState || shown.targetState
    Box(modifier) {
        Box(Modifier.fillMaxSize().backdropSource(backdrop.takeIf { live })) { content() }
        AnimatedVisibility(
            visibleState = shown,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = (bottom - SHADOW_ROOM).coerceAtLeast(0.dp)),
            enter = fadeIn(tween(120)) + scaleIn(spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium), initialScale = 0.86f),
            exit = fadeOut(tween(220)) + scaleOut(tween(220), targetScale = 0.94f),
        ) {
            ZoomPill(zoom, backdrop)
        }
    }
}

/** 胶囊四周留给投影的位置，淡入淡出时投影才不会被裁成方角。 */
private val SHADOW_ROOM = 16.dp

@Composable
private fun ZoomPill(zoom: Float, backdrop: Backdrop?) {
    val glass = LocalGlass.current
    val colors = MaterialTheme.colorScheme
    val body = when {
        glass == null -> Modifier.shadow(6.dp, Capsule).background(colors.surfaceContainerHigh, Capsule)
        backdrop != null -> Modifier.liquidGlass(backdrop)
        // 画不了真玻璃的设备：底色要完全不透明，投影才不会从里面透出来
        else -> Modifier
            .shadow(10.dp, Capsule, clip = false, ambientColor = glass.shadow, spotColor = glass.shadow)
            .liquidGlass(backdrop = null, tint = glass.solidTint.copy(alpha = 1f))
    }
    val groove = colors.onSurface.copy(alpha = if (glass?.dark == true) 0.22f else 0.16f)
    val fill = colors.primary
    val mark = colors.onSurface.copy(alpha = 0.45f)
    val markOnFill = colors.onPrimary
    Box(
        Modifier
            .padding(SHADOW_ROOM)
            .then(body)
            .semantics { contentDescription = "课表缩放 ${(zoom * 100).roundToInt()}%" }
            .padding(horizontal = 20.dp, vertical = 15.dp)
            .size(128.dp, 10.dp)
            .drawWithCache {
                val r = size.height / 2
                val round = CornerRadius(r)
                fun at(value: Float) = r + (size.width - r * 2) * ScheduleLayout.zoomFraction(value)
                // 槽是凹下去的，上沿压一点暗；填充是一道水，上沿透出色系的光色
                val hollow = Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.14f), Color.Transparent), endY = r * 1.2f)
                val water = glass?.let { Brush.verticalGradient(listOf(lerp(fill, it.glow, 0.55f), fill), endY = size.height) } ?: SolidColor(fill)
                val rim = glass?.let { Rim(it, size, r, 1.dp.toPx()) }
                val filled = Size(at(zoom) + r, size.height)
                val middle = Offset(at(1f), r)
                val dot = 1.8.dp.toPx()
                onDrawBehind {
                    drawRoundRect(groove, cornerRadius = round)
                    if (glass != null) drawRoundRect(hollow, cornerRadius = round)
                    drawRoundRect(water, size = filled, cornerRadius = round)
                    rim?.draw(this)
                    // 原大小的记号；水漫过去之后换成反色，仍看得见
                    drawCircle(if (filled.width > middle.x + dot) markOnFill else mark, dot, middle)
                }
            },
    )
}
