package io.github.joyreverie.onebnu.ui.glass

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.os.PowerManager
import androidx.annotation.RequiresApi
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * 一片水面：内容像沉在水底，点一下荡开涟漪，水光的网纹缓缓流动。
 *
 * 两种用法：考试日历那样的小块 [always] 一直流动；课表这种整屏的平时完全静止（不加任何效果、不产生一帧），
 * 点一下才起涟漪，散尽后又回到普通绘制 —— 课表是拿来读的，不能一直晃。
 */
@Stable
class WaterState {

    internal class Drop(val x: Float, val y: Float, val strength: Float, var age: Float = 0f)

    private val drops = ArrayDeque<Drop>()

    /** 走过的秒数；画面读它，变一次就重画一次。 */
    internal var time by mutableFloatStateOf(0f)
        private set

    /** 有涟漪还没散。 */
    internal var lively by mutableStateOf(false)
        private set

    /** 涟漪的总强度，0～1，用来带出网纹再淡掉。 */
    internal val energy: Float
        get() = drops.maxOfOrNull { it.strength * fade(it.age) }?.coerceIn(0f, 1f) ?: 0f

    /** 在 [at]（水面自己的坐标，像素）落一滴水。 */
    fun touch(at: Offset, strength: Float = 1f) {
        if (drops.size >= MAX_DROPS) drops.removeFirst()
        drops.addLast(Drop(at.x, at.y, strength))
        lively = true
    }

    internal fun advance(seconds: Float) {
        drops.forEach { it.age += seconds }
        drops.removeAll { it.age > LIFE }
        time += seconds
        if (drops.isEmpty()) lively = false
    }

    /** 立刻平静下来。 */
    internal fun still() {
        drops.clear()
        lively = false
    }

    internal fun fill(out: FloatArray) {
        out.fill(0f)
        drops.forEachIndexed { i, d ->
            out[i * 4] = d.x
            out[i * 4 + 1] = d.y
            out[i * 4 + 2] = d.age
            out[i * 4 + 3] = d.strength * fade(d.age)
        }
    }

    internal companion object {
        const val MAX_DROPS = 6

        /** 一圈涟漪从起到散的秒数。 */
        const val LIFE = 1.4f

        /** 先快后慢地衰减，到 [LIFE] 时恰好为零，撤掉效果那一帧看不出跳变。 */
        fun fade(age: Float): Float {
            if (age >= LIFE) return 0f
            val tail = (1f - age / LIFE).coerceIn(0f, 1f)
            return exp(-1.1f * age) * tail
        }
    }
}

@Composable
fun rememberWater(): WaterState = remember { WaterState() }

/** 着色器只有 Android 13 起才有；更早的系统上内容照常显示，只是没有水波。 */
@Composable
fun Modifier.water(state: WaterState, always: Boolean): Modifier {
    val glass = LocalGlass.current ?: return this
    if (glass.tier != GlassTier.REFRACT || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return this
    val context = LocalContext.current
    // 省电模式下不一直流动，点一下仍有涟漪
    val flowing = always && remember { context.getSystemService(PowerManager::class.java)?.isPowerSaveMode != true }
    val web by produceState<Bitmap?>(null) { value = withContext(Dispatchers.Default) { CausticWeb.bitmap } }

    val window = LocalWindowInfo.current
    LaunchedEffect(state, flowing, window) {
        // 弹窗盖上来之后底下的水就停住：看不清也没人看，把每一帧都让给弹窗的动画
        fun moving() = window.isWindowFocused && (flowing || state.lively)
        while (true) {
            snapshotFlow { moving() }.first { it }
            var last = 0L
            while (moving()) {
                withFrameNanos { now ->
                    if (last == 0L) last = now
                    val passed = (now - last) / 1e9f
                    // 只有慢流时 60 帧就够；起了涟漪才跟满刷新率
                    if (state.lively || passed >= CALM_STEP) {
                        state.advance(passed.coerceAtMost(0.05f))
                        last = now
                    }
                }
            }
            if (!window.isWindowFocused) state.still()
        }
    }

    val painter = remember(web, glass) { web?.let { WaterPainter(it, glass.dark) } } ?: return this
    return graphicsLayer {
        // 先读时间：内容不用重画，只换这一层的效果
        val t = state.time
        // 效果会画满整个画布，不裁的话水纹会漫到标题和表头上
        clip = true
        renderEffect = if (flowing || state.lively) painter.effect(state, t, size, density, flowing) else null
    }
}

/** 手指落下（和拖动途中）在水面点出涟漪；只旁听，不影响点击与滚动。 */
fun Modifier.waterTouch(state: WaterState, trail: Boolean): Modifier = pointerInput(state, trail) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        if (!trail) {
            // 滚动、翻页不起涟漪：轻点一下，或按住没动，才算碰了水面
            val slop = viewConfiguration.touchSlop
            val moved = withTimeoutOrNull(HOLD_MS) {
                var away = false
                do {
                    val c = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
                    if (c != null && (c.position - down.position).getDistance() > slop) away = true
                } while (!away && c != null && c.pressed)
                away
            }
            if (moved != true) state.touch(down.position)
            return@awaitEachGesture
        }
        state.touch(down.position)
        var last = down.position
        do {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val c = event.changes.firstOrNull { it.id == down.id } ?: break
            if (hypot(c.position.x - last.x, c.position.y - last.y) > 34.dp.toPx()) {
                last = c.position
                state.touch(last, 0.55f)
            }
        } while (c.pressed)
    }
}

