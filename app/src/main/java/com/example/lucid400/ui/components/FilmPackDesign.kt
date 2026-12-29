package com.example.lucid400.ui.components

import com.example.lucid400.model.FilmStock

/**
 * Hand-drawn, house-made canister artwork per stock. The palettes and label layouts are inspired by
 * the publicly visible colour schemes of the real retail packs (for recognition), but no official
 * logo, typeface or packaging artwork is copied. Text on every canister describes the stock itself.
 */
data class FilmPackDesign(
    val style: PackStyle,
    val bodyTop: Long,
    val bodyMid: Long,
    val bodyBottom: Long,
    val capTop: Long,
    val capMid: Long,
    val capBottom: Long,
    val labelBg: Long,
    val labelInk: Long,
    val bandTop: Long,
    val bandBottom: Long,
    val accent: Long,
    val leader: Long,
    val line1: String,
    val line2: String,
    val line3: String,
)

enum class PackStyle {
    PORTRA, GOLD, EKTAR, ULTRAMAX, E100,
    SUPERIA, PRO400H, VELVIA, PROVIA, ACROS,
    TRIX, HP5, DELTA, CINESTILL, LOMO,
    LUCKY_C400, LUCKY_C200, LUCKY_SHD100, LUCKY_SHD400,
}

object FilmPackDesigns {
    private val designs: Map<String, FilmPackDesign> = mapOf(
        "portra400" to FilmPackDesign(
            PackStyle.PORTRA,
            0xFFFAD85E, 0xFFF1C13A, 0xFFC58E19,
            0xFF5C5348, 0xFF2D2822, 0xFF12100D,
            0xFFF6ECD4, 0xFF1C345D,
            0xFF1E3A6C, 0xFFE0702A, 0xFFE0702A, 0xFFEADBBE,
            "PORTRA", "400", "PROFESSIONAL",
        ),
        "gold200" to FilmPackDesign(
            PackStyle.GOLD,
            0xFFFBDD60, 0xFFF2BF24, 0xFFC7870F,
            0xFFF3C63A, 0xFFCB8D17, 0xFF845608,
            0xFFFFF4D0, 0xFF2A1B05,
            0xFFD42520, 0xFFD42520, 0xFFE7691E, 0xFFF5E5BD,
            "GOLD", "200", "COLOR",
        ),
        "ektar100" to FilmPackDesign(
            PackStyle.EKTAR,
            0xFFDB3640, 0xFFB81C2B, 0xFF760C16,
            0xFF3C3C3E, 0xFF1D1D1F, 0xFF080809,
            0xFFF7EFE2, 0xFF151515,
            0xFF161616, 0xFFF1B62D, 0xFFE45B27, 0xFFF3E3C7,
            "EKTAR", "100", "PROFESSIONAL",
        ),
        "ultramax400" to FilmPackDesign(
            PackStyle.ULTRAMAX,
            0xFFFCDE58, 0xFFF4C01E, 0xFFC4870F,
            0xFFF6C82C, 0xFFDDA316, 0xFF956408,
            0xFFFFF0B8, 0xFF1C4894,
            0xFFD42127, 0xFF1F4E9C, 0xFFD42127, 0xFFF5E4BB,
            "ULTRAMAX", "400", "COLOR",
        ),
        "ektachrome100" to FilmPackDesign(
            PackStyle.E100,
            0xFFF5F6F6, 0xFFD9DDDF, 0xFF959DA4,
            0xFFE8EBED, 0xFFB4BBC0, 0xFF666D74,
            0xFF1E5EA6, 0xFFF7F6EE,
            0xFF143E73, 0xFFE97824, 0xFFF2C448, 0xFFF1E8D7,
            "EKTACHROME", "E100", "E-6",
        ),
        "superiax400" to FilmPackDesign(
            PackStyle.SUPERIA,
            0xFF2F946C, 0xFF1F6B4D, 0xFF103D2C,
            0xFF3DA17A, 0xFF1B6045, 0xFF0D3022,
            0xFFF2F4E7, 0xFF174C39,
            0xFF1F7A55, 0xFFD12B7C, 0xFFE2CE49, 0xFFF1EAD5,
            "SUPERIA", "X-TRA 400", "4TH COLOR",
        ),
        "pro400h" to FilmPackDesign(
            PackStyle.PRO400H,
            0xFFEDF2ED, 0xFFD5DED8, 0xFFA0AFA8,
            0xFFF0F3EF, 0xFFC3CEC8, 0xFF85938D,
            0xFFF0F4EF, 0xFF285246,
            0xFF86BDA4, 0xFFE2B7BF, 0xFF6FA98F, 0xFFF2ECD9,
            "PRO", "400H", "FUJICOLOR",
        ),
        "velvia50" to FilmPackDesign(
            PackStyle.VELVIA,
            0xFF31563C, 0xFF172C20, 0xFF08110C,
            0xFF2F503A, 0xFF12241A, 0xFF050C08,
            0xFFE8D6A0, 0xFF142419,
            0xFF1C4A32, 0xFFB5943C, 0xFFB5943C, 0xFFEADDB6,
            "VELVIA", "50", "FUJICHROME",
        ),
        "provia100f" to FilmPackDesign(
            PackStyle.PROVIA,
            0xFF38647E, 0xFF1D4057, 0xFF0F2533,
            0xFFD8DEE2, 0xFFA6AFB6, 0xFF6D7981,
            0xFFDDE2E4, 0xFF153A52,
            0xFF26656A, 0xFF245F92, 0xFF26656A, 0xFFE6DFD2,
            "PROVIA", "100F", "FUJICHROME",
        ),
        "acros100ii" to FilmPackDesign(
            PackStyle.ACROS,
            0xFF2C3137, 0xFF181C20, 0xFF07090B,
            0xFF3B4147, 0xFF1C2024, 0xFF08090B,
            0xFFE4E7E9, 0xFF121518,
            0xFF121518, 0xFF7E9CAE, 0xFF8FB4C8, 0xFFE4E0D5,
            "ACROS", "100 II", "NEOPAN",
        ),
        "trix400" to FilmPackDesign(
            PackStyle.TRIX,
            0xFF313131, 0xFF171717, 0xFF060606,
            0xFF3B3B3B, 0xFF171717, 0xFF050505,
            0xFFF2C21B, 0xFF111111,
            0xFF111111, 0xFF111111, 0xFFF2C21B, 0xFFE9DDC2,
            "TRI-X", "400", "BLACK & WHITE",
        ),
        "hp5plus400" to FilmPackDesign(
            PackStyle.HP5,
            0xFF2C2C2C, 0xFF151515, 0xFF060606,
            0xFF343434, 0xFF181818, 0xFF050505,
            0xFFEDE7D8, 0xFF161616,
            0xFF2E7D4F, 0xFF1B1B1B, 0xFF2E7D4F, 0xFFE7DABC,
            "HP5", "PLUS 400", "ILFORD",
        ),
        "delta100" to FilmPackDesign(
            PackStyle.DELTA,
            0xFF262626, 0xFF111111, 0xFF040404,
            0xFF353535, 0xFF151515, 0xFF050505,
            0xFFF0F0EA, 0xFF111111,
            0xFFE5C231, 0xFF111111, 0xFFE5C231, 0xFFE5DFD0,
            "DELTA", "100", "PROFESSIONAL",
        ),
        "cinestill800t" to FilmPackDesign(
            PackStyle.CINESTILL,
            0xFF2C4B6A, 0xFF15283E, 0xFF07121F,
            0xFFC0C4C7, 0xFF7C8388, 0xFF3B4146,
            0xFFD73327, 0xFFFFF4DF,
            0xFF0D1B2B, 0xFF0D1B2B, 0xFFF1E5D2, 0xFFC7BCAA,
            "CINESTILL", "800T", "TUNGSTEN 3200K",
        ),
        "lomochromepurple" to FilmPackDesign(
            PackStyle.LOMO,
            0xFF8F40C8, 0xFF5B269E, 0xFF2B0E55,
            0xFFC9329B, 0xFF7A1E82, 0xFF3A115B,
            0xFF1D1038, 0xFFF8ECFF,
            0xFFE53D9A, 0xFF49D5C4, 0xFFE53D9A, 0xFFE0B6E2,
            "LOMOCHROME", "PURPLE", "ISO 100-400",
        ),
        "luckyc400" to FilmPackDesign(
            PackStyle.LUCKY_C400,
            0xFFE3BF6C, 0xFFC89C45, 0xFF8A6422,
            0xFF3A2A20, 0xFF201712, 0xFF0C0806,
            0xFFB51D25, 0xFFFFF2D5,
            0xFFF1C453, 0xFFF1C453, 0xFFF1C453, 0xFFEBD8B2,
            "LUCKY", "C400", "COLOR 400",
        ),
        "luckyc200" to FilmPackDesign(
            PackStyle.LUCKY_C200,
            0xFFF8EAED, 0xFFEBCAD2, 0xFFB88A98,
            0xFFC93A78, 0xFF8E2151, 0xFF4A1130,
            0xFFC32869, 0xFFFFF7EE,
            0xFF2B8C92, 0xFF2B8C92, 0xFFF6D4A4, 0xFFF3E5D0,
            "LUCKY", "C200", "COLOR 200",
        ),
        "luckyshd100" to FilmPackDesign(
            PackStyle.LUCKY_SHD100,
            0xFF3C3C3C, 0xFF1C1C1C, 0xFF080808,
            0xFF404040, 0xFF1A1A1A, 0xFF070707,
            0xFFE9E2D2, 0xFF161616,
            0xFFB5222A, 0xFF1B1B1B, 0xFFB5222A, 0xFFE5D6B8,
            "LUCKY", "SHD 100", "PANCHROMATIC",
        ),
        "luckyshd400" to FilmPackDesign(
            PackStyle.LUCKY_SHD400,
            0xFF303030, 0xFF151515, 0xFF040404,
            0xFF393939, 0xFF191919, 0xFF050505,
            0xFFDFC073, 0xFF151515,
            0xFF111111, 0xFFB5222A, 0xFFB5222A, 0xFFE7D8B8,
            "LUCKY", "SHD 400", "PANCHROMATIC",
        ),
    )

