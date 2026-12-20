package io.github.joyreverie.onebnu.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import io.github.joyreverie.onebnu.core.store.ColorTheme
import io.github.joyreverie.onebnu.ui.glass.rimStops
import kotlin.math.min
import kotlin.math.sqrt

/**
 * 桌面小组件的玻璃面板。
 *
 * 小组件由桌面进程绘制，跑不了着色器，也拿不到壁纸去模糊，所以玻璃是事先画好的一张半透明图：
 * 透着壁纸的底 + 主题色柔光 + 厚玻璃的双层高光边，顶上嵌一块同样质感的色带。
 */
internal object WidgetGlass {

    /** 一张图的像素上限：小组件的图要跨进程传给桌面，同时有几种尺寸，太大会被系统拒收。 */
    private const val MAX_PIXELS = 420_000f
    private const val MAX_SCALE = 2.5f

    private const val HERO_INSET = 5f

    fun panel(widthDp: Int, heightDp: Int, headerDp: Float, cornerDp: Float, theme: ColorTheme, dark: Boolean): Bitmap {
        val w = widthDp.coerceAtLeast(40).toFloat()
        val h = heightDp.coerceAtLeast(40).toFloat()
        val scale = min(MAX_SCALE, sqrt(MAX_PIXELS / (w * h)))
        val bitmap = Bitmap.createBitmap((w * scale).toInt(), (h * scale).toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap).apply { scale(scale, scale) }
        val glow = theme.glow()
        val white = 0xFFFFFFFF.toInt()
        val box = RectF(0f, 0f, w, h)
        val shape = Path().apply { addRoundRect(box, cornerDp, cornerDp, Path.Direction.CW) }

        canvas.save()
        canvas.clipPath(shape)
        // 底：上缘更透，下面字多的地方实一些
        val base = if (dark) ColorTheme.mix(0xFF10141C.toInt(), glow, 0.10f) else white
        fill(canvas, box, 0f, LinearGradient(0f, 0f, 0f, h, alpha(base, if (dark) 0.60f else 0.66f), alpha(base, if (dark) 0.74f else 0.80f), Shader.TileMode.CLAMP))
        glowSpot(canvas, box, w * 0.05f, h * 0.30f, w * 0.75f, alpha(glow, if (dark) 0.30f else 0.34f))
        glowSpot(canvas, box, w * 1.02f, h * 0.95f, w * 0.70f, alpha(ColorTheme.mix(glow, 0xFF8FD8FF.toInt(), 0.5f), if (dark) 0.22f else 0.32f))
        // 一道斜着的反光
        fill(
            canvas, box, 0f,
            LinearGradient(
                0f, 0f, w * 0.9f, h,
                intArrayOf(alpha(white, if (dark) 0.10f else 0.42f), alpha(white, 0f), alpha(white, 0f), alpha(white, if (dark) 0.05f else 0.26f)),
                floatArrayOf(0f, 0.36f, 0.72f, 1f), Shader.TileMode.CLAMP,
            ),
        )
        canvas.restore()
        rim(canvas, box, cornerDp, dark, thick = true)

        // 色带：嵌在面板里的一块深色玻璃，圆角与外框同心
        val hero = RectF(HERO_INSET, HERO_INSET, w - HERO_INSET, headerDp)
        val heroRadius = (cornerDp - HERO_INSET).coerceIn(8f, hero.height() / 2)
        val colors = theme.glassHero(dark).map { alpha(it, 0.90f) }.toIntArray()
        fill(canvas, hero, heroRadius, LinearGradient(hero.left, 0f, hero.right, hero.bottom, colors, null, Shader.TileMode.CLAMP))
        fill(
            canvas, hero, heroRadius,
            LinearGradient(0f, hero.top, 0f, hero.centerY(), alpha(white, ColorTheme.GLASS_SHEEN), alpha(white, 0.03f), Shader.TileMode.CLAMP),
        )
        rim(canvas, hero, heroRadius, dark = true, thick = false)
        return bitmap
    }

    private fun rim(canvas: Canvas, box: RectF, radius: Float, dark: Boolean, thick: Boolean) {
        val white = 0xFFFFFFFF.toInt()
        val bright = if (dark) 0.42f else 1f
        val side = if (dark) 0.20f else 0.66f
        fun ring(inset: Float, width: Float, strength: Float) {
            val r = RectF(box).apply { inset(inset + width / 2, inset + width / 2) }
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = width
                // 与应用里的高光边同一个道理：上下两条长边各自匀着亮，只在圆角里过渡到两侧
                val (from, to) = rimStops(r.height(), radius)
                shader = LinearGradient(
                    0f, r.top, 0f, r.bottom,
                    intArrayOf(alpha(white, bright * strength), alpha(white, side * strength), alpha(white, side * strength), alpha(white, bright * 0.6f * strength)),
                    floatArrayOf(0f, from, to, 1f), Shader.TileMode.CLAMP,
                )
            }
            val corner = (radius - inset - width / 2).coerceAtLeast(0f)
            canvas.drawRoundRect(r, corner, corner, paint)
        }
        ring(0f, 1.1f, 1f)
        if (thick) {
            ring(1.1f, 1.4f, 0.34f)
            ring(2.5f, 1.4f, 0.14f)
        }
    }

    private fun glowSpot(canvas: Canvas, box: RectF, cx: Float, cy: Float, r: Float, color: Int) =
        fill(canvas, box, 0f, RadialGradient(cx, cy, r, intArrayOf(color, alpha(color, 0f)), null, Shader.TileMode.CLAMP))

    private fun fill(canvas: Canvas, box: RectF, radius: Float, shader: Shader) {
        canvas.drawRoundRect(box, radius, radius, Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply { this.shader = shader })
    }

    private fun alpha(color: Int, a: Float): Int = (color and 0xFFFFFF) or ((a.coerceIn(0f, 1f) * 255).toInt() shl 24)
}
