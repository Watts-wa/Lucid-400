package com.example.lucid400.model

/**
 * The 19 film stocks requested for Lucid 400, in display order.
 *
 * Each record is a self-contained, versioned recipe: H&D curve, colour response, grain model,
 * halation/optics and per-stock defect tendencies.  See README.md for the research notes and links;
 * the numbers are deliberate approximations for a mobile RGB sensor, not scanned manufacturer LUTs.
 */
object FilmCatalog {

    const val CATALOG_VERSION = "1.0.0"
    const val DEFAULT_FILM_ID = "portra400"

    val films: List<FilmStock> = listOf(
        portra400(),
        gold200(),
        ektar100(),
        ultramax400(),
        superiaXtra400(),
        pro400h(),
        velvia50(),
        provia100f(),
        ektachromeE100(),
        triX400(),
        hp5Plus400(),
        acros100II(),
        cinestill800t(),
        delta100(),
        lomoChromePurple(),
        luckyC400(),
        luckyC200(),
        luckyShd100(),
        luckyShd400(),
    )

    private val byId: Map<String, FilmStock> = films.associateBy { it.id }

    fun byId(id: String): FilmStock = byId[id] ?: byId.getValue(DEFAULT_FILM_ID)

    fun exists(id: String): Boolean = byId.containsKey(id)

    // ---------------------------------------------------------------------------------------------
    // Colour stocks
    // ---------------------------------------------------------------------------------------------

    private fun portra400() = colorStock(
        id = "portra400", name = "Portra 400", alias = null, shortName = "Portra 400", iso = 400,
        type = FilmType.COLOR_NEGATIVE,
        palette = palette(0xFFE7C89C, 0xFFC77A42, 0xFFF3E7D1, 0xFF3A2A1D, 0xFF5A4A3B),
        style = "柔和、温暖的彩色负片。以自然肤色、细腻的肤色过渡和从容的高光著称，像一张被日光轻轻包住的底片。",
        traits = "阴影趾部柔软，中间调对比适中，高光肩部长而顺滑；轻微暖调，饱和度克制，肤色不过分橙红。",
        colorSensitivity = "对红、绿反应均衡，肤色偏奶油暖调；蓝色与青色阴影保留一点冷感；高光略暖。",
        target = "人像、街头、日常逆光与旅行；适合在复杂光线下保留柔和层次。",
        tone = ToneParams(toeStops = 3.2f, toeFloor = 0.014f, slope = 0.145f, shoulderStops = 3.0f, densityMax = 1.74f, exposureBias = 0.15f, scanGamma = 0.97f, blackLift = 0.009f),
        matrix = matrix3(1.045f, 0.015f, -0.020f, 0.005f, 1.000f, 0.000f, -0.020f, 0.010f, 0.940f),
        saturation = 0.98f, satShadows = 0.92f, satMidtones = 1.00f, satHighlights = 0.92f,
        satReds = 0.98f, satYellows = 1.00f, satGreens = 0.97f, satCyans = 1.00f, satBlues = 0.96f, satMagentas = 0.98f,
        shadowTint = floatArrayOf(-0.006f, 0.004f, 0.012f), midTint = floatArrayOf(0.006f, 0.002f, -0.004f), highlightTint = floatArrayOf(0.020f, 0.008f, -0.018f),
        grain = GrainParams(intensity = 0.035f, size = 1.20f, shadowWeight = 0.55f, midWeight = 1.0f, highlightWeight = 0.62f, rgbCorrelation = 0.62f, clump = 0.50f),
        halation = HalationParams(strength = 0.18f, radius = 0.0045f, threshold = 0.78f, edgeBias = 0.70f, color = floatArrayOf(1.00f, 0.42f, 0.16f)),
        lens = LensParams(vignetteStrength = 0.16f, vignetteFalloff = 2.1f, edgeSoftening = 0.18f, edgeSofteningStart = 0.58f, chromaticAberration = 0.00055f),
        defects = DefectParams(0.08f, 0.012f, 0.12f, 0.08f),
        sources = listOf("Kodak Alaris 官方产品资料 Portra 400（E-4050）", "公开实拍样片与社区色彩观察汇总"),
    )

    private fun gold200() = colorStock(
        id = "gold200", name = "Gold 200", alias = null, shortName = "Gold 200", iso = 200,
        type = FilmType.COLOR_NEGATIVE,
        palette = palette(0xFFF0C24E, 0xFFD78A1D, 0xFFFFF1C8, 0xFF4E3210, 0xFF6B4A1E),
        style = "日常彩色负片里的“黄金时刻”。温暖的黄色高光、饱满但不尖锐的颜色，带明显的怀旧日光感。",
        traits = "中间调对比中等，肩部宽容；金黄色高光偏暖，红、橙和黄色明亮，阴影略微压缩。",
        colorSensitivity = "红、橙、黄表现突出，绿色温暖；蓝色略向青色靠拢，肤色偏金。",
        target = "晴天街头、夏日、食物与生活记录。",
        tone = ToneParams(3.0f, 0.016f, 0.150f, 3.0f, 1.80f, 0.10f, 0.93f, 0.008f),
        matrix = matrix3(1.070f, 0.025f, -0.035f, 0.010f, 1.000f, 0.000f, -0.030f, 0.020f, 0.900f),
        saturation = 1.08f, satShadows = 0.95f, satMidtones = 1.02f, satHighlights = 0.96f,
        satReds = 1.08f, satYellows = 1.10f, satGreens = 1.00f, satCyans = 0.95f, satBlues = 0.92f, satMagentas = 1.00f,
        shadowTint = floatArrayOf(-0.012f, 0.002f, 0.006f), midTint = floatArrayOf(0.012f, 0.006f, -0.006f), highlightTint = floatArrayOf(0.040f, 0.020f, -0.030f),
        grain = GrainParams(0.045f, 1.35f, 0.58f, 1.0f, 0.65f, 0.58f, 0.52f),
        halation = HalationParams(0.22f, 0.0050f, 0.78f, 0.65f, floatArrayOf(1.00f, 0.40f, 0.14f)),
        lens = LensParams(0.20f, 2.2f, 0.24f, 0.55f, 0.00080f),
        defects = DefectParams(0.12f, 0.018f, 0.20f, 0.10f),
        sources = listOf("Kodak 官方 Gold 200 产品页", "公开样片与用户实拍观察汇总"),
    )

