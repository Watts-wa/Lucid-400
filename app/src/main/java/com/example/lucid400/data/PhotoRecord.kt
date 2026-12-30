package com.example.lucid400.data

import android.net.Uri
import com.example.lucid400.camera.formatExposureTime
import com.example.lucid400.film.RenderReport
import com.example.lucid400.model.FilmCatalog
import org.json.JSONArray
import org.json.JSONObject

/**
 * Metadata for one processed Lucid 400 frame. The same JSON is stored in app preferences (fast
 * gallery lookup) and embedded inside the JPEG's EXIF ImageDescription (self-describing file).
 */
data class PhotoRecord(
    val uri: Uri = Uri.EMPTY,
    val displayName: String = "",
    val filmId: String = FilmCatalog.DEFAULT_FILM_ID,
    val filmName: String = "",
    val capturedAt: Long = System.currentTimeMillis(),
    val width: Int = 0,
    val height: Int = 0,
    val aspect: String = "4:3",
    val pipeline: String = "RAW_DNG",
    val cameraModel: String = "",
    val lensLabel: String = "",
    val exposureLabel: String = "",
    val focalLengthMm: Float? = null,
    val aperture: Float? = null,
    val dngUri: Uri? = null,
    val dngDisplayName: String? = null,
    val presetVersion: String = "",
    val seed: Int = 0,
    val warnings: List<String> = emptyList(),
    val reportJson: String? = null,
    /** Favourite flag is owned by MediaRepository (URI-set backed), not by the embedded EXIF JSON. */
    val favorite: Boolean = false,
    /** Actual exposure metadata when the Camera2 result reported it. */
    val iso: Int? = null,
    val exposureTimeNs: Long? = null,
) {
    val isRaw: Boolean get() = pipeline == "RAW_DNG"
    val pipelineLabel: String
        get() = when (pipeline) {
            "RAW_DNG" -> "RAW / DNG · 16F"
            "JPG_FALLBACK" -> "JPG 兼容 · 降级近似"
            else -> "元数据不可用"
        }
    val cameraLine: String
        get() = listOfNotNull(
            cameraModel.takeIf { it.isNotBlank() },
            lensLabel.takeIf { it.isNotBlank() },
        ).joinToString(" · ")
    /** ISO read-out for the viewer, with a best-effort fallback for photos saved by older versions. */
    val isoDisplay: String
        get() = iso?.let { "ISO $it" }
            ?: exposureLabel.split(" · ").firstOrNull { it.startsWith("ISO ") }
            ?: "ISO —"
    /** Shutter read-out for the viewer, with a best-effort fallback for older saved metadata. */
    val shutterDisplay: String
        get() = exposureTimeNs?.let { formatExposureTime(it) }
            ?: exposureLabel.split(" · ").firstOrNull { it.isNotBlank() && !it.startsWith("ISO ") && it != "自动曝光" }
            ?: "—"

    fun toJson(): JSONObject = JSONObject().apply {
        put("schema", 1)
        put("app", "Lucid 400")
        put("displayName", displayName)
        put("filmId", filmId)
        put("filmName", filmName)
        put("capturedAt", capturedAt)
        put("width", width)
        put("height", height)
        put("aspect", aspect)
        put("pipeline", pipeline)
        put("cameraModel", cameraModel)
        put("lensLabel", lensLabel)
        put("exposureLabel", exposureLabel)
        focalLengthMm?.let { put("focalLengthMm", it.toDouble()) }
        aperture?.let { put("aperture", it.toDouble()) }
        dngUri?.let { put("dngUri", it.toString()) }
        dngDisplayName?.let { put("dngDisplayName", it) }
        put("presetVersion", presetVersion)
        put("seed", seed)
        put("warnings", JSONArray(warnings))
        reportJson?.let { put("report", JSONObject(it)) }
        iso?.let { put("iso", it) }
        exposureTimeNs?.let { put("exposureTimeNs", it) }
    }

    companion object {
        fun fromJson(json: JSONObject?): PhotoRecord? {
            if (json == null) return null
            val filmId = json.optString("filmId", FilmCatalog.DEFAULT_FILM_ID)
            val warningsJson = json.optJSONArray("warnings")
            val warnings = buildList {
                if (warningsJson != null) for (i in 0 until warningsJson.length()) add(warningsJson.optString(i))
            }
            val dngUri = if (json.has("dngUri") && !json.isNull("dngUri")) {
                runCatching { Uri.parse(json.optString("dngUri")) }.getOrNull()
            } else null
            val iso = if (json.has("iso") && !json.isNull("iso")) json.optInt("iso").takeIf { it > 0 } else null
            val exposureTimeNs = if (json.has("exposureTimeNs") && !json.isNull("exposureTimeNs")) {
                json.optLong("exposureTimeNs").takeIf { it > 0L }
            } else null
            return PhotoRecord(
                displayName = json.optString("displayName", ""),
                filmId = if (FilmCatalog.exists(filmId)) filmId else FilmCatalog.DEFAULT_FILM_ID,
                filmName = json.optString("filmName", FilmCatalog.byId(filmId).name),
                capturedAt = json.optLong("capturedAt", 0L),
                width = json.optInt("width", 0),
                height = json.optInt("height", 0),
                aspect = json.optString("aspect", "4:3"),
                pipeline = json.optString("pipeline", "RAW_DNG"),
                cameraModel = json.optString("cameraModel", ""),
                lensLabel = json.optString("lensLabel", ""),
                exposureLabel = json.optString("exposureLabel", ""),
                focalLengthMm = if (json.has("focalLengthMm")) json.optDouble("focalLengthMm").toFloat() else null,
                aperture = if (json.has("aperture")) json.optDouble("aperture").toFloat() else null,
                dngUri = dngUri,
                dngDisplayName = if (json.has("dngDisplayName") && !json.isNull("dngDisplayName")) json.optString("dngDisplayName") else null,
                presetVersion = json.optString("presetVersion", ""),
                seed = json.optInt("seed", 0),
                warnings = warnings,
                reportJson = json.optJSONObject("report")?.toString(),
                iso = iso,
                exposureTimeNs = exposureTimeNs,
            )
        }
    }
}

