package io.github.joyreverie.onebnu.ui.glass

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asComposeRenderEffect

/**
 * 玻璃控件背后那一块画面要做的处理：模糊 → 提一点饱和度 → 边缘折射。
 * 模糊与饱和度走系统自带的效果（系统会先降采样再模糊，比在着色器里逐点采样便宜得多），
 * 自己的着色器只负责折射，而且只有靠边的一圈需要多采两次样。
 */
internal object LensEffect {

    /** Android 12：只有模糊，没有可编程着色器。 */
    @RequiresApi(Build.VERSION_CODES.S)
    fun frosted(blurPx: Float, saturation: Float): androidx.compose.ui.graphics.RenderEffect =
        frost(blurPx, saturation).asComposeRenderEffect()

    /** Android 13 起：模糊之上再加边缘折射。 */
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun refracting(
        size: Size,
        radiusPx: Float,
        bezelPx: Float,
        depthPx: Float,
        fringe: Float,
        blurPx: Float,
        saturation: Float,
    ): androidx.compose.ui.graphics.RenderEffect = RenderEffect
        .createChainEffect(lens(size, radiusPx, bezelPx, depthPx, fringe, zoom = 1f), frost(blurPx, saturation))
        .asComposeRenderEffect()

    /** 一块通透的透镜：不模糊，只有边缘折射与 [zoom] 倍的放大。 */
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun clear(
        size: Size,
        radiusPx: Float,
        bezelPx: Float,
        depthPx: Float,
        fringe: Float,
        zoom: Float = 1f,
    ): androidx.compose.ui.graphics.RenderEffect =
        lens(size, radiusPx, bezelPx, depthPx, fringe, zoom).asComposeRenderEffect()

    /**
     * 浮在内容上的一滴水珠：中间原样透过，靠边的一圈把外侧的画面压缩着收进来，
     * 所以停在两个图标之间时，两边的图标都在边上露出一截。
     *
     * 图层要比水珠四周各大 [margin]，多出来的部分就是边缘能看到的外侧。
     * 着色器只编译一次；深度没变就复用上一次的效果。
     */
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    class Droplet(size: Size, margin: Float, radiusPx: Float, bezelPx: Float, fringe: Float) {
        private val shader = RuntimeShader(DROPLET).apply {
            setFloatUniform("size", size.width, size.height)
            setFloatUniform("margin", margin)
            setFloatUniform("radius", radiusPx)
            setFloatUniform("bezel", bezelPx.coerceAtLeast(1f))
            setFloatUniform("fringe", fringe)
        }
        private var depth = Float.NaN
        private var last: androidx.compose.ui.graphics.RenderEffect? = null

        fun at(depthPx: Float): androidx.compose.ui.graphics.RenderEffect {
            last?.takeIf { kotlin.math.abs(depth - depthPx) < 0.25f }?.let { return it }
            depth = depthPx
            shader.setFloatUniform("depth", depthPx)
            return RenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect().also { last = it }
        }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun lens(size: Size, radiusPx: Float, bezelPx: Float, depthPx: Float, fringe: Float, zoom: Float): RenderEffect =
        RenderEffect.createRuntimeShaderEffect(lensShader(size, radiusPx, bezelPx, depthPx, fringe, zoom), "content")

    /** 直接当画笔用的折射着色器，画面经输入 "content" 给进去；不必为一张静止的图另开离屏图层。 */
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun lensShader(size: Size, radiusPx: Float, bezelPx: Float, depthPx: Float, fringe: Float, zoom: Float = 1f): RuntimeShader =
        RuntimeShader(LENS).apply {
            setFloatUniform("size", size.width, size.height)
            setFloatUniform("radius", radiusPx)
            setFloatUniform("bezel", bezelPx.coerceAtLeast(1f))
            setFloatUniform("depth", depthPx)
            setFloatUniform("fringe", fringe)
            setFloatUniform("zoom", zoom)
        }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun frost(blurPx: Float, saturation: Float): RenderEffect = RenderEffect.createColorFilterEffect(
        ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(saturation) }),
        RenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP),
    )

    /**
     * 把控件当成一块边缘磨圆的厚玻璃：离边 [bezel] 以内是弧面，越靠边越陡，看到的画面就越往里偏，
     * 于是边上映出的是更靠中间的内容；中间是平的，原样透过。
     * 红蓝两色偏移量差一点点，弧面上出现很淡的色边。
     */
    private const val LENS = """
        uniform shader content;
        uniform float2 size;
        uniform float radius;
        uniform float bezel;
        uniform float depth;
        uniform float fringe;
        uniform float zoom;

        half4 main(float2 p) {
            float2 c = p - size * 0.5;
            float2 q = abs(c) - size * 0.5 + radius;
            float2 corner = max(q, float2(0.0));
            float reach = length(corner);
            // 到圆角矩形边界的有向距离，里面是负的
            float dist = reach + min(max(q.x, q.y), 0.0) - radius;
            float t = clamp(1.0 + dist / bezel, 0.0, 1.0);
            float2 base = size * 0.5 + c / zoom;
            if (t <= 0.0) return content.eval(base);

            float2 n;
            if (reach > 0.0001) {
                n = corner / reach;
            } else {
                n = q.x > q.y ? float2(1.0, 0.0) : float2(0.0, 1.0);
            }
            n *= float2(c.x < 0.0 ? -1.0 : 1.0, c.y < 0.0 ? -1.0 : 1.0);

            // 四分之一圆弧的坡度：平处为 0，贴边时到 1
            float slope = 1.0 - sqrt(max(1.0 - t * t, 0.0));
            float2 bend = -n * slope * depth;
            half4 mid = content.eval(base + bend);
            mid.r = content.eval(base + bend * (1.0 + fringe)).r;
            mid.b = content.eval(base + bend * (1.0 - fringe)).b;
            return mid;
        }
    """

    private const val DROPLET = """
        uniform shader content;
        uniform float2 size;
        uniform float margin;
        uniform float radius;
        uniform float bezel;
        uniform float depth;
        uniform float fringe;

        half4 main(float2 p) {
            float2 c = p - margin - size * 0.5;
            float2 q = abs(c) - size * 0.5 + radius;
            float2 corner = max(q, float2(0.0));
            float reach = length(corner);
            float dist = reach + min(max(q.x, q.y), 0.0) - radius;
            if (dist > 1.5) return half4(0.0);
            float t = clamp(1.0 + dist / bezel, 0.0, 1.0);
            if (t <= 0.0) return content.eval(p);
            float2 n = reach > 0.0001 ? corner / reach : (q.x > q.y ? float2(1.0, 0.0) : float2(0.0, 1.0));
            n *= float2(c.x < 0.0 ? -1.0 : 1.0, c.y < 0.0 ? -1.0 : 1.0);
            // 往外看，而且越靠边看得越远：采样点始终单调向外，画面只会压缩，不会翻折出碎影
            float2 bend = n * (t * t * t) * depth;
            half4 mid = content.eval(p + bend);
            mid.r = content.eval(p + bend * (1.0 - fringe)).r;
            mid.b = content.eval(p + bend * (1.0 + fringe)).b;
            return mid;
        }
    """
}
