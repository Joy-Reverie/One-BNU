package io.github.joyreverie.onebnu.ui.glass

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.joyreverie.onebnu.ui.components.tick
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class GlassTab(val label: String, val icon: ImageVector, val selectedIcon: ImageVector)

private val BAR = 62.dp
private val GAP_ABOVE = 8.dp
private val GAP_BELOW = 12.dp

/** 悬浮导航栏连同上下留白的总高度，不含系统手势区。 */
val GLASS_TAB_BAR_SPACE = BAR + GAP_ABOVE + GAP_BELOW

/** 侧边栏最长多少；屏幕矮时（手机横屏）跟着缩短。 */
private val RAIL_LENGTH = 316.dp
private val RAIL_START = 14.dp
private val RAIL_END = 10.dp

/** 竖着放时连同左右留白的总宽度，不含系统栏与刘海。 */
val GLASS_TAB_RAIL_SPACE = RAIL_START + BAR + RAIL_END

/** 水珠离栏边的距离：平时与按起来时。按起来时涨到几乎贴着栏边，但始终不出栏。 */
private val REST_INSET = 5.dp
private val LIFT_INSET = 1.5.dp

/**
 * 悬浮的玻璃导航栏，选中项是一枚真正的透镜。
 *
 * 平时它贴在栏上；手指按下时涨满栏高、变通透，可以左右拖着走，玻璃栏和图标从它里面折射放大出来，
 * 松手落到最近的一项。它只在栏的高度以内活动，也只映出栏里的东西，栏外的页面不会被卷进来。图标画两份：外面是常规色，透镜里是选中色，透镜经过哪儿，哪儿就换色。
 *
 * 位置与浮起程度只在绘制时读取，拖动期间不重组、不重新布局。
 *
 * [vertical] 时竖着放在屏幕左侧（横屏与大屏），同一颗透镜改成上下走，手感完全一样。
 */
