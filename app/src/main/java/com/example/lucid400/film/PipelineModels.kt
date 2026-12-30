package com.example.lucid400.film

import com.example.lucid400.camera.CameraPipeline
import com.example.lucid400.model.FilmAspect
import com.example.lucid400.model.FilmStock
import com.example.lucid400.model.SettingsState
import com.example.lucid400.model.WatermarkInk
import com.example.lucid400.model.WatermarkStyle
import java.io.File

/** Master switches exposed on the "physical effects" settings page. */
data class OpticalControls(
    val halation: Boolean = true,
    val vignette: Boolean = true,
    val edgeSoftening: Boolean = true,
    val chromaticAberration: Boolean = true,
    val frameJitter: Boolean = false,
    val flicker: Boolean = false,
    val dust: Boolean = false,
    val scratches: Boolean = false,
) {
    companion object {
        fun from(settings: SettingsState) = OpticalControls(
            halation = settings.halationEnabled,
            vignette = settings.vignetteEnabled,
            edgeSoftening = settings.edgeSofteningEnabled,
            chromaticAberration = settings.chromaticAberrationEnabled,
            frameJitter = settings.frameJitterEnabled,
            flicker = settings.flickerEnabled,
            dust = settings.dustEnabled,
            scratches = settings.scratchesEnabled,
        )
    }
}

data class DevelopOptions(
    val film: FilmStock,
    val aspect: FilmAspect,
    val watermark: WatermarkStyle,
    val watermarkInk: WatermarkInk,
    /** Photographer / studio name printed in Lucid signature styles. Blank falls back to LUCID 400. */
    val signatureName: String = "LUCID 400",
    /** When false the RAW is still developed, but no untouched DNG is written to the media library. */
    val saveRawDng: Boolean = true,
    val controls: OpticalControls,
    val seed: Int,
    val frameNumber: Int = 1,
    val capturedAt: Long = System.currentTimeMillis(),
    /** Physical phone orientation in degrees counter-clockwise from portrait (0/90/180/270). */
    val deviceRotationDegrees: Int = 0,
    val isFrontFacing: Boolean = false,
    /** Mirror the final rendered frame horizontally. Only honoured for the front camera. */
    val mirrorHorizontal: Boolean = false,
    /** Software focal crop (1 = full frame). DNG archival always keeps the untouched full sensor. */
    val cropFactor: Float = 1f,
) {
    companion object {
        fun from(
            settings: SettingsState,
            seed: Int = (System.nanoTime() and 0x7FFFFFFF).toInt(),
            frameNumber: Int = 1,
            capturedAt: Long = System.currentTimeMillis(),
            deviceRotationDegrees: Int = 0,
            isFrontFacing: Boolean = false,
            mirrorHorizontal: Boolean = false,
            cropFactor: Float = 1f,
        ) =
            DevelopOptions(
                film = settings.film,
                aspect = settings.aspect,
                watermark = settings.watermark,
                watermarkInk = settings.watermarkInk,
                signatureName = settings.signatureName,
                saveRawDng = settings.saveRawDng,
                controls = OpticalControls.from(settings),
                seed = seed,
                frameNumber = frameNumber,
                capturedAt = capturedAt,
                deviceRotationDegrees = deviceRotationDegrees,
                isFrontFacing = isFrontFacing,
                mirrorHorizontal = mirrorHorizontal,
                cropFactor = cropFactor,
            )
    }
}

/** A JSON-friendly, reproducible account of what actually happened to this frame. */
data class RenderReport(
    val pipeline: CameraPipeline,
    val presetId: String,
    val presetVersion: String,
    val cfaPattern: String,
    val rawFormatLabel: String,
    val rawEncodingNote: String,
    val wbApplied: Boolean,
    val wbEstimated: Boolean,
    val ccmApplied: Boolean,
    val lensShadingApplied: Boolean,
    val hotPixelsCorrected: Int,
    val rawNormalisationScale: Float,
    val highlightHeadroomStops: Float,
    val highlightsClippedFraction: Float,
    val exposureNormalisationGain: Float,
    val flickerGain: Float,
    val halationApplied: Boolean,
    val vignetteApplied: Boolean,
    val edgeSofteningApplied: Boolean,
    val chromaticAberrationApplied: Boolean,
    val frameJitterApplied: Boolean,
    val dustApplied: Boolean,
    val scratchesApplied: Boolean,
    val dngSaved: Boolean,
    val sourceWidth: Int,
    val sourceHeight: Int,
    val outputWidth: Int,
    val outputHeight: Int,
    val seed: Int,
    val processingMs: Long,
    val noiseProfile: List<Pair<Float, Float>>,
    val warnings: List<String>,
    val notes: List<String>,
)

data class DevelopedOutput(
    val jpegBytes: ByteArray,
    /** Original DNG in a cache directory; null in JPG compatibility mode or if DNG writing failed. */
    val dngTempFile: File?,
    val width: Int,
    val height: Int,
    val report: RenderReport,
)

data class ProgressUpdate(val fraction: Float, val stage: String)
