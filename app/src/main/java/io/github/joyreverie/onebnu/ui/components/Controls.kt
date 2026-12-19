package io.github.joyreverie.onebnu.ui.components

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.DrawTransform
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.joyreverie.onebnu.ui.glass.Capsule
import io.github.joyreverie.onebnu.ui.glass.GlassStyle
import io.github.joyreverie.onebnu.ui.glass.GlassTier
import io.github.joyreverie.onebnu.ui.glass.LensEffect
import io.github.joyreverie.onebnu.ui.glass.LocalBackdrop
import io.github.joyreverie.onebnu.ui.glass.LocalGlass
import io.github.joyreverie.onebnu.ui.glass.Rim
import io.github.joyreverie.onebnu.ui.glass.castLayer
import io.github.joyreverie.onebnu.ui.glass.glassKnob
import io.github.joyreverie.onebnu.ui.glass.glassTouch
import io.github.joyreverie.onebnu.ui.glass.liquidGlass
import io.github.joyreverie.onebnu.ui.glass.pearl
import io.github.joyreverie.onebnu.ui.theme.LocalAccents
import kotlin.math.abs
import kotlinx.coroutines.launch

/*
 * 会随界面风格换样子的基础控件。经典风格一律转交 Material 原件，参数与原来的写法相同；
 * 玻璃风格用半透明底 + 高光边自己画。页面里该用这几个，而不是直接用 Material 的。
 */

/** 顶栏的刷新按钮：玻璃风格下点一次图标转一圈，看得出点到了；经典风格与原来一样。 */
@Composable
fun BnuRefreshAction(description: String, onClick: () -> Unit, enabled: Boolean = true) {
    val spin = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val glass = LocalGlass.current != null
    IconButton(
        onClick = {
            onClick()
            if (glass) scope.launch { spin.animateTo(spin.targetValue + 360f, spring(dampingRatio = 0.78f, stiffness = 70f)) }
        },
        enabled = enabled,
    ) {
        Icon(Icons.Filled.Refresh, description, Modifier.graphicsLayer { rotationZ = spin.value })
    }
}

/** 主按钮。[shape] 只对经典风格有效，玻璃风格一律是胶囊。 */
@Composable
fun BnuButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.shape,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit,
) {
    if (LocalGlass.current == null) {
        Button(onClick, modifier, enabled, shape, contentPadding = contentPadding, content = content)
        return
    }
    val ink = if (enabled) Color.White else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    val hero = LocalAccents.current.heroGradient
    val flat = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    GlassButton(onClick, modifier, enabled, ink, contentPadding, depth = 0.6f, content = content) {
        if (enabled) drawRect(hero) else drawRect(flat)
    }
}

/** 次要按钮。 */
@Composable
fun BnuOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.outlinedShape,
    content: @Composable RowScope.() -> Unit,
) {
    if (LocalGlass.current == null) {
        OutlinedButton(onClick, modifier, enabled, shape, content = content)
        return
    }
    GlassPearlButton(onClick, modifier, enabled, ButtonDefaults.ContentPadding, content = content)
}

/** 标题栏右侧那类小按钮。经典风格是纯文字按钮，玻璃风格是一颗小胶囊。 */
@Composable
fun BnuCompactButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    if (LocalGlass.current == null) {
        TextButton(onClick, modifier, enabled, contentPadding = PaddingValues(horizontal = 8.dp), content = content)
        return
    }
    GlassPearlButton(
        onClick, modifier, enabled, PaddingValues(start = 10.dp, end = 13.dp),
        minWidth = 48.dp, minHeight = 32.dp, grow = 1.10f, content = content,
    )
}

