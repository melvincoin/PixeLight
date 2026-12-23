package nl.linkedtoday.pixellight

import kotlin.math.abs

/** Local frames only. The Java renderer has no Binder, service or file access. */
class PreviewFrames(look: Ambient) {
    private val renderer = nl.linkedtoday.pixellight.core.Renderer()
    private val config = look.toJson()
    fun frame(elapsed: Long): IntArray = renderer.frame(config, elapsed, LED_COUNT)
}

object Renderer {
    fun frame(pattern: Pattern, tMs: Long, cfg: Ambient): IntArray =
        PreviewFrames(cfg.copy(pattern = pattern)).frame(tMs)

    fun hsv(h: Float, s: Float = 1f, v: Float = 1f): Int {
        val c = v * s
        val x = c * (1 - abs((h / 60f) % 2 - 1))
        val m = v - c
        val (r, g, b) = when (((h / 60).toInt()) % 6) {
            0 -> Triple(c, x, 0f)
            1 -> Triple(x, c, 0f)
            2 -> Triple(0f, c, x)
            3 -> Triple(0f, x, c)
            4 -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        return (0xFF shl 24) or
            (((r + m) * 255).toInt() shl 16) or
            (((g + m) * 255).toInt() shl 8) or
            ((b + m) * 255).toInt()
    }
}
