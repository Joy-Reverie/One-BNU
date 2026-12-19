package io.github.joyreverie.onebnu.ui.glass

/**
 * 小图的模糊：横竖各做三遍均值，结果接近高斯。每个像素的开销与半径无关，
 * 四五百像素高的缩略图在后台几毫秒就能算完，所有系统版本都能用。
 */
internal object SoftBlur {

    /** 就地模糊 [px]（不透明的 ARGB，逐行排列），边缘外按最靠边的像素补。 */
    fun blur(px: IntArray, width: Int, height: Int, radius: Int) {
        if (width <= 0 || height <= 0 || radius <= 0) return
        val line = IntArray(maxOf(width, height))
        repeat(3) {
            for (y in 0 until height) pass(px, line, y * width, 1, width, radius)
            for (x in 0 until width) pass(px, line, x, width, height, radius)
        }
    }

    private fun pass(px: IntArray, line: IntArray, start: Int, step: Int, count: Int, radius: Int) {
        for (i in 0 until count) line[i] = px[start + i * step]
        val last = count - 1
        val span = radius * 2 + 1
        var r = 0
        var g = 0
        var b = 0
        for (i in -radius..radius) {
            val c = line[i.coerceIn(0, last)]
            r += c shr 16 and 0xFF
            g += c shr 8 and 0xFF
            b += c and 0xFF
        }
        for (i in 0 until count) {
            px[start + i * step] = (0xFF shl 24) or
                ((r + span / 2) / span shl 16) or ((g + span / 2) / span shl 8) or ((b + span / 2) / span)
            val enter = line[(i + radius + 1).coerceAtMost(last)]
            val leave = line[(i - radius).coerceAtLeast(0)]
            r += (enter shr 16 and 0xFF) - (leave shr 16 and 0xFF)
            g += (enter shr 8 and 0xFF) - (leave shr 8 and 0xFF)
            b += (enter and 0xFF) - (leave and 0xFF)
        }
    }
}
