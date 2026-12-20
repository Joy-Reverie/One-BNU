package io.github.joyreverie.onebnu.ui.profile

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.joyreverie.onebnu.ui.components.BnuButton
import io.github.joyreverie.onebnu.ui.components.BnuOutlinedButton
import io.github.joyreverie.onebnu.ui.components.BnuPanelDialog
import io.github.joyreverie.onebnu.ui.components.BnuSlider
import io.github.joyreverie.onebnu.ui.glass.LocalGlass
import io.github.joyreverie.onebnu.ui.glass.Rim
import io.github.joyreverie.onebnu.ui.glass.SoftBlur
import io.github.joyreverie.onebnu.ui.theme.LocalDarkTheme
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 选好图片后的裁剪弹窗：拖动、双指或用滑杆缩放，圆圈里就是头像。横屏时取景框在左、操作在右。 */
@Composable
fun AvatarCropDialog(
    source: Bitmap,
    onDismiss: () -> Unit,
    onConfirm: (Bitmap) -> Unit,
) {
    var zoom by remember(source) { mutableFloatStateOf(MIN_ZOOM) }
    var offset by remember(source) { mutableStateOf(Offset.Zero) }
    var viewportSize by remember(source) { mutableStateOf(IntSize.Zero) }

    fun transform(focus: Offset, pan: Offset, wanted: Float) {
        val next = wanted.coerceIn(MIN_ZOOM, MAX_ZOOM)
        offset = clampOffset(zoomAbout(offset, focus, next / zoom, pan), source, viewportSize, next)
        zoom = next
    }

    val viewport = @Composable { modifier: Modifier ->
        CropViewport(
            bitmap = source,
            zoom = { zoom },
            offset = { offset },
            onTransform = { focus, pan, gesture -> transform(focus, pan, zoom * gesture) },
            onSizeChanged = {
                viewportSize = it
                offset = clampOffset(offset, source, it, zoom)
            },
            modifier = modifier,
        )
    }
    val slider = @Composable {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ZoomIcon(16.dp)
            Spacer(Modifier.width(10.dp))
            BnuSlider(
                value = fractionOf(zoom),
                onValueChange = { transform(Offset.Zero, Offset.Zero, zoomAt(it)) },
                description = "缩放",
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(10.dp))
            ZoomIcon(24.dp)
        }
    }
    val buttons = @Composable {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BnuOutlinedButton(onDismiss, Modifier.weight(1f)) { Text("取消") }
            BnuButton(
                onClick = { cropAvatar(source, viewportSize, zoom, offset)?.let(onConfirm) },
                modifier = Modifier.weight(1f),
            ) { Text("完成") }
        }
    }
    val title = @Composable { Text("设置头像", style = MaterialTheme.typography.titleLarge) }

    val screen = LocalConfiguration.current
    val wide = screen.screenHeightDp < 560 && screen.screenWidthDp > screen.screenHeightDp
    BnuPanelDialog(onDismiss, maxWidth = if (wide) 600.dp else 380.dp) {
        if (wide) {
            Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                viewport(Modifier.size((screen.screenHeightDp - 112).coerceIn(160, 320).dp))
                Spacer(Modifier.width(24.dp))
                Column(Modifier.weight(1f)) {
                    title()
                    Spacer(Modifier.height(20.dp))
                    slider()
                    Spacer(Modifier.height(20.dp))
                    buttons()
                }
            }
        } else {
            Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                title()
                Spacer(Modifier.height(16.dp))
                viewport(Modifier.widthIn(max = 340.dp).fillMaxWidth().aspectRatio(1f))
                Spacer(Modifier.height(14.dp))
                slider()
                Spacer(Modifier.height(14.dp))
                buttons()
            }
        }
    }
}

/** 滑杆两头的小图与大图：哪边是缩小、哪边是放大。 */
@Composable
private fun ZoomIcon(size: Dp) {
    Icon(Icons.Outlined.Image, null, Modifier.size(size), tint = MaterialTheme.colorScheme.onSurfaceVariant)
}