    private fun ektar100() = colorStock(
        id = "ektar100", name = "Ektar 100", alias = null, shortName = "Ektar 100", iso = 100,
        type = FilmType.COLOR_NEGATIVE,
        palette = palette(0xFF2E77B7, 0xFFE2523B, 0xFFF2EBDD, 0xFF12314C, 0xFF243746),
        style = "极细颗粒、高饱和与高锐度的现代彩色负片。红色、蓝色和青色非常鲜明，画面干净利落。",
        traits = "趾部较紧、中间调斜率较高，高光肩部相对短；对比鲜明，锐度感强，肤色容易偏红橙。",
        colorSensitivity = "对红、蓝最敏感，天空偏青蓝，红色浓郁；绿色偏深，肤色需要稍微收敛。",
        target = "风光、建筑、旅行与色彩鲜明的静物。",
        tone = ToneParams(2.3f, 0.010f, 0.185f, 2.2f, 1.98f, 0.0f, 0.85f, 0.008f),
        matrix = matrix3(1.050f, 0.010f, -0.040f, 0.000f, 1.000f, 0.000f, -0.030f, 0.000f, 1.080f),
        saturation = 1.15f, satShadows = 1.00f, satMidtones = 1.10f, satHighlights = 0.96f,
        satReds = 1.12f, satYellows = 1.02f, satGreens = 1.06f, satCyans = 1.10f, satBlues = 1.12f, satMagentas = 1.04f,
        shadowTint = floatArrayOf(-0.008f, 0.004f, 0.015f), midTint = floatArrayOf(0f, 0f, 0f), highlightTint = floatArrayOf(0.000f, 0.000f, 0.008f),
        grain = GrainParams(0.028f, 1.05f, 0.50f, 0.95f, 0.58f, 0.64f, 0.42f),
        halation = HalationParams(0.08f, 0.0035f, 0.84f, 0.70f, floatArrayOf(1.00f, 0.45f, 0.20f)),
        lens = LensParams(0.13f, 2.4f, 0.10f, 0.66f, 0.00035f),
        defects = DefectParams(0.06f, 0.008f, 0.10f, 0.06f),
        sources = listOf("Kodak 官方 Ektar 100 产品页（极细颗粒、高饱和）", "公开实拍样片与社区观察汇总"),
    )

    private fun ultramax400() = colorStock(
        id = "ultramax400", name = "UltraMax 400", alias = "全能 400", shortName = "UltraMax 400", iso = 400,
        type = FilmType.COLOR_NEGATIVE,
        palette = palette(0xFFE44E32, 0xFFF4B72B, 0xFFFFE9C4, 0xFF3B1D12, 0xFF3B2A22),
        style = "高饱和、明快直接的日常 400 度负片，常被称作“全能 400”。红、蓝、黄鲜明，颗粒比专业人像卷更明显。",
        traits = "中等偏高对比，宽容度好但不如 Portra 柔和；色彩响亮，红色和蓝色尤其饱满，高光略暖。",
        colorSensitivity = "红、蓝、黄响应积极，绿色浓；肤色偏暖略橙；阴影保持一定对比。",
        target = "街拍、活动、旅行和需要 ISO 400 的日常场景。",
        tone = ToneParams(2.8f, 0.014f, 0.158f, 2.8f, 1.82f, 0.05f, 0.92f, 0.008f),
        matrix = matrix3(1.060f, 0.020f, -0.030f, 0.010f, 1.000f, 0.000f, -0.025f, 0.010f, 0.970f),
        saturation = 1.10f, satShadows = 0.98f, satMidtones = 1.05f, satHighlights = 0.98f,
        satReds = 1.10f, satYellows = 1.06f, satGreens = 1.00f, satCyans = 0.96f, satBlues = 1.08f, satMagentas = 1.00f,
        shadowTint = floatArrayOf(-0.010f, 0.002f, 0.012f), midTint = floatArrayOf(0f, 0f, 0f), highlightTint = floatArrayOf(0.020f, 0.010f, -0.015f),
        grain = GrainParams(0.050f, 1.50f, 0.60f, 1.0f, 0.68f, 0.58f, 0.55f),
        halation = HalationParams(0.16f, 0.0045f, 0.80f, 0.65f, floatArrayOf(1.00f, 0.38f, 0.13f)),
        lens = LensParams(0.19f, 2.2f, 0.22f, 0.56f, 0.00080f),
        defects = DefectParams(0.14f, 0.020f, 0.20f, 0.12f),
        sources = listOf("Kodak 官方 UltraMax 400 产品页", "公开实拍样片与社区观察汇总"),
    )

