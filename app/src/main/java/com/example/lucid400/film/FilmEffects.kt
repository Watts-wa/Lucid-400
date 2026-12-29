package com.example.lucid400.film

import com.example.lucid400.model.ColorResponseParams
import com.example.lucid400.model.FilmStock
import com.example.lucid400.model.GrainParams
import com.example.lucid400.model.HalationParams
import java.util.Random
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Signal-domain film effects. Everything here operates on floats in scene-linear light or on
 * film density; nothing is a final-image overlay except the explicitly optional dust/scratches.
 */
internal object FilmEffects {

    // ---------------------------------------------------------------------------------------------
    // Malvar-He-Cutler demosaic (gradient-corrected linear interpolation, 5x5 kernels)
    // ---------------------------------------------------------------------------------------------

    fun malvarDemosaic(raw: FloatArray, w: Int, h: Int, cfa: Int): FloatArray {
        val out = FloatArray(w * h * 3)
        // Canonical RGGB coordinates are shifted relative to the physical CFA by (dx, dy).
        val dx = if (cfa == 1 || cfa == 3) 1 else 0 // GRBG, BGGR
        val dy = if (cfa == 2 || cfa == 3) 1 else 0 // GBRG, BGGR
        for (r in 0 until h) {
            for (c in 0 until w) {
                val o = (r * w + c) * 3
                val vr = (r - dy) and 1
                val vc = (c - dx) and 1
                when {
                    vr == 0 && vc == 0 -> {
                        out[o] = raw[r * w + c]
                        out[o + 1] = gAtRb(raw, w, h, r, c)
                        out[o + 2] = dAtOpposite(raw, w, h, r, c)
                    }
                    vr == 0 && vc == 1 -> {
                        out[o] = aAtG(raw, w, h, r, c)
                        out[o + 1] = raw[r * w + c]
                        out[o + 2] = atAtG(raw, w, h, r, c)
                    }
                    vr == 1 && vc == 0 -> {
                        out[o] = atAtG(raw, w, h, r, c)
                        out[o + 1] = raw[r * w + c]
                        out[o + 2] = aAtG(raw, w, h, r, c)
                    }
                    else -> {
                        out[o] = dAtOpposite(raw, w, h, r, c)
                        out[o + 1] = gAtRb(raw, w, h, r, c)
                        out[o + 2] = raw[r * w + c]
                    }
                }
            }
        }
        return out
    }

    private fun s(raw: FloatArray, w: Int, h: Int, y: Int, x: Int): Float {
        val yy = if (y < 0) 0 else if (y >= h) h - 1 else y
        val xx = if (x < 0) 0 else if (x >= w) w - 1 else x
        return raw[yy * w + xx]
    }

    private fun gAtRb(raw: FloatArray, w: Int, h: Int, r: Int, c: Int): Float {
        val value = 4f * s(raw, w, h, r, c) +
            2f * (s(raw, w, h, r - 1, c) + s(raw, w, h, r + 1, c) + s(raw, w, h, r, c - 1) + s(raw, w, h, r, c + 1)) -
            (s(raw, w, h, r - 2, c) + s(raw, w, h, r + 2, c) + s(raw, w, h, r, c - 2) + s(raw, w, h, r, c + 2))
        return value / 8f
    }

    private fun dAtOpposite(raw: FloatArray, w: Int, h: Int, r: Int, c: Int): Float {
        val diag = s(raw, w, h, r - 1, c - 1) + s(raw, w, h, r - 1, c + 1) +
            s(raw, w, h, r + 1, c - 1) + s(raw, w, h, r + 1, c + 1)
        val axial2 = s(raw, w, h, r - 2, c) + s(raw, w, h, r + 2, c) +
            s(raw, w, h, r, c - 2) + s(raw, w, h, r, c + 2)
        return (2f * diag + 6f * s(raw, w, h, r, c) - 1.5f * axial2) / 8f
    }

    /** Missing colour at a green site where that colour's known samples are left/right. */
    private fun aAtG(raw: FloatArray, w: Int, h: Int, r: Int, c: Int): Float {
        val diag = s(raw, w, h, r - 1, c - 1) + s(raw, w, h, r - 1, c + 1) +
            s(raw, w, h, r + 1, c - 1) + s(raw, w, h, r + 1, c + 1)
        val vertical2 = s(raw, w, h, r - 2, c) + s(raw, w, h, r + 2, c)
        val horizontal2 = s(raw, w, h, r, c - 2) + s(raw, w, h, r, c + 2)
        val value = 0.5f * vertical2 - diag - horizontal2 +
            4f * (s(raw, w, h, r, c - 1) + s(raw, w, h, r, c + 1)) +
            5f * s(raw, w, h, r, c)
        return value / 8f
    }