@Composable
fun GlassTabBar(
    tabs: List<GlassTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    vertical: Boolean = false,
) {
    val glass = LocalGlass.current ?: return
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val pos = remember { Animatable(selectedIndex.coerceAtLeast(0).toFloat()) }
    val lift = remember { Animatable(0f) }
    var held by remember { mutableStateOf(false) }
    val current by rememberUpdatedState(selectedIndex)
    val select by rememberUpdatedState(onSelect)

    LaunchedEffect(selectedIndex) {
        // 进详情页时没有选中项，水珠留在原地，回来时不用重新飞一趟；松手落位的动画已经在跑就不打断
        if (selectedIndex < 0 || held) return@LaunchedEffect
        if (pos.targetValue == selectedIndex.toFloat()) return@LaunchedEffect
        launch {
            lift.animateTo(1f, tween(140))
            lift.animateTo(0f, SETTLE)
        }
        pos.animateTo(selectedIndex.toFloat(), GLIDE)
    }

    val bar = rememberGraphicsLayer()
    val ink = rememberGraphicsLayer()
    var origin by remember { mutableStateOf(Offset.Zero) }

    Box(
        if (vertical) modifier.fillMaxHeight().padding(start = RAIL_START, end = RAIL_END, top = 8.dp, bottom = 8.dp)
        else modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = GAP_ABOVE, bottom = GAP_BELOW),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .then(
                    if (vertical) Modifier.width(BAR).heightIn(max = RAIL_LENGTH).fillMaxHeight()
                    else Modifier.widthIn(max = 420.dp).fillMaxWidth().height(BAR),
                )
                .onGloballyPositioned { origin = it.positionInRoot() }
                .pointerInput(tabs.size, vertical) {
                    fun along(o: Offset) = if (vertical) o.y else o.x
                    // 在 Initial 阶段就把触摸收下，图标自己的点击只留给键盘与读屏
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        down.consume()
                        held = true
                        val cell = (if (vertical) size.height else size.width).toFloat() / tabs.size
                        fun at(o: Offset) = along(o) / cell - 0.5f
                        val tracker = VelocityTracker().apply { addPosition(down.uptimeMillis, down.position) }
                        // 按在水珠上就从原处拖起，按在别处则让它滑到手指底下
                        val grab = (pos.value - at(down.position)).takeIf { abs(it) < 0.5f } ?: 0f
                        var target = (at(down.position) + grab).coerceIn(0f, tabs.lastIndex.toFloat())
                        var near = target.roundToInt()
                        val rising: Job = scope.launch { lift.animateTo(1f, tween(120)) }
                        scope.launch { pos.animateTo(target, FOLLOW) }
                        var released = false
                        try {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val c = event.changes.firstOrNull { it.id == down.id } ?: break
                                tracker.addPosition(c.uptimeMillis, c.position)
                                val moved = c.position != c.previousPosition
                                c.consume()
                                if (!c.pressed) {
                                    released = true
                                    break
                                }
                                if (moved) {
                                    target = (at(c.position) + grab).coerceIn(-0.16f, tabs.lastIndex + 0.16f)
                                    val goal = target
                                    scope.launch { pos.animateTo(goal, FOLLOW) }
                                    val n = goal.roundToInt().coerceIn(0, tabs.lastIndex)
                                    if (n != near) {
                                        near = n
                                        view.tick()
                                    }
                                }
                            }
                        } finally {
                            val fling = runCatching { tracker.calculateVelocity().let { if (vertical) it.y else it.x } }.getOrDefault(0f) / cell
                            val index = if (released) {
                                (target + (fling * 0.06f).coerceIn(-0.6f, 0.6f)).roundToInt().coerceIn(0, tabs.lastIndex)
                            } else {
                                current.coerceAtLeast(0)
                            }
                            held = false
                            scope.launch { pos.animateTo(index.toFloat(), GLIDE) }
                            scope.launch {
                                rising.join()
                                lift.animateTo(0f, SETTLE)
                            }
                            if (released) {
                                if (index != current) view.tick()
                                select(index)
                            }
                        }
                    }
                },
        ) {
            // 玻璃栏本体，录一份给透镜用
            Box(
                Modifier
                    .matchParentSize()
                    .drawWithContent {
                        bar.record { this@drawWithContent.drawContent() }
                        drawLayer(bar)
                    },
            ) { Spacer(Modifier.matchParentSize().liquidGlass(backdrop, elevation = 14.dp)) }

            // 外面的常规色图标，让出透镜盖住的那一块
            val hole = remember { Path() }
            val edge = remember { Path() }
            val inner = remember { Path() }
            TabIcons(
                tabs,
                ink = { MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f) },
                filled = false,
                vertical = vertical,
                modifier = Modifier
                    .matchParentSize()
                    .selectableGroup()
                    .drawWithContent {
                        hole.rewind()
                        val d = droplet(pos.value, pos.velocity, lift.value, tabs.size, size, vertical, this)
                        hole.addRoundRect(RoundRect(d.rect, CornerRadius(d.rect.minDimension / 2)))
                        clipPath(hole, ClipOp.Difference) { this@drawWithContent.drawContent() }
                    },
                cell = { i ->
                    Modifier
                        .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Tab, onClickLabel = tabs[i].label) {
                            onSelect(i)
                        }
                        .semantics {
                            contentDescription = tabs[i].label
                            selected = i == selectedIndex
                        }
                },
            )

            // 选中色的图标只录不画，由透镜取用
            TabIcons(
                tabs,
                ink = { MaterialTheme.colorScheme.primary },
                filled = true,
                vertical = vertical,
                modifier = Modifier.matchParentSize().drawWithContent { ink.record { this@drawWithContent.drawContent() } },
            )

            Spacer(
                Modifier.matchParentSize().drawWithCache {
                    val full = dropletSize(tabs.size, size, LIFT_INSET.toPx(), vertical)
                    val short = full.minDimension
                    // 图层四周多录一圈，边缘折射时才有外侧的画面可看
                    val margin = short * 0.45f
                    val wide = Size(full.width + margin * 2, full.height + margin * 2)
                    val lens = dropletLens(glass, full, margin)
                    val bend = if (!full.isEmpty() && glass.tier == GlassTier.REFRACT && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        LensEffect.Droplet(full, margin, radiusPx = short / 2, bezelPx = short * 0.46f, fringe = 0.14f)
                    } else {
                        null
                    }
                    val rim = Rim(glass, full, short / 2, 1.dp.toPx(), bezel = true)
                    val rest = Brush.verticalGradient(
                        listOf(
                            glass.glow.copy(alpha = if (glass.dark) 0.40f else 0.46f),
                            glass.glow.copy(alpha = if (glass.dark) 0.22f else 0.26f),
                        ),
                        startY = margin,
                        endY = margin + full.height,
                    )
                    val clear = Color.White.copy(alpha = if (glass.dark) 0.10f else 0.22f)
                    val fill = if (glass.tier == GlassTier.PLAIN) glass.solidTint else glass.tint
                    edge.rewind()
                    edge.addRoundRect(RoundRect(Rect(Offset.Zero, size), CornerRadius(size.minDimension / 2)))
                    // 栏自己的高光边不收进透镜，否则会在水珠上下缘压出一道亮线
                    val skin = 3.dp.toPx()
                    inner.rewind()
                    inner.addRoundRect(RoundRect(Rect(Offset.Zero, size).deflate(skin), CornerRadius(size.minDimension / 2 - skin)))
                    onDrawBehind {
                        val up = lift.value.coerceIn(0f, 1.2f)
                        val shown = up.coerceAtMost(1f)
                        val d = droplet(pos.value, pos.velocity, up, tabs.size, size, vertical, this)
                        val sx = d.rect.width / full.width
                        val sy = d.rect.height / full.height
                        val zoom = 1.02f + 0.18f * shown
                        val at = origin
                        val radius = CornerRadius(short / 2)
                        lens.record(size = IntSize(wide.width.roundToInt(), wide.height.roundToInt())) {
                            // 以水珠中心为原点把栏上的画面放大；形变交给图层，里面先反着缩回去，图标不会跟着压扁
                            withTransform({
                                translate(wide.width / 2, wide.height / 2)
                                scale(zoom / sx, zoom / sy, Offset.Zero)
                                translate(-d.rect.center.x, -d.rect.center.y)
                            }) {
                                withTransform({ translate(-at.x, -at.y) }) { glass.ambient.draw(this) }
                                // 栏外补成同样质感的玻璃：边缘折射往外看时，看到的还是栏
                                drawRect(fill, Offset(-size.width, -size.height), size * 3f)
                                clipPath(inner) { drawLayer(bar) }
                            }
                            drawRoundRect(rest, Offset(margin, margin), full, radius, alpha = 1f - 0.72f * shown)
                            drawRoundRect(clear, cornerRadius = CornerRadius.Zero, alpha = shown)
                            withTransform({
                                translate(wide.width / 2, wide.height / 2)
                                scale(zoom / sx, zoom / sy, Offset.Zero)
                                translate(-d.rect.center.x, -d.rect.center.y)
                            }) { drawLayer(ink) }
                        }
                        if (bend != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            // 贴在栏上时几乎是平的，浮起来弧面才显出来
                            lens.renderEffect = bend.at(margin * 0.70f * shown)
                        }
                        lens.shadowElevation = 6.dp.toPx() * shown
                        // 连投影一起收在栏的轮廓里
                        clipPath(edge) {
                            withTransform({
                                translate(d.rect.left, d.rect.top)
                                scale(sx, sy, Offset.Zero)
                            }) { translate(-margin, -margin) { drawLayer(lens) } }
                            translate(d.rect.left, d.rect.top) { rim.draw(this, d.rect.size, d.rect.minDimension / 2) }
                        }
                    }
                },
            )
        }
    }
}