    private fun superiaXtra400() = colorStock(
        id = "superiax400", name = "Superia X-Tra 400", alias = null, shortName = "Superia 400", iso = 400,
        type = FilmType.COLOR_NEGATIVE,
        palette = palette(0xFF2C9E79, 0xFFE7D04A, 0xFFE9F0DC, 0xFF173E34, 0xFF233A35),
        style = "带有典型富士冷调的 400 度负片：青绿阴影、鲜明的绿色与蓝色，以及相对细密的颗粒。",
        traits = "中等对比，暗部偏青绿，整体干净；高光偏中性并带一点冷意。",
        colorSensitivity = "对绿、蓝、青和红色敏感；绿色鲜艳略微偏青，肤色在阴影中会显得更冷，紫色略收敛。",
        target = "城市夜景、霓虹、海岸与日常街拍。",
        tone = ToneParams(2.9f, 0.013f, 0.160f, 2.9f, 1.86f, 0.0f, 0.89f, 0.008f),
        matrix = matrix3(0.980f, 0.020f, 0.000f, 0.005f, 1.030f, 0.000f, 0.000f, 0.020f, 0.980f),
        saturation = 1.06f, satShadows = 0.96f, satMidtones = 1.04f, satHighlights = 0.96f,
        satReds = 1.04f, satYellows = 1.00f, satGreens = 1.12f, satCyans = 1.10f, satBlues = 1.08f, satMagentas = 0.95f,
        shadowTint = floatArrayOf(-0.018f, 0.014f, 0.010f), midTint = floatArrayOf(-0.004f, 0.004f, 0.004f), highlightTint = floatArrayOf(0.012f, -0.004f, -0.012f),
        grain = GrainParams(0.047f, 1.45f, 0.58f, 1.0f, 0.65f, 0.60f, 0.52f),
        halation = HalationParams(0.14f, 0.0045f, 0.82f, 0.65f, floatArrayOf(1.00f, 0.32f, 0.12f)),
        lens = LensParams(0.18f, 2.1f, 0.20f, 0.58f, 0.00065f),
        defects = DefectParams(0.12f, 0.018f, 0.18f, 0.10f),
        sources = listOf("Fujifilm 官方 Superia X-TRA 400 产品页", "公开样片与社区色彩观察汇总"),
    )

    private fun pro400h() = colorStock(
        id = "pro400h", name = "Pro 400H", alias = null, shortName = "Pro 400H", iso = 400,
        type = FilmType.COLOR_NEGATIVE,
        palette = palette(0xFF8EC9B6, 0xFFE9B7BE, 0xFFF5F0E7, 0xFF2D4741, 0xFF3C514C),
        style = "以空气感、低对比和柔和的薄荷绿阴影著称的专业 400 度负片。肤色奶油般清透，高光宽阔。",
        traits = "趾部很长，中间调斜率低；反差轻柔，暗部有青绿调，白色高光略偏冷，整体明亮。",
        colorSensitivity = "对绿、青和蓝敏感，肤色带一点粉；红色收敛，绿色清新，蓝色干净。",
        target = "人像、婚礼、日系空气感与逆光。",
        tone = ToneParams(3.4f, 0.016f, 0.132f, 3.5f, 1.64f, 0.25f, 1.00f, 0.010f),
        matrix = matrix3(0.990f, 0.025f, 0.000f, 0.000f, 1.015f, 0.015f, 0.000f, 0.030f, 0.970f),
        saturation = 0.93f, satShadows = 0.92f, satMidtones = 0.96f, satHighlights = 0.90f,
        satReds = 0.92f, satYellows = 0.96f, satGreens = 1.06f, satCyans = 1.04f, satBlues = 0.98f, satMagentas = 0.96f,
        shadowTint = floatArrayOf(-0.012f, 0.014f, 0.020f), midTint = floatArrayOf(0.000f, 0.004f, 0.004f), highlightTint = floatArrayOf(0.010f, 0.008f, 0.008f),
        grain = GrainParams(0.038f, 1.30f, 0.52f, 0.95f, 0.55f, 0.65f, 0.46f),
        halation = HalationParams(0.12f, 0.0040f, 0.82f, 0.65f, floatArrayOf(1.00f, 0.48f, 0.22f)),
        lens = LensParams(0.12f, 2.0f, 0.22f, 0.58f, 0.00060f),
        defects = DefectParams(0.07f, 0.012f, 0.10f, 0.08f),
        sources = listOf("Fujifilm Pro 400H 技术资料（自然肤色、中性灰平衡）", "公开样片与社区观察汇总"),
    )

    private fun velvia50() = colorStock(
        id = "velvia50", name = "Velvia 50", alias = null, shortName = "Velvia 50", iso = 50,
        type = FilmType.COLOR_REVERSAL,
        palette = palette(0xFF1E5A3C, 0xFFD13B4A, 0xFFF4EDCD, 0xFF163326, 0xFF25271F),
        style = "传奇的高饱和反转片。红、绿、蓝浓烈，黑色深沉，反差高，风景像被重新点亮。",
        traits = "趾部短而深，中间调斜率陡，高光肩部窄；宽容度小，曝光略欠时颜色最浓。",
        colorSensitivity = "红、绿、蓝都很敏感，绿色鲜艳偏暖，蓝色深邃，紫色易偏洋红；肤色浓重偏红。",
        target = "日落、森林、花卉与高反差风光；不适合复杂混合光下的人像。",
        tone = ToneParams(2.2f, 0.008f, 0.195f, 2.1f, 2.02f, -0.10f, 0.84f, 0.004f),
        matrix = matrix3(1.030f, 0.000f, -0.030f, 0.000f, 1.020f, -0.010f, -0.020f, 0.030f, 1.030f),
        saturation = 1.24f, satShadows = 1.04f, satMidtones = 1.12f, satHighlights = 1.02f,
        satReds = 1.18f, satYellows = 1.10f, satGreens = 1.22f, satCyans = 1.16f, satBlues = 1.20f, satMagentas = 1.10f,
        shadowTint = floatArrayOf(-0.005f, 0.000f, 0.015f), midTint = floatArrayOf(0f, 0f, 0f), highlightTint = floatArrayOf(0.012f, 0.000f, -0.012f),
        grain = GrainParams(0.030f, 1.05f, 0.48f, 0.92f, 0.55f, 0.65f, 0.40f),
        halation = HalationParams(0.08f, 0.0030f, 0.86f, 0.65f, floatArrayOf(1.00f, 0.45f, 0.22f)),
        lens = LensParams(0.20f, 2.6f, 0.10f, 0.68f, 0.00030f),
        defects = DefectParams(0.06f, 0.008f, 0.08f, 0.06f),
        sources = listOf("Fujifilm 官方 Velvia 50 产品页（高饱和、日光型反转片）", "公开反转片样片与社区观察汇总"),
    )

