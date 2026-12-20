package io.github.joyreverie.onebnu.ui.glass

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.joyreverie.onebnu.core.store.ColorTheme
import kotlin.math.roundToInt

/*
 * 液态玻璃的材质。分两种，成本差得很远，别用混：
 *
 *  - 真玻璃 [liquidGlass]：实时取背后的画面做模糊与折射。只给浮在滚动内容之上的少数控件用
 *    （底部导航、顶栏按钮、悬浮按钮），一屏三四块、面积都不大。
 *  - 静态玻璃 [glassRim] + 半透明底：卡片、按钮、开关都用它。页面背景本来就是柔光，
 *    半透明叠上去和模糊过的没有区别，滚动时不产生任何额外的离屏绘制。
 */

/** 这台设备画得起哪一档真玻璃。 */
enum class GlassTier {
    /** Android 13+：模糊 + 折射。 */
    REFRACT,

    /** Android 12：只有模糊。 */
    BLUR,

    /** 更早的系统或低内存设备：不取背后画面，用更实的半透明底代替。 */
    PLAIN,
    ;

    companion object {
        /** 只有 debug 预览会设：在新系统上看旧系统的降级效果。 */
        internal var previewOverride: GlassTier? = null

        fun of(context: Context): GlassTier {
            previewOverride?.let { return it }
            val lowRam = context.getSystemService(ActivityManager::class.java)?.isLowRamDevice == true
            return pick(Build.VERSION.SDK_INT, lowRam)
        }

        internal fun pick(sdk: Int, lowRam: Boolean): GlassTier = when {
            lowRam || sdk < Build.VERSION_CODES.S -> PLAIN
            sdk < Build.VERSION_CODES.TIRAMISU -> BLUR
            else -> REFRACT
        }
    }
}

/** 一套玻璃的配色，由主题按色系与深浅色算好。 */
@Immutable
class GlassStyle(
    val tier: GlassTier,
    val dark: Boolean,
    /** 色系的光色，导航栏水珠、选中态的底用它，比主色透亮。 */
    val glow: Color,
    val ambient: Ambient,
    /** 真玻璃上叠的一层底色，压住背后的杂色、保证图标读得清。 */
    val tint: Color,
    /** [GlassTier.PLAIN] 下代替它的底色，几乎不透明。 */
    val solidTint: Color,
    /** 高光边：迎光的一边 [rimBright]，背光的一边回亮一点 [rimReturn]，两侧 [rimSide]；圆形上与光垂直的两处最暗 [rimDim]。 */
    val rimBright: Color,
    val rimSide: Color,
    val rimDim: Color,
    val rimReturn: Color,
    /** 玻璃外沿的一圈淡影，浅色下没有它边界会化在背景里。 */
    val edge: Color,
    val shadow: Color,
)

/** 当前的玻璃配色；经典风格下为 null，各控件据此走原来的画法。 */
val LocalGlass = staticCompositionLocalOf<GlassStyle?> { null }

/** 浮在内容之上的控件从哪儿取背后的画面；没有滚动内容从底下经过的地方为 null。 */
val LocalBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/**
 * 一份可以反复引用的画面。[backdropSource] 把内容录进 [layer]，玻璃控件再把它画一遍。
 * 录的是绘制指令而不是像素，内容滚动时不需要重录，也没有截图那种一帧延迟。
 */
@Stable
class Backdrop internal constructor(internal val layer: GraphicsLayer) {
    internal var origin by mutableStateOf(Offset.Zero)
}

@Composable
fun rememberBackdrop(): Backdrop? {
    val glass = LocalGlass.current
    if (glass == null || glass.tier == GlassTier.PLAIN) return null
    val layer = rememberGraphicsLayer()
    return remember(layer) { Backdrop(layer) }
}

/** 标记「从玻璃底下经过」的内容。玻璃控件必须是它的兄弟节点，不能在它里面，否则会画进自己。 */
fun Modifier.backdropSource(backdrop: Backdrop?): Modifier {
    if (backdrop == null) return this
    return onGloballyPositioned { backdrop.origin = it.positionInRoot() }
        .drawWithContent {
            backdrop.layer.record { this@drawWithContent.drawContent() }
            drawLayer(backdrop.layer)
        }
}