/**
 * 取景框。圈里是清楚的原图，圈外是同一张图的磨砂，图片不够宽的地方由边缘的颜色接着铺满，不露空白。
 * 两层都是拿图直接当画笔，拖动时只换取图的位置，不重组也没有逐帧模糊。
 */
@Composable
private fun CropViewport(
    bitmap: Bitmap,
    zoom: () -> Float,
    offset: () -> Offset,
    onTransform: (focus: Offset, pan: Offset, zoom: Float) -> Unit,
    onSizeChanged: (IntSize) -> Unit,
    modifier: Modifier,
) {
    val glass = LocalGlass.current
    val dark = LocalDarkTheme.current
    val frosted by produceState<Bitmap?>(null, bitmap) {
        value = withContext(Dispatchers.Default) { runCatching { frost(bitmap) }.getOrNull() }
    }
    val veil = if (dark) Color.Black.copy(alpha = 0.42f) else Color.White.copy(alpha = 0.36f)
    val empty = MaterialTheme.colorScheme.surfaceVariant
    Box(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .onSizeChanged(onSizeChanged)
            .pointerInput(bitmap) {
                detectTransformGestures { centroid, pan, gestureZoom, _ ->
                    onTransform(centroid - Offset(size.width / 2f, size.height / 2f), pan, gestureZoom)
                }
            }
            .drawWithCache {
                val sharp = ImagePaint(bitmap, bitmap)
                val blurred = frosted?.let { ImagePaint(it, bitmap) }
                val diameter = cropDiameter(size)
                val corner = Offset((size.width - diameter) / 2, (size.height - diameter) / 2)
                val circle = Size(diameter, diameter)
                val rim = glass?.let { Rim(it, circle, diameter / 2, 1.5.dp.toPx(), bezel = true) }
                onDrawBehind {
                    val scale = imageScale(bitmap, diameter, zoom())
                    val left = size.width / 2 + offset().x - bitmap.width * scale / 2
                    val top = size.height / 2 + offset().y - bitmap.height * scale / 2
                    val canvas = drawContext.canvas.nativeCanvas
                    drawRect(empty)
                    blurred?.let { canvas.drawRect(0f, 0f, size.width, size.height, it.at(left, top, scale)) }
                    drawRect(veil)
                    canvas.drawCircle(size.width / 2, size.height / 2, diameter / 2, sharp.at(left, top, scale))
                    if (rim != null) {
                        translate(corner.x, corner.y) { rim.draw(this, circle) }
                    } else {
                        drawCircle(Color.White, diameter / 2, style = Stroke(2.dp.toPx()))
                    }
                }
            },
    )
}

