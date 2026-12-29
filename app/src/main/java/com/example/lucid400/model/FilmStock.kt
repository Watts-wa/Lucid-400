package com.example.lucid400.model

/**
 * Lucid 400 film emulation model.
 *
 * Every film stock is described by data only: no look is hard-coded in the renderer.  The renderer
 * consumes these versioned presets so that a look can be reproduced, diffed and versioned.
 *
 * The values are estimates assembled in 2026 from manufacturer data sheets/pages and published
 * community observations.  They are NOT measured spectral response curves and no film manufacturer
 * endorses or supplies this project.
 */
enum class FilmType(val label: String, val english: String, val isColor: Boolean, val isReversal: Boolean) {
    COLOR_NEGATIVE("彩色负片", "C-41 COLOUR NEGATIVE", true, false),
    COLOR_REVERSAL("彩色反转片", "E-6 COLOUR REVERSAL", true, true),
    BLACK_AND_WHITE("黑白负片", "BLACK & WHITE NEGATIVE", false, false),
    SPECIAL("特效彩色负片", "EXPERIMENTAL COLOUR NEGATIVE", true, false),
}

enum class FilmAspect(val label: String, val ratio: Float, val note: String) {
    RATIO_4_3("4:3", 4f / 3f, "传感器原生画幅"),
    RATIO_3_2("3:2", 3f / 2f, "经典 135 胶片画幅"),
    RATIO_16_9("16:9", 16f / 9f, "宽银幕"),
    RATIO_1_1("1:1", 1f, "中画幅方格"),
}

enum class ShutterColor(
    val label: String,
    val highlight: Long,
    val base: Long,
    val shade: Long,
    val ink: Long,
) {
    SILVER("银色", 0xFFF6F3EB, 0xFFBFC2C3, 0xFF686D71, 0xFF2B2C2D),
    RED("红色", 0xFFFF8270, 0xFFD83035, 0xFF7C111A, 0xFF3B090C),
    YELLOW("黄色", 0xFFFFEC91, 0xFFF2B920, 0xFF956108, 0xFF3E2A04),
    ORANGE("橙色", 0xFFFFC07C, 0xFFF07B24, 0xFF95400D, 0xFF3F1B06),
}

enum class WatermarkStyle(val label: String, val note: String) {
    NONE("无水印", "只保留纯净画面"),
    SIGNATURE("Lucid 签名", "右下角留一枚可自定义名字的签名"),
    SIGNATURE_DATE("签名 + 日期", "签名旁记录拍摄日期；名字可在下方填写"),
    DATE_STAMP("纯日期", "右下角橙红色发光的胶片日期戳，仅显示 年 月 日"),
    FILM_BORDER("胶片边框", "带片边标记的黑色胶片框"),
}

/** Text colour used by the baked-in signatures and film-edge markings. */
enum class WatermarkInk(val label: String, val note: String, val argb: Int) {
    WHITE("白色", "接近传统胶片片边的米白色字", 0xFFF1E8D8.toInt()),
    ORANGE("橙色", "暖橙色的片边字，像旧胶片上的彩色编号", 0xFFFF8A3C.toInt()),
}

data class FilmPalette(
    val body: Long,
    val accent: Long,
    val paper: Long,
    val ink: Long,
    val cap: Long,
)

/** Normalised H&D (density vs. exposure) response. All values are per-stop unless noted. */
data class ToneParams(
    val toeStops: Float,
    val toeFloor: Float,
    val slope: Float,
    val shoulderStops: Float,
    /** Density range used when scanning / inverting the developed film. Higher = more contrast. */
    val densityMax: Float,
    /** Exposure bias in stops applied before the characteristic curve. */
    val exposureBias: Float = 0f,
    /**
     * Scan/print contrast applied after removing the Dmin/base-fog floor. Values below 1 lift the
     * midtones of dense stocks (Velvia, Ektar) without changing the H&D curve itself.
     */
    val scanGamma: Float = 1f,
    /** Small print-paper black lift so the shadow toe never becomes a dead digital zero. */
    val blackLift: Float = 0.008f,
)

/**
 * Film colour response. Matrix is row-major in scene-linear light and models dye-layer crosstalk /
 * colour balance before development. Saturation and split-tone values are applied after scan.
 */
data class ColorResponseParams(
    val matrix: FloatArray,
    val saturation: Float = 1f,
    val satShadows: Float = 1f,
    val satMidtones: Float = 1f,
    val satHighlights: Float = 1f,
    val satReds: Float = 1f,
    val satYellows: Float = 1f,
    val satGreens: Float = 1f,
    val satCyans: Float = 1f,
    val satBlues: Float = 1f,
    val satMagentas: Float = 1f,
    /** Additive offsets in display-encoded RGB, weighted by luminance zone. */
    val shadowTint: FloatArray = floatArrayOf(0f, 0f, 0f),
    val midTint: FloatArray = floatArrayOf(0f, 0f, 0f),
    val highlightTint: FloatArray = floatArrayOf(0f, 0f, 0f),
    /** Spectral approximation for panchromatic B&W stocks: R, G, B weights. */
    val bwMix: FloatArray = floatArrayOf(0.30f, 0.58f, 0.12f),
)

/**
 * Grain is synthesized in optical density before the scan transform.
 * intensity is the standard deviation in normalised density units.
 * size is the dominant grain-cell size in pixels for a 4000 px long edge.
 */
data class GrainParams(
    val intensity: Float,
    val size: Float,
    val shadowWeight: Float,
    val midWeight: Float,
    val highlightWeight: Float,
    val rgbCorrelation: Float,
    val clump: Float,
)

data class HalationParams(
    val strength: Float,
    val radius: Float,
    val threshold: Float,
    val edgeBias: Float,
    val color: FloatArray,
)

data class LensParams(
    val vignetteStrength: Float,
    val vignetteFalloff: Float,
    val edgeSoftening: Float,
    val edgeSofteningStart: Float,
    val chromaticAberration: Float,
)

/** Per-stock tendencies; the user-facing master switches live in settings. */
data class DefectParams(
    val frameJitter: Float,
    val flicker: Float,
    val dust: Float,
    val scratches: Float,
)

data class FilmStock(
    val id: String,
    val name: String,
    val alias: String?,
    val shortName: String,
    val iso: Int,
    val type: FilmType,
    val palette: FilmPalette,
    val style: String,
    val traits: String,
    val colorSensitivity: String,
    val targetNote: String,
    val tone: ToneParams,
    val color: ColorResponseParams,
    val grain: GrainParams,
    val halation: HalationParams,
    val lens: LensParams,
    val defects: DefectParams,
    val sources: List<String>,
    val version: String = "1.0.0",
) {
    val label: String get() = if (alias.isNullOrBlank()) name else "$name / $alias"
    val isColor: Boolean get() = type.isColor
    val isReversal: Boolean get() = type.isReversal
}

fun matrix3(vararg values: Float): FloatArray {
    require(values.size == 9) { "A 3x3 matrix needs 9 values" }
    return values.copyOf()
}