    private fun provia100f() = colorStock(
        id = "provia100f", name = "Provia 100F", alias = null, shortName = "Provia 100F", iso = 100,
        type = FilmType.COLOR_REVERSAL,
        palette = palette(0xFF3B7FA6, 0xFFF0C85B, 0xFFF2F2E9, 0xFF1C3B4D, 0xFF2A3A45),
        style = "平衡、干净的专业反转片。颜色鲜明但不过火，蓝色干净，灰色中性，颗粒极细。",
        traits = "对比中等偏高，黑位扎实，趾部与肩部较紧凑；色彩忠实，阴影微冷，锐度自然。",
        colorSensitivity = "红、绿、蓝响应均衡；绿色自然，蓝色清透，红色鲜明不过分，肤色真实。",
        target = "旅行、建筑、人像、自然与需要可靠色彩的场合。",
        tone = ToneParams(2.4f, 0.009f, 0.175f, 2.4f, 1.90f, 0.0f, 0.88f, 0.007f),
        matrix = matrix3(1.010f, 0.000f, -0.010f, 0.000f, 1.010f, -0.010f, 0.000f, 0.010f, 1.020f),
        saturation = 1.06f, satShadows = 0.98f, satMidtones = 1.04f, satHighlights = 1.00f,
        satReds = 1.04f, satYellows = 1.00f, satGreens = 1.05f, satCyans = 1.04f, satBlues = 1.06f, satMagentas = 1.00f,
        shadowTint = floatArrayOf(-0.002f, 0.002f, 0.008f), midTint = floatArrayOf(0f, 0f, 0f), highlightTint = floatArrayOf(0.000f, 0.002f, -0.002f),
        grain = GrainParams(0.034f, 1.15f, 0.50f, 0.94f, 0.55f, 0.64f, 0.42f),
        halation = HalationParams(0.06f, 0.0030f, 0.86f, 0.70f, floatArrayOf(1.00f, 0.45f, 0.22f)),
        lens = LensParams(0.14f, 2.4f, 0.10f, 0.66f, 0.00035f),
        defects = DefectParams(0.06f, 0.010f, 0.08f, 0.06f),
        sources = listOf("Fujifilm 官方 Provia 100F 产品页（超细颗粒、中等饱和度）", "公开反转片样片与社区观察汇总"),
    )

    private fun ektachromeE100() = colorStock(
        id = "ektachrome100", name = "Ektachrome E100", alias = null, shortName = "Ektachrome E100", iso = 100,
        type = FilmType.COLOR_REVERSAL,
        palette = palette(0xFFE7E2D5, 0xFF2A6AA3, 0xFFF4F0E4, 0xFF1B2D3B, 0xFF3B3C3A),
        style = "新一代 Ektachrome 日光型反转片：细腻颗粒、准确色彩、适度增强的饱和度，适合扫描。",
        traits = "中性色调，红色和蓝色明亮，肤色自然；阴影与高光细节保留良好，反差中高但比 Velvia 柔和。",
        colorSensitivity = "红、蓝干净鲜明，绿色自然，黄色克制；中性灰准确，整体比 Velvia 更清冷理性。",
        target = "人像、时装、旅行与日光下的通用反转片。",
        tone = ToneParams(2.5f, 0.010f, 0.170f, 2.4f, 1.87f, 0.0f, 0.89f, 0.007f),
        matrix = matrix3(1.020f, 0.000f, -0.020f, 0.000f, 1.010f, -0.010f, -0.010f, 0.010f, 1.040f),
        saturation = 1.08f, satShadows = 0.98f, satMidtones = 1.05f, satHighlights = 0.98f,
        satReds = 1.12f, satYellows = 0.98f, satGreens = 1.02f, satCyans = 1.04f, satBlues = 1.13f, satMagentas = 1.00f,
        shadowTint = floatArrayOf(-0.004f, 0.003f, 0.010f), midTint = floatArrayOf(0f, 0f, 0f), highlightTint = floatArrayOf(0.004f, 0.002f, -0.004f),
        grain = GrainParams(0.032f, 1.10f, 0.50f, 0.94f, 0.55f, 0.64f, 0.40f),
        halation = HalationParams(0.07f, 0.0032f, 0.86f, 0.70f, floatArrayOf(1.00f, 0.45f, 0.22f)),
        lens = LensParams(0.13f, 2.4f, 0.09f, 0.68f, 0.00030f),
        defects = DefectParams(0.05f, 0.008f, 0.06f, 0.05f),
        sources = listOf("Kodak 官方 Ektachrome E100 产品页（准确色彩、适度增强饱和度、优化扫描）", "公开 E-6 样片与社区观察汇总"),
    )