/** 拿 [image] 当画笔，按 [original] 的大小铺开；[image] 可以是缩小过的同一张图。 */
private class ImagePaint(private val image: Bitmap, private val original: Bitmap) {
    private val shader = BitmapShader(image, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
    private val matrix = Matrix()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    fun at(left: Float, top: Float, scale: Float): Paint {
        matrix.setScale(scale * original.width / image.width, scale * original.height / image.height)
        matrix.postTranslate(left, top)
        shader.setLocalMatrix(matrix)
        paint.shader = shader
        return paint
    }
}

/** 缩到很小再模糊，放大铺开就是磨砂。透明的地方垫白。 */
private fun frost(source: Bitmap): Bitmap {
    val k = FROST_SIDE / min(source.width, source.height).toFloat()
    val w = (source.width * k).roundToInt().coerceIn(1, FROST_SIDE * 4)
    val h = (source.height * k).roundToInt().coerceIn(1, FROST_SIDE * 4)
    val small = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    AndroidCanvas(small).apply {
        drawColor(android.graphics.Color.WHITE)
        drawBitmap(source, null, RectF(0f, 0f, w.toFloat(), h.toFloat()), Paint(Paint.FILTER_BITMAP_FLAG))
    }
    val px = IntArray(w * h)
    small.getPixels(px, 0, w, 0, 0, w, h)
    SoftBlur.blur(px, w, h, 2)
    small.setPixels(px, 0, w, 0, 0, w, h)
    return small
}

private const val FROST_SIDE = 80

private fun clampOffset(
    offset: Offset,
    bitmap: Bitmap,
    viewportSize: IntSize,
    zoom: Float,
): Offset {
    if (viewportSize.width <= 0 || viewportSize.height <= 0) return offset
    val cropDiameter = cropDiameter(viewportSize)
    val totalScale = imageScale(bitmap, cropDiameter, zoom)
    val maxX = max(0f, (bitmap.width * totalScale - cropDiameter) / 2f)
    val maxY = max(0f, (bitmap.height * totalScale - cropDiameter) / 2f)
    return Offset(
        offset.x.coerceIn(-maxX, maxX),
        offset.y.coerceIn(-maxY, maxY),
    )
}

private fun cropAvatar(
    bitmap: Bitmap,
    viewportSize: IntSize,
    zoom: Float,
    offset: Offset,
): Bitmap? {
    if (viewportSize.width <= 0 || viewportSize.height <= 0) return null

    val cropDiameter = cropDiameter(viewportSize)
    val totalScale = imageScale(bitmap, cropDiameter, zoom)
    val centerX = viewportSize.width / 2f
    val centerY = viewportSize.height / 2f
    val imageLeft = centerX + offset.x - bitmap.width * totalScale / 2f
    val imageTop = centerY + offset.y - bitmap.height * totalScale / 2f
    val sourceSize = floor(cropDiameter / totalScale).toInt().coerceAtLeast(1)
    val sourceLeft = ((centerX - cropDiameter / 2f - imageLeft) / totalScale)
        .roundToInt()
        .coerceIn(0, bitmap.width - 1)
    val sourceTop = ((centerY - cropDiameter / 2f - imageTop) / totalScale)
        .roundToInt()
        .coerceIn(0, bitmap.height - 1)
    val actualSize = sourceSize
        .coerceAtMost(bitmap.width - sourceLeft)
        .coerceAtMost(bitmap.height - sourceTop)
        .coerceAtLeast(1)
    val square = Bitmap.createBitmap(bitmap, sourceLeft, sourceTop, actualSize, actualSize)
    val resultSize = 512
    val result = Bitmap.createBitmap(resultSize, resultSize, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(result)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    canvas.drawCircle(resultSize / 2f, resultSize / 2f, resultSize / 2f, paint)
    paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
    canvas.drawBitmap(square, null, RectF(0f, 0f, resultSize.toFloat(), resultSize.toFloat()), paint)
    paint.xfermode = null
    if (square !== bitmap) square.recycle()
    return result
}

private fun cropDiameter(size: IntSize): Float = cropDiameter(
    min(size.width, size.height).toFloat(),
)

private fun cropDiameter(size: androidx.compose.ui.geometry.Size): Float = cropDiameter(
    min(size.width, size.height),
)

private fun cropDiameter(minDimension: Float): Float = minDimension * CIRCLE

private fun imageScale(bitmap: Bitmap, cropDiameter: Float, zoom: Float): Float =
    max(cropDiameter / bitmap.width, cropDiameter / bitmap.height) * zoom

/**
 * 缩放 [ratio] 倍再平移 [pan] 之后的偏移：[focus]（相对取景框中心）底下的那一点跟着手指，不会越缩越偏。
 */
internal fun zoomAbout(offset: Offset, focus: Offset, ratio: Float, pan: Offset): Offset =
    (offset - focus) * ratio + focus + pan

/** 滑杆走的是倍数的对数：每滑过同样一段，看起来放大的程度一样。 */
internal fun zoomAt(fraction: Float): Float =
    MIN_ZOOM * (MAX_ZOOM / MIN_ZOOM).pow(fraction.coerceIn(0f, 1f))

internal fun fractionOf(zoom: Float): Float =
    (ln(zoom / MIN_ZOOM) / ln(MAX_ZOOM / MIN_ZOOM)).coerceIn(0f, 1f)

/** 圆形取景占取景框短边的比例。 */
private const val CIRCLE = 0.86f
internal const val MIN_ZOOM = 1f
internal const val MAX_ZOOM = 4f