    /** Missing colour at a green site where that colour's known samples are above/below. */
    private fun atAtG(raw: FloatArray, w: Int, h: Int, r: Int, c: Int): Float {
        val diag = s(raw, w, h, r - 1, c - 1) + s(raw, w, h, r - 1, c + 1) +
            s(raw, w, h, r + 1, c - 1) + s(raw, w, h, r + 1, c + 1)
        val vertical2 = s(raw, w, h, r - 2, c) + s(raw, w, h, r + 2, c)
        val horizontal2 = s(raw, w, h, r, c - 2) + s(raw, w, h, r, c + 2)
        val value = 0.5f * horizontal2 - diag - vertical2 +
            4f * (s(raw, w, h, r - 1, c) + s(raw, w, h, r + 1, c)) +
            5f * s(raw, w, h, r, c)
        return value / 8f
    }

    // ---------------------------------------------------------------------------------------------
    // Optical effects (scene-linear, before film development)
    // ---------------------------------------------------------------------------------------------

    fun applyChromaticAberration(rgb: FloatArray, w: Int, h: Int, amount: Float) {
        if (amount <= 0.00001f || w < 4 || h < 4) return
        val src = rgb.copyOf()
        val cx = (w - 1) * 0.5f
        val cy = (h - 1) * 0.5f
        val k = amount.coerceIn(-0.01f, 0.01f)
        val rScale = 1f + k
        val bScale = 1f - k
        for (y in 0 until h) {
            for (x in 0 until w) {
                val dx = x - cx
                val dy = y - cy
                val o = (y * w + x) * 3
                rgb[o] = bilinearChannel(src, w, h, cx + dx * rScale, cy + dy * rScale, 0)
                rgb[o + 2] = bilinearChannel(src, w, h, cx + dx * bScale, cy + dy * bScale, 2)
            }
        }
    }

    fun applyVignette(rgb: FloatArray, w: Int, h: Int, strength: Float, falloff: Float) {
        if (strength <= 0.0001f || w < 2 || h < 2) return
        val cx = (w - 1) * 0.5f
        val cy = (h - 1) * 0.5f
        val invSqrt2 = 0.70710678f
        for (y in 0 until h) {
            val ny = (y - cy) / cy
            for (x in 0 until w) {
                val nx = (x - cx) / cx
                val rr = sqrt(nx * nx + ny * ny) * invSqrt2
                if (rr <= 0.18f) continue
                val gain = 1f - strength * rr.pow(falloff)
                val o = (y * w + x) * 3
                rgb[o] *= gain
                rgb[o + 1] *= gain
                rgb[o + 2] *= gain
            }
        }
    }

    /**
     * Field softness: blur a quarter-resolution copy and blend it in only toward the corners.
     * This keeps the central image crisp while letting edges fall off like a simple vintage lens.
     */
    fun applyEdgeSoftening(rgb: FloatArray, w: Int, h: Int, strength: Float, start: Float) {
        if (strength <= 0.001f || w < 32 || h < 32) return
        val step = 4
        val lw = (w + step - 1) / step
        val lh = (h + step - 1) / step
        val low = FloatArray(lw * lh * 3)
        for (ly in 0 until lh) {
            val y0 = ly * step
            val y1 = min(h, y0 + step)
            for (lx in 0 until lw) {
                val x0 = lx * step
                val x1 = min(w, x0 + step)
                var sr = 0f; var sg = 0f; var sb = 0f; var count = 0
                for (yy in y0 until y1) {
                    var idx = (yy * w + x0) * 3
                    for (xx in x0 until x1) {
                        sr += rgb[idx]; sg += rgb[idx + 1]; sb += rgb[idx + 2]
                        idx += 3; count++
                    }
                }
                val inv = 1f / max(1, count)
                val o = (ly * lw + lx) * 3
                low[o] = sr * inv; low[o + 1] = sg * inv; low[o + 2] = sb * inv
            }
        }
        val radius = max(1, (min(w, h) / 1800f).roundToInt())
        for (pass in 0 until 2) for (ch in 0..2) boxBlurChannel(low, lw, lh, 3, ch, radius)
        val cx = (w - 1) * 0.5f
        val cy = (h - 1) * 0.5f
        val invSqrt2 = 0.70710678f
        val tmp = FloatArray(3)
        for (y in 0 until h) {
            val ny = (y - cy) / cy
            val ly = (y + 0.5f) * lh / h - 0.5f
            for (x in 0 until w) {
                val nx = (x - cx) / cx
                val rr = sqrt(nx * nx + ny * ny) * invSqrt2
                val wt = FilmMath.smoothstep(start.coerceIn(0.1f, 0.95f), 1f, rr) * strength
                if (wt <= 0.0005f) continue
                val lx = (x + 0.5f) * lw / w - 0.5f
                bilinear3(low, lw, lh, lx, ly, tmp)
                val o = (y * w + x) * 3
                rgb[o] = rgb[o] * (1f - wt) + tmp[0] * wt
                rgb[o + 1] = rgb[o + 1] * (1f - wt) + tmp[1] * wt
                rgb[o + 2] = rgb[o + 2] * (1f - wt) + tmp[2] * wt
            }
        }
    }

