package io.github.joyreverie.onebnu.ui.glass

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.joyreverie.onebnu.ui.theme.popup
import kotlin.coroutines.resume
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/**
 * 弹窗、菜单、底部弹层的玻璃面板：透出磨砂过的页面，边上有折射和高光。
 *
 * 它们各在自己的窗口里，拿不到页面的绘制内容，所以弹出时把页面缩小拍一张、模糊好再垫在下面；
 * 弹窗开着时页面不会动，一张就够，也就没有逐帧模糊的开销。拍不到（系统拒绝、低内存设备）时就是实色面板。
 * 面上再盖一层较实的底色，保证字读得清。
 *
 * [sheet] 为真时只有上边两个圆角，下边贴着屏幕底。
 */
@Composable
fun Modifier.glassPanel(radius: Dp, sheet: Boolean = false): Modifier {
    val glass = LocalGlass.current ?: return this
    val solid = MaterialTheme.colorScheme.popup
    val shot by rememberPageShot(enabled = glass.tier != GlassTier.PLAIN)
    val shown by animateFloatAsState(if (shot != null) 1f else 0f, tween(160), label = "panel")
    var at by remember { mutableStateOf(Offset.Zero) }
    return this
        .onGloballyPositioned { at = it.positionOnScreen() }
        .drawWithCache {
            val r = radius.toPx().coerceAtMost(size.minDimension / 2)
            // 底部弹层往下多算一截，下边的圆角和高光就落在画面外
            val area = if (sheet) Size(size.width, size.height + r * 2) else size
            val corner = CornerRadius(r)
            val rim = Rim(glass, area, r, 1.dp.toPx(), bezel = true)
            val pane = shot?.let { Pane(it, area, r, bezelPx = 20.dp.toPx(), depthPx = 44.dp.toPx(), bent = glass.tier == GlassTier.REFRACT) }
            val through = if (glass.dark) THROUGH_DARK else THROUGH_LIGHT
            val sheen = Brush.verticalGradient(
                0f to Color.White.copy(alpha = if (glass.dark) 0.07f else 0.42f),
                1f to Color.Transparent,
                endY = 96.dp.toPx().coerceAtMost(size.height.coerceAtLeast(1f)),
            )
            onDrawBehind {
                clipRect {
                    drawRoundRect(solid, size = area, cornerRadius = corner)
                    pane?.draw(drawContext.canvas.nativeCanvas, at, through * shown)
                    drawRoundRect(sheen, size = area, cornerRadius = corner)
                    rim.draw(this, area)
                }
            }
        }
        // 内容单独成层：底板随弹层滑动每帧重画时，上面的文字不用跟着重录
        .graphicsLayer { }
}

/** 页面透出来几成：只让色块透个影子，字形完全认不出来。 */
private const val THROUGH_LIGHT = 0.38f
private const val THROUGH_DARK = 0.34f

/** 缩小并模糊好的页面；[origin] 是它在屏幕上的左上角。 */
private class PageShot(val image: Bitmap, val origin: Offset)

/**
 * 把 [PageShot] 画成一块圆角玻璃。页面图直接当画笔，连同边缘折射一遍画完，
 * 底部弹层滑动时每帧只换一下取图的位置，没有离屏图层。
 */
private class Pane(
    private val shot: PageShot,
    private val area: Size,
    private val radius: Float,
    bezelPx: Float,
    depthPx: Float,
    bent: Boolean,
) {
    private val page = BitmapShader(shot.image, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
    private val matrix = Matrix()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val lens: RuntimeShader? =
        if (bent && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            page.filterMode = BitmapShader.FILTER_MODE_LINEAR
            LensEffect.lensShader(area, radius, bezelPx, depthPx, fringe = 0.12f)
        } else {
            null
        }

    fun draw(canvas: Canvas, at: Offset, alpha: Float) {
        if (area.isEmpty()) return
        matrix.setScale(SHRINK.toFloat(), SHRINK.toFloat())
        matrix.postTranslate(shot.origin.x - at.x, shot.origin.y - at.y)
        page.setLocalMatrix(matrix)
        if (lens != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // 取图位置变了要重新交给着色器，它拿的是当时的一份
            lens.setInputShader("content", page)
            paint.shader = lens
        } else {
            paint.shader = page
        }
        paint.alpha = (alpha * 255).roundToInt().coerceIn(0, 255)
        canvas.drawRoundRect(0f, 0f, area.width, area.height, radius, radius, paint)
    }
}

@Composable
private fun rememberPageShot(enabled: Boolean): State<PageShot?> {
    val context = LocalContext.current
    return produceState<PageShot?>(null, context, enabled) {
        val activity = context.activity().takeIf { enabled } ?: return@produceState
        // 取画面要占用渲染线程，拍到一张就够；刚启动时窗口可能还没有画面，隔一会儿再试一次
        value = shoot(activity) ?: run {
            delay(RETRY_MS)
            shoot(activity)
        }
    }
}

private tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}

private suspend fun shoot(activity: Activity): PageShot? {
    val decor = activity.window?.decorView ?: return null
    if (decor.width <= 0 || decor.height <= 0 || !decor.isAttachedToWindow) return null
    val small = Bitmap.createBitmap(
        (decor.width / SHRINK).coerceAtLeast(1),
        (decor.height / SHRINK).coerceAtLeast(1),
        Bitmap.Config.ARGB_8888,
    )
    val copied = suspendCancellableCoroutine { done ->
        // 窗口的画面还没准备好或不许截取时会抛异常，按拍不到处理
        runCatching {
            PixelCopy.request(activity.window, small, { done.resume(it == PixelCopy.SUCCESS) }, Handler(Looper.getMainLooper()))
        }.onFailure { done.resume(false) }
    }
    if (!copied) return null
    val where = IntArray(2).also(decor::getLocationOnScreen)
    val radius = (BLUR_DP * activity.resources.displayMetrics.density / SHRINK).roundToInt().coerceAtLeast(1)
    withContext(Dispatchers.Default) {
        val px = IntArray(small.width * small.height)
        small.getPixels(px, 0, small.width, 0, 0, small.width, small.height)
        SoftBlur.blur(px, small.width, small.height, radius)
        small.setPixels(px, 0, small.width, 0, 0, small.width, small.height)
    }
    return PageShot(small, Offset(where[0].toFloat(), where[1].toFloat()))
}

private const val RETRY_MS = 400L
private const val SHRINK = 5
private const val BLUR_DP = 11f