/** 页面最底下的背景：经典风格是纯色，玻璃风格是柔光。 */
@Composable
fun Modifier.appBackground(): Modifier {
    val glass = LocalGlass.current ?: return background(MaterialTheme.colorScheme.background)
    return onSizeChanged { glass.ambient.size = it }.drawBehind { glass.ambient.draw(this) }
}

/** 胶囊形。 */
val Capsule = RoundedCornerShape(50)

/**
 * 真玻璃。[radius] 超过短边一半时就是胶囊 / 圆形；[tint] 换掉默认底色，给需要强调的按钮用。
 * 没有 [backdrop]（背后只有静止的背景）时不做离屏处理，直接叠半透明底，看起来一样。
 */
@Composable
fun Modifier.liquidGlass(
    backdrop: Backdrop?,
    radius: Dp = 999.dp,
    tint: Color? = null,
    elevation: Dp = 10.dp,
    blur: Dp = 5.dp,
    zoom: Float = 1f,
): Modifier {
    val glass = LocalGlass.current ?: return this
    var origin by remember { mutableStateOf(Offset.Zero) }
    val live = backdrop != null && glass.tier != GlassTier.PLAIN
    val fill = tint ?: if (glass.tier == GlassTier.PLAIN) glass.solidTint else glass.tint
    // 背后只有柔光时没有画面垫底，投影会从半透明的玻璃里透出来发灰，所以只给真玻璃投影
    val cast = if (live) {
        shadow(elevation, RoundedCornerShape(radius), clip = false, ambientColor = glass.shadow, spotColor = glass.shadow)
    } else {
        this
    }
    return cast
        .onGloballyPositioned { origin = it.positionInRoot() }
        .drawWithCache {
            val r = radius.toPx().coerceAtMost(size.minDimension / 2)
            val lens = if (live) lensLayer(glass.tier, r, blur.toPx(), zoom) else null
            val rim = Rim(glass, size, r, 1.dp.toPx(), bezel = true)
            onDrawWithContent {
                if (lens != null && backdrop != null) {
                    val at = origin
                    val from = backdrop.origin
                    lens.record {
                        // 先垫背景再画内容：页面本身是透明的，不垫的话玻璃后面会漏出没模糊的原文
                        translate(-at.x, -at.y) { glass.ambient.draw(this) }
                        translate(from.x - at.x, from.y - at.y) { drawLayer(backdrop.layer) }
                    }
                    drawLayer(lens)
                }
                drawRoundRect(fill, cornerRadius = CornerRadius(r))
                rim.draw(this)
                drawContent()
            }
        }
}

private fun CacheDrawScope.lensLayer(tier: GlassTier, radiusPx: Float, blurPx: Float, zoom: Float): GraphicsLayer {
    // 图层自己也有个 size（整数像素），先取出绘制区域的，免得在 apply 里被盖住
    val area = size
    val short = area.minDimension
    return obtainGraphicsLayer().apply {
        renderEffect = when {
            area.isEmpty() -> null
            // 不模糊的透镜：只有着色器能画；Android 12 上就是原样透过
            blurPx <= 0f -> if (tier == GlassTier.REFRACT && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                LensEffect.clear(area, radiusPx, bezelPx = short * 0.30f, depthPx = short * 0.34f, fringe = 0.16f, zoom = zoom)
            } else {
                null
            }
            tier == GlassTier.REFRACT && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ->
                LensEffect.refracting(
                    size = area,
                    radiusPx = radiusPx,
                    // 弧面宽度与折射深度都跟着控件大小走，小圆钮不至于整个糊成一团
                    bezelPx = (short * 0.36f).coerceAtMost(22.dp.toPx()),
                    depthPx = (short * 0.52f).coerceAtMost(32.dp.toPx()),
                    fringe = 0.10f,
                    blurPx = blurPx,
                    saturation = 1.35f,
                )
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> LensEffect.frosted(blurPx * 2.4f, 1.35f)
            else -> null
        }
        setRoundRectOutline(Offset.Zero, area, radiusPx)
        clip = true
    }
}