    /**
     * Halation: light that passed through the emulsion reflects from the film base/pressure plate
     * and re-exposes the red-sensitive layer. We only take edge-gated highlight light from the
     * scene, scatter it through a broad blur at quarter resolution, then add it as WARM EXTRA
     * EXPOSURE before the characteristic curve. It is therefore not a bloom/screen overlay.
     */
    fun applyHalation(rgb: FloatArray, w: Int, h: Int, p: HalationParams, isColor: Boolean) {
        if (p.strength <= 0.001f || w < 16 || h < 16) return
        val step = 4
        val lw = (w + step - 1) / step
        val lh = (h + step - 1) / step
        val luma = FloatArray(lw * lh)
        val mask = FloatArray(lw * lh)
        val threshold = p.threshold.coerceIn(0.2f, 1.5f)
        for (ly in 0 until lh) {
            val y0 = ly * step
            val y1 = min(h, y0 + step)
            for (lx in 0 until lw) {
                val x0 = lx * step
                val x1 = min(w, x0 + step)
                var sumY = 0f; var sumMax = 0f; var count = 0
                for (yy in y0 until y1) {
                    var idx = (yy * w + x0) * 3
                    for (xx in x0 until x1) {
                        val r = rgb[idx]; val g = rgb[idx + 1]; val b = rgb[idx + 2]
                        sumY += 0.2126f * r + 0.7152f * g + 0.0722f * b
                        sumMax += max(r, max(g, b))
                        idx += 3; count++
                    }
                }
                val inv = 1f / max(1, count)
                val li = ly * lw + lx
                luma[li] = sumY * inv
                val maxAvg = sumMax * inv
                // Broad, soft highlight selection: anything above threshold contributes, with a
                // 0.45-stop transition. Scatter is later gated by local edge strength.
                mask[li] = FilmMath.smoothstep(threshold, threshold + 0.45f, maxAvg)
            }
        }
        val edgeBias = p.edgeBias.coerceIn(0f, 1f)
        val source = FloatArray(lw * lh)
        for (ly in 0 until lh) {
            for (lx in 0 until lw) {
                val i = ly * lw + lx
                if (mask[i] <= 0f) continue
                val xm = lx - 1; val xp = lx + 1; val ym = ly - 1; val yp = ly + 1
                val x0 = if (xm < 0) 0 else xm; val x1 = if (xp >= lw) lw - 1 else xp
                val y0 = if (ym < 0) 0 else ym; val y1 = if (yp >= lh) lh - 1 else yp
                val gx = (luma[ly * lw + x1] - luma[ly * lw + x0]) * 0.5f
                val gy = (luma[y1 * lw + lx] - luma[y0 * lw + lx]) * 0.5f
                val grad = sqrt(gx * gx + gy * gy)
                val edge = FilmMath.smoothstep(0.025f, 0.24f, grad)
                source[i] = mask[i] * ((1f - edgeBias) + edgeBias * edge)
            }
        }
        val radius = max(1, (p.radius * min(w, h) / step).roundToInt())
        repeat(3) { boxBlurSingle(source, lw, lh, radius) }

        val gain = p.strength * if (isColor) 0.60f else 0.85f
        val c0 = p.color.getOrElse(0) { 1f }
        val c1 = p.color.getOrElse(1) { 0.4f }
        val c2 = p.color.getOrElse(2) { 0.15f }
        for (y in 0 until h) {
            val ly = (y + 0.5f) * lh / h - 0.5f
            for (x in 0 until w) {
                val lx = (x + 0.5f) * lw / w - 0.5f
                val glow = bilinearSingle(source, lw, lh, lx, ly)
                if (glow <= 0.0005f) continue
                val add = glow * gain
                val o = (y * w + x) * 3
                rgb[o] += c0 * add
                rgb[o + 1] += c1 * add
                rgb[o + 2] += c2 * add
            }
        }
    }