private val FOLLOW = spring<Float>(dampingRatio = 0.82f, stiffness = 900f)
private val GLIDE = spring<Float>(dampingRatio = 0.66f, stiffness = 300f)
private val SETTLE = spring<Float>(dampingRatio = 0.58f, stiffness = 260f)

private class Droplet(val rect: Rect)

private fun dropletSize(count: Int, bar: Size, inset: Float, vertical: Boolean): Size =
    if (vertical) Size(bar.width - inset * 2, bar.height / count - inset * 2)
    else Size(bar.width / count - inset * 2, bar.height - inset * 2)

/** 水珠此刻的外形：按起来时变大，跑得越快拉得越长、压得越扁；怎么变都不超出栏。 */
private fun droplet(pos: Float, velocity: Float, lift: Float, count: Int, bar: Size, vertical: Boolean, density: Density): Droplet {
    val edge = with(density) { 1.dp.toPx() }
    val over = with(density) { REST_INSET.toPx() + (LIFT_INSET - REST_INSET).toPx() * lift }.coerceAtLeast(edge)
    val base = dropletSize(count, bar, over, vertical)
    val stretch = (abs(velocity) * 0.026f).coerceAtMost(0.30f)
    // 先按「沿着栏」和「横过栏」两个方向算，最后再落到宽高上
    val length = if (vertical) bar.height else bar.width
    val long = (if (vertical) base.height else base.width) * (1f + stretch)
    val across = (if (vertical) base.width else base.height) * (1f - stretch * 0.40f)
    val from = (length / count * (pos + 0.5f) - long / 2).coerceIn(over, (length - over - long).coerceAtLeast(over))
    val side = ((if (vertical) bar.width else bar.height) - across) / 2
    return Droplet(if (vertical) Rect(Offset(side, from), Size(across, long)) else Rect(Offset(from, side), Size(long, across)))
}

private fun androidx.compose.ui.draw.CacheDrawScope.dropletLens(glass: GlassStyle, full: Size, margin: Float): GraphicsLayer =
    obtainGraphicsLayer().apply {
        setRoundRectOutline(Offset(margin, margin), full, full.minDimension / 2)
        ambientShadowColor = glass.shadow
        spotShadowColor = glass.shadow
        clip = true
    }

@Composable
private fun TabIcons(
    tabs: List<GlassTab>,
    ink: @Composable () -> Color,
    filled: Boolean,
    vertical: Boolean,
    modifier: Modifier,
    cell: @Composable (Int) -> Modifier = { Modifier },
) {
    val tint = ink()
    val one: @Composable (Int, Modifier) -> Unit = { i, slot ->
        Box(slot.then(cell(i)), contentAlignment = Alignment.Center) {
            Icon(if (filled) tabs[i].selectedIcon else tabs[i].icon, null, Modifier.size(26.dp), tint = tint)
        }
    }
    if (vertical) {
        Column(modifier) { tabs.indices.forEach { one(it, Modifier.weight(1f).fillMaxWidth()) } }
    } else {
        Row(modifier) { tabs.indices.forEach { one(it, Modifier.weight(1f).fillMaxHeight()) } }
    }
}
