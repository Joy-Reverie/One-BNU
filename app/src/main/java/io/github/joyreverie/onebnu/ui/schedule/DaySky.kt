package io.github.joyreverie.onebnu.ui.schedule

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.joyreverie.onebnu.ui.glass.LocalGlass
import io.github.joyreverie.onebnu.ui.glass.Rim
import io.github.joyreverie.onebnu.ui.theme.LocalDarkTheme

/**
 * 课表的底：一天从上到下是上午、下午、晚上三块天色，晨光偏暖、午后清蓝、入夜偏紫。
 * 一眼能看出课在一天里的哪一段，又不用给每个空格子都画一个框。
 *
 * 颜色都压得很淡，课程块盖在上面照常清楚。它画在分页之外，左右切周时不动，也不随翻页重画。
 */
internal enum class DayPart(val first: Int, val last: Int) {
    MORNING(1, 4),
    AFTERNOON(5, 8),
    EVENING(9, 12),
}

/** 一块天色：从 [top] 到 [bottom]，[light] 是日光或月光，圆心按宽高的比例。 */
private class Sky(val top: Color, val bottom: Color, val light: Color, val cx: Float, val cy: Float)

private fun skyOf(part: DayPart, dark: Boolean): Sky = when (part) {
    DayPart.MORNING ->
        if (dark) Sky(Color(0xFF4A3F49), Color(0xFF2A3B56), Color(0xFFDCA070), 0.10f, 0f)
        else Sky(Color(0xFFFFEEDD), Color(0xFFEAF3FF), Color(0xFFFFD9AE), 0.10f, 0f)
    DayPart.AFTERNOON ->
        if (dark) Sky(Color(0xFF27486C), Color(0xFF2B3861), Color(0xFF6FB4EA), 0.90f, 0.05f)
        else Sky(Color(0xFFD6ECFF), Color(0xFFE6ECFF), Color(0xFFAEDDFF), 0.90f, 0.05f)
    DayPart.EVENING ->
        if (dark) Sky(Color(0xFF323064), Color(0xFF1B1E42), Color(0xFF9C93E8), 0.80f, 0.10f)
        else Sky(Color(0xFFE8E4FF), Color(0xFFD3DBFB), Color(0xFFFAF7FF), 0.80f, 0.10f)
}

/** 画在整块网格底下；[gutter] 是左侧节次刻度的宽度，天色从它右边开始。 */
@Composable
internal fun Modifier.daySky(rowHeight: Dp, gutter: Dp): Modifier {
    val glass = LocalGlass.current
    val dark = LocalDarkTheme.current
    val tint = glass?.glow ?: MaterialTheme.colorScheme.primary
    val outline = MaterialTheme.colorScheme.outlineVariant
    return drawWithCache {
        val row = rowHeight.roundToPx().toFloat()
        val left = gutter.roundToPx().toFloat()
        val gap = GAP.toPx()
        val radius = PANEL_RADIUS.toPx()
        val hair = 1.dp.toPx()
        val column = (size.width - left) / 7
        // 玻璃风格底下已经有一层柔光，天色薄一点，让它透上来
        val strength = if (glass != null) 0.58f else if (dark) 0.62f else 0.72f
        val line = Color.White.copy(alpha = if (dark) 0.045f else 0.50f)
        val strong = Color.White.copy(alpha = if (dark) 0.10f else 0.90f)
        val panels = DayPart.entries.map { part ->
            val area = Size(
                (size.width - left - gap * 2).coerceAtLeast(0f),
                (row * (part.last - part.first + 1) - gap * 2).coerceAtLeast(0f),
            )
            val sky = skyOf(part, dark)
            // 各块带一点所选色系；晨光是暖色，掺进冷色会发灰，不掺
            fun soft(c: Color) = lerp(c, tint, if (part == DayPart.MORNING) 0f else 0.06f).copy(alpha = strength)
            Panel(
                at = Offset(left + gap, row * (part.first - 1) + gap),
                area = area,
                part = part,
                body = Brush.verticalGradient(
                    0f to soft(sky.top),
                    1f to soft(sky.bottom),
                    endY = area.height.coerceAtLeast(1f),
                ),
                light = Brush.radialGradient(
                    0f to sky.light.copy(alpha = if (dark) 0.20f else 0.50f),
                    0.5f to sky.light.copy(alpha = if (dark) 0.06f else 0.17f),
                    1f to sky.light.copy(alpha = 0f),
                    center = Offset(area.width * sky.cx, area.height * sky.cy),
                    radius = (area.width * 0.55f).coerceAtLeast(1f),
                ),
                rim = glass?.let { Rim(it, area, radius, hair) },
            )
        }
        onDrawBehind {
            panels.forEach { p ->
                if (p.area.isEmpty()) return@forEach
                translate(p.at.x, p.at.y) {
                    val corner = CornerRadius(radius)
                    drawRoundRect(p.body, size = p.area, cornerRadius = corner)
                    drawRoundRect(p.light, size = p.area, cornerRadius = corner)
                    // 列线从头到尾一样淡；行线在两节一大节的交界处重一档，顺着它就能对到左边的时间
                    for (day in 1..6) {
                        val x = column * day - gap
                        drawLine(line, Offset(x, radius / 2), Offset(x, p.area.height - radius / 2), hair)
                    }
                    for (period in p.part.first until p.part.last) {
                        val y = row * (period - p.part.first + 1) - gap
                        drawLine(if (period % 2 == 0) strong else line, Offset(radius / 2, y), Offset(p.area.width - radius / 2, y), hair)
                    }
                    if (p.rim != null) {
                        p.rim.draw(this, p.area)
                    } else {
                        drawRoundRect(outline, size = p.area, cornerRadius = corner, alpha = 0.5f, style = Stroke(hair))
                    }
                }
            }
        }
    }
}

