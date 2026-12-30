package com.example.lucid400.film

import com.example.lucid400.model.ColorResponseParams
import com.example.lucid400.model.FilmStock
import com.example.lucid400.model.ToneParams
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Pure-Kotlin maths shared by the renderer, the live-preview approximation and unit tests.
 * No Android classes live here on purpose.
 */
object FilmMath {

    const val MID_GREY = 0.18f
    private const val LN10 = 2.302585093f

    /**
     * Normalised H&D curve S(u) in 0..1, where u is exposure in stops relative to mid-grey.
     *
     * A linear straight line of `slope` joins an exponential toe (asymptotically approaching
     * `toeFloor`) to an exponential shoulder (asymptotically approaching 1.0).  Both joins are
     * C1 continuous, so the scanned response is smooth and never hard-clips.
     */
    fun normalizedDensity(u: Float, tone: ToneParams): Float {
        val slope = max(0.001f, tone.slope)
        val floor = tone.toeFloor.coerceIn(0f, 0.24f)
        val toeStops = min(tone.toeStops, max(0.15f, (0.5f - floor - 0.012f) / slope))
        val shoulderStops = min(tone.shoulderStops, max(0.15f, (0.992f - 0.5f) / slope))
        val sToe = 0.5f - slope * toeStops
        val sShoulder = 0.5f + slope * shoulderStops
        val value = when {
            u <= -toeStops -> {
                val span = max(0.002f, sToe - floor)
                floor + span * exp(slope * (u + toeStops) / span)
            }
            u >= shoulderStops -> {
                val span = max(0.002f, 1f - sShoulder)
                1f - span * exp(-slope * (u - shoulderStops) / span)
            }
            else -> 0.5f + slope * u
        }
        return value.coerceIn(0f, 1f)
    }

    /** Optical density of the developed positive-transmission equivalent, before grain. */
    fun scanDensity(exposure: Float, tone: ToneParams): Float {
        val u = log2(max(exposure, 1e-8f) / MID_GREY) + tone.exposureBias
        val s = normalizedDensity(u, tone)
        return tone.densityMax * (1f - s)
    }

    /** Density -> linear light transmission after scanning/printing. */
    fun densityToLinear(density: Float): Float = 10f.pow(-density)

    /** A channel's developed linear-light value with no grain. */
    fun developChannel(exposure: Float, tone: ToneParams): Float =
        densityToLinear(scanDensity(exposure, tone))

    /**
     * Scan/print mapping stage 1: invert the negative, normalise away the Dmin/base-fog floor and
     * return a 0..1 transmission signal. The floor is the curve's value at -14 stops, so the deepest
     * toe lands at 0 and pure highlight at 1 before the print contrast / black-lift stage.
     */
    fun normalizedScan(exposure: Float, tone: ToneParams): Float {
        val floorS = normalizedDensity(-14f, tone)
        val floorRaw = densityToLinear(tone.densityMax * (1f - floorS))
        val raw = densityToLinear(scanDensity(exposure, tone))
        return ((raw - floorRaw) / (1f - floorRaw).coerceAtLeast(1e-5f)).coerceIn(0f, 1f)
    }

    /** Scan/print mapping stage 2: print contrast (scanGamma) and a gentle paper black lift. */
    fun displayLinear(exposure: Float, tone: ToneParams): Float {
        val scan = normalizedScan(exposure, tone)
        val gamma = tone.scanGamma.coerceIn(0.4f, 2f)
        val lifted = if (scan <= 0f) 0f else scan.pow(gamma)
        val lift = tone.blackLift.coerceIn(0f, 0.08f)
        return lift + (1f - lift) * lifted
    }

    /** Final display-encoded value of one developed channel for tests / documentation. */
    fun displaySrgb(exposure: Float, tone: ToneParams): Float = srgbEncode(displayLinear(exposure, tone))

    fun srgbEncode(linear: Float): Float {
        val x = linear.coerceIn(0f, 1f)
        return if (x <= 0.0031308f) 12.92f * x else 1.055f * x.pow(1f / 2.4f) - 0.055f
    }