/** Flatten a RenderReport into a compact JSON object for EXIF and gallery metadata. */
fun RenderReport.toCompactJson(): String = JSONObject().apply {
    put("pipeline", pipeline.name)
    put("preset", "$presetId@$presetVersion")
    put("cfa", cfaPattern)
    put("rawFormat", rawFormatLabel)
    put("rawEncoding", rawEncodingNote)
    put("wbApplied", wbApplied)
    put("wbEstimated", wbEstimated)
    put("ccmApplied", ccmApplied)
    put("lensShadingApplied", lensShadingApplied)
    put("hotPixelsCorrected", hotPixelsCorrected)
    put("rawNormalisationScale", rawNormalisationScale.toDouble())
    put("highlightHeadroomStops", round3(highlightHeadroomStops))
    put("highlightsClippedFraction", round4(highlightsClippedFraction))
    put("exposureNormalisationGain", round3(exposureNormalisationGain))
    put("flickerGain", round3(flickerGain))
    put("halationApplied", halationApplied)
    put("vignetteApplied", vignetteApplied)
    put("edgeSofteningApplied", edgeSofteningApplied)
    put("chromaticAberrationApplied", chromaticAberrationApplied)
    put("frameJitterApplied", frameJitterApplied)
    put("dustApplied", dustApplied)
    put("scratchesApplied", scratchesApplied)
    put("dngSaved", dngSaved)
    put("source", "${sourceWidth}x$sourceHeight")
    put("output", "${outputWidth}x$outputHeight")
    put("seed", seed)
    put("processingMs", processingMs)
    put("noiseProfile", JSONArray().apply {
        for ((s, o) in noiseProfile) put(JSONArray().put(round4(s)).put(round4(o)))
    })
    put("warnings", JSONArray(warnings))
    put("notes", JSONArray(notes))
}.toString()

private fun round3(v: Float): Double = (v * 1000.0).toInt() / 1000.0
private fun round4(v: Float): Double = (v * 10000.0).toInt() / 10000.0
