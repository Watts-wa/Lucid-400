package com.example.lucid400.film

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.DngCreator
import android.hardware.camera2.params.LensShadingMap
import android.util.Size
import androidx.core.content.res.ResourcesCompat
import com.example.lucid400.R
import com.example.lucid400.camera.CameraPipeline
import com.example.lucid400.camera.CapturePayload
import com.example.lucid400.camera.JpegCapturePayload
import com.example.lucid400.camera.LensShadingData
import com.example.lucid400.camera.RawCapturePayload
import com.example.lucid400.camera.RawFormat
import com.example.lucid400.camera.cfaArrangementName
import com.example.lucid400.model.FilmAspect
import com.example.lucid400.model.FilmStock
import com.example.lucid400.model.WatermarkStyle
import com.example.lucid400.model.WatermarkInk
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.Random
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The Lucid 400 develop pipeline.
 *
 * RAW path:
 *   Camera2 RAW -> linearise black/white -> bad-pixel correction -> lens shading -> demosaic
 *   (WB gains were applied in the Bayer domain) -> CCM -> exposure normalisation -> optical effects
 *   -> film exposure/H&D curve -> density-domain grain -> scan/print colour response -> sRGB output
 *   -> optional physical defects -> crop / gate weave / rotation -> watermark -> JPEG.
 *
 * The same renderer is used for the explicitly marked JPG compatibility path, after an sRGB decode.
 * There is no hidden "filter" shortcut and no silent JPG fallback.
 */
class FilmDevelopPipeline(private val context: Context) {

    // Inconsolata (SIL OFL) is the open-source Consolas-style face used on all image watermarks.
    private val watermarkRegular: Typeface by lazy {
        runCatching { ResourcesCompat.getFont(context, R.font.inconsolata_regular) }.getOrNull()
            ?: Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
    }
    private val watermarkBold: Typeface by lazy {
        runCatching { ResourcesCompat.getFont(context, R.font.inconsolata_bold) }.getOrNull()
            ?: Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }

    fun develop(
        payload: CapturePayload,
        options: DevelopOptions,
        onProgress: (ProgressUpdate) -> Unit,
    ): DevelopedOutput {
        return when (payload) {
            is RawCapturePayload -> developRaw(payload, options, onProgress)
            is JpegCapturePayload -> developJpegCompat(payload, options, onProgress)
        }
    }

    // ---------------------------------------------------------------------------------------------
    // RAW path
    // ---------------------------------------------------------------------------------------------