/** 只有一个图标的圆按钮，用在页面里（顶栏的不用它）。经典风格是普通图标按钮。 */
@Composable
fun BnuRoundButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    if (LocalGlass.current == null) {
        IconButton(onClick, modifier, enabled, content = content)
        return
    }
    GlassPearlButton(
        onClick, modifier, enabled, PaddingValues(0.dp),
        minWidth = 36.dp, minHeight = 36.dp, grow = 1.14f,
    ) { Box(Modifier.size(20.dp), contentAlignment = Alignment.Center, propagateMinConstraints = true) { content() } }
}

/** 不带颜色的玻璃按钮，字用主色。 */
@Composable
private fun GlassPearlButton(
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    contentPadding: PaddingValues,
    minWidth: Dp = 64.dp,
    minHeight: Dp = 44.dp,
    grow: Float = 1.05f,
    content: @Composable RowScope.() -> Unit,
) {
    val glass = LocalGlass.current ?: return
    val ink = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    val fill = if (enabled) glass.pearl else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)
    GlassButton(onClick, modifier, enabled, ink, contentPadding, 0.8f, minWidth, minHeight, grow, content) { drawRect(fill) }
}

@Composable
private fun GlassButton(
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    ink: Color,
    contentPadding: PaddingValues,
    depth: Float,
    minWidth: Dp = 64.dp,
    minHeight: Dp = 44.dp,
    grow: Float = 1.05f,
    content: @Composable RowScope.() -> Unit,
    fill: DrawScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    CompositionLocalProvider(LocalContentColor provides ink) {
        ProvideTextStyle(MaterialTheme.typography.labelLarge) {
            Row(
                modifier
                    .minimumInteractiveComponentSize()
                    .glassTouch(grow, enabled = enabled)
                    .glassKnob(if (enabled) depth else 0.3f, raised = enabled, fill = fill)
                    .clip(Capsule)
                    .clickable(source, ripple(), enabled, role = Role.Button, onClick = onClick)
                    .defaultMinSize(minWidth, minHeight)
                    .padding(contentPadding),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                content = content,
            )
        }
    }
}

/** 筛选片。[containerColor] 只给经典风格的未选中态换底色。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BnuFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = Color.Transparent,
) {
    val glass = LocalGlass.current
    if (glass == null) {
        FilterChip(
            selected = selected,
            onClick = onClick,
            label = label,
            modifier = modifier,
            colors = FilterChipDefaults.filterChipColors(containerColor = containerColor),
        )
        return
    }
    val source = remember { MutableInteractionSource() }
    val fill by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary else glass.pearl,
        tween(200),
        label = "chip",
    )
    val ink by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        tween(200),
        label = "chipInk",
    )
    CompositionLocalProvider(LocalContentColor provides ink) {
        ProvideTextStyle(MaterialTheme.typography.labelLarge) {
            Box(
                modifier
                    .glassTouch(1.08f)
                    .glassKnob(if (selected) 0.5f else 0.7f) { drawRect(fill) }
                    .clip(Capsule)
                    .selectable(selected, source, ripple(), role = Role.Checkbox, onClick = onClick)
                    .heightIn(min = 36.dp)
                    .padding(horizontal = 15.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center,
            ) { label() }
        }
    }
}

private val TRACK_W = 52.dp
private val TRACK_H = 30.dp
private val THUMB_W = 29.dp
private val THUMB_PAD = 3.dp

/**
 * 整行可点、行尾带开关的那种行，用它代替 `clip`：经典风格裁成圆角；
 * 玻璃风格的滑块浮起来会略微超出行的边界，四周留出余量，不能贴着边切平。
 */
@Composable
fun Modifier.switchRowClip(): Modifier = clip(if (LocalGlass.current == null) RoundedCornerShape(12.dp) else RoomyShape)

private object RoomyShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Rectangle(size.toRect().inflate(with(density) { 14.dp.toPx() }))
}