    fun applyGain(rgb: FloatArray, gain: Float) {
        if (gain == 1f) return
        for (i in rgb.indices) rgb[i] *= gain
    }

    // ---------------------------------------------------------------------------------------------
    // Film characteristic curve + density-domain grain + display/scan colour response
    // ---------------------------------------------------------------------------------------------

    private class DensityLut(tone: com.example.lucid400.model.ToneParams) {
        val minU = -14f
        val maxU = 12f
        val n = 4096
        val values = FloatArray(n + 1) { i -> FilmMath.normalizedDensity(minU + (maxU - minU) * i / n, tone) }

        fun s(exposure: Float, bias: Float): Float {
            val u = log2(max(exposure, 1e-8f) / FilmMath.MID_GREY) + bias
            if (u <= minU) return values[0]
            if (u >= maxU) return values[n]
            val t = (u - minU) / (maxU - minU) * n
            val i = min(n - 1, t.toInt())
            val f = t - i
            return values[i] + (values[i + 1] - values[i]) * f
        }
    }

    /** Lookup table for the scan/print/display mapping: normalised scan -> sRGB encoded value. */
    private class ScanDisplayLut(tone: com.example.lucid400.model.ToneParams) {
        private val size = 4096
        private val gamma = tone.scanGamma.coerceIn(0.4f, 2f)
        private val lift = tone.blackLift.coerceIn(0f, 0.08f)
        private val table = FloatArray(size + 1) { i ->
            val p = i.toFloat() / size
            val lifted = if (p <= 0f) 0f else p.pow(gamma)
            FilmMath.srgbEncode(lift + (1f - lift) * lifted)
        }

        operator fun invoke(scan: Float): Float {
            val p = scan.coerceIn(0f, 1f) * size
            val i = p.toInt().coerceAtMost(size - 1)
            val f = p - i
            return table[i] + (table[i + 1] - table[i]) * f
        }
    }