    private fun developRaw(
        payload: RawCapturePayload,
        options: DevelopOptions,
        onProgress: (ProgressUpdate) -> Unit,
    ): DevelopedOutput {
        val startNs = System.nanoTime()
        val capturedAt = options.capturedAt
        val film = options.film
        val w = payload.width
        val h = payload.height
        val n = w * h
        val chars = payload.characteristics
        val result = payload.result
        val format = payload.rawFormat
        val captureRotation = FilmMath.captureRotationDegrees(
            payload.sensorOrientation, options.deviceRotationDegrees, options.isFrontFacing
        )
        val warnings = ArrayList<String>()
        val notes = ArrayList<String>()

        onProgress(ProgressUpdate(0.02f, "读取 CaptureResult · 分析 RAW 布局"))
        val samples = payload.samples
        require(samples.size >= n) { "RAW 样本数量不足：${samples.size} < $n" }

        val whiteSensor = chars.get(CameraCharacteristics.SENSOR_INFO_WHITE_LEVEL)
            ?.takeIf { it > 0 } ?: when (format) {
            RawFormat.RAW10 -> 1023
            RawFormat.RAW12 -> 4095
            RawFormat.RAW_SENSOR -> 65535
        }
        val whiteNative = when (format) {
            RawFormat.RAW10 -> min(whiteSensor, 1023)
            RawFormat.RAW12 -> min(whiteSensor, 4095)
            RawFormat.RAW_SENSOR -> whiteSensor
        }
        var maxSample = 0
        for (i in 0 until n) {
            val u = samples[i].toInt() and 0xFFFF
            if (u > maxSample) maxSample = u
        }
        val rawScale = if (format == RawFormat.RAW_SENSOR && whiteNative in 1..4095 && maxSample > whiteNative * 1.25f) {
            65535f / whiteNative
        } else 1f
        if (rawScale > 1.01f) {
            notes.add("HAL returned ${whiteNative}-range RAW in a 16-bit container; compensated x${"%.2f".format(rawScale)}")
        }
        val whiteEffective = whiteNative * rawScale

        // Black level per physical CFA position (row-major 2x2: (0,0),(0,1),(1,0),(1,1)).
        val dynamicBlack = result.get(CaptureResult.SENSOR_DYNAMIC_BLACK_LEVEL)
        val staticPattern = chars.get(CameraCharacteristics.SENSOR_BLACK_LEVEL_PATTERN)
        val blackPhysical = FloatArray(4)
        for (row in 0..1) for (col in 0..1) {
            val phys = (row shl 1) or col
            blackPhysical[phys] = when {
                dynamicBlack != null && dynamicBlack.size >= 4 -> dynamicBlack[phys]
                staticPattern != null -> staticPattern.getOffsetForIndex(col, row).toFloat()
                else -> 0f
            } * rawScale
        }
        notes.add(if (dynamicBlack != null) "黑电平：逐帧 SENSOR_DYNAMIC_BLACK_LEVEL" else "黑电平：静态 SENSOR_INFO_BLACK_LEVEL_PATTERN")

        // White-balance gains: [R, G_even, G_odd, B], normalised to mean green.
        val gainsVector = result.get(CaptureResult.COLOR_CORRECTION_GAINS)
        var wbRaw: FloatArray? = null
        if (gainsVector != null) {
            val ge = gainsVector.greenEven
            val go = gainsVector.greenOdd
            val gm = (ge + go) * 0.5f
            if (gm > 1e-5f && gainsVector.red > 0f && gainsVector.blue > 0f) {
                wbRaw = floatArrayOf(gainsVector.red / gm, ge / gm, go / gm, gainsVector.blue / gm)
            }
        }
        if (wbRaw == null) notes.add("COLOR_CORRECTION_GAINS 缺失，将在去马赛克后使用灰世界估计")

        val ccm = result.get(CaptureResult.COLOR_CORRECTION_TRANSFORM)?.let { transform ->
            FloatArray(9) { i -> transform.getElement(i % 3, i / 3).toFloat() }
        }
        if (ccm == null) notes.add("COLOR_CORRECTION_TRANSFORM 缺失，使用恒等 CCM")

        // Lens shading correction gains, copied from the capture result before leaving the camera thread's data.
        val shadingMap = result.get(CaptureResult.STATISTICS_LENS_SHADING_CORRECTION_MAP)
        val shading = copyLensShading(shadingMap)
        if (shading == null) notes.add("STATISTICS_LENS_SHADING_CORRECTION_MAP 不可用，未应用镜头阴影增益")
        else notes.add("镜头阴影：已应用 ${shading.width}x${shading.height} 增益网格")

        // Hot pixel map, mapped from active-array coords into RAW stream coords.
        val hotPixels = mapHotPixels(result, chars, w, h, notes)

        val rawEncodingNote = payload.encodingNote

        // DNG archival is optional and is done from the untouched unpacked samples before we modify
        // anything. Turning it off must not affect the RAW → film development path below.
        var dngFile: File? = null
        if (options.saveRawDng) {
            onProgress(ProgressUpdate(0.08f, "归档原始 DNG · DngCreator"))
            try {
                dngFile = writeDng(payload, options, capturedAt)
            } catch (t: Throwable) {
                warnings.add("DNG 原始文件保存失败，成片仍会处理：${t.message ?: t.javaClass.simpleName}")
            }
        } else {
            onProgress(ProgressUpdate(0.08f, "跳过原始 DNG · 仅生成胶片成片"))
            notes.add("原始 DNG：用户已关闭「保存原始 RAW (DNG)」，这张照片只保存冲洗成片")
        }

        // Linearise raw, remove black level, apply lens shading and white-balance gains in the Bayer domain.
        onProgress(ProgressUpdate(0.12f, "RAW 线性化 · 黑/白电平 · 镜头阴影 · 白平衡"))
        val rawLinear = FloatArray(n)
        var clippedCount = 0L
        val clipThreshold = whiteEffective * 0.995f
        val cfa = payload.cfaArrangement
        val shadingLw = shading?.width ?: 0
        val shadingLh = shading?.height ?: 0
        for (row in 0 until h) {
            val rowBase = row * w
            val parityRow = row and 1
            for (col in 0 until w) {
                val idx = rowBase + col
                val sVal = samples[idx].toInt() and 0xFFFF
                if (sVal >= clipThreshold) clippedCount++
                val phys = (parityRow shl 1) or (col and 1)
                val cfaChannel = cfaChannelAt(cfa, parityRow, col and 1)
                val black = blackPhysical[phys]
                val range = (whiteEffective - black).coerceAtLeast(1f)
                var v = (sVal - black) / range
                if (v < 0f) v = 0f
                if (shading != null) {
                    val ch = shadingChannel(cfaChannel, parityRow)
                    v *= bilinearShadingGain(shading, col, row, w, h, ch)
                }
                if (wbRaw != null) {
                    val gain = when (cfaChannel) {
                        0 -> wbRaw[0]
                        3 -> wbRaw[3]
                        else -> if (parityRow == 0) wbRaw[1] else wbRaw[2]
                    }
                    v *= gain
                }
                rawLinear[idx] = v
            }
        }
        payload.samples = ShortArray(0)
        val clippedFraction = clippedCount.toFloat() / n.toFloat()

        onProgress(ProgressUpdate(0.17f, "坏点校正 · Malvar-He-Cutler 去马赛克"))
        val hotCorrected = correctHotPixels(rawLinear, w, h, hotPixels)
        var rgb: FloatArray? = FilmEffects.malvarDemosaic(rawLinear, w, h, cfa)
        // Drop the raw linear buffer reference before the large RGB buffers are allocated later.
        val rgbArray = rgb!!

        onProgress(ProgressUpdate(0.29f, "白平衡 · 应用色彩矩阵 CCM"))
        var wbEstimated = false
        var wbApplied = wbRaw != null
        if (wbRaw == null) {
            wbApplied = estimateGrayWorldWb(rgbArray)
            wbEstimated = wbApplied
            if (!wbApplied) notes.add("灰世界白平衡估计失败，保留传感器原始通道平衡")
        }
        var ccmApplied = false
        if (ccm != null) {
            applyCcm(rgbArray, ccm)
            ccmApplied = true
        }

        onProgress(ProgressUpdate(0.39f, "曝光归一化 · 保留线性浮点高光"))
        val exposureGain = normaliseExposure(rgbArray)
        val headroom = highlightHeadroomStops(rgbArray)

        onProgress(ProgressUpdate(0.44f, "光学效应 · 进入胶片曝光"))
        if (options.cropFactor > 1.001f) {
            notes.add("数字裁切：等效焦距倍率 ${"%.2f".format(Locale.US, options.cropFactor)}×；DNG 若有保存，仍为完整传感器画面")
        }
        val scene = processScene(
            rgb = rgbArray, w = w, h = h, options = options, seed = options.seed,
            outputRotation = captureRotation, capturedAt = capturedAt,
            frameNumber = options.frameNumber, pipelineTag = "RAW 16F", onProgress = onProgress,
        )
        rgb = null

        onProgress(ProgressUpdate(0.95f, "编码 JPEG 成片"))
        val jpegBytes = encodeJpeg(scene.bitmap)
        scene.bitmap.recycle()

        val report = RenderReport(
            pipeline = CameraPipeline.RAW_DNG,
            presetId = film.id,
            presetVersion = film.version,
            cfaPattern = cfaArrangementName(cfa),
            rawFormatLabel = format.label,
            rawEncodingNote = rawEncodingNote,
            wbApplied = wbApplied,
            wbEstimated = wbEstimated,
            ccmApplied = ccmApplied,
            lensShadingApplied = shading != null,
            hotPixelsCorrected = hotCorrected,
            rawNormalisationScale = rawScale,
            highlightHeadroomStops = headroom,
            highlightsClippedFraction = clippedFraction,
            exposureNormalisationGain = exposureGain,
            flickerGain = scene.flickerGain,
            halationApplied = scene.halationApplied,
            vignetteApplied = scene.vignetteApplied,
            edgeSofteningApplied = scene.edgeSofteningApplied,
            chromaticAberrationApplied = scene.chromaticAberrationApplied,
            frameJitterApplied = scene.jitterApplied,
            dustApplied = scene.dustApplied,
            scratchesApplied = scene.scratchesApplied,
            dngSaved = dngFile != null,
            sourceWidth = w,
            sourceHeight = h,
            outputWidth = scene.width,
            outputHeight = scene.height,
            seed = options.seed,
            processingMs = (System.nanoTime() - startNs) / 1_000_000L,
            noiseProfile = readNoiseProfile(result),
            warnings = warnings,
            notes = notes,
        )
        onProgress(ProgressUpdate(1f, "冲洗完成"))
        return DevelopedOutput(jpegBytes, dngFile, scene.width, scene.height, report)
    }