private const val HOLD_MS = 140L
private const val CALM_STEP = 1f / 66f

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class WaterPainter(web: Bitmap, private val dark: Boolean) {

    private val drops = FloatArray(WaterState.MAX_DROPS * 4)
    private val shader = RuntimeShader(WATER).apply {
        setInputShader(
            "web",
            BitmapShader(web, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).apply { filterMode = BitmapShader.FILTER_MODE_LINEAR },
        )
    }

    fun effect(state: WaterState, time: Float, size: Size, density: Float, flowing: Boolean): androidx.compose.ui.graphics.RenderEffect? {
        if (size.isEmpty()) return null
        state.fill(drops)
        val energy = state.energy
        shader.setFloatUniform("size", size.width, size.height)
        shader.setFloatUniform("time", time)
        shader.setFloatUniform("dp", density)
        shader.setFloatUniform("wave", if (flowing) 1.1f * density else 0.6f * density * energy)
        // 涟漪只是点到为止：字轻轻晃一下、泛一道微光，不打断阅读；整屏的课表再收着些
        shader.setFloatUniform("swell", density * if (flowing) 2.6f else 1.7f)
        val base = if (dark) 0.14f else 0.42f
        shader.setFloatUniform("glint", if (flowing) base * (1f + 0.15f * energy) else base * 0.25f * energy)
        shader.setFloatUniform("crest", (if (dark) 0.10f else 0.24f) * if (flowing) 1f else 0.8f)
        shader.setFloatUniform("shade", if (dark) 0.10f else 0.05f)
        shader.setFloatUniform("texel", CausticWeb.SIZE / (170f * density))
        shader.setFloatUniform("drops", drops)
        return RenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
    }
}

/**
 * 水底的光网：一张可以无缝平铺的细胞纹贴图，启动后第一次用到时在后台算一次。
 * 逐像素现算要在着色器里对每个点比九个邻居，预先算好再采样两次就够了。
 */
private object CausticWeb {
    const val SIZE = 256
    private const val CELLS = 22

    val bitmap: Bitmap by lazy {
        val rnd = Random(20261218)
        val xs = FloatArray(CELLS) { rnd.nextFloat() * SIZE }
        val ys = FloatArray(CELLS) { rnd.nextFloat() * SIZE }
        val px = IntArray(SIZE * SIZE)
        for (y in 0 until SIZE) for (x in 0 until SIZE) {
            var near = Float.MAX_VALUE
            var next = Float.MAX_VALUE
            for (i in 0 until CELLS) {
                val d = hypot(wrap(x - xs[i]), wrap(y - ys[i]))
                if (d < near) {
                    next = near
                    near = d
                } else if (d < next) {
                    next = d
                }
            }
            // 离两颗种子一样远的地方是网线；越靠近越亮，两侧柔和地落下去
            val edge = (next - near) / 7.5f
            val v = (exp(-edge * edge) * 255).toInt().coerceIn(0, 255)
            px[y * SIZE + x] = (0xFF shl 24) or (v shl 16) or (v shl 8) or v
        }
        Bitmap.createBitmap(px, SIZE, SIZE, Bitmap.Config.ARGB_8888)
    }

    private fun wrap(d: Float): Float {
        val a = kotlin.math.abs(d)
        return if (a > SIZE / 2f) SIZE - a else a
    }
}

/**
 * 水面：起伏的缓波 + 最多六圈涟漪一起推着画面走，再叠上网纹与波峰的反光、波谷的暗影。
 * 靠近边缘时位移收到零，不会把画面外的空白卷进来。颜色都按预乘透明度算，底下透明的地方也能有光。
 */
private const val WATER = """
    uniform shader content;
    uniform shader web;
    uniform float2 size;
    uniform float time;
    uniform float dp;
    uniform float wave;
    uniform float swell;
    uniform float glint;
    uniform float crest;
    uniform float shade;
    uniform float texel;
    uniform float4 drops[6];

    half4 main(float2 p) {
        float2 q = p / (dp * 44.0);
        float2 bend = wave * float2(
            sin(q.y * 1.9 + time * 1.15 + sin(q.x * 1.2 - time * 0.6)),
            cos(q.x * 1.7 - time * 0.95 + sin(q.y * 1.4 + time * 0.75)));
        float light = 0.0;
        for (int i = 0; i < 6; i++) {
            float4 d = drops[i];
            float2 v = p - d.xy;
            float r = length(v) + 0.001;
            float s = (r - d.z * dp * 120.0) / (dp * 15.0);
            float env = exp(-s * s) * d.w * smoothstep(0.0, 0.07, d.z);
            float2 dir = v / r;
            bend += dir * sin(s * 3.0) * env * swell;
            light += dot(dir, float2(-0.55, -0.83)) * cos(s * 3.0) * env;
        }
        float2 rim = min(p, size - p) / (dp * 12.0);
        bend *= clamp(min(rim.x, rim.y), 0.0, 1.0);
        half4 c = content.eval(clamp(p + bend, float2(0.5), size - 0.5));

        float2 u = (p + bend * 2.5) * texel;
        u += 9.0 * float2(sin(u.y * 0.035 + time * 0.50), cos(u.x * 0.031 - time * 0.43));
        float net = web.eval(u + float2(time * 5.0, time * 3.0)).r;
        float2 k = u * 0.71 + float2(97.0 - time * 4.0, 41.0 + time * 4.5);
        net = net * 0.62 + web.eval(k).r * 0.38;

        half up = half(clamp(net * net * glint + max(light, 0.0) * crest, 0.0, 1.0));
        half down = half(clamp(-light * shade, 0.0, 1.0));
        c.rgb *= 1.0 - down;
        c.a += (1.0 - c.a) * down;
        c.rgb += (1.0 - c.rgb) * up;
        c.a += (1.0 - c.a) * up;
        return c;
    }
"""