    private fun cinestill800t() = colorStock(
        id = "cinestill800t", name = "CineStill 800T", alias = null, shortName = "CineStill 800T", iso = 800,
        type = FilmType.COLOR_NEGATIVE,
        palette = palette(0xFF242B3A, 0xFFE04B2A, 0xFFF0E3D3, 0xFF1B1F2B, 0xFF3A2F2E),
        style = "钨丝灯平衡的 800 度电影负片。标志性的暖橙红色高光光晕来自片基反射，暗部呈青色电影感。",
        traits = "中等对比、宽容度好；对强光源有显著的 Halation 红橙晕边，肤色调暖，青蓝阴影浓郁。",
        colorSensitivity = "钨丝灯下红色、橙色明亮，蓝色偏冷；日光下整体偏蓝，需要 85 滤镜或暖调校正。绿色略带青。",
        target = "夜景、霓虹、钨丝灯人像与有强点光源的街景。",
        tone = ToneParams(2.8f, 0.013f, 0.158f, 3.1f, 1.79f, 0.15f, 0.96f, 0.008f),
        matrix = matrix3(1.040f, 0.020f, -0.030f, 0.000f, 1.000f, 0.030f, -0.020f, 0.040f, 1.020f),
        saturation = 1.08f, satShadows = 1.02f, satMidtones = 1.04f, satHighlights = 1.00f,
        satReds = 1.16f, satYellows = 1.02f, satGreens = 0.96f, satCyans = 1.08f, satBlues = 1.08f, satMagentas = 1.04f,
        shadowTint = floatArrayOf(-0.020f, 0.024f, 0.032f), midTint = floatArrayOf(0.000f, 0.002f, 0.004f), highlightTint = floatArrayOf(0.030f, 0.006f, -0.026f),
        grain = GrainParams(0.062f, 1.70f, 0.62f, 1.0f, 0.72f, 0.55f, 0.58f),
        halation = HalationParams(0.82f, 0.0070f, 0.62f, 0.45f, floatArrayOf(1.00f, 0.25f, 0.06f)),
        lens = LensParams(0.28f, 2.0f, 0.28f, 0.52f, 0.00100f),
        defects = DefectParams(0.10f, 0.025f, 0.10f, 0.08f),
        sources = listOf("CineStill 官方 800T 与胶片指南（无防光晕层、片基反射导致红橙 halation）", "CineStill 官方 FAQ（halation 成因）", "公开夜景样片与社区观察汇总"),
    )

    private fun lomoChromePurple() = colorStock(
        id = "lomochromepurple", name = "LomoChrome Purple", alias = null, shortName = "LomoChrome Purple", iso = 200,
        type = FilmType.SPECIAL,
        palette = palette(0xFF7B3A9C, 0xFFE34B8E, 0xFFF0D7EA, 0xFF3C1650, 0xFF3A2840),
        style = "大胆的彩色负片实验：绿色被翻成李子紫与洋红，天空呈青绿/蓝色，红色保留为温暖的土地色。",
        traits = "中高对比，颜色偏移强烈；肤色被柔化为桃色或黄绿，阴影偏紫，高光带洋红。ISO 100–400 可变。",
        colorSensitivity = "绿色是主角：越纯的绿越偏紫；红色偏橙土地色，蓝色变青/蓝绿，黄色变粉桃。",
        target = "植物、花园、草地、创意人像与刻意超现实的风光。",
        tone = ToneParams(2.5f, 0.011f, 0.170f, 2.5f, 1.90f, 0.15f, 0.92f, 0.009f),
        // Row-normalised so neutral light stays neutral: reds -> earthy orange, greens -> purple, blues -> teal.
        matrix = matrix3(0.64516f, 0.35484f, 0.00000f, 0.50000f, 0.07143f, 0.42857f, 0.05556f, 0.38889f, 0.55556f),
        saturation = 1.08f, satShadows = 1.00f, satMidtones = 1.05f, satHighlights = 0.98f,
        satReds = 1.05f, satYellows = 0.95f, satGreens = 1.20f, satCyans = 0.92f, satBlues = 1.10f, satMagentas = 1.12f,
        shadowTint = floatArrayOf(0.012f, -0.004f, 0.028f), midTint = floatArrayOf(0.004f, -0.004f, 0.012f), highlightTint = floatArrayOf(0.010f, 0.000f, 0.006f),
        grain = GrainParams(0.052f, 1.55f, 0.58f, 1.0f, 0.66f, 0.56f, 0.58f),
        halation = HalationParams(0.12f, 0.0042f, 0.82f, 0.55f, floatArrayOf(1.00f, 0.32f, 0.30f)),
        lens = LensParams(0.30f, 1.9f, 0.25f, 0.54f, 0.00100f),
        defects = DefectParams(0.16f, 0.025f, 0.22f, 0.16f),
        sources = listOf("Lomography 官方 LomoChrome Purple 2021 配方产品页（绿色偏移、紫/李子色）", "公开样片与社区观察汇总"),
    )

    private fun luckyC400() = colorStock(
        id = "luckyc400", name = "Lucky C400", alias = "乐凯 C400", shortName = "Lucky C400", iso = 400,
        type = FilmType.COLOR_NEGATIVE,
        palette = palette(0xFFC6A664, 0xFF9D3D2D, 0xFFEFE2C4, 0xFF3B2A18, 0xFF4B3E2F),
        style = "国产乐凯 C400 彩色负片：比柯达更克制的暖意、略冷的整体与轻微偏绿，带城市纪实的粗粝颗粒。",
        traits = "中等对比，色彩略哑，暗部偏冷绿，高光稍暖；颗粒较明显，边角有旧胶片的朴素感。",
        colorSensitivity = "绿色深沉并带青，蓝色偏冷，红色收敛偏暗；肤色偏暖但饱和度不高。",
        target = "城市扫街、雨天、旧街区与预算旅行摄影。",
        tone = ToneParams(2.9f, 0.014f, 0.155f, 3.0f, 1.75f, 0.10f, 0.95f, 0.009f),
        matrix = matrix3(0.990f, 0.020f, 0.000f, 0.000f, 1.010f, 0.010f, 0.000f, 0.030f, 0.960f),
        saturation = 0.94f, satShadows = 0.90f, satMidtones = 0.96f, satHighlights = 0.92f,
        satReds = 0.96f, satYellows = 0.96f, satGreens = 1.04f, satCyans = 1.02f, satBlues = 1.02f, satMagentas = 0.94f,
        shadowTint = floatArrayOf(-0.012f, 0.010f, 0.004f), midTint = floatArrayOf(-0.002f, 0.002f, 0.000f), highlightTint = floatArrayOf(0.008f, 0.004f, -0.008f),
        grain = GrainParams(0.060f, 1.60f, 0.60f, 1.0f, 0.68f, 0.58f, 0.60f),
        halation = HalationParams(0.16f, 0.0050f, 0.80f, 0.60f, floatArrayOf(1.00f, 0.40f, 0.15f)),
        lens = LensParams(0.24f, 2.0f, 0.30f, 0.52f, 0.00100f),
        defects = DefectParams(0.18f, 0.030f, 0.30f, 0.18f),
        sources = listOf("Amateur Photographer Lucky C400 评测（颗粒明显、色彩偏色个性）", "公开评测与用户样片观察汇总"),
    )

