package io.github.joyreverie.onebnu.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.DrawTransform
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.joyreverie.onebnu.ui.glass.GlassStyle
import io.github.joyreverie.onebnu.ui.glass.LocalGlass
import io.github.joyreverie.onebnu.ui.glass.Rim
import io.github.joyreverie.onebnu.ui.glass.castLayer
import io.github.joyreverie.onebnu.ui.glass.glassTouch
import io.github.joyreverie.onebnu.ui.theme.LocalAccents
import io.github.joyreverie.onebnu.ui.theme.LocalDarkTheme
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

data class SegmentOption(val label: String, val icon: ImageVector? = null)

/**
 * 两三个视图之间来回切的分段开关。
 *
 * 用滑块而不是两个按钮：滑块一直停在当前那一段上，不看文字颜色也知道现在在哪个视图，
 * 切换时滑过去也说明了「这是同一份内容的两种看法」，不是两个入口。
 */
@Composable
fun SegmentedSwitch(
    options: List<SegmentOption>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (options.isEmpty()) return
    val glass = LocalGlass.current
    if (glass != null) {
        GlassSegments(glass, options, selectedIndex.coerceIn(0, options.lastIndex), onSelect, modifier)
        return
    }
    val accents = LocalAccents.current
    val thumbShape = RoundedCornerShape(11.dp)
    // 浅色靠阴影把滑块从槽里托起来；深色里阴影看不见，改成「槽暗、滑块亮」。
    val dark = LocalDarkTheme.current
    val trackColor = if (dark) MaterialTheme.colorScheme.surface else accents.raised
    val thumbColor = if (dark) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface

    Surface(
        modifier = modifier.height(44.dp),
        color = trackColor,
        shape = RoundedCornerShape(15.dp),
        border = BorderStroke(1.dp, accents.hairline),
    ) {
        BoxWithConstraints(Modifier.padding(4.dp)) {
            val segment = maxWidth / options.size
            val offset by animateDpAsState(
                segment * selectedIndex.coerceIn(0, options.lastIndex),
                tween(220),
                label = "segmentThumb",
            )
            Box(
                Modifier
                    .offset { IntOffset(offset.roundToPx(), 0) }
                    .width(segment)
                    .fillMaxHeight()
                    .shadowSoft(thumbShape, elevation = 1.dp)
                    .background(thumbColor, thumbShape),
            )
            Row(Modifier.fillMaxSize().selectableGroup()) {
                options.forEachIndexed { index, option ->
                    val selected = index == selectedIndex
                    val content by animateColorAsState(
                        if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        tween(220),
                        label = "segmentContent",
                    )
                    Row(
                        Modifier
                            .width(segment)
                            .fillMaxHeight()
                            .clip(thumbShape)
                            .selectable(
                                selected = selected,
                                role = Role.Tab,
                                onClick = { onSelect(index) },
                            ),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        option.icon?.let {
                            Icon(it, null, Modifier.size(17.dp), tint = content)
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(
                            option.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = content,
                        )
                    }
                }
            }
        }
    }
}

private val SEG_H = 44.dp
private val SEG_PAD = 4.dp

/** 滑块浮起时四周各涨出多少，与开关的滑块一样略高出槽。 */
private val SEG_LIFT = 6.dp

/**
 * 玻璃风格的分段开关，和 [BnuSwitch] 是同一套手感：滑块平时是一颗贴在槽里的玻璃珠，
 * 换选项或按着拖时浮成透镜滑过去，底下的字从边缘折射出来，再落回去。
 *
 * 字画两份：槽上是常规色，滑块里是选中色，滑块经过哪儿哪儿就换色。位置只在绘制时读，滑动期间不重组。
 */
@Composable
private fun GlassSegments(
    glass: GlassStyle,
    options: List<SegmentOption>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier,
) {
    val scope = rememberCoroutineScope()
    val pos = remember { Animatable(selectedIndex.toFloat()) }
    val lift = remember { Animatable(0f) }
    var dragging by remember { mutableStateOf(false) }
    var cell by remember { mutableFloatStateOf(1f) }
    val current by rememberUpdatedState(selectedIndex)
    val last = options.lastIndex
    LaunchedEffect(selectedIndex) {
        val goal = selectedIndex.toFloat()
        if (dragging || pos.targetValue == goal) return@LaunchedEffect
        launch {
            lift.animateTo(1f, tween(130))
            lift.animateTo(0f, SEG_SETTLE)
        }
        pos.animateTo(goal, SEG_GLIDE)
    }

    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = if (glass.dark) 0.12f else 0.08f)
    val ink = rememberGraphicsLayer()
    val hole = remember { Path() }
    Box(
        modifier
            .glassTouch(1.02f)
            .height(SEG_H)
            .onSizeChanged { cell = (it.width / options.size.toFloat()).coerceAtLeast(1f) }
            .draggable(
                rememberDraggableState { dx ->
                    scope.launch { pos.snapTo((pos.value + dx / cell).coerceIn(0f, last.toFloat())) }
                },
                Orientation.Horizontal,
                onDragStarted = {
                    dragging = true
                    scope.launch { lift.animateTo(1f, tween(110)) }
                },
                onDragStopped = { velocity ->
                    dragging = false
                    val next = (pos.value + (velocity / cell * 0.06f).coerceIn(-0.6f, 0.6f)).roundToInt().coerceIn(0, last)
                    scope.launch { pos.animateTo(next.toFloat(), SEG_GLIDE) }
                    scope.launch { lift.animateTo(0f, SEG_SETTLE) }
                    if (next != current) onSelect(next)
                },
            ),
    ) {
        // 选中色的字只录不画，由滑块取用
        SegmentLabels(
            options,
            // 深色下滑块是一块灰白，主色字压在上面偏糊，用正文色
            if (glass.dark) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary,
            FontWeight.SemiBold,
            Modifier.matchParentSize().clearAndSetSemantics {}.drawWithContent { ink.record { this@drawWithContent.drawContent() } },
        )
        Spacer(
            Modifier.matchParentSize().drawWithCache {
                val area = size
                val round = CornerRadius(size.height / 2)
                val rim = Rim(glass, size, size.height / 2, 1.dp.toPx())
                val groove = Brush.verticalGradient(
                    listOf(Color.Black.copy(alpha = if (glass.dark) 0.20f else 0.09f), Color.Transparent),
                    endY = size.height * 0.45f,
                )
                val rest = thumb(0f, 0f, 0f, options.size, size, this).size
                val full = thumb(0f, 0f, 1f, options.size, size, this).size
                // 弧面收窄一些，中间的字保持平直好认；折射也浅一些，上下缘够不到字，不会压出一线碎影
                val lens = thumbLens(glass, full, bezel = 0.30f, depth = 0.21f, fringe = 0.08f)
                val cast = castLayer(glass, full)
                val bead = Rim(glass, full, full.height / 2, 1.dp.toPx(), bezel = true)
                fun DrawScope.slot() {
                    drawRoundRect(track, cornerRadius = round)
                    drawRoundRect(groove, cornerRadius = round)
                    rim.draw(this, this@drawWithCache.size)
                }
                onDrawBehind {
                    val up = lift.value.coerceIn(0f, 1.15f)
                    val shown = up.coerceAtMost(1f)
                    val box = thumb(pos.value, pos.velocity, up, options.size, size, this)
                    hole.rewind()
                    hole.addRoundRect(RoundRect(box, CornerRadius(box.height / 2)))
                    clipPath(hole, ClipOp.Difference) { slot() }
                    if (rest.isEmpty()) return@onDrawBehind
                    val sx = box.width / full.width
                    val sy = box.height / full.height
                    val zoom = 1f + 0.08f * shown
                    fun DrawTransform.look() {
                        // 以滑块中心为原点放大槽上的画面；形变交给图层，里面先反着缩回去，字不会跟着压扁
                        translate(full.width / 2, full.height / 2)
                        scale(zoom / sx, zoom / sy, Offset.Zero)
                        translate(-box.center.x, -box.center.y)
                    }
                    // 停稳后字直接画在滑块上，不经图层，笔画是锐利的
                    val still = shown < 0.02f
                    val solid = if (glass.dark) 0.20f else 0.94f
                    val clear = if (glass.dark) 0.10f else 0.24f
                    lens.record(size = IntSize(full.width.roundToInt(), full.height.roundToInt())) {
                        // 透镜里只铺槽底，不画槽的圆头和边：它始终只映出槽里的东西，也避开圆角矩形不等比缩放时的接缝
                        withTransform({ look() }) {
                            val from = Offset(-area.width, -area.height)
                            drawRect(track, from, area * 3f)
                            drawRect(groove, from, area * 3f)
                        }
                        drawRect(Color.White, alpha = solid + (clear - solid) * shown)
                        if (!still) withTransform({ look() }) { drawLayer(ink) }
                    }
                    cast.shadowElevation = 2.dp.toPx() + 7.dp.toPx() * shown
                    val place: DrawTransform.() -> Unit = {
                        translate(box.left, box.top)
                        scale(sx, sy, Offset.Zero)
                    }
                    clipPath(hole, ClipOp.Difference) { withTransform(place) { drawLayer(cast) } }
                    withTransform(place) { drawLayer(lens) }
                    translate(box.left, box.top) { bead.draw(this, box.size, box.height / 2) }
                    if (still) clipPath(hole) { drawLayer(ink) }
                }
            },
        )
        // 槽上的字，让出滑块盖住的那一块；点击与读屏都在这一层
        SegmentLabels(
            options,
            MaterialTheme.colorScheme.onSurfaceVariant,
            FontWeight.Medium,
            Modifier.matchParentSize().selectableGroup().drawWithContent {
                val box = thumb(pos.value, pos.velocity, lift.value.coerceIn(0f, 1.15f), options.size, size, this)
                hole.rewind()
                hole.addRoundRect(RoundRect(box, CornerRadius(box.height / 2)))
                clipPath(hole, ClipOp.Difference) { this@drawWithContent.drawContent() }
            },
        ) { i ->
            Modifier.selectable(
                selected = i == selectedIndex,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Tab,
                onClick = { onSelect(i) },
            )
        }
    }
}

