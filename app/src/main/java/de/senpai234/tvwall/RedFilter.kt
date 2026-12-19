package de.senpai234.tvwall

/**
 * The red light filter as a colour matrix (Android's 4x5 layout, values 0..255).
 *
 * At [strength] 1 green and blue are removed entirely and the brightness of each pixel goes
 * into the red channel, so the picture stays readable but contains no blue light. Black stays
 * black. Below 1 the original picture is mixed in.
 */
object RedFilter {

    fun matrix(strength: Float): FloatArray {
        val s = strength.coerceIn(0f, 1f)
        val keep = 1f - s
        return floatArrayOf(
            keep + s * LUMA_R, s * LUMA_G, s * LUMA_B, 0f, 0f,
            0f, keep, 0f, 0f, 0f,
            0f, 0f, keep, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        )
    }

    // Perceived brightness of red, green and blue (Rec. 601).
    private const val LUMA_R = 0.299f
    private const val LUMA_G = 0.587f
    private const val LUMA_B = 0.114f
}
