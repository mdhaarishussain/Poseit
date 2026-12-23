package com.poseit.app.detect

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Finds the lines inside a figure: an arm across the chest, a hand at the chin, one leg over the other. A silhouette
 * alone hides them, and they are often what makes the pose.
 *
 * A Canny edge detector on the colours of the sample picture (smooth, find where the colour changes fastest, keep faint
 * edges only when they continue a clear one). Pure Kotlin on flat arrays; about 0.1 s for a guide on a phone.
 */
internal object InnerLines {

    /** A round area without lines, in pixels: the face, whose eyes and mouth would only lie over the user's own. */
    class Blank(val x: Float, val y: Float, val radius: Float)

    private const val SMOOTH = 1.6f
    private const val SMOOTH_EDGES = 1f

    /** Colour change per pixel (of 255) that starts a line, and that is enough to continue one. */
    private const val CLEAR = 11f
    private const val FAINT = 5f

    /** Shorter lines are creases and buttons. */
    private const val MIN_LENGTH_PX = 38

    /** Distance to the silhouette within which its own line already says everything. */
    private const val RIM_PX = 7

    /**
     * @param pixels ARGB (not premultiplied), row by row
     * @param mask the figure, as for [GuideRenderer.render]
     * @return the pixels on a line
     */
    fun find(pixels: IntArray, mask: BooleanArray, width: Int, height: Int, blanks: List<Blank> = emptyList()): BooleanArray {
        val n = width * height
        require(pixels.size >= n && mask.size >= n) { "Picture and mask don't fit $width x $height" }
        val strength = FloatArray(n)
        val bestX = FloatArray(n)
        val bestY = FloatArray(n)
        val best = FloatArray(n)
        val kernel = gaussian(SMOOTH)
        for (shift in intArrayOf(16, 8, 0)) {
            val channel = FloatArray(n) { i ->
                val p = pixels[i]
                val a = (p ushr 24) / 255f
                ((p shr shift) and 0xFF) * a + 128f * (1f - a)
            }
            blur(channel, width, height, kernel)
            for (y in 1 until height - 1) {
                val row = y * width
                for (x in 1 until width - 1) {
                    val i = row + x
                    if (!mask[i]) continue
                    val above = i - width
                    val below = i + width
                    val dx = (channel[above + 1] + 2f * channel[i + 1] + channel[below + 1] - channel[above - 1] - 2f * channel[i - 1] - channel[below - 1]) / 8f
                    val dy = (channel[below - 1] + 2f * channel[below] + channel[below + 1] - channel[above - 1] - 2f * channel[above] - channel[above + 1]) / 8f
                    val m = dx * dx + dy * dy
                    strength[i] += m
                    if (m > best[i]) {
                        best[i] = m
                        bestX[i] = dx
                        bestY[i] = dy
                    }
                }
            }
        }
        for (i in 0 until n) strength[i] = sqrt(strength[i])
        blur(strength, width, height, gaussian(SMOOTH_EDGES))

        val rim = GuideRenderer.squaredDistanceToEdge(mask, width, height, RIM_PX)
        val ridge = BooleanArray(n)
        for (y in 1 until height - 1) for (x in 1 until width - 1) {
            val i = y * width + x
            val s = strength[i]
            if (s <= FAINT || !mask[i] || rim[i] != Int.MAX_VALUE) continue
            if (blanks.any { b -> (x - b.x) * (x - b.x) + (y - b.y) * (y - b.y) < b.radius * b.radius }) continue
            // Strongest across the line, in one of four directions.
            val across = when (((atan2(bestY[i], bestX[i]) / (PI / 4)).roundToInt() % 4 + 4) % 4) {
                0 -> 1
                1 -> width + 1
                2 -> width
                else -> width - 1
            }
            ridge[i] = s >= strength[i - across] && s > strength[i + across]
        }
        return longClearLines(ridge, strength, width, height)
    }

    /** Keeps connected lines that are clear somewhere and long enough. */
    private fun longClearLines(ridge: BooleanArray, strength: FloatArray, width: Int, height: Int): BooleanArray {
        val out = BooleanArray(ridge.size)
        val visited = BooleanArray(ridge.size)
        val queue = IntArray(ridge.size)
        for (start in ridge.indices) {
            if (!ridge[start] || visited[start]) continue
            var head = 0
            var tail = 0
            var clear = false
            queue[tail++] = start
            visited[start] = true
            while (head < tail) {
                val i = queue[head++]
                if (strength[i] > CLEAR) clear = true
                val x = i % width
                val y = i / width
                for (ny in maxOf(y - 1, 0)..minOf(y + 1, height - 1)) for (nx in maxOf(x - 1, 0)..minOf(x + 1, width - 1)) {
                    val j = ny * width + nx
                    if (ridge[j] && !visited[j]) {
                        visited[j] = true
                        queue[tail++] = j
                    }
                }
            }
            if (clear && tail >= MIN_LENGTH_PX) for (k in 0 until tail) out[queue[k]] = true
        }
        return out
    }

    private fun gaussian(sigma: Float): FloatArray {
        val r = ceil(3f * sigma).toInt()
        val k = FloatArray(2 * r + 1) { val d = abs(it - r); exp(-d * d / (2f * sigma * sigma)) }
        val sum = k.sum()
        return FloatArray(k.size) { k[it] / sum }
    }

    /** In place, rows then columns; the border repeats. */
    private fun blur(v: FloatArray, width: Int, height: Int, kernel: FloatArray) {
        val r = kernel.size / 2
        val line = FloatArray(maxOf(width, height))
        for (y in 0 until height) {
            val row = y * width
            for (x in 0 until width) line[x] = v[row + x]
            for (x in 0 until width) {
                var sum = 0f
                for (k in kernel.indices) sum += kernel[k] * line[(x + k - r).coerceIn(0, width - 1)]
                v[row + x] = sum
            }
        }
        for (x in 0 until width) {
            for (y in 0 until height) line[y] = v[y * width + x]
            for (y in 0 until height) {
                var sum = 0f
                for (k in kernel.indices) sum += kernel[k] * line[(y + k - r).coerceIn(0, height - 1)]
                v[y * width + x] = sum
            }
        }
    }
}