private val SEG_GLIDE = spring<Float>(dampingRatio = 0.72f, stiffness = 300f)
private val SEG_SETTLE = spring<Float>(dampingRatio = 0.55f, stiffness = 190f)

/** 滑块此刻的外形：浮起来变大，跑得越快拉得越长、压得越扁。 */
private fun thumb(pos: Float, velocity: Float, lift: Float, count: Int, slot: Size, density: Density): Rect = with(density) {
    val pad = SEG_PAD.toPx()
    val cell = (slot.width - pad * 2) / count
    val grow = SEG_LIFT.toPx() * lift
    val stretch = (abs(velocity) * 0.02f).coerceAtMost(0.12f)
    val w = ((cell + grow) * (1f + stretch)).coerceAtLeast(0f)
    val h = ((slot.height - pad * 2 + grow * 2) * (1f - stretch * 0.5f)).coerceAtLeast(0f)
    Rect(Offset(pad + cell * (pos + 0.5f) - w / 2, (slot.height - h) / 2), Size(w, h))
}

@Composable
private fun SegmentLabels(
    options: List<SegmentOption>,
    ink: Color,
    weight: FontWeight,
    modifier: Modifier,
    cell: @Composable (Int) -> Modifier = { Modifier },
) {
    Row(modifier.padding(horizontal = SEG_PAD)) {
        options.forEachIndexed { i, option ->
            Row(
                Modifier.weight(1f).fillMaxHeight().then(cell(i)),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                option.icon?.let {
                    Icon(it, null, Modifier.size(17.dp), tint = ink)
                    Spacer(Modifier.width(6.dp))
                }
                Text(option.label, style = MaterialTheme.typography.labelLarge, fontWeight = weight, color = ink, maxLines = 1)
            }
        }
    }
}
