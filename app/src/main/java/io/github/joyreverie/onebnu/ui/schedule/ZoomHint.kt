package io.github.joyreverie.onebnu.ui.schedule

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.joyreverie.onebnu.ui.glass.Capsule
import io.github.joyreverie.onebnu.ui.glass.LocalGlass
import io.github.joyreverie.onebnu.ui.glass.liquidGlass
import kotlin.math.roundToInt

/**
 * 双指缩放课表时浮在屏幕下方正中的提示：一段刻度条加百分比，条上的小点是 100% 的位置。
 * 只用来看，不接管触摸，底下的课照常能点。
 */
@Composable
internal fun ZoomHint(visible: Boolean, zoom: Float, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(tween(120)) + scaleIn(spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium), initialScale = 0.86f),
        exit = fadeOut(tween(220)) + scaleOut(tween(220), targetScale = 0.94f),
    ) {
        ZoomPill(zoom)
    }
}

@Composable
private fun ZoomPill(zoom: Float) {
    val glass = LocalGlass.current
    val colors = MaterialTheme.colorScheme
    // 底下就是课程文字，底色要完全不透明，数字才读得清
    val body = if (glass != null) {
        Modifier
            .shadow(10.dp, Capsule, clip = false, ambientColor = glass.shadow, spotColor = glass.shadow)
            .liquidGlass(backdrop = null, tint = glass.solidTint.copy(alpha = 1f))
    } else {
        Modifier.shadow(6.dp, Capsule).background(colors.surfaceContainerHigh, Capsule)
    }
    Row(
        // 四周留出投影的位置，淡入淡出时才不会被裁成方角
        Modifier.padding(16.dp).then(body).height(44.dp).padding(start = 20.dp, end = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val track = colors.onSurface.copy(alpha = 0.14f)
        val mark = colors.onSurface.copy(alpha = 0.40f)
        val fill = colors.primary
        Canvas(Modifier.size(84.dp, 12.dp)) {
            val thick = 5.dp.toPx()
            val from = thick / 2
            val length = size.width - thick
            val y = size.height / 2
            fun at(value: Float) = Offset(from + length * ScheduleLayout.zoomFraction(value), y)
            drawLine(track, Offset(from, y), Offset(from + length, y), thick, StrokeCap.Round)
            drawLine(fill, Offset(from, y), at(zoom), thick, StrokeCap.Round)
            // 原大小的记号：填过去之后换成反色，仍看得见
            drawCircle(if (zoom > 1.02f) colors.onPrimary else mark, 1.4.dp.toPx(), at(1f))
        }
        Text(
            "${(zoom * 100).roundToInt()}%",
            Modifier.widthIn(min = 48.dp),
            // 数字等宽，缩放途中胶囊不会左右抖
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurface,
            textAlign = TextAlign.End,
            maxLines = 1,
        )
    }
}