private class Panel(
    val at: Offset,
    val area: Size,
    val part: DayPart,
    val body: Brush,
    val light: Brush,
    val rim: Rim?,
)

/**
 * 「今天」这一列：每段天色里各一条带主题色的薄玻璃，上浓下淡，外加一圈细边。
 * 底下的天色仍透得出来，只比旁边深一点；用纯白会像缺了一块，直接用主色（偏深）又会发灰。
 */
@Composable
internal fun Modifier.todayLane(rowHeight: Dp): Modifier {
    val dark = LocalDarkTheme.current
    val colors = MaterialTheme.colorScheme
    // 经典风格没有现成的光色，把主色按比例提亮；兑白会发灰
    val glow = LocalGlass.current?.glow ?: if (dark) colors.primary else colors.primary.brightened()
    return drawWithCache {
        val row = rowHeight.roundToPx().toFloat()
        val gap = GAP.toPx()
        val hair = 1.dp.toPx()
        val bands = DayPart.entries.map { part ->
            val top = row * (part.first - 1) + gap
            val height = (row * (part.last - part.first + 1) - gap * 2).coerceAtLeast(1f)
            fun fade(from: Float, to: Float) =
                Brush.verticalGradient(0f to glow.copy(alpha = from), 1f to glow.copy(alpha = to), startY = top, endY = top + height)
            Lane(top, height, if (dark) fade(0.20f, 0.07f) else fade(0.22f, 0.06f), if (dark) fade(0.34f, 0.10f) else fade(0.42f, 0.12f))
        }
        onDrawBehind {
            val corner = CornerRadius(LANE_RADIUS.toPx())
            val width = size.width - gap * 2
            bands.forEach { b ->
                drawRoundRect(b.fill, Offset(gap, b.top), Size(width, b.height), corner)
                drawRoundRect(
                    b.edge,
                    Offset(gap + hair / 2, b.top + hair / 2),
                    Size(width - hair, (b.height - hair).coerceAtLeast(0f)),
                    corner,
                    style = Stroke(hair),
                )
            }
        }
    }
}

/** 色相不变，明度提到最高一档。 */
private fun Color.brightened(): Color {
    val k = 0.96f / maxOf(red, green, blue, 0.01f)
    return Color(red * k, green * k, blue * k)
}

private class Lane(val top: Float, val height: Float, val fill: Brush, val edge: Brush)

/** 与课程块四周留的空一致，面板的边和课程块的边才对得齐。 */
private val GAP = 1.5.dp
private val PANEL_RADIUS = 14.dp
private val LANE_RADIUS = 10.dp