/** 厚玻璃容器的边：最外一圈高光，往里几毫米又是一圈，中间夹着倒角的反光。 */
@Composable
fun Modifier.glassTank(radius: Dp): Modifier {
    val glass = LocalGlass.current ?: return this
    return drawWithCache {
        val r = radius.toPx()
        val gap = 5.dp.toPx()
        val outer = Rim(glass, size, r, 1.2.dp.toPx(), bezel = true)
        val inside = Size((size.width - gap * 2).coerceAtLeast(0f), (size.height - gap * 2).coerceAtLeast(0f))
        val inner = Rim(glass, inside, r - gap, 1.dp.toPx())
        onDrawWithContent {
            drawContent()
            outer.draw(this)
            translate(gap, gap) { inner.draw(this, inside) }
        }
    }
}

/** 高光顺着哪个方向由亮到暗。 */
internal enum class RimAxis {
    /** 从上到下：绝大多数长条与卡片。 */
    DOWN,

    /** 从左到右：竖着的胶囊（侧栏）。 */
    ACROSS,

    /** 从左上到右下：圆形。 */
    DIAGONAL,
    ;

    companion object {
        /**
         * 高光该由边的**朝向**决定，同一条直边从头到尾一样亮。整块按对角线渐变只有圆形是对的：
         * 长条的对角线几乎是平的，会画成两头亮、中间暗，看着像中间被捏窄了一截。
         * 所以长条一律横着穿过短边，让两条长边各自匀着亮。
         */
        fun of(area: Size, radius: Float): RimAxis {
            val short = area.minDimension
            val capsule = radius >= short * 0.48f
            return when {
                capsule && area.maxDimension < short * 1.15f -> DIAGONAL
                capsule && area.height > area.width -> ACROSS
                else -> DOWN
            }
        }
    }
}

/** 高光只在圆角那一段里过渡，直边上保持不变；返回圆角结束、另一头圆角开始的位置（0..1）。 */
internal fun rimStops(length: Float, radius: Float): Pair<Float, Float> {
    if (length <= 0f) return 0.5f to 0.5f
    val corner = (radius / length).coerceIn(0.02f, 0.5f)
    return corner to 1f - corner
}

/** 高光边的画刷，大小不变就不重建。 */
internal class Rim(
    private val glass: GlassStyle,
    size: Size,
    private val radius: Float,
    private val width: Float,
    /** 再往里画一圈由亮到无的弧面反光，像厚玻璃的倒角；给浮起的按钮用，卡片不用。 */
    private val bezel: Boolean = false,
    /** 倒角反光的深浅；矮小的控件收一点，免得压到字。 */
    private val depth: Float = 1f,
) {
    private class Brushes(val area: Size, val light: Brush, val bevel: Brush, val round: Boolean)

    private var brushes = build(size, radius)

    private fun build(area: Size, radius: Float): Brushes {
        val dark = glass.dark
        val axis = RimAxis.of(area, radius)
        if (axis == RimAxis.DIAGONAL) {
            val end = Offset(area.width, area.height)
            return Brushes(
                area,
                Brush.linearGradient(
                    0f to glass.rimBright, 0.38f to glass.rimDim, 0.68f to glass.rimDim, 1f to glass.rimReturn,
                    start = Offset.Zero, end = end,
                ),
                Brush.linearGradient(
                    0f to Color.White.copy(alpha = if (dark) 0.30f else 0.95f),
                    0.34f to glass.glow.copy(alpha = if (dark) 0.16f else 0.50f),
                    0.70f to glass.glow.copy(alpha = if (dark) 0.10f else 0.62f),
                    1f to Color.White.copy(alpha = if (dark) 0.22f else 0.95f),
                    start = Offset.Zero, end = end,
                ),
                round = true,
            )
        }
        val across = axis == RimAxis.ACROSS
        val (from, to) = rimStops(if (across) area.width else area.height, radius)
        val end = if (across) Offset(area.width, 0f) else Offset(0f, area.height)
        fun along(bright: Color, side: Color, back: Color) =
            Brush.linearGradient(0f to bright, from to side, to to side, 1f to back, start = Offset.Zero, end = end)
        return Brushes(
            area,
            along(glass.rimBright, glass.rimSide, glass.rimReturn),
            along(
                Color.White.copy(alpha = if (dark) 0.20f else 0.90f),
                lerp(glass.glow, Color.White, 0.5f).copy(alpha = if (dark) 0.11f else 0.55f),
                lerp(glass.glow, Color.White, 0.5f).copy(alpha = if (dark) 0.13f else 0.70f),
            ),
            round = false,
        )
    }

    /**
     * [area] 是这一圈所在的大小，默认就是当前画布。会变形的滑块直接按此刻的大小和圆角描，
     * 不要放在不等比的缩放里画：圆角描边被压扁时，中间会漏出一条细线。
     */
    fun draw(scope: DrawScope, area: Size = scope.size, radius: Float = this.radius) = with(scope) {
        val size = area
        if (size.width <= width * 2 || size.height <= width * 2) return@with
        // 高光的过渡贴着圆角走，滑块变形时要跟着重算，否则下缘的亮边会落在外面
        if (brushes.area != size) brushes = build(size, radius)
        // 淡影和高光走同一条线、都贴着外沿：高光暗下去的那一段由淡影接住轮廓，不会看出内外两圈
        val at = Offset(width / 2, width / 2)
        val box = Size(size.width - width, size.height - width)
        val corner = CornerRadius((radius - width / 2).coerceAtLeast(0f))
        if (bezel) drawBevel(this, size, radius)
        drawRoundRect(glass.edge, at, box, corner, style = Stroke(width))
        drawRoundRect(brushes.light, at, box, corner, style = Stroke(width))
    }

    private fun drawBevel(scope: DrawScope, size: Size, radius: Float) = with(scope) {
        val rings = 5
        // 长边上整条都是匀的，倒角要收薄：一线亮边加一点柔光；照圆形那样厚会像套了个框
        val step = if (brushes.round) 1.15f else 0.80f
        val full = if (brushes.round) 0.75f else 0.62f
        for (i in 0 until rings) {
            val inset = width * ((if (brushes.round) 1.4f else 1.2f) + i * step)
            if (size.width <= inset * 2 || size.height <= inset * 2) return@with
            val k = 1f - i / rings.toFloat()
            drawRoundRect(
                brushes.bevel,
                Offset(inset, inset),
                Size(size.width - inset * 2, size.height - inset * 2),
                CornerRadius((radius - inset).coerceAtLeast(0f)),
                style = Stroke(width * (step + 0.05f)),
                alpha = k * k * full * depth,
            )
        }
    }
}