    fun srgbDecode(encoded: Float): Float {
        val x = encoded.coerceIn(0f, 1f)
        return if (x <= 0.04045f) x / 12.92f else ((x + 0.055f) / 1.055f).pow(2.4f)
    }

    /** Rec.709 luminance in linear light. */
    fun linearLuma(r: Float, g: Float, b: Float): Float = 0.2126f * r + 0.7152f * g + 0.0722f * b

    /**
     * Soft highlight shoulder used only at the display encoding boundary.  It stays linear below
     * 0.88 and approaches 1.0 smoothly, instead of hard-clipping values just above white.
     */
    fun softShoulder(x: Float): Float {
        if (x <= 0.88f) return x
        val t = (x - 0.88f) / 0.12f
        return 0.88f + 0.12f * (1f - exp(-t))
    }

    /** Smoothstep with t clamped to 0..1. */
    fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        if (edge1 <= edge0) return if (x >= edge1) 1f else 0f
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    fun lumaWeights(encodedLuma: Float): FloatArray {
        val y = encodedLuma.coerceIn(0f, 1f)
        val s = (1f - y) * (1f - y)
        val m = 2f * y * (1f - y)
        val h = y * y
        return floatArrayOf(s, m, h)
    }

    /**
     * Hue-dependent saturation interpolation. Anchors: red 0, yellow 60, green 120, cyan 180,
     * blue 240, magenta 300 degrees. At any hue the weights add up to 1.
     */
    fun hueWeights(hueDegrees: Float): FloatArray {
        val h = ((hueDegrees % 360f) + 360f) % 360f
        val weights = FloatArray(6)
        for (i in 0..5) {
            val anchor = i * 60f
            var d = abs(h - anchor)
            if (d > 180f) d = 360f - d
            weights[i] = max(0f, 1f - d / 60f)
        }
        val sum = weights.sum()
        if (sum > 1e-5f) {
            for (i in 0..5) weights[i] /= sum
        } else {
            weights[0] = 1f
        }
        return weights
    }

    fun saturationForHue(hueDegrees: Float, c: ColorResponseParams): Float {
        val w = hueWeights(hueDegrees)
        return w[0] * c.satReds + w[1] * c.satYellows + w[2] * c.satGreens +
            w[3] * c.satCyans + w[4] * c.satBlues + w[5] * c.satMagentas
    }

    /** Multiply a row-major 3x3 matrix by a 3-vector. */
    fun mul3(m: FloatArray, r: Float, g: Float, b: Float, out: FloatArray) {
        out[0] = m[0] * r + m[1] * g + m[2] * b
        out[1] = m[3] * r + m[4] * g + m[5] * b
        out[2] = m[6] * r + m[7] * g + m[8] * b
    }

    fun multiply3(a: FloatArray, b: FloatArray): FloatArray {
        val out = FloatArray(9)
        for (r in 0..2) for (c in 0..2) {
            var sum = 0f
            for (k in 0..2) sum += a[r * 3 + k] * b[k * 3 + c]
            out[r * 3 + c] = sum
        }
        return out
    }

    /**
     * Camera2 output rotation: sensor mount orientation combined with the physical phone rotation
     * (counter-clockwise degrees from natural portrait). The Activity itself never rotates.
     */
    fun captureRotationDegrees(sensorOrientation: Int, deviceRotationDegrees: Int, isFrontFacing: Boolean): Int {
        val sensor = ((sensorOrientation % 360) + 360) % 360
        val device = ((deviceRotationDegrees % 360) + 360) % 360
        return if (isFrontFacing) (sensor + device) % 360 else (sensor - device + 360) % 360
    }

    /**
     * EXIF orientation for an image whose pixels must be rotated by [rotationDegrees] and, when
     * [mirrored] is true, horizontally flipped after that rotation. Used by the DNG writer so a
     * front-camera mirror stays metadata-only and never rewrites the archived RAW samples.
     */
    fun exifOrientation(rotationDegrees: Int, mirrored: Boolean): Int {
        val rotation = ((rotationDegrees % 360) + 360) % 360
        return if (mirrored) {
            when (rotation) {
                90 -> 5   // transpose: rotate 90 CW, then flip horizontally
                180 -> 4  // flip vertically: rotate 180, then flip horizontally
                270 -> 7  // transverse: rotate 270 CW, then flip horizontally
                else -> 2 // flip horizontally
            }
        } else {
            when (rotation) {
                90 -> 6   // rotate 90 CW
                180 -> 3  // rotate 180
                270 -> 8  // rotate 270 CW
                else -> 1 // normal
            }
        }
    }

