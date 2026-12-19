package io.github.joyreverie.onebnu.ui.glass

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * 液态玻璃风格的底：一张柔和的多色光晕，铺满整个窗口、静止不动。
 *
 * 光晕只在尺寸变化时画一次，画进八分之一大小的位图里，之后每帧就是贴一张图。
 * 直接每帧画四个全屏径向渐变在高刷屏上是纯浪费：它没有细节，缩小再放大看不出区别。
 *
 * 坐标一律以 Compose 根节点左上角为原点，玻璃控件据此取到自己背后那一块。
 */
@Stable
class Ambient(private val base: Color, private val spots: List<Spot>) {

    /** 一团光晕：圆心按窗口宽高的比例，半径按窗口短边的比例（横屏按宽度算会铺成一片浓色）。 */
    class Spot(val color: Color, val alpha: Float, val cx: Float, val cy: Float, val radius: Float)

    /** 窗口大小，由铺背景的那个节点写入。 */
    internal var size by mutableStateOf(IntSize.Zero)

    private var image: ImageBitmap? = null
    private var imageFor = IntSize.Zero

    private val fades = HashMap<FadeKey, ImageBitmap>()

    private data class FadeKey(val window: IntSize, val height: Int, val top: Boolean)

    private fun image(): ImageBitmap? {
        val want = size
        if (want.width <= 0 || want.height <= 0) return null
        image?.takeIf { imageFor == want }?.let { return it }
        val bitmap = ImageBitmap(shrink(want.width), shrink(want.height))
        paint(bitmap) {
            drawRect(base)
            val w = this.size.width
            val h = this.size.height
            spots.forEach { s ->
                val center = Offset(w * s.cx, h * s.cy)
                val r = minOf(w, h) * s.radius
                drawCircle(
                    Brush.radialGradient(
                        // 多给几档，衰减更接近高斯，边缘看不出一圈
                        0f to s.color.copy(alpha = s.alpha),
                        0.35f to s.color.copy(alpha = s.alpha * 0.66f),
                        0.65f to s.color.copy(alpha = s.alpha * 0.24f),
                        1f to s.color.copy(alpha = 0f),
                        center = center,
                        radius = r,
                    ),
                    radius = r,
                    center = center,
                )
            }
        }
        fades.clear()
        image = bitmap
        imageFor = want
        return bitmap
    }

    /** 铺满窗口。调用方先把画布平移到根节点原点。 */
    fun draw(scope: DrawScope) {
        val img = image()
        if (img == null) {
            scope.drawRect(base)
            return
        }
        scope.drawImage(
            img,
            dstOffset = IntOffset.Zero,
            dstSize = size,
            filterQuality = FilterQuality.Low,
        )
    }

    /**
     * 窗口上沿或下沿的一条背景，朝内容方向渐隐。盖在滚动内容上，内容滑到悬浮栏附近就融进背景，
     * 标题和图标不用再压着正文。背景不是纯色，所以不能用一条纯色渐变代替，否则会看出一块补丁。
     */
    fun drawFade(scope: DrawScope, height: Int, top: Boolean) {
        val img = image() ?: return
        if (height <= 0) return
        val window = size
        val fade = fades.getOrPut(FadeKey(window, height, top)) {
            val h = shrink(height)
            ImageBitmap(img.width, h).also { out ->
                paint(out) {
                    val dy = if (top) 0 else h - img.height
                    drawImage(img, topLeft = Offset(0f, dy.toFloat()))
                    val stops = arrayOf(
                        0f to Color.Black.copy(alpha = 0.96f),
                        0.45f to Color.Black.copy(alpha = 0.86f),
                        0.75f to Color.Black.copy(alpha = 0.42f),
                        1f to Color.Transparent,
                    )
                    val mask = if (top) {
                        Brush.verticalGradient(*stops)
                    } else {
                        Brush.verticalGradient(*stops, startY = this.size.height, endY = 0f)
                    }
                    drawRect(mask, blendMode = BlendMode.DstIn)
                }
            }
        }
        scope.drawImage(
            fade,
            dstOffset = IntOffset.Zero,
            dstSize = IntSize(window.width, height),
            filterQuality = FilterQuality.Low,
        )
    }

    private fun paint(bitmap: ImageBitmap, block: DrawScope.() -> Unit) {
        CanvasDrawScope().draw(
            Density(1f),
            LayoutDirection.Ltr,
            Canvas(bitmap),
            Size(bitmap.width.toFloat(), bitmap.height.toFloat()),
            block,
        )
    }

    private fun shrink(px: Int): Int = ceil(px / SCALE).roundToInt().coerceAtLeast(2)

    private companion object {
        const val SCALE = 8f
    }
}
