package eu.kanade.domain.kuro

object KuroPageColors {

    /**
     * Composes a 4x5 row-major ColorMatrix array without Android dependencies for JVM testing.
     */
    fun colorMatrixOf(
        grayscale: Boolean,
        invertedColors: Boolean,
        scanEnhance: Boolean,
        amoledInkInvert: Boolean,
    ): FloatArray? {
        if (!grayscale && !invertedColors && !scanEnhance && !amoledInkInvert) return null

        var matrix = identityMatrix()
        if (amoledInkInvert) {
            matrix = multiplyMatrices(
                post = scaleOffsetMatrix(scale = -1.08f, offset = 248f),
                pre = matrix,
            )
        } else if (invertedColors) {
            matrix = multiplyMatrices(
                post = scaleOffsetMatrix(scale = -1f, offset = 255f),
                pre = matrix,
            )
        }

        if (scanEnhance) {
            matrix = multiplyMatrices(
                post = scaleOffsetMatrix(scale = 1.24f, offset = -28f),
                pre = matrix,
            )
        }

        if (grayscale) {
            matrix = multiplyMatrices(
                post = floatArrayOf(
                    0.2126f, 0.7152f, 0.0722f, 0f, 0f,
                    0.2126f, 0.7152f, 0.0722f, 0f, 0f,
                    0.2126f, 0.7152f, 0.0722f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f,
                ),
                pre = matrix,
            )
        }
        return matrix
    }

    private fun identityMatrix(): FloatArray = floatArrayOf(
        1f, 0f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f, 0f,
        0f, 0f, 1f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    )

    private fun scaleOffsetMatrix(scale: Float, offset: Float): FloatArray = floatArrayOf(
        scale, 0f, 0f, 0f, offset,
        0f, scale, 0f, 0f, offset,
        0f, 0f, scale, 0f, offset,
        0f, 0f, 0f, 1f, 0f,
    )

    private fun multiplyMatrices(post: FloatArray, pre: FloatArray): FloatArray {
        val out = FloatArray(20)
        for (r in 0..3) {
            val rowOff = r * 5
            for (c in 0..3) {
                var sum = 0f
                for (k in 0..3) {
                    sum += post[rowOff + k] * pre[k * 5 + c]
                }
                out[rowOff + c] = sum
            }
            var offsetSum = post[rowOff + 4]
            for (k in 0..3) {
                offsetSum += post[rowOff + k] * pre[k * 5 + 4]
            }
            out[rowOff + 4] = offsetSum
        }
        return out
    }
}