    private fun luckyC200() = colorStock(
        id = "luckyc200", name = "Lucky C200", alias = "乐凯 C200", shortName = "Lucky C200", iso = 200,
        type = FilmType.COLOR_NEGATIVE,
        palette = palette(0xFFE7A9B7, 0xFFB33A76, 0xFFF5E4E0, 0xFF4F1F3B, 0xFF4A3442),
        style = "色彩个性鲜明的乐凯彩色负片：洋红与紫色底色、鲜艳的红色、偏青的绿色，高光泛黄、阴影偏绿。",
        traits = "中等反差，暗部质感一般；整体偏洋红，红色鲜艳，绿色偏青，高光带暖黄，阴影有青绿感。",
        colorSensitivity = "红、洋红突出；绿色偏青，蓝色略偏紫；肤色带黄调，高光比阴影更暖。",
        target = "日常记录、复古色调、红色物体与夜间灯光。",
        tone = ToneParams(3.0f, 0.017f, 0.145f, 3.0f, 1.70f, 0.15f, 0.99f, 0.009f),
        matrix = matrix3(1.100f, -0.030f, 0.020f, 0.010f, 0.950f, 0.000f, 0.020f, 0.080f, 1.000f),
        saturation = 1.02f, satShadows = 0.96f, satMidtones = 1.02f, satHighlights = 0.98f,
        satReds = 1.12f, satYellows = 1.00f, satGreens = 1.02f, satCyans = 1.06f, satBlues = 1.00f, satMagentas = 1.06f,
        shadowTint = floatArrayOf(-0.012f, 0.012f, 0.002f), midTint = floatArrayOf(0.008f, 0.000f, 0.008f), highlightTint = floatArrayOf(0.028f, 0.014f, -0.014f),
        grain = GrainParams(0.046f, 1.40f, 0.58f, 1.0f, 0.68f, 0.60f, 0.55f),
        halation = HalationParams(0.18f, 0.0050f, 0.78f, 0.60f, floatArrayOf(1.00f, 0.42f, 0.16f)),
        lens = LensParams(0.25f, 2.0f, 0.30f, 0.52f, 0.00100f),
        defects = DefectParams(0.16f, 0.028f, 0.28f, 0.16f),
        sources = listOf("百度百科“乐凯 C200 彩色胶卷”条目（偏洋红/紫、红色鲜艳、绿色偏青、高光黄阴影绿）", "公开样片与社区观察汇总"),
    )

    // ---------------------------------------------------------------------------------------------
    // Black & white stocks
    // ---------------------------------------------------------------------------------------------

    private fun triX400() = bwStock(
        id = "trix400", name = "Tri-X 400", alias = null, shortName = "Tri-X 400", iso = 400,
        palette = palette(0xFF2A2A28, 0xFFE7D8B6, 0xFFE9E2D4, 0xFF141413, 0xFF4A4842),
        style = "经典黑白负片的粗粝与诗意。明显的银盐颗粒、结实的黑位和戏剧性中间调，适合纪实与街头。",
        traits = "对比偏高，暗部沉实但保留层次，高光有细节；颗粒清晰，边缘锐利，推动冲洗时反差更高。",
        colorSensitivity = "全色响应：蓝、紫偏亮，红、橙偏暗，绿色中等。绿色滤镜会让肤色更干净，红滤镜压暗天空。",
        target = "纪实、黑白人像、夜间街头与高反差场景。",
        tone = ToneParams(2.6f, 0.012f, 0.165f, 2.7f, 1.84f, 0.05f, 0.91f, 0.006f),
        bwMix = floatArrayOf(0.28f, 0.60f, 0.12f),
        shadowTint = floatArrayOf(0.006f, 0.002f, -0.004f), midTint = floatArrayOf(0.002f, 0.000f, -0.002f), highlightTint = floatArrayOf(0.004f, 0.002f, -0.002f),
        grain = GrainParams(0.058f, 1.55f, 0.58f, 1.0f, 0.68f, 1.0f, 0.58f),
        halation = HalationParams(0.20f, 0.0050f, 0.80f, 0.60f, floatArrayOf(1.00f, 0.36f, 0.12f)),
        lens = LensParams(0.25f, 2.0f, 0.30f, 0.52f, 0.00100f),
        defects = DefectParams(0.12f, 0.020f, 0.22f, 0.15f),
        sources = listOf("Kodak 官方 Tri-X 400 产品页（经典颗粒、宽容度、锐度）", "公开黑白样片与社区观察汇总"),
    )

