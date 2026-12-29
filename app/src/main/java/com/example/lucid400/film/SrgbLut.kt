package com.example.lucid400.film

/** Fast sRGB encoding LUT used in hot pixel loops. */
internal object SrgbEncodeLut {
    private const val SIZE = 4096
    private val table = FloatArray(SIZE + 1) { i ->
        FilmMath.srgbEncode(i.toFloat() / SIZE)
    }

    operator fun invoke(linear: Float): Float {
        if (linear <= 0f) return 0f
        if (linear >= 1f) return 1f
        val p = linear * SIZE
        val i = p.toInt()
        val f = p - i
        return table[i] + (table[i + 1] - table[i]) * f
    }
}

/** Fast sRGB decoding LUT used by the JPG compatibility path. */
internal object SrgbDecodeLut {
    private const val SIZE = 4096
    private val table = FloatArray(SIZE + 1) { i ->
        FilmMath.srgbDecode(i.toFloat() / SIZE)
    }

    operator fun invoke(byteValue: Int): Float {
        val v = byteValue.coerceIn(0, 255)
        return table[(v * SIZE + 127) / 255]
    }
}