/** 开关，可点也可左右拖。[onCheckedChange] 为 null 时只显示状态，点击由外层整行处理。 */
@Composable
fun BnuSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val glass = LocalGlass.current
    if (glass == null) {
        Switch(checked, onCheckedChange, modifier, enabled = enabled)
        return
    }
    val scope = rememberCoroutineScope()
    val at = remember { Animatable(if (checked) 1f else 0f) }
    val lift = remember { Animatable(0f) }
    var dragging by remember { mutableStateOf(false) }
    val state by rememberUpdatedState(checked)
    // 不论是点开关还是点整行，滑块都先浮成一颗透镜、滑过去、再落回来
    LaunchedEffect(checked) {
        val goal = if (checked) 1f else 0f
        if (dragging || at.targetValue == goal) return@LaunchedEffect
        launch {
            lift.animateTo(1f, tween(130))
            lift.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = 190f))
        }
        at.animateTo(goal, spring(dampingRatio = 0.70f, stiffness = 260f))
    }
    val density = LocalDensity.current
    val travel = with(density) { (TRACK_W - THUMB_W - THUMB_PAD * 2).toPx() }
    val off = MaterialTheme.colorScheme.onSurface.copy(alpha = if (glass.dark) 0.22f else 0.15f)
    val on = MaterialTheme.colorScheme.primary
    val source = remember { MutableInteractionSource() }
    Box(
        modifier
            .then(
                if (onCheckedChange != null) {
                    Modifier
                        .minimumInteractiveComponentSize()
                        .toggleable(checked, source, indication = null, enabled, Role.Switch, onCheckedChange)
                        .draggable(
                            rememberDraggableState { dx -> scope.launch { at.snapTo((at.value + dx / travel).coerceIn(0f, 1f)) } },
                            Orientation.Horizontal,
                            enabled = enabled,
                            onDragStarted = {
                                dragging = true
                                scope.launch { lift.animateTo(1f, tween(110)) }
                            },
                            onDragStopped = {
                                dragging = false
                                val next = at.value > 0.5f
                                if (next != state) onCheckedChange(next)
                                scope.launch { at.animateTo(if (next) 1f else 0f, spring(dampingRatio = 0.70f, stiffness = 260f)) }
                                scope.launch { lift.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = 190f)) }
                            },
                        )
                } else {
                    Modifier
                },
            )
            .alpha(if (enabled) 1f else 0.42f)
            .requiredSize(TRACK_W, TRACK_H)
            .drawWithCache {
                val round = CornerRadius(size.height / 2)
                val rim = Rim(glass, size, size.height / 2, 1.dp.toPx())
                val groove = Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.16f), Color.Transparent), endY = size.height * 0.45f)
                // 浮起时的最大尺寸；透镜按它建一次，平时缩着画
                val full = Size(THUMB_W.toPx() * 1.34f, (TRACK_H - THUMB_PAD * 2).toPx() * 1.46f)
                val lens = thumbLens(glass, full)
                val cast = castLayer(glass, full)
                val bead = Rim(glass, full, full.height / 2, 1.dp.toPx(), bezel = true)
                val hole = Path()
                fun DrawScope.track(p: Float) {
                    drawRoundRect(off, cornerRadius = round)
                    drawRoundRect(on, cornerRadius = round, alpha = p)
                    drawRoundRect(groove, cornerRadius = round)
                    rim.draw(this, this@drawWithCache.size)
                }
                onDrawBehind {
                    val p = at.value.coerceIn(0f, 1f)
                    val up = lift.value.coerceIn(0f, 1.15f)
                    val shown = up.coerceAtMost(1f)
                    val stretch = (abs(at.velocity) * 0.018f).coerceAtMost(0.16f)
                    val w = THUMB_W.toPx() * (1f + 0.34f * up) * (1f + stretch)
                    val h = (TRACK_H - THUMB_PAD * 2).toPx() * (1f + 0.46f * up) * (1f - stretch * 0.5f)
                    val cx = THUMB_PAD.toPx() + THUMB_W.toPx() / 2 + travel * at.value
                    val box = Rect(Offset(cx - w / 2, (size.height - h) / 2), Size(w, h))
                    hole.rewind()
                    hole.addRoundRect(RoundRect(box, CornerRadius(h / 2)))
                    clipPath(hole, ClipOp.Difference) { track(p) }
                    val sx = w / full.width
                    val sy = h / full.height
                    lens.record {
                        withTransform({
                            scale(1f / sx, 1f / sy, Offset.Zero)
                            translate(-box.left, -box.top)
                        }) { track(p) }
                        // 落下时是一颗实心的白玻璃珠，浮起时只剩一层薄薄的亮
                        drawRoundRect(Color.White, cornerRadius = CornerRadius(full.height / 2), alpha = 1f - 0.80f * shown)
                    }
                    cast.shadowElevation = 2.dp.toPx() + 7.dp.toPx() * shown
                    val place: DrawTransform.() -> Unit = {
                        translate(box.left, box.top)
                        scale(sx, sy, Offset.Zero)
                    }
                    clipPath(hole, ClipOp.Difference) { withTransform(place) { drawLayer(cast) } }
                    withTransform(place) { drawLayer(lens) }
                    translate(box.left, box.top) { bead.draw(this, box.size, h / 2) }
                }
            },
    )
}

