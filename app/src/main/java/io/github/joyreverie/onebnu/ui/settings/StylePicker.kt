package io.github.joyreverie.onebnu.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.joyreverie.onebnu.core.store.ColorTheme
import io.github.joyreverie.onebnu.core.store.VisualStyle
import io.github.joyreverie.onebnu.ui.theme.LocalDarkTheme

/** 界面风格二选一：每种风格画一张小样，颜色跟着当前色系与深浅色走，点一下整个应用就地换装。 */
@Composable
internal fun StylePicker(selected: VisualStyle, theme: ColorTheme, onSelect: (VisualStyle) -> Unit) {
    Text("界面风格", style = MaterialTheme.typography.bodyMedium)
    Spacer(Modifier.height(8.dp))
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        VisualStyle.entries.forEach { style ->
            StyleTile(style, theme, style == selected, Modifier.weight(1f)) { onSelect(style) }
        }
    }
}

@Composable
private fun StyleTile(style: VisualStyle, theme: ColorTheme, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val dark = LocalDarkTheme.current
    val primary = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(18.dp)
    val ring by animateColorAsState(if (selected) primary else MaterialTheme.colorScheme.outlineVariant, label = "ring")
    Column(
        modifier
            .clip(shape)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .border(if (selected) 2.dp else 1.dp, ring, shape)
            .padding(6.dp),
    ) {
        Canvas(Modifier.fillMaxWidth().height(92.dp).clip(RoundedCornerShape(13.dp))) {
            when (style) {
                VisualStyle.CLASSIC -> classicSample(primary, dark)
                VisualStyle.LIQUID_GLASS -> glassSample(primary, Color(theme.glow()), dark)
            }
        }
        Text(
            style.label,
            Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) primary else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

private fun DrawScope.classicSample(primary: Color, dark: Boolean) {
    val card = if (dark) Color(0xFF1D222B) else Color.White
    drawRect(if (dark) Color(0xFF0E1116) else Color(0xFFEFF2F8))
    val m = 9.dp.toPx()
    val w = size.width - m * 2
    drawRoundRect(primary, Offset(m, m), Size(w, 22.dp.toPx()), CornerRadius(6.dp.toPx()))
    drawRoundRect(card, Offset(m, m + 28.dp.toPx()), Size(w, 24.dp.toPx()), CornerRadius(6.dp.toPx()))
    val bar = 20.dp.toPx()
    drawRect(card, Offset(0f, size.height - bar), Size(size.width, bar))
    dots(primary, size.height - bar / 2, 0f, size.width)
}

private fun DrawScope.glassSample(primary: Color, glow: Color, dark: Boolean) {
    val base = if (dark) Color(0xFF0A0D13) else lerp(Color.White, glow, 0.08f)
    drawRect(base)
    fun spot(color: Color, x: Float, y: Float) = drawRect(
        Brush.radialGradient(
            listOf(color.copy(alpha = if (dark) 0.42f else 0.50f), color.copy(alpha = 0f)),
            center = Offset(size.width * x, size.height * y),
            radius = size.width * 0.62f,
        ),
    )
    spot(glow, 0.05f, 0.1f)
    spot(lerp(glow, Color(0xFF5CC8FF), 0.6f), 1f, 0.35f)
    spot(lerp(glow, Color(0xFFA493FF), 0.6f), 0.2f, 1f)
    val m = 9.dp.toPx()
    val w = size.width - m * 2
    val fill = Color.White.copy(alpha = if (dark) 0.10f else 0.55f)
    fun pane(at: Offset, s: Size, r: Float, color: Color = fill) {
        drawRoundRect(color, at, s, CornerRadius(r))
        drawRoundRect(
            Brush.linearGradient(
                listOf(Color.White.copy(alpha = if (dark) 0.45f else 1f), Color.White.copy(alpha = 0.12f), Color.White.copy(alpha = 0.5f)),
                start = at,
                end = at + Offset(s.width, s.height),
            ),
            at, s, CornerRadius(r), style = Stroke(1.dp.toPx()),
        )
    }
    pane(Offset(m, m), Size(w, 22.dp.toPx()), 9.dp.toPx(), primary.copy(alpha = 0.85f))
    pane(Offset(m, m + 28.dp.toPx()), Size(w, 24.dp.toPx()), 9.dp.toPx())
    val bar = 20.dp.toPx()
    val inset = m * 1.7f
    val top = size.height - bar - 6.dp.toPx()
    pane(Offset(inset, top), Size(size.width - inset * 2, bar), bar / 2, Color.White.copy(alpha = if (dark) 0.16f else 0.70f))
    dots(primary, top + bar / 2, inset, size.width - inset)
}

/** 底栏上的四个圆点，第一个是选中项。 */
private fun DrawScope.dots(primary: Color, y: Float, left: Float, right: Float) {
    val cell = (right - left) / 4
    repeat(4) { i ->
        drawCircle(
            if (i == 0) primary else primary.copy(alpha = 0.28f),
            radius = (if (i == 0) 4.5f else 3f) * density,
            center = Offset(left + cell * (i + 0.5f), y),
        )
    }
}