    private fun hp5Plus400() = bwStock(
        id = "hp5plus400", name = "HP5 Plus 400", alias = null, shortName = "HP5 Plus 400", iso = 400,
        palette = palette(0xFF5A5D59, 0xFFE2C488, 0xFFE9E6DC, 0xFF262724, 0xFF3F403B),
        style = "宽容、可靠且可推冲的英国黑白负片。中等对比、细腻但富有质感的颗粒，暗部柔和。",
        traits = "趾部长，曝光不足时仍能保留暗部；中间调平稳，高光柔和，整体不似 Tri-X 那样硬朗。",
        colorSensitivity = "全色响应，红、绿、蓝平衡；蓝紫略亮，红色稍暗，肤色过渡自然。",
        target = "旅行纪实、人像、弱光与需要推冲到 1600 的场合。",
        tone = ToneParams(2.9f, 0.016f, 0.152f, 3.2f, 1.76f, 0.10f, 0.95f, 0.007f),
        bwMix = floatArrayOf(0.30f, 0.58f, 0.12f),
        shadowTint = floatArrayOf(-0.002f, 0.000f, 0.005f), midTint = floatArrayOf(0.001f, 0.000f, 0.000f), highlightTint = floatArrayOf(0.006f, 0.003f, -0.003f),
        grain = GrainParams(0.052f, 1.60f, 0.55f, 0.98f, 0.70f, 1.0f, 0.55f),
        halation = HalationParams(0.20f, 0.0052f, 0.80f, 0.60f, floatArrayOf(1.00f, 0.36f, 0.12f)),
        lens = LensParams(0.25f, 2.0f, 0.32f, 0.50f, 0.00110f),
        defects = DefectParams(0.14f, 0.022f, 0.20f, 0.14f),
        sources = listOf("Ilford 官方 HP5 PLUS 产品页（高感、细颗粒、中等对比、可推冲）", "公开黑白样片与社区观察汇总"),
    )

    private fun acros100II() = bwStock(
        id = "acros100ii", name = "Acros 100 II", alias = null, shortName = "Acros 100 II", iso = 100,
        palette = palette(0xFF1C2228, 0xFFC8D2D8, 0xFFECEEEC, 0xFF111418, 0xFF484D52),
        style = "极细颗粒的富士黑白负片。深黑、顺滑的灰阶与近乎消失的颗粒，长曝光表现优秀。",
        traits = "趾部深而干净，中间调细腻，高光肩部柔和；黑位醇厚，锐度高，影调克制。",
        colorSensitivity = "类全色响应：绿色与青色偏亮，红、橙被压暗；蓝色较深，尤其适合建筑与天空层次。",
        target = "建筑、静物、长曝光与细腻黑白人像。",
        tone = ToneParams(2.4f, 0.008f, 0.170f, 2.7f, 1.88f, 0.0f, 0.88f, 0.005f),
        bwMix = floatArrayOf(0.22f, 0.62f, 0.16f),
        shadowTint = floatArrayOf(-0.006f, 0.000f, 0.010f), midTint = floatArrayOf(-0.002f, 0.000f, 0.003f), highlightTint = floatArrayOf(0.000f, 0.000f, 0.002f),
        grain = GrainParams(0.032f, 1.15f, 0.48f, 0.92f, 0.55f, 1.0f, 0.42f),
        halation = HalationParams(0.10f, 0.0038f, 0.82f, 0.65f, floatArrayOf(1.00f, 0.40f, 0.16f)),
        lens = LensParams(0.17f, 2.2f, 0.16f, 0.58f, 0.00060f),
        defects = DefectParams(0.06f, 0.010f, 0.08f, 0.06f),
        sources = listOf("Fujifilm 官方 Neopan 100 Acros II 产品页（超细颗粒、丰富灰阶、优秀倒易律）", "公开黑白样片与社区观察汇总"),
    )

    private fun delta100() = bwStock(
        id = "delta100", name = "Delta 100", alias = null, shortName = "Delta 100", iso = 100,
        palette = palette(0xFFDDD5C3, 0xFF272725, 0xFFF2EFE6, 0xFF1B1B1A, 0xFF3C3C38),
        style = "依尔福现代平板颗粒黑白负片。极细颗粒、高锐度、干净的灰阶与平稳高光。",
        traits = "中等对比，黑位扎实而不过分沉重；阴影细节充足，高光柔和，影调现代、利落。",
        colorSensitivity = "全色响应；蓝紫略亮，红橙略暗，绿色自然；肤色平滑，适合使用黄/橙滤镜调整天空。",
        target = "风光、建筑、静物与高解析度黑白人像。",
        tone = ToneParams(2.5f, 0.009f, 0.160f, 2.8f, 1.82f, 0.0f, 0.90f, 0.006f),
        bwMix = floatArrayOf(0.27f, 0.60f, 0.13f),
        shadowTint = floatArrayOf(-0.003f, 0.001f, 0.006f), midTint = floatArrayOf(0f, 0f, 0f), highlightTint = floatArrayOf(0.004f, 0.002f, 0.000f),
        grain = GrainParams(0.030f, 1.10f, 0.48f, 0.92f, 0.55f, 1.0f, 0.40f),
        halation = HalationParams(0.10f, 0.0038f, 0.84f, 0.65f, floatArrayOf(1.00f, 0.42f, 0.18f)),
        lens = LensParams(0.16f, 2.3f, 0.14f, 0.60f, 0.00050f),
        defects = DefectParams(0.06f, 0.010f, 0.08f, 0.06f),
        sources = listOf("Ilford 官方 Delta 100 技术资料（ISO 100、极细颗粒、专业黑白）", "公开黑白样片与社区观察汇总"),
    )

    private fun luckyShd100() = bwStock(
        id = "luckyshd100", name = "Lucky SHD 100", alias = "乐凯 SHD 100", shortName = "SHD 100", iso = 100,
        palette = palette(0xFFB9B7AB, 0xFF2A2A27, 0xFFEAE7DC, 0xFF171715, 0xFF41413B),
        style = "乐凯新一代 SHD100 全色中速黑白负片：清晰度高、宽容度大，颗粒细腻，适合放大。",
        traits = "趾部平稳，中间调对比适中，高光略暖；颗粒细，锐度扎实，灰阶朴素而自然。",
        colorSensitivity = "全色响应，绿色、黄色较亮；红、橙偏暗，蓝色适中略深，接近传统中速黑白卷。",
        target = "人像、建筑、风光与日常黑白创作。",
        tone = ToneParams(2.6f, 0.010f, 0.162f, 2.8f, 1.80f, 0.05f, 0.92f, 0.006f),
        bwMix = floatArrayOf(0.30f, 0.58f, 0.12f),
        shadowTint = floatArrayOf(0.004f, 0.002f, 0.000f), midTint = floatArrayOf(0.002f, 0.000f, 0.000f), highlightTint = floatArrayOf(0.006f, 0.003f, -0.002f),
        grain = GrainParams(0.045f, 1.25f, 0.55f, 0.98f, 0.62f, 1.0f, 0.50f),
        halation = HalationParams(0.14f, 0.0045f, 0.82f, 0.65f, floatArrayOf(1.00f, 0.40f, 0.16f)),
        lens = LensParams(0.20f, 2.1f, 0.22f, 0.56f, 0.00080f),
        defects = DefectParams(0.10f, 0.015f, 0.12f, 0.10f),
        sources = listOf("乐凯医疗科技官方“新一代 SHD100 黑白照相胶卷”介绍（高清晰度、大宽容度、细颗粒）", "公开黑白样片与社区观察汇总"),
    )