/**
 * 静态玻璃的高光边，画在内容之上；经典风格下什么也不做，调用处不用判断。
 * [strength] 用来给小面积或深色底的元素收一收。
 */
@Composable
fun Modifier.glassRim(radius: Dp, strength: Float = 1f): Modifier {
    val glass = LocalGlass.current ?: return this
    return drawWithCache {
        val r = radius.toPx().coerceAtMost(size.minDimension / 2)
        val rim = Rim(if (strength == 1f) glass else glass.scaled(strength), size, r, 1.dp.toPx())
        onDrawWithContent {
            drawContent()
            rim.draw(this)
        }
    }
}

private fun GlassStyle.scaled(k: Float) = GlassStyle(
    tier, dark, glow, ambient, tint, solidTint,
    rimBright.copy(alpha = rimBright.alpha * k),
    rimSide.copy(alpha = rimSide.alpha * k),
    rimDim.copy(alpha = rimDim.alpha * k),
    rimReturn.copy(alpha = rimReturn.alpha * k),
    edge.copy(alpha = edge.alpha * k),
    shadow,
)

/** 彩色块（英雄卡、主按钮）上半截的一层反光，画在底色之上、内容之下；经典风格下不画。 */
@Composable
fun Modifier.glassSheen(alpha: Float = ColorTheme.GLASS_SHEEN): Modifier {
    if (LocalGlass.current == null) return this
    return drawWithCache {
        val sheen = Brush.verticalGradient(
            0f to Color.White.copy(alpha = alpha),
            0.5f to Color.White.copy(alpha = alpha * 0.18f),
            1f to Color.Transparent,
        )
        onDrawBehind { drawRect(sheen) }
    }
}

/**
 * 凸起的胶囊玻璃珠，与开关的滑块同一种质感：底下有影、上半截映着天光、边上一圈倒角反光。按钮和筛选片都用它当底。
 * [fill] 画底色，在绘制时执行，里面读动画值不会重组；[depth] 是倒角的深浅，[raised] 为 false 时没有投影。
 *
 * 投影只落在轮廓外面：底色多半是半透明的，影子从底下透上来会发灰。经典风格下不画。
 */