    /**
     * Signal-dependent grain in optical density.
     *
     * - Grain cell spacing and contrast depend on stock/ISO; intensity follows a toe/mid/shoulder
     *   weight curve and each channel's local developed density.
     * - A tileable multi-octave value-noise lattice is bilinearly interpolated so grains have
     *   spatial extent and clump instead of being i.i.d. per-pixel Gaussian noise.
     * - Colour stock noise is a mixture of one common silver/dye-cloud field and layer-specific
     *   fields, controlled by rgbCorrelation. B&W uses the common field only.
     * - Noise is added to density D before the scan transform out = 10^(-D).
     */
    fun renderFilm(rgb: FloatArray, w: Int, h: Int, film: FilmStock, seed: Int) {
        val tone = film.tone
        val lut = DensityLut(tone)
        val bias = tone.exposureBias
        val dMax = tone.densityMax
        val grain = film.grain
        val longEdge = max(w, h).toFloat()
        val spacing = max(0.65f, grain.size * max(0.72f, longEdge / 4000f))
        val commonTile = NoiseTile(seed xor 0x1A2B3C)
        val individualTiles = Array(3) { ch -> NoiseTile(seed + 101 + ch * 7919) }
        val clump = grain.clump.coerceIn(0f, 1f)
        val wCoarse = 0.45f
        val wClump = 0.15f + 0.45f * clump
        val commonNorm = sqrt(1f + wCoarse * wCoarse + wClump * wClump)
        val rho = grain.rgbCorrelation.coerceIn(0f, 1f)
        val indiv = sqrt(max(0f, 1f - rho * rho))
        val intensity = grain.intensity
        // Remove the Dmin/base-fog floor after density-to-transmission inversion. This is the
        // scanner/print stage; grain still lives in density before this transform.
        val floorDensity = dMax * (1f - lut.values[0])
        val floorRaw = 10f.pow(-floorDensity)
        val scanSpan = max(1e-5f, 1f - floorRaw)
        val invScanSpan = 1f / scanSpan

        if (!film.isColor) {
            val bw = film.color.bwMix
            val b0 = bw.getOrElse(0) { 0.3f }
            val b1 = bw.getOrElse(1) { 0.58f }
            val b2 = bw.getOrElse(2) { 0.12f }
            for (y in 0 until h) {
                for (x in 0 until w) {
                    val o = (y * w + x) * 3
                    val r = rgb[o]; val g = rgb[o + 1]; val b = rgb[o + 2]
                    val exposure = max(0f, b0 * r + b1 * g + b2 * b)
                    val s = lut.s(exposure, bias)
                    val weight = grainWeight(s, grain)
                    val common = commonNoise(commonTile, x, y, spacing, wCoarse, wClump) / commonNorm
                    val d = dMax * (1f - s) + intensity * weight * common
                    val out = ((10f.pow(-d) - floorRaw) * invScanSpan).coerceIn(0f, 1f)
                    rgb[o] = out; rgb[o + 1] = out; rgb[o + 2] = out
                }
            }
            return
        }

        val m = film.color.matrix
        val m0 = m[0]; val m1 = m[1]; val m2 = m[2]
        val m3 = m[3]; val m4 = m[4]; val m5 = m[5]
        val m6 = m[6]; val m7 = m[7]; val m8 = m[8]
        val xOffsets = floatArrayOf(13.1f, 37.7f, 71.3f)
        val yOffsets = floatArrayOf(7.3f, 53.9f, 19.1f)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val o = (y * w + x) * 3
                val r0 = rgb[o]; val g0 = rgb[o + 1]; val b0 = rgb[o + 2]
                val er = max(0f, m0 * r0 + m1 * g0 + m2 * b0)
                val eg = max(0f, m3 * r0 + m4 * g0 + m5 * b0)
                val eb = max(0f, m6 * r0 + m7 * g0 + m8 * b0)
                val sr = lut.s(er, bias)
                val sg = lut.s(eg, bias)
                val sb = lut.s(eb, bias)
                val common = commonNoise(commonTile, x, y, spacing, wCoarse, wClump) / commonNorm
                val nR = rho * common + indiv * individualTiles[0].sample(x + xOffsets[0], y + yOffsets[0], spacing * 1.11f)
                val nG = rho * common + indiv * individualTiles[1].sample(x + xOffsets[1], y + yOffsets[1], spacing * 1.11f)
                val nB = rho * common + indiv * individualTiles[2].sample(x + xOffsets[2], y + yOffsets[2], spacing * 1.11f)
                val dr = dMax * (1f - sr) + intensity * grainWeight(sr, grain) * nR
                val dg = dMax * (1f - sg) + intensity * grainWeight(sg, grain) * nG
                val db = dMax * (1f - sb) + intensity * grainWeight(sb, grain) * nB
                rgb[o] = ((10f.pow(-dr) - floorRaw) * invScanSpan).coerceIn(0f, 1f)
                rgb[o + 1] = ((10f.pow(-dg) - floorRaw) * invScanSpan).coerceIn(0f, 1f)
                rgb[o + 2] = ((10f.pow(-db) - floorRaw) * invScanSpan).coerceIn(0f, 1f)
            }
        }
    }

    private fun commonNoise(
        tile: NoiseTile, x: Int, y: Int, spacing: Float, wCoarse: Float, wClump: Float,
    ): Float {
        val base = tile.sample(x + 13.1f, y + 7.3f, spacing)
        val coarse = tile.sample(x + 131.7f, y + 71.9f, spacing * 2.7f)
        val clumpLayer = tile.sample(x + 517.3f, y + 239.1f, spacing * 7.5f)
        return base + wCoarse * coarse + wClump * clumpLayer
    }

    private fun grainWeight(s: Float, g: GrainParams): Float {
        val shadow = (1f - s) * (1f - s)
        val mid = 2f * s * (1f - s)
        val high = s * s
        return g.shadowWeight * shadow + g.midWeight * mid + g.highlightWeight * high
    }

    /** Scan/print/display mapping in-place: normalised scan signal -> print contrast -> sRGB. */
    fun gradeFilm(rgb: FloatArray, w: Int, h: Int, film: FilmStock) {
        val c = film.color
        val scan = ScanDisplayLut(film.tone)
        if (!film.isColor) {
            val st = c.shadowTint; val mt = c.midTint; val ht = c.highlightTint
            for (i in rgb.indices step 3) {
                val g = scan(rgb[i])
                val sh = (1f - g) * (1f - g)
                val mi = 2f * g * (1f - g)
                val hi = g * g
                rgb[i] = (g + sh * st[0] + mi * mt[0] + hi * ht[0]).coerceIn(0f, 1f)
                rgb[i + 1] = (g + sh * st[1] + mi * mt[1] + hi * ht[1]).coerceIn(0f, 1f)
                rgb[i + 2] = (g + sh * st[2] + mi * mt[2] + hi * ht[2]).coerceIn(0f, 1f)
            }
            return
        }
        val st = c.shadowTint; val mt = c.midTint; val ht = c.highlightTint
        for (i in rgb.indices step 3) {
            var rr = scan(rgb[i])
            var gg = scan(rgb[i + 1])
            var bb = scan(rgb[i + 2])
            val yEnc = 0.2126f * rr + 0.7152f * gg + 0.0722f * bb
            val sh = (1f - yEnc) * (1f - yEnc)
            val mi = 2f * yEnc * (1f - yEnc)
            val hi = yEnc * yEnc
            val toneSat = sh * c.satShadows + mi * c.satMidtones + hi * c.satHighlights

            // RGB -> HSV for hue-selective saturation response.
            val mx = max(rr, max(gg, bb))
            val mn = min(rr, min(gg, bb))
            val delta = mx - mn
            var hue = 0f
            if (delta > 1e-6f) {
                hue = when (mx) {
                    rr -> 60f * (((gg - bb) / delta) % 6f)
                    gg -> 60f * (((bb - rr) / delta) + 2f)
                    else -> 60f * (((rr - gg) / delta) + 4f)
                }
                if (hue < 0f) hue += 360f
            }
            var hueFactor = 0f
            for (k in 0..5) {
                var d = abs(hue - k * 60f)
                if (d > 180f) d = 360f - d
                val wk = max(0f, 1f - d / 60f)
                hueFactor += wk * when (k) {
                    0 -> c.satReds
                    1 -> c.satYellows
                    2 -> c.satGreens
                    3 -> c.satCyans
                    4 -> c.satBlues
                    else -> c.satMagentas
                }
            }
            val sat = if (mx > 1e-6f) delta / mx else 0f
            val newSat = (sat * c.saturation * toneSat * hueFactor).coerceIn(0f, 1f)
            if (mx > 1e-6f) {
                val chr = mx * newSat
                val hp = hue / 60f
                val xComp = chr * (1f - abs(hp % 2f - 1f))
                val m0 = mx - chr
                when (hp.toInt()) {
                    0 -> { rr = chr + m0; gg = xComp + m0; bb = m0 }
                    1 -> { rr = xComp + m0; gg = chr + m0; bb = m0 }
                    2 -> { rr = m0; gg = chr + m0; bb = xComp + m0 }
                    3 -> { rr = m0; gg = xComp + m0; bb = chr + m0 }
                    4 -> { rr = xComp + m0; gg = m0; bb = chr + m0 }
                    else -> { rr = chr + m0; gg = m0; bb = xComp + m0 }
                }
            } else {
                rr = mx; gg = mx; bb = mx
            }
            rr += sh * st[0] + mi * mt[0] + hi * ht[0]
            gg += sh * st[1] + mi * mt[1] + hi * ht[1]
            bb += sh * st[2] + mi * mt[2] + hi * ht[2]
            rgb[i] = rr.coerceIn(0f, 1f)
            rgb[i + 1] = gg.coerceIn(0f, 1f)
            rgb[i + 2] = bb.coerceIn(0f, 1f)
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Optional physical / mechanical defects (operate on encoded RGB before crop & jitter)
    // ---------------------------------------------------------------------------------------------

    fun applyDustAndScratches(
        rgb: FloatArray, w: Int, h: Int, film: FilmStock, dustEnabled: Boolean, scratchesEnabled: Boolean, seed: Int,
    ) {
        val minDim = min(w, h).toFloat()
        if (dustEnabled && film.defects.dust > 0f) {
            val rng = Random((seed xor 0x51F15E).toLong())
            val count = (1f + film.defects.dust * 10f).roundToInt().coerceIn(1, 8)
            repeat(count) {
                val cx = rng.nextFloat() * w
                val cy = rng.nextFloat() * h
                val baseR = minDim * (0.0007f + 0.0018f * rng.nextFloat()) * (0.65f + film.defects.dust * 1.3f)
                val elongation = 0.55f + 0.9f * rng.nextFloat()
                val angle = rng.nextFloat() * Math.PI.toFloat()
                val light = rng.nextFloat() < 0.78f
                val opacity = (0.16f + 0.34f * rng.nextFloat()) * (0.6f + film.defects.dust * 0.7f)
                val tr = if (light) 0.91f else 0.045f
                val tg = if (light) 0.88f else 0.045f
                val tb = if (light) 0.81f else 0.045f
                val cosA = kotlin.math.cos(angle); val sinA = kotlin.math.sin(angle)
                val bound = (baseR * max(1f, elongation)).toInt() + 2
                val x0 = max(0, cx.toInt() - bound); val x1 = min(w - 1, cx.toInt() + bound)
                val y0 = max(0, cy.toInt() - bound); val y1 = min(h - 1, cy.toInt() + bound)
                for (yy in y0..y1) {
                    val dy = yy - cy
                    for (xx in x0..x1) {
                        val dx = xx - cx
                        val u = (dx * cosA + dy * sinA) / max(0.5f, baseR)
                        val v = (-dx * sinA + dy * cosA) / max(0.5f, baseR * elongation)
                        val dist2 = u * u + v * v
                        if (dist2 >= 1f) continue
                        val fall = (1f - dist2) * (1f - dist2) * opacity
                        val o = (yy * w + xx) * 3
                        rgb[o] += (tr - rgb[o]) * fall
                        rgb[o + 1] += (tg - rgb[o + 1]) * fall
                        rgb[o + 2] += (tb - rgb[o + 2]) * fall
                    }
                }
            }
        }
        if (scratchesEnabled && film.defects.scratches > 0f) {
            val rng = Random((seed xor 0x5C4A7C).toLong())
            val count = (1f + film.defects.scratches * 3f).toInt().coerceIn(1, 2)
            repeat(count) {
                val x0 = (0.10f + 0.80f * rng.nextFloat()) * w
                val yStart = (rng.nextFloat() * 0.30f * h).toInt()
                val yEnd = (h * (0.62f + 0.38f * rng.nextFloat())).toInt().coerceAtMost(h - 1)
                val amp = (0.002f + 0.005f * rng.nextFloat()) * w
                val freq = 1.2f + 3.0f * rng.nextFloat()
                val phase = rng.nextFloat() * 6.2831855f
                val width = max(0.65f, minDim * 0.00055f) * (0.75f + film.defects.scratches * 0.9f)
                val opacity = (0.13f + 0.24f * rng.nextFloat()) * (0.55f + film.defects.scratches * 0.75f)
                val light = rng.nextFloat() < 0.82f
                val tr = if (light) 0.90f else 0.06f
                val tg = if (light) 0.87f else 0.06f
                val tb = if (light) 0.80f else 0.06f
                val span = max(1, yEnd - yStart)
                for (yy in yStart..yEnd) {
                    val t = (yy - yStart).toFloat() / span
                    val env = sinApprox(3.1415927f * t).coerceIn(0f, 1f)
                    if (env <= 0.02f) continue
                    val cx = x0 + amp * kotlin.math.sin(freq * 2f * 3.1415927f * (yy.toFloat() / h) + phase) + amp * 0.4f * (t - 0.5f)
                    val xa = max(0, floor(cx - width * 2.6f).toInt())
                    val xb = min(w - 1, (cx + width * 2.6f).toInt() + 1)
                    for (xx in xa..xb) {
                        val dx = (xx - cx) / width
                        val fall = kotlin.math.exp(-dx * dx) * opacity * env
                        if (fall <= 0.0015f) continue
                        val o = (yy * w + xx) * 3
                        rgb[o] += (tr - rgb[o]) * fall
                        rgb[o + 1] += (tg - rgb[o + 1]) * fall
                        rgb[o + 2] += (tb - rgb[o + 2]) * fall
                    }
                }
            }
        }
    }

    private fun sinApprox(x: Float): Float {
        // Exact sin is fine here: this runs per scan row, not per pixel.
        return kotlin.math.sin(x)
    }

    // ---------------------------------------------------------------------------------------------
    // Small signal helpers
    // ---------------------------------------------------------------------------------------------

    private fun bilinearChannel(src: FloatArray, w: Int, h: Int, x: Float, y: Float, channel: Int): Float {
        val cx = x.coerceIn(0f, (w - 1).toFloat())
        val cy = y.coerceIn(0f, (h - 1).toFloat())
        val x0 = cx.toInt()
        val y0 = cy.toInt()
        val x1 = if (x0 + 1 < w) x0 + 1 else x0
        val y1 = if (y0 + 1 < h) y0 + 1 else y0
        val tx = cx - x0
        val ty = cy - y0
        val i00 = (y0 * w + x0) * 3 + channel
        val i10 = (y0 * w + x1) * 3 + channel
        val i01 = (y1 * w + x0) * 3 + channel
        val i11 = (y1 * w + x1) * 3 + channel
        val a = src[i00] + (src[i10] - src[i00]) * tx
        val b = src[i01] + (src[i11] - src[i01]) * tx
        return a + (b - a) * ty
    }

    private fun bilinear3(src: FloatArray, w: Int, h: Int, x: Float, y: Float, out: FloatArray) {
        val cx = x.coerceIn(0f, (w - 1).toFloat())
        val cy = y.coerceIn(0f, (h - 1).toFloat())
        val x0 = cx.toInt()
        val y0 = cy.toInt()
        val x1 = if (x0 + 1 < w) x0 + 1 else x0
        val y1 = if (y0 + 1 < h) y0 + 1 else y0
        val tx = cx - x0
        val ty = cy - y0
        val o00 = (y0 * w + x0) * 3
        val o10 = (y0 * w + x1) * 3
        val o01 = (y1 * w + x0) * 3
        val o11 = (y1 * w + x1) * 3
        for (c in 0..2) {
            val a = src[o00 + c] + (src[o10 + c] - src[o00 + c]) * tx
            val b = src[o01 + c] + (src[o11 + c] - src[o01 + c]) * tx
            out[c] = a + (b - a) * ty
        }
    }

    private fun bilinearSingle(src: FloatArray, w: Int, h: Int, x: Float, y: Float): Float {
        val cx = x.coerceIn(0f, (w - 1).toFloat())
        val cy = y.coerceIn(0f, (h - 1).toFloat())
        val x0 = cx.toInt()
        val y0 = cy.toInt()
        val x1 = if (x0 + 1 < w) x0 + 1 else x0
        val y1 = if (y0 + 1 < h) y0 + 1 else y0
        val tx = cx - x0
        val ty = cy - y0
        val a = src[y0 * w + x0] + (src[y0 * w + x1] - src[y0 * w + x0]) * tx
        val b = src[y1 * w + x0] + (src[y1 * w + x1] - src[y1 * w + x0]) * tx
        return a + (b - a) * ty
    }

    private fun boxBlurChannel(data: FloatArray, w: Int, h: Int, channels: Int, channel: Int, radius: Int) {
        if (radius <= 0) return
        val tmp = FloatArray(w * h)
        val win = 2 * radius + 1
        val inv = 1f / win
        for (y in 0 until h) {
            var sum = 0f
            val rowBase = y * w
            for (k in -radius..radius) {
                val xx = if (k < 0) 0 else if (k >= w) w - 1 else k
                sum += data[(rowBase + xx) * channels + channel]
            }
            for (x in 0 until w) {
                tmp[rowBase + x] = sum * inv
                val outX = if (x - radius < 0) 0 else x - radius
                val inX0 = x + radius + 1
                val inX = if (inX0 >= w) w - 1 else inX0
                sum += data[(rowBase + inX) * channels + channel] - data[(rowBase + outX) * channels + channel]
            }
        }
        for (x in 0 until w) {
            var sum = 0f
            for (k in -radius..radius) {
                val yy = if (k < 0) 0 else if (k >= h) h - 1 else k
                sum += tmp[yy * w + x]
            }
            for (y in 0 until h) {
                data[(y * w + x) * channels + channel] = sum * inv
                val outY = if (y - radius < 0) 0 else y - radius
                val inY0 = y + radius + 1
                val inY = if (inY0 >= h) h - 1 else inY0
                sum += tmp[inY * w + x] - tmp[outY * w + x]
            }
        }
    }

    private fun boxBlurSingle(data: FloatArray, w: Int, h: Int, radius: Int) {
        boxBlurChannel(data, w, h, 1, 0, radius)
    }

    /** 512x512 tileable lattice of approximately unit-variance values, bilinearly interpolated. */
    private class NoiseTile(seed: Int) {
        private val size = 512
        private val mask = size - 1
        private val values = FloatArray(size * size) { idx ->
            val x = idx and mask
            val y = idx ushr 9
            val u1 = FilmMath.hash01(x, y, seed)
            val u2 = FilmMath.hash01(x + 1973, y + 9277, seed + 4127)
            (u1 + u2 - 1f) * 2.4494898f // triangular distribution, mean 0, std 1, bounded
        }

        fun sample(x: Float, y: Float, spacing: Float): Float {
            val safeSpacing = max(0.05f, spacing)
            val gx = x / safeSpacing
            val gy = y / safeSpacing
            val ix = floor(gx).toInt()
            val iy = floor(gy).toInt()
            val tx = gx - ix
            val ty = gy - iy
            val x0 = ix and mask; val x1 = (ix + 1) and mask
            val y0 = (iy and mask) * size; val y1 = ((iy + 1) and mask) * size
            val a = values[y0 + x0] + (values[y0 + x1] - values[y0 + x0]) * tx
            val b = values[y1 + x0] + (values[y1 + x1] - values[y1 + x0]) * tx
            // Bilinear interpolation of unit-variance lattice values has expected variance ~4/9.
            return (a + (b - a) * ty) * 1.5f
        }
    }
}