/** 浮起的滑块：一块通透的透镜。[bezel] 与 [depth] 是弧面宽度和折射深度，按高度的比例算。 */
internal fun CacheDrawScope.thumbLens(
    glass: GlassStyle,
    full: Size,
    bezel: Float = 0.42f,
    depth: Float = 0.55f,
    fringe: Float = 0.20f,
): GraphicsLayer = obtainGraphicsLayer().apply {
    if (!full.isEmpty() && glass.tier == GlassTier.REFRACT && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        renderEffect = LensEffect.clear(
            size = full,
            radiusPx = full.height / 2,
            bezelPx = full.height * bezel,
            depthPx = full.height * depth,
            fringe = fringe,
        )
    }
    setRoundRectOutline(Offset.Zero, full, full.height / 2)
    clip = true
}

/** 二选一、三选一的分段选择。经典风格是 Material 的描边分段按钮，玻璃风格与 [SegmentedSwitch] 同款。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BnuSegmentedButtons(
    options: List<SegmentOption>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (LocalGlass.current != null) {
        SegmentedSwitch(options, selectedIndex, onSelect, modifier.fillMaxWidth())
        return
    }
    SingleChoiceSegmentedButtonRow(modifier.fillMaxWidth()) {
        options.forEachIndexed { i, o ->
            val shape = SegmentedButtonDefaults.itemShape(index = i, count = options.size)
            if (o.icon != null) {
                SegmentedButton(
                    selected = i == selectedIndex,
                    onClick = { onSelect(i) },
                    shape = shape,
                    icon = { Icon(o.icon, null, Modifier.size(SegmentedButtonDefaults.IconSize)) },
                    label = { Text(o.label) },
                )
            } else {
                SegmentedButton(
                    selected = i == selectedIndex,
                    onClick = { onSelect(i) },
                    shape = shape,
                    label = { Text(o.label) },
                )
            }
        }
    }
}

/** 悬浮的「加号」按钮。 */
@Composable
fun BnuAddButton(description: String, onClick: () -> Unit, size: Dp = 58.dp) {
    if (LocalGlass.current == null) {
        FloatingActionButton(onClick = onClick) { Icon(Icons.Filled.Add, description) }
        return
    }
    val source = remember { MutableInteractionSource() }
    Box(
        Modifier
            .glassTouch(1.14f)
            .size(size)
            .liquidGlass(LocalBackdrop.current, tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.78f), elevation = 12.dp)
            .clip(Capsule)
            .clickable(source, ripple(), role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.Add, description, Modifier.size(26.dp), tint = MaterialTheme.colorScheme.onPrimary)
    }
}