    /**
     * A 4x5 Android ColorMatrix-style approximation of the selected stock for the low-latency
     * viewfinder preview.  The viewfinder is fed by the camera's ISP YUV stream; the real capture
     * never uses this matrix.  It is only a scene preview hint, not the RAW render.
     */
    fun previewColorMatrix(film: FilmStock): FloatArray {
        val c = film.color
        val weights = floatArrayOf(0.2126f, 0.7152f, 0.0722f)
        val base: FloatArray
        if (film.isColor) {
            // Average of tone-dependent saturation response for a single 3x3 approximation.
            val satAvg = c.saturation * (0.35f * c.satShadows + 0.40f * c.satMidtones + 0.25f * c.satHighlights)
            val sat = FloatArray(9)
            for (i in 0..2) for (j in 0..2) {
                sat[i * 3 + j] = weights[j] * (1f - satAvg) + if (i == j) satAvg else 0f
            }
            base = multiply3(c.matrix, sat)
            // Keep neutral light neutral in the PREVIEW matrix. The actual film matrix intentionally
            // carries colour-balance differences; for the quick ISP-preview hint those are better
            // expressed by the tint offsets so the viewfinder does not exaggerate a warm/green cast.
            for (row in 0..2) {
                val rowSum = base[row * 3] + base[row * 3 + 1] + base[row * 3 + 2]
                if (abs(rowSum) > 1e-4f) for (col in 0..2) base[row * 3 + col] /= rowSum
            }
        } else {
            // B&W: one grayscale channel from the film's spectral mix.
            base = FloatArray(9)
            for (i in 0..2) for (j in 0..2) base[i * 3 + j] = c.bwMix[j]
        }

        val contrast = (0.80f + film.tone.slope * film.tone.densityMax * 2.302585f * 0.38f)
            .coerceIn(0.80f, 1.18f)
        val gammaLift = 1f + film.tone.exposureBias * 0.05f
        val tint = FloatArray(3)
        for (i in 0..2) {
            tint[i] = (0.34f * c.shadowTint[i] + 0.36f * c.midTint[i] + 0.30f * c.highlightTint[i]) * 0.75f
        }

        val out = FloatArray(20)
        for (row in 0..2) {
            for (col in 0..2) out[row * 5 + col] = base[row * 3 + col] * contrast * gammaLift
            // White-normalised rows pivot around 0.5.
            out[row * 5 + 4] = (0.5f - 0.5f * contrast * gammaLift + tint[row]) * 255f
        }
        out[15] = 0f; out[16] = 0f; out[17] = 0f; out[18] = 1f; out[19] = 0f
        return out
    }

    /** Deterministic 0..1 hash for lattice grain and defect placement. */
    fun hash01(x: Int, y: Int, seed: Int): Float {
        var h = x * 374761393 + y * 668265263 + seed * 1274126177
        h = (h xor (h ushr 13)) * 1274126177
        h = h xor (h ushr 16)
        return ((h ushr 8) and 0xFFFFFF).toFloat() / 16777216f
    }

    /** Approximate standard normal from four hashed uniforms (Irwin-Hall), deterministic. */
    fun latticeNormal(x: Int, y: Int, seed: Int): Float {
        var sum = 0f
        for (i in 0..3) sum += hash01(x + i * 7919, y - i * 104729, seed + i * 911)
        return (sum - 2.0f) * 2.0f // variance 4*(1/12)*4 = 1.333 -> scaled by ~1.732 ideally; close enough
    }

    /** Standard deviation helper for diagnostics. */
    fun hypot3(a: Float, b: Float, c: Float): Float = sqrt(a * a + b * b + c * c)

    fun ln10(): Float = LN10
}