    private fun luckyShd400() = bwStock(
        id = "luckyshd400", name = "Lucky SHD 400", alias = "乐凯 SHD 400", shortName = "SHD 400", iso = 400,
        palette = palette(0xFF4C4B46, 0xFFD2B16D, 0xFFE7E1D2, 0xFF201F1B, 0xFF35332D),
        style = "乐凯新一代 SHD400 全色高速黑白负片：适合弱光与运动，清晰度高、宽容度大，颗粒较 SHD100 明显。",
        traits = "中等对比，阴影柔和，高光有层次；颗粒感强于 SHD100 但结构紧密，适合推冲。",
        colorSensitivity = "全色响应，蓝紫敏感，绿、黄次之，红橙偏暗；肤色过渡自然。",
        target = "弱光街头、现场演出、运动与需要速度的黑白纪实。",
        tone = ToneParams(2.6f, 0.012f, 0.160f, 2.9f, 1.78f, 0.10f, 0.95f, 0.007f),
        bwMix = floatArrayOf(0.30f, 0.57f, 0.13f),
        shadowTint = floatArrayOf(0.003f, 0.002f, 0.002f), midTint = floatArrayOf(0.002f, 0.000f, 0.000f), highlightTint = floatArrayOf(0.005f, 0.002f, -0.002f),
        grain = GrainParams(0.060f, 1.50f, 0.58f, 1.0f, 0.68f, 1.0f, 0.56f),
        halation = HalationParams(0.16f, 0.0050f, 0.80f, 0.60f, floatArrayOf(1.00f, 0.38f, 0.14f)),
        lens = LensParams(0.22f, 2.1f, 0.26f, 0.54f, 0.00090f),
        defects = DefectParams(0.14f, 0.020f, 0.16f, 0.12f),
        sources = listOf("乐凯医疗科技官方“新一代 SHD400 黑白胶卷”介绍（全色高速、解像力高、宽容度大）", "公开黑白样片与社区观察汇总"),
    )

    // ---------------------------------------------------------------------------------------------
    // Builders
    // ---------------------------------------------------------------------------------------------

    private fun palette(body: Long, accent: Long, paper: Long, ink: Long, cap: Long) =
        FilmPalette(body = body, accent = accent, paper = paper, ink = ink, cap = cap)

    private fun colorStock(
        id: String,
        name: String,
        alias: String?,
        shortName: String,
        iso: Int,
        type: FilmType,
        palette: FilmPalette,
        style: String,
        traits: String,
        colorSensitivity: String,
        target: String,
        tone: ToneParams,
        matrix: FloatArray,
        saturation: Float,
        satShadows: Float,
        satMidtones: Float,
        satHighlights: Float,
        satReds: Float,
        satYellows: Float,
        satGreens: Float,
        satCyans: Float,
        satBlues: Float,
        satMagentas: Float,
        shadowTint: FloatArray,
        midTint: FloatArray,
        highlightTint: FloatArray,
        grain: GrainParams,
        halation: HalationParams,
        lens: LensParams,
        defects: DefectParams,
        sources: List<String>,
    ) = FilmStock(
        id = id, name = name, alias = alias, shortName = shortName, iso = iso, type = type, palette = palette,
        style = style, traits = traits, colorSensitivity = colorSensitivity, targetNote = target,
        tone = tone,
        color = ColorResponseParams(
            matrix = matrix, saturation = saturation,
            satShadows = satShadows, satMidtones = satMidtones, satHighlights = satHighlights,
            satReds = satReds, satYellows = satYellows, satGreens = satGreens, satCyans = satCyans,
            satBlues = satBlues, satMagentas = satMagentas,
            shadowTint = shadowTint, midTint = midTint, highlightTint = highlightTint,
        ),
        grain = grain, halation = halation, lens = lens, defects = defects, sources = sources,
        version = CATALOG_VERSION,
    )

    private fun bwStock(
        id: String,
        name: String,
        alias: String?,
        shortName: String,
        iso: Int,
        palette: FilmPalette,
        style: String,
        traits: String,
        colorSensitivity: String,
        target: String,
        tone: ToneParams,
        bwMix: FloatArray,
        shadowTint: FloatArray,
        midTint: FloatArray,
        highlightTint: FloatArray,
        grain: GrainParams,
        halation: HalationParams,
        lens: LensParams,
        defects: DefectParams,
        sources: List<String>,
    ) = FilmStock(
        id = id, name = name, alias = alias, shortName = shortName, iso = iso, type = FilmType.BLACK_AND_WHITE,
        palette = palette, style = style, traits = traits, colorSensitivity = colorSensitivity,
        targetNote = target, tone = tone,
        color = ColorResponseParams(
            matrix = matrix3(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f),
            saturation = 1f, bwMix = bwMix,
            shadowTint = shadowTint, midTint = midTint, highlightTint = highlightTint,
        ),
        grain = grain, halation = halation, lens = lens, defects = defects, sources = sources,
        version = CATALOG_VERSION,
    )
}