@Composable
fun Modifier.glassKnob(depth: Float = 1f, raised: Boolean = true, fill: DrawScope.() -> Unit): Modifier {
    val glass = LocalGlass.current ?: return this
    val paint by rememberUpdatedState(fill)
    return drawWithCache {
        val r = size.minDimension / 2
        val outline = Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), CornerRadius(r))) }
        val cast = if (raised && !size.isEmpty()) castLayer(glass, size).apply { shadowElevation = 3.dp.toPx() } else null
        val sky = Brush.verticalGradient(
            0f to Color.White.copy(alpha = if (glass.dark) 0.12f else 0.30f),
            1f to Color.Transparent,
            endY = size.height * 0.55f,
        )
        val rim = Rim(glass, size, r, 1.dp.toPx(), bezel = true, depth = depth)
        onDrawBehind {
            if (cast != null) clipPath(outline, ClipOp.Difference) { drawLayer(cast) }
            clipPath(outline) { paint() }
            drawRoundRect(sky, cornerRadius = CornerRadius(r))
            rim.draw(this)
        }
    }
}

/**
 * 只用来投影的一块胶囊。画它时要把轮廓以内裁掉：玻璃是半透明的，影子留在底下会发灰，
 * 而且系统投影正中有一道细缝，会透出一条横线。
 */
internal fun CacheDrawScope.castLayer(glass: GlassStyle, area: Size): GraphicsLayer = obtainGraphicsLayer().apply {
    setRoundRectOutline(Offset.Zero, area, area.minDimension / 2)
    ambientShadowColor = glass.shadow
    spotShadowColor = glass.shadow
    clip = true
    record(size = IntSize(area.width.roundToInt(), area.height.roundToInt())) { drawRect(Color.White) }
}

/** 没有颜色的玻璃珠底色：浅色下接近开关滑块的白，深色下是一层薄亮。 */
val GlassStyle.pearl: Color get() = Color.White.copy(alpha = if (dark) 0.13f else 0.72f)

/**
 * 一片带颜色的薄玻璃，给彩色小图标当底：底色基本是匀的，上半截有一点天光，边上一道细高光，底下落一点同色的影。
 * 图标才是主角，所以不画厚倒角、高光也压得很淡，免得把图标的线条冲花。
 * [color] 是底色，[accent] 是同色相更深的一档。经典风格下不画。
 */
@Composable
fun Modifier.glassBead(color: Color, accent: Color, radius: Dp): Modifier {
    val glass = LocalGlass.current ?: return this
    val shape = RoundedCornerShape(radius)
    return shadow(2.dp, shape, clip = false, ambientColor = accent, spotColor = accent)
        .drawWithCache {
            val r = radius.toPx().coerceAtMost(size.minDimension / 2)
            val body = Brush.verticalGradient(
                0f to lerp(color, Color.White, if (glass.dark) 0.05f else 0.22f),
                0.5f to color,
                1f to lerp(color, accent, if (glass.dark) 0.08f else 0.07f),
            )
            // 天光往下淡到全无，不在图标背后留一道分界
            val sky = Brush.verticalGradient(
                0f to Color.White.copy(alpha = if (glass.dark) 0.09f else 0.34f),
                1f to Color.Transparent,
                endY = size.height * 0.5f,
            )
            val rim = Rim(glass.scaled(0.7f), size, r, 1.dp.toPx())
            onDrawBehind {
                drawRoundRect(body, cornerRadius = CornerRadius(r))
                drawRoundRect(sky, cornerRadius = CornerRadius(r))
                rim.draw(this)
            }
        }
}

/** 悬浮栏附近的内容渐隐，见 [Ambient.drawFade]。 */
@Composable
fun EdgeFade(height: Dp, top: Boolean, modifier: Modifier = Modifier) {
    val glass = LocalGlass.current ?: return
    var x by remember { mutableStateOf(0f) }
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .onGloballyPositioned { x = it.positionInRoot().x }
            .clipToBounds()
            .drawBehind { translate(left = -x) { glass.ambient.drawFade(this, size.height.toInt(), top) } },
    )
}