    fun of(film: FilmStock): FilmPackDesign = designs[film.id] ?: fallback(film)

    private fun fallback(film: FilmStock): FilmPackDesign {
        val p = film.palette
        return FilmPackDesign(
            PackStyle.GOLD,
            lighten(p.body, 0.25f), p.body, darken(p.body, 0.35f),
            lighten(p.cap, 0.25f), p.cap, darken(p.cap, 0.4f),
            p.paper, p.ink, p.accent, p.accent, p.accent, p.paper,
            film.name.uppercase(), film.iso.toString(), film.type.english,
        )
    }

    private fun lighten(color: Long, f: Float): Long = blend(color, 0xFFFFFFFF, f)
    private fun darken(color: Long, f: Float): Long = blend(color, 0xFF000000, f)
    private fun blend(a: Long, b: Long, f: Float): Long {
        val ar = ((a shr 16) and 0xFF).toInt(); val ag = ((a shr 8) and 0xFF).toInt(); val ab = (a and 0xFF).toInt()
        val br = ((b shr 16) and 0xFF).toInt(); val bg = ((b shr 8) and 0xFF).toInt(); val bb = (b and 0xFF).toInt()
        val r = (ar + (br - ar) * f).toInt().coerceIn(0, 255)
        val g = (ag + (bg - ag) * f).toInt().coerceIn(0, 255)
        val bl = (ab + (bb - ab) * f).toInt().coerceIn(0, 255)
        return (0xFFL shl 24) or (r.toLong() shl 16) or (g.toLong() shl 8) or bl.toLong()
    }
}