    // ---------------------------------------------------------------------------------------------
    // JPG compatibility path (explicitly degraded)
    // ---------------------------------------------------------------------------------------------

    private fun developJpegCompat(
        payload: JpegCapturePayload,
        options: DevelopOptions,
        onProgress: (ProgressUpdate) -> Unit,
    ): DevelopedOutput {
        val startNs = System.nanoTime()
        val capturedAt = options.capturedAt
        val notes = ArrayList<String>()
        val warnings = ArrayList<String>()
        val captureRotation = FilmMath.captureRotationDegrees(
            payload.sensorOrientation, options.deviceRotationDegrees, options.isFrontFacing
        )
        warnings.add("JPG 兼容模式：输入是 ISP 处理后的 8-bit JPG，成片为降级近似，不是 RAW 管线")
        warnings.add("高光余量、传感器 CCM、镜头阴影和 RAW 光学信息无法从 JPG 中恢复")
        notes.add("Pipeline: 8-bit JPEG -> sRGB linearisation LUT -> film develop (same renderer as RAW)")
        onProgress(ProgressUpdate(0.04f, "JPG 兼容模式 · 解码 8-bit 输入"))

        val jpeg = payload.jpegBytes
        require(jpeg.isNotEmpty()) { "JPG 捕获数据为空" }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) error("无法解析 JPG 兼容帧")
        var sample = 1
        var pixels = bounds.outWidth.toLong() * bounds.outHeight
        while (pixels > 12_500_000L && sample < 16) {
            sample *= 2
            pixels = (bounds.outWidth / sample).toLong() * (bounds.outHeight / sample)
        }
        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bmp = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size, decodeOptions)
            ?: error("JPG 兼容帧解码失败")
        val w = bmp.width
        val h = bmp.height
        val n = w * h
        val rgb = FloatArray(n * 3)
        val row = IntArray(w)
        for (y in 0 until h) {
            bmp.getPixels(row, 0, w, 0, y, w, 1)
            var o = y * w * 3
            for (x in 0 until w) {
                val color = row[x]
                rgb[o] = SrgbDecodeLut((color shr 16) and 0xFF)
                rgb[o + 1] = SrgbDecodeLut((color shr 8) and 0xFF)
                rgb[o + 2] = SrgbDecodeLut(color and 0xFF)
                o += 3
            }
        }
        bmp.recycle()
        payload.jpegBytes = ByteArray(0)
        if (sample > 1) notes.add("Large JPG was inSampleSize-decoded by $sample for memory safety")

        onProgress(ProgressUpdate(0.24f, "JPG 兼容模式 · 曝光归一化"))
        if (options.cropFactor > 1.001f) {
            notes.add("数字裁切：等效焦距倍率 ${"%.2f".format(Locale.US, options.cropFactor)}×；成片分辨率相应下降")
        }
        val exposureGain = normaliseExposure(rgb)
        val headroom = highlightHeadroomStops(rgb)

        val scene = processScene(
            rgb = rgb, w = w, h = h, options = options, seed = options.seed,
            outputRotation = captureRotation, capturedAt = capturedAt,
            frameNumber = options.frameNumber, pipelineTag = "JPG COMPAT", onProgress = onProgress,
        )

        onProgress(ProgressUpdate(0.95f, "编码 JPEG 成片（兼容模式）"))
        val jpegBytes = encodeJpeg(scene.bitmap)
        scene.bitmap.recycle()

        val report = RenderReport(
            pipeline = CameraPipeline.JPG_FALLBACK,
            presetId = options.film.id,
            presetVersion = options.film.version,
            cfaPattern = "—",
            rawFormatLabel = "JPG (8-bit ISP processed)",
            rawEncodingNote = "sRGB JPEG -> decode LUT -> linear light",
            wbApplied = false,
            wbEstimated = false,
            ccmApplied = false,
            lensShadingApplied = false,
            hotPixelsCorrected = 0,
            rawNormalisationScale = 1f,
            highlightHeadroomStops = headroom,
            highlightsClippedFraction = 0f,
            exposureNormalisationGain = exposureGain,
            flickerGain = scene.flickerGain,
            halationApplied = scene.halationApplied,
            vignetteApplied = scene.vignetteApplied,
            edgeSofteningApplied = scene.edgeSofteningApplied,
            chromaticAberrationApplied = scene.chromaticAberrationApplied,
            frameJitterApplied = scene.jitterApplied,
            dustApplied = scene.dustApplied,
            scratchesApplied = scene.scratchesApplied,
            dngSaved = false,
            sourceWidth = w,
            sourceHeight = h,
            outputWidth = scene.width,
            outputHeight = scene.height,
            seed = options.seed,
            processingMs = (System.nanoTime() - startNs) / 1_000_000L,
            noiseProfile = emptyList(),
            warnings = warnings,
            notes = notes,
        )
        onProgress(ProgressUpdate(1f, "冲洗完成（JPG 降级路径）"))
        return DevelopedOutput(jpegBytes, null, scene.width, scene.height, report)
    }

    // ---------------------------------------------------------------------------------------------
    // Shared linear-scene stage
    // ---------------------------------------------------------------------------------------------

    private data class SceneOutcome(
        val bitmap: Bitmap,
        val width: Int,
        val height: Int,
        val halationApplied: Boolean,
        val vignetteApplied: Boolean,
        val edgeSofteningApplied: Boolean,
        val chromaticAberrationApplied: Boolean,
        val jitterApplied: Boolean,
        val dustApplied: Boolean,
        val scratchesApplied: Boolean,
        val flickerGain: Float,
    )

    private fun processScene(
        rgb: FloatArray,
        w: Int,
        h: Int,
        options: DevelopOptions,
        seed: Int,
        outputRotation: Int,
        capturedAt: Long,
        frameNumber: Int,
        pipelineTag: String,
        onProgress: (ProgressUpdate) -> Unit,
    ): SceneOutcome {
        val film = options.film
        val lens = film.lens
        val controls = options.controls
        val defects = film.defects

        val caApplied = controls.chromaticAberration && lens.chromaticAberration > 0.00001f
        if (caApplied) {
            onProgress(ProgressUpdate(0.47f, "光学效应 · 横向色差"))
            FilmEffects.applyChromaticAberration(rgb, w, h, lens.chromaticAberration)
        }
        val vignetteApplied = controls.vignette && lens.vignetteStrength > 0.001f
        if (vignetteApplied) {
            onProgress(ProgressUpdate(0.49f, "光学效应 · 暗角"))
            FilmEffects.applyVignette(rgb, w, h, lens.vignetteStrength, lens.vignetteFalloff)
        }
        val edgeApplied = controls.edgeSoftening && lens.edgeSoftening > 0.002f
        if (edgeApplied) {
            onProgress(ProgressUpdate(0.52f, "光学效应 · 边缘柔化"))
            FilmEffects.applyEdgeSoftening(rgb, w, h, lens.edgeSoftening, lens.edgeSofteningStart)
        }
        val halationApplied = controls.halation && film.halation.strength > 0.002f
        if (halationApplied) {
            onProgress(ProgressUpdate(0.55f, "光学效应 · 片基 Halation（边缘高光）"))
            FilmEffects.applyHalation(rgb, w, h, film.halation, film.isColor)
        }

        var flickerGain = 1f
        if (controls.flicker && defects.flicker > 0.0001f) {
            val rng = Random((seed xor 0x3C6EF372).toLong())
            flickerGain = 1f + defects.flicker * (rng.nextFloat() * 2f - 1f) * 1.4f
            flickerGain = flickerGain.coerceIn(0.82f, 1.20f)
            FilmEffects.applyGain(rgb, flickerGain)
        }

        onProgress(ProgressUpdate(0.59f, "胶片曝光 · 密度响应曲线（趾部 / 斜率 / 肩部）与颗粒"))
        FilmEffects.renderFilm(rgb, w, h, film, seed)

        onProgress(ProgressUpdate(0.76f, "色彩响应 · 饱和度 / 分区色调"))
        FilmEffects.gradeFilm(rgb, w, h, film)

        val dustApplied = controls.dust && defects.dust > 0f
        val scratchesApplied = controls.scratches && defects.scratches > 0f
        if (dustApplied || scratchesApplied) {
            onProgress(ProgressUpdate(0.81f, "物理缺陷 · 灰尘 / 划痕"))
            FilmEffects.applyDustAndScratches(rgb, w, h, film, dustApplied, scratchesApplied, seed)
        }

        onProgress(ProgressUpdate(0.87f, "扫描 / 显示输出 · 裁切 / 方向 / 封装"))
        val jitter = controls.frameJitter && defects.frameJitter > 0.0001f
        val packed = packBitmap(
            rgb = rgb, w = w, h = h, aspect = options.aspect,
            rotationDegrees = outputRotation, jitter = jitter,
            jitterStrength = defects.frameJitter, seed = seed,
            cropFactor = options.cropFactor,
            // Mirroring is a front-camera feature; never let the flag affect a rear frame.
            mirrorHorizontal = options.isFrontFacing && options.mirrorHorizontal,
        )

        onProgress(ProgressUpdate(0.91f, "水印 / 片边标记"))
        drawWatermark(
            bitmap = packed.bitmap,
            style = options.watermark,
            film = film,
            capturedAt = capturedAt,
            frameNumber = frameNumber,
            pipelineTag = pipelineTag,
            ink = options.watermarkInk,
            signatureName = options.signatureName,
        )
        return SceneOutcome(
            bitmap = packed.bitmap,
            width = packed.width,
            height = packed.height,
            halationApplied = halationApplied,
            vignetteApplied = vignetteApplied,
            edgeSofteningApplied = edgeApplied,
            chromaticAberrationApplied = caApplied,
            jitterApplied = jitter,
            dustApplied = dustApplied,
            scratchesApplied = scratchesApplied,
            flickerGain = flickerGain,
        )
    }

    // ---------------------------------------------------------------------------------------------
    // RAW support helpers
    // ---------------------------------------------------------------------------------------------

    private fun writeDng(payload: RawCapturePayload, options: DevelopOptions, capturedAt: Long): File {
        val w = payload.width
        val h = payload.height
        val dir = File(context.cacheDir, "lucid_pending").apply { mkdirs() }
        val file = File.createTempFile("lucid_raw_", ".dng", dir)
        try {
            val samples = payload.samples
            val buffer = ByteBuffer.allocateDirect(w * h * 2).order(ByteOrder.nativeOrder())
            for (i in 0 until w * h) buffer.putShort(samples[i])
            buffer.rewind()
            BufferedOutputStream(FileOutputStream(file), 1 shl 16).use { out ->
                val creator = DngCreator(payload.characteristics, payload.result)
                val captureRotation = FilmMath.captureRotationDegrees(
                    payload.sensorOrientation, options.deviceRotationDegrees, options.isFrontFacing
                )
                creator.setOrientation(
                    FilmMath.exifOrientation(
                        captureRotation,
                        mirrored = options.isFrontFacing && options.mirrorHorizontal,
                    )
                )
                creator.setDescription(
                    "Lucid 400 - ${options.film.name} - original Camera2 RAW archived by DngCreator - " +
                        "${payload.rawFormat.label} ${w}x$h - ${options.film.id}@${options.film.version} - seed ${options.seed}"
                )
                creator.writeByteBuffer(out, Size(w, h), buffer, 0L)
                out.flush()
            }
            return file
        } catch (t: Throwable) {
            runCatching { file.delete() }
            throw t
        }
    }

    private fun copyLensShading(map: LensShadingMap?): LensShadingData? {
        if (map == null) return null
        val lw = map.columnCount
        val lh = map.rowCount
        if (lw <= 0 || lh <= 0) return null
        return try {
            val arr = FloatArray(lw * lh * 4)
            var o = 0
            for (row in 0 until lh) for (col in 0 until lw) {
                for (ch in 0..3) arr[o++] = map.getGainFactor(ch, col, row)
            }
            LensShadingData(lw, lh, arr)
        } catch (_: Throwable) {
            null
        }
    }

    private fun readNoiseProfile(result: CaptureResult): List<Pair<Float, Float>> {
        val profile = result.get(CaptureResult.SENSOR_NOISE_PROFILE) ?: return emptyList()
        return profile.map { (it.first ?: 0.0).toFloat() to (it.second ?: 0.0).toFloat() }
    }

    private fun mapHotPixels(
        result: CaptureResult,
        chars: CameraCharacteristics,
        w: Int,
        h: Int,
        notes: MutableList<String>,
    ): IntArray {
        val points = result.get(CaptureResult.STATISTICS_HOT_PIXEL_MAP) ?: return IntArray(0)
        if (points.isEmpty()) return IntArray(0)
        val active = chars.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE)
        val unique = LinkedHashSet<Long>()
        var skipped = 0
        for (p in points) {
            val rx: Int
            val ry: Int
            if (active != null && active.width() > 0 && active.height() > 0) {
                val sx = w.toFloat() / active.width()
                val sy = h.toFloat() / active.height()
                rx = ((p.x - active.left) * sx).roundToInt()
                ry = ((p.y - active.top) * sy).roundToInt()
            } else {
                rx = p.x
                ry = p.y
            }
            // Only interior pixels are corrected; the kernels need same-colour neighbours at ±2.
            if (rx in 2 until w - 2 && ry in 2 until h - 2) {
                unique.add((ry.toLong() shl 32) or (rx.toLong() and 0xFFFFFFFFL))
            } else skipped++
        }
        notes.add("坏点图：${points.size} 个坐标，${unique.size} 个在 RAW 流内，$skipped 个越界/边缘（映射自 active array）")
        val out = IntArray(unique.size * 2)
        var i = 0
        for (v in unique) {
            out[i++] = (v and 0xFFFFFFFFL).toInt()
            out[i++] = (v ushr 32).toInt()
        }
        return out
    }

    private fun correctHotPixels(raw: FloatArray, w: Int, h: Int, hotPixels: IntArray): Int {
        if (hotPixels.isEmpty()) return 0
        var corrected = 0
        var i = 0
        while (i + 1 < hotPixels.size) {
            val x = hotPixels[i]
            val y = hotPixels[i + 1]
            i += 2
            if (x < 2 || y < 2 || x >= w - 2 || y >= h - 2) continue
            val center = y * w + x
            val sum = raw[(y - 2) * w + x] + raw[(y + 2) * w + x] + raw[y * w + (x - 2)] + raw[y * w + (x + 2)]
            raw[center] = sum * 0.25f
            corrected++
        }
        return corrected
    }

    private fun bilinearShadingGain(s: LensShadingData, x: Int, y: Int, w: Int, h: Int, channel: Int): Float {
        val lw = s.width
        val lh = s.height
        val fx = (x + 0.5f) / w * lw - 0.5f
        val fy = (y + 0.5f) / h * lh - 0.5f
        val x0 = floor(fx).toInt()
        val y0 = floor(fy).toInt()
        val tx = (fx - x0).coerceIn(0f, 1f)
        val ty = (fy - y0).coerceIn(0f, 1f)
        val xa = x0.coerceIn(0, lw - 1)
        val xb = (x0 + 1).coerceIn(0, lw - 1)
        val ya = y0.coerceIn(0, lh - 1)
        val yb = (y0 + 1).coerceIn(0, lh - 1)
        val g00 = s.gains[(ya * lw + xa) * 4 + channel]
        val g10 = s.gains[(ya * lw + xb) * 4 + channel]
        val g01 = s.gains[(yb * lw + xa) * 4 + channel]
        val g11 = s.gains[(yb * lw + xb) * 4 + channel]
        val top = g00 + (g10 - g00) * tx
        val bottom = g01 + (g11 - g01) * tx
        return (top + (bottom - top) * ty).coerceIn(0.02f, 32f)
    }

    /** 0 = R, 1 = Gr (green on red row / even physical row for RGGB), 2 = Gb, 3 = B. */
    private fun cfaChannelAt(cfa: Int, rowParity: Int, colParity: Int): Int {
        return when (cfa) {
            0 -> when { // RGGB
                rowParity == 0 && colParity == 0 -> 0
                rowParity == 1 && colParity == 1 -> 3
                else -> if (rowParity == 0) 1 else 2
            }
            1 -> when { // GRBG
                rowParity == 0 && colParity == 1 -> 0
                rowParity == 1 && colParity == 0 -> 3
                else -> if (rowParity == 0) 1 else 2
            }
            2 -> when { // GBRG
                rowParity == 1 && colParity == 0 -> 0
                rowParity == 0 && colParity == 1 -> 3
                else -> if (rowParity == 0) 1 else 2
            }
            else -> when { // BGGR (3)
                rowParity == 1 && colParity == 1 -> 0
                rowParity == 0 && colParity == 0 -> 3
                else -> if (rowParity == 0) 1 else 2
            }
        }
    }

    /** Maps a CFA channel to the RGGB gain channel used by Camera2's lens shading map. */
    private fun shadingChannel(cfaChannel: Int, rowParity: Int): Int = when (cfaChannel) {
        0 -> 0
        3 -> 3
        else -> if (rowParity == 0) 1 else 2
    }

    private fun estimateGrayWorldWb(rgb: FloatArray): Boolean {
        val pixelCount = rgb.size / 3
        val step = max(1, pixelCount / 300_000)
        var sr = 0.0; var sg = 0.0; var sb = 0.0; var count = 0L
        var p = 0
        while (p < pixelCount) {
            val i = p * 3
            val r = rgb[i]; val g = rgb[i + 1]; val b = rgb[i + 2]
            if (r > 0.005f && g > 0.005f && b > 0.005f && r < 1.2f && g < 1.2f && b < 1.2f) {
                sr += r; sg += g; sb += b; count++
            }
            p += step
        }
        if (count < 32) return false
        val ar = (sr / count).toFloat(); val ag = (sg / count).toFloat(); val ab = (sb / count).toFloat()
        if (ar <= 1e-4f || ag <= 1e-4f || ab <= 1e-4f) return false
        val gainR = (ag / ar).coerceIn(0.25f, 4f)
        val gainB = (ag / ab).coerceIn(0.25f, 4f)
        for (i in rgb.indices step 3) {
            rgb[i] *= gainR
            rgb[i + 2] *= gainB
        }
        return true
    }

    private fun applyCcm(rgb: FloatArray, ccm: FloatArray) {
        for (i in rgb.indices step 3) {
            val r = rgb[i]; val g = rgb[i + 1]; val b = rgb[i + 2]
            val nr = ccm[0] * r + ccm[1] * g + ccm[2] * b
            val ng = ccm[3] * r + ccm[4] * g + ccm[5] * b
            val nb = ccm[6] * r + ccm[7] * g + ccm[8] * b
            rgb[i] = if (nr > 0f) nr else 0f
            rgb[i + 1] = if (ng > 0f) ng else 0f
            rgb[i + 2] = if (nb > 0f) nb else 0f
        }
    }

    /** Normalise the log-average scene luminance to 18% grey while keeping values > 1 in float. */
    private fun normaliseExposure(rgb: FloatArray): Float {
        val pixelCount = rgb.size / 3
        val step = max(1, pixelCount / 250_000)
        var sumLog = 0.0
        var count = 0L
        var p = 0
        while (p < pixelCount) {
            val i = p * 3
            val y = 0.2126f * rgb[i] + 0.7152f * rgb[i + 1] + 0.0722f * rgb[i + 2]
            if (y > 1e-6f) {
                sumLog += ln(y.toDouble())
                count++
            }
            p += step
        }
        if (count < 8) return 1f
        val geoMean = exp(sumLog / count).toFloat()
        val gain = (FilmMath.MID_GREY / max(geoMean, 1e-6f)).coerceIn(0.30f, 4.0f)
        if (abs(gain - 1f) > 1e-4f) FilmEffects.applyGain(rgb, gain)
        return gain
    }

    private fun highlightHeadroomStops(rgb: FloatArray): Float {
        var x = 0f
        for (i in rgb.indices) if (rgb[i] > x) x = rgb[i]
        return log2(max(x, FilmMath.MID_GREY) / FilmMath.MID_GREY).coerceAtLeast(0f)
    }

    // ---------------------------------------------------------------------------------------------
    // Output mapping: crop -> orientation -> gate weave -> bitmap -> watermark
    // ---------------------------------------------------------------------------------------------

    private data class PackedBitmap(val bitmap: Bitmap, val width: Int, val height: Int)

    private fun packBitmap(
        rgb: FloatArray, w: Int, h: Int, aspect: FilmAspect, rotationDegrees: Int,
        jitter: Boolean, jitterStrength: Float, seed: Int, cropFactor: Float = 1f,
        mirrorHorizontal: Boolean = false,
    ): PackedBitmap {
        val targetAspect = aspect.ratio
        // Apply the digital focal crop first, then the selected aspect. Doing it in this order keeps
        // the final composition centred while the DNG (written earlier from the untouched RAW) stays
        // at the full sensor field of view.
        val focalRegion = DigitalCrop.region(w, h, cropFactor)
        val aspectRegion = DigitalCrop.aspectRegion(focalRegion.width, focalRegion.height, targetAspect)
        val cropW = aspectRegion.width
        val cropH = aspectRegion.height
        val cropX = focalRegion.x + aspectRegion.x
        val cropY = focalRegion.y + aspectRegion.y
        val rotation = ((rotationDegrees % 360) + 360) % 360
        val swap = rotation == 90 || rotation == 270
        val outW = if (swap) cropH else cropW
        val outH = if (swap) cropW else cropH
        val bitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val row = IntArray(outW)

        val rng = Random((seed xor 0x2F6E2B1).toLong())
        val shiftX = if (jitter) (rng.nextFloat() * 2f - 1f) * jitterStrength * min(cropW, cropH) * 0.0035f else 0f
        val shiftY = if (jitter) (rng.nextFloat() * 2f - 1f) * jitterStrength * min(cropW, cropH) * 0.0035f else 0f
        val angle = if (jitter) (rng.nextFloat() * 2f - 1f) * jitterStrength * 0.0009f else 0f
        val zoom = if (jitter) {
            (1.0015f + abs(shiftX) / cropW + abs(shiftY) / cropH + abs(angle) * 1.6f).coerceAtLeast(1f)
        } else 1f

        val ccx = (cropW - 1) * 0.5f
        val ccy = (cropH - 1) * 0.5f
        val cosA = cos(angle)
        val sinA = sin(angle)
        val tmp = FloatArray(3)
        val invZoom = 1f / zoom

        for (dy in 0 until outH) {
            for (dx in 0 until outW) {
                // Mirror after orientation, before the watermark is drawn, so stamped text stays readable.
                val outX = if (mirrorHorizontal) outW - 1 - dx else dx
                val sx0: Float
                val sy0: Float
                when (rotation) {
                    90 -> { sx0 = dy.toFloat(); sy0 = (cropH - 1 - outX).toFloat() }
                    180 -> { sx0 = (cropW - 1 - outX).toFloat(); sy0 = (cropH - 1 - dy).toFloat() }
                    270 -> { sx0 = (cropW - 1 - dy).toFloat(); sy0 = outX.toFloat() }
                    else -> { sx0 = outX.toFloat(); sy0 = dy.toFloat() }
                }
                if (!jitter) {
                    val fx = cropX + sx0.toInt()
                    val fy = cropY + sy0.toInt()
                    val i = (fy * w + fx) * 3
                    row[dx] = argb(rgb[i], rgb[i + 1], rgb[i + 2])
                } else {
                    val ux = sx0 - ccx - shiftX
                    val uy = sy0 - ccy - shiftY
                    val srx = ccx + (cosA * ux + sinA * uy) * invZoom
                    val sry = ccy + (-sinA * ux + cosA * uy) * invZoom
                    val fx = cropX + srx.coerceIn(0f, (cropW - 1).toFloat())
                    val fy = cropY + sry.coerceIn(0f, (cropH - 1).toFloat())
                    bilinearEncoded(rgb, w, h, fx, fy, tmp)
                    row[dx] = argb(tmp[0], tmp[1], tmp[2])
                }
            }
            bitmap.setPixels(row, 0, outW, 0, dy, outW, 1)
        }
        return PackedBitmap(bitmap, outW, outH)
    }

    private fun bilinearEncoded(rgb: FloatArray, w: Int, h: Int, x: Float, y: Float, out: FloatArray) {
        val x0 = x.toInt().coerceIn(0, w - 1)
        val y0 = y.toInt().coerceIn(0, h - 1)
        val x1 = if (x0 + 1 < w) x0 + 1 else x0
        val y1 = if (y0 + 1 < h) y0 + 1 else y0
        val tx = (x - x0).coerceIn(0f, 1f)
        val ty = (y - y0).coerceIn(0f, 1f)
        val o00 = (y0 * w + x0) * 3
        val o10 = (y0 * w + x1) * 3
        val o01 = (y1 * w + x0) * 3
        val o11 = (y1 * w + x1) * 3
        for (c in 0..2) {
            val a = rgb[o00 + c] + (rgb[o10 + c] - rgb[o00 + c]) * tx
            val b = rgb[o01 + c] + (rgb[o11 + c] - rgb[o01 + c]) * tx
            out[c] = a + (b - a) * ty
        }
    }

    private fun argb(r: Float, g: Float, b: Float): Int {
        val rr = (r * 255f + 0.5f).toInt().coerceIn(0, 255)
        val gg = (g * 255f + 0.5f).toInt().coerceIn(0, 255)
        val bb = (b * 255f + 0.5f).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (rr shl 16) or (gg shl 8) or bb
    }

    private fun encodeJpeg(bitmap: Bitmap): ByteArray {
        val out = ByteArrayOutputStream(4 * 1024 * 1024)
        if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 94, out)) error("JPEG 编码失败")
        return out.toByteArray()
    }

    // ---------------------------------------------------------------------------------------------
    // Watermarks
    // ---------------------------------------------------------------------------------------------

    private fun drawWatermark(
        bitmap: Bitmap, style: WatermarkStyle, film: FilmStock, capturedAt: Long,
        frameNumber: Int, pipelineTag: String, ink: WatermarkInk, signatureName: String,
    ) {
        if (style == WatermarkStyle.NONE) return
        val canvas = Canvas(bitmap)
        val w = bitmap.width.toFloat()
        val h = bitmap.height.toFloat()
        when (style) {
            WatermarkStyle.SIGNATURE ->
                drawSignature(canvas, w, h, film, capturedAt, withDate = false, ink = ink, signatureName = signatureName)
            WatermarkStyle.SIGNATURE_DATE ->
                drawSignature(canvas, w, h, film, capturedAt, withDate = true, ink = ink, signatureName = signatureName)
            WatermarkStyle.DATE_STAMP -> drawDateStamp(canvas, w, h, capturedAt)
            WatermarkStyle.FILM_BORDER ->
                drawFilmBorder(canvas, w, h, film, capturedAt, frameNumber, pipelineTag, ink)
            WatermarkStyle.NONE -> Unit
        }
    }

    private fun drawSignature(
        canvas: Canvas, w: Float, h: Float, film: FilmStock, capturedAt: Long, withDate: Boolean,
        ink: WatermarkInk, signatureName: String,
    ) {
        val minDim = min(w, h)
        val margin = minDim * 0.036f
        var size = max(16f, minDim * 0.0185f)
        // The signer name is the first half of the line. Blank falls back to the house name so old
        // previews/settings remain valid after upgrading.
        val signer = signatureName.trim().ifEmpty { "LUCID 400" }
        val text = "$signer  ·  ${film.name.uppercase(Locale.US)}"
        val main = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = watermarkBold
            letterSpacing = 0.035f
            textSize = size
            textAlign = Paint.Align.LEFT
        }
        val maxWidth = w * 0.72f
        val measured = main.measureText(text)
        if (measured > maxWidth) {
            size *= maxWidth / measured
            main.textSize = size
        }
        val textWidth = main.measureText(text)
        val dateText = formatDate(capturedAt, withTime = true)
        val dateSize = size * 0.56f
        val date = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = watermarkRegular
            letterSpacing = 0.030f
            textSize = dateSize
            textAlign = Paint.Align.LEFT
        }
        val ySig = h - margin - (if (withDate) dateSize * 1.55f else 0f)
        val xSig = w - margin - textWidth
        val lineY = ySig - size * 1.22f
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink.argb.withAlpha(125)
            strokeWidth = max(1f, size * 0.035f)
            style = Paint.Style.STROKE
        }
        canvas.drawLine(w - margin - textWidth, lineY, w - margin, lineY, linePaint)
        val shadowOffset = max(1f, size * 0.045f)
        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = main.typeface
            letterSpacing = main.letterSpacing
            textSize = size
            color = Color.argb(150, 0, 0, 0)
            textAlign = Paint.Align.LEFT
        }
        canvas.drawText(text, xSig + shadowOffset, ySig + shadowOffset, shadow)
        main.color = ink.argb.withAlpha(226)
        canvas.drawText(text, xSig, ySig, main)
        if (withDate) {
            val dateWidth = date.measureText(dateText)
            val xDate = w - margin - dateWidth
            val yDate = h - margin
            val dateShadow = Paint(date).apply { color = Color.argb(150, 0, 0, 0) }
            canvas.drawText(dateText, xDate + shadowOffset, yDate + shadowOffset, dateShadow)
            date.color = ink.argb.withAlpha(196)
            canvas.drawText(dateText, xDate, yDate, date)
        }
    }

    private fun drawFilmBorder(
        canvas: Canvas, w: Float, h: Float, film: FilmStock, capturedAt: Long,
        frameNumber: Int, pipelineTag: String, ink: WatermarkInk,
    ) {
        val minDim = min(w, h)
        // A real 35mm strip carries its sprocket holes and edge print along the two LONG edges; the
        // short edges are just the thin cut between frames. So a landscape frame gets top/bottom
        // rebates and a portrait frame gets left/right rebates. No edge text is ever put on the
        // short sides.
        val band = minDim * 0.060f
        val side = band * 0.34f
        val landscape = w >= h
        val black = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF070707.toInt() }
        if (landscape) {
            canvas.drawRect(0f, 0f, w, band, black)
            canvas.drawRect(0f, h - band, w, h, black)
            canvas.drawRect(0f, 0f, side, h, black)
            canvas.drawRect(w - side, 0f, w, h, black)
        } else {
            canvas.drawRect(0f, 0f, w, side, black)
            canvas.drawRect(0f, h - side, w, h, black)
            canvas.drawRect(0f, 0f, band, h, black)
            canvas.drawRect(w - band, 0f, w, h, black)
        }
        val leftInset = if (landscape) side else band
        val topInset = if (landscape) band else side
        val rightInset = leftInset
        val bottomInset = topInset
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(62, 241, 232, 216) // guide line stays a neutral film-base grey
            strokeWidth = max(1f, minDim * 0.0005f)
            style = Paint.Style.STROKE
        }
        canvas.drawRect(leftInset, topInset, w - rightInset, h - bottomInset, line)

        // Film-edge perforation marks, only in the long rebates.
        val perf = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(48, 241, 232, 216) }
        val perfW = band * 0.42f
        val perfH = band * 0.105f
        val step = perfW * 1.75f
        val r = perfH * 0.32f
        if (landscape) {
            var px = side + band * 0.45f
            while (px + perfW < w - side - band * 0.45f) {
                val top = RectF(px, band * 0.06f, px + perfW, band * 0.06f + perfH)
                val bottom = RectF(px, h - band * 0.06f - perfH, px + perfW, h - band * 0.06f)
                canvas.drawRoundRect(top, r, r, perf)
                canvas.drawRoundRect(bottom, r, r, perf)
                px += step
            }
        } else {
            var py = side + band * 0.45f
            while (py + perfW < h - side - band * 0.45f) {
                val left = RectF(band * 0.06f, py, band * 0.06f + perfH, py + perfW)
                val right = RectF(w - band * 0.06f - perfH, py, w - band * 0.06f, py + perfW)
                canvas.drawRoundRect(left, r, r, perf)
                canvas.drawRoundRect(right, r, r, perf)
                py += step
            }
        }

        val textPx = band * 0.29f
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = watermarkBold
            letterSpacing = 0.065f
            textSize = textPx
            color = ink.argb.withAlpha(220)
            textAlign = Paint.Align.LEFT
        }
        val brandText = "LUCID 400"
        val stockText = "${film.name.uppercase(Locale.US)}  ·  ISO ${film.iso}"
        val dateText = formatDate(capturedAt, withTime = false)
        val frameText = "FRAME ${frameNumber.coerceAtLeast(1).toString().padStart(3, '0')}  ·  $pipelineTag"
        if (landscape) {
            val leftX = side + band * 0.45f
            val rightX = w - side - band * 0.45f
            val topBase = band * 0.69f
            val bottomBase = h - band * 0.29f
            canvas.drawText(brandText, leftX, topBase, tp)
            canvas.drawText(stockText, rightX - tp.measureText(stockText), topBase, tp)
            canvas.drawText(dateText, leftX, bottomBase, tp)
            canvas.drawText(frameText, rightX - tp.measureText(frameText), bottomBase, tp)
        } else {
            // Rotate the two long rebates into the horizontal text space. A clockwise quarter-turn
            // maps the landscape strip's top rebate to the portrait right side and its bottom rebate
            // to the portrait left side, so the film-edge layout is the same strip, just rotated.
            val start = side + band * 0.45f
            val end = h - side - band * 0.45f
            val halfSpan = (end - start) / 2f
            val centreY = h / 2f
            val baseline = -(tp.ascent() + tp.descent()) / 2f
            fun drawRebate(centreX: Float, leftText: String, rightText: String) {
                canvas.save()
                canvas.translate(centreX, centreY)
                canvas.rotate(90f)
                canvas.drawText(leftText, -halfSpan, baseline, tp)
                canvas.drawText(rightText, halfSpan - tp.measureText(rightText), baseline, tp)
                canvas.restore()
            }
            drawRebate(w - band * 0.5f, brandText, stockText)
            drawRebate(band * 0.5f, dateText, frameText)
        }
    }

    /**
     * Pure date imprint in the spirit of a 1990s quartz-date back: small warm-orange numerals at the
     * lower-right, with a soft red/orange halo. This is intentionally independent of [WatermarkInk]
     * and of the signature name; it is a single-purpose date stamp, not a photographer credit.
     */
    private fun drawDateStamp(canvas: Canvas, w: Float, h: Float, capturedAt: Long) {
        val minDim = min(w, h)
        val dateTextSize = max(20f, minDim * 0.036f)
        val margin = minDim * 0.048f
        val pattern = SimpleDateFormat("''yy MM dd", Locale.US)
        pattern.timeZone = TimeZone.getDefault()
        val text = pattern.format(Date(capturedAt))
        val core = Color.argb(248, 255, 137, 58)

        fun glowPaint(blurRadius: Float, glowColor: Int): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = watermarkBold
            letterSpacing = 0.085f
            textSize = dateTextSize
            textAlign = Paint.Align.RIGHT
            color = core
            setShadowLayer(blurRadius, 0f, 0f, glowColor)
        }

        val x = w - margin
        val baseline = h - margin
        // Two overlapping passes: a wide red-orange halo, then a tighter warm glow, then the crisp
        // orange numeral core. On a Bitmap-backed Canvas shadowLayer is real blurred glow, not a
        // drop shadow or a flat outline.
        canvas.drawText(text, x, baseline, glowPaint(dateTextSize * 1.05f, Color.argb(82, 255, 68, 34)))
        canvas.drawText(text, x, baseline, glowPaint(dateTextSize * 0.44f, Color.argb(150, 255, 99, 42)))
        canvas.drawText(
            text,
            x,
            baseline,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = watermarkBold
                letterSpacing = 0.085f
                textSize = dateTextSize
                textAlign = Paint.Align.RIGHT
                color = core
            },
        )
    }

    private fun formatDate(ms: Long, withTime: Boolean): String {
        val pattern = if (withTime) "yyyy.MM.dd  HH:mm" else "yyyy.MM.dd"
        val format = SimpleDateFormat(pattern, Locale.US)
        format.timeZone = TimeZone.getDefault()
        return format.format(Date(ms))
    }

}

private fun Int.withAlpha(alpha: Int): Int =
    (this and 0x00FFFFFF) or (alpha.coerceIn(0, 255) shl 24)
