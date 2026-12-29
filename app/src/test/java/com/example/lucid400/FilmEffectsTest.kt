package com.example.lucid400

import com.example.lucid400.film.FilmEffects
import com.example.lucid400.model.FilmCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sqrt

class FilmEffectsTest {

    @Test
    fun malvarDemosaic_reconstructs_flat_colour_field_for_every_bayer_order() {
        val w = 24
        val h = 20
        val colours = floatArrayOf(0.42f, 0.51f, 0.23f)
        for (cfa in 0..3) {
            val raw = FloatArray(w * h)
            for (y in 0 until h) for (x in 0 until w) {
                val ch = when (cfa) {
                    0 -> when { y % 2 == 0 && x % 2 == 0 -> 0; y % 2 == 1 && x % 2 == 1 -> 3; y % 2 == 0 -> 1; else -> 2 }
                    1 -> when { y % 2 == 0 && x % 2 == 1 -> 0; y % 2 == 1 && x % 2 == 0 -> 3; y % 2 == 0 -> 1; else -> 2 }
                    2 -> when { y % 2 == 1 && x % 2 == 0 -> 0; y % 2 == 0 && x % 2 == 1 -> 3; y % 2 == 0 -> 1; else -> 2 }
                    else -> when { y % 2 == 1 && x % 2 == 1 -> 0; y % 2 == 0 && x % 2 == 0 -> 3; y % 2 == 0 -> 1; else -> 2 }
                }
                raw[y * w + x] = when (ch) {
                    0 -> colours[0]
                    3 -> colours[2]
                    else -> colours[1]
                }
            }
            val out = FilmEffects.malvarDemosaic(raw, w, h, cfa)
            // Clamped boundary handling is only approximate for the 5x5 kernels; check the interior.
            for (y in 3 until h - 3) for (x in 3 until w - 3) {
                val i = y * w + x
                for (ch in 0..2) {
                    assertEquals(
                        "cfa=$cfa pixel=$x,$y channel=$ch",
                        colours[ch],
                        out[i * 3 + ch],
                        1e-4f,
                    )
                }
            }
        }
    }

    @Test
    fun malvarDemosaic_keeps_a_smooth_field_smooth() {
        val w = 32
        val h = 32
        val raw = FloatArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            raw[y * w + x] = 0.15f + 0.25f * (x + y) / (w + h - 2f)
        }
        val out = FilmEffects.malvarDemosaic(raw, w, h, 0)
        // Every reconstructed channel should stay inside the local range with no ringing at interior pixels.
        for (y in 4 until h - 4) for (x in 4 until w - 4) {
            val lo = 0.15f + 0.25f * (x + y - 4) / (w + h - 2f) - 1e-3f
            val hi = 0.15f + 0.25f * (x + y + 4) / (w + h - 2f) + 1e-3f
            for (ch in 0..2) {
                val v = out[(y * w + x) * 3 + ch]
                assertTrue("channel $ch out of range at $x,$y: $v", v in lo..hi)
            }
        }
    }

    @Test
    fun grain_is_signal_dependent_and_spatially_correlated() {
        val film = FilmCatalog.byId("trix400")
        val size = 112
        val mid = FloatArray(size * size * 3) { 0.18f }
        val shadow = FloatArray(size * size * 3) { 0.025f }
        FilmEffects.renderFilm(mid, size, size, film, seed = 12345)
        FilmEffects.renderFilm(shadow, size, size, film, seed = 12345)
        val midStats = lumaStats(mid, size)
        val shadowStats = lumaStats(shadow, size)
        assertTrue("midtones should contain visible grain, std=${midStats.std}", midStats.std > 0.006f)
        assertTrue("midtone grain should be stronger than deep-shadow grain", midStats.std > shadowStats.std * 1.15f)
        assertTrue("grain should be spatially correlated (measured ${midStats.neighbourCorrelation})", midStats.neighbourCorrelation > 0.18f)
    }

    @Test
    fun halation_is_a_warm_edge_reflection_not_a_global_bloom() {
        val w = 160
        val h = 160
        val background = 0.04f
        val base = FloatArray(w * h * 3) { background }
        val lit = base.copyOf()
        for (y in 68..91) for (x in 68..91) {
            val o = (y * w + x) * 3
            lit[o] = 0.95f; lit[o + 1] = 0.95f; lit[o + 2] = 0.95f
        }
        val film = FilmCatalog.byId("cinestill800t")
        FilmEffects.applyHalation(lit, w, h, film.halation, isColor = true)

        // A pixel a few pixels outside the bright square should gain warm extra exposure.
        val near = (80 * w + 62) * 3
        val addR = lit[near] - base[near]
        val addG = lit[near + 1] - base[near + 1]
        val addB = lit[near + 2] - base[near + 2]
        assertTrue("expected red-dominant halation, got R=$addR G=$addG B=$addB", addR > addG + 0.002f && addG > addB)
        assertTrue("halation should be visible near the edge (R+=$addR)", addR > 0.004f)
        assertTrue("red channel must dominate the added exposure", addR > addB * 3f)

        // Energy falls off with distance: a pixel far from the highlight is essentially untouched,
        // unlike a global bloom or a flat screen overlay.
        val far = (80 * w + 25) * 3
        val farR = lit[far] - base[far]
        assertTrue("halation should be local, far R+=$farR vs near R+=$addR", farR < addR * 0.25f)
        assertTrue("far corner must stay untouched", abs(lit[0] - base[0]) < 1e-5f)

        // Black & white stocks get a monochrome-compatible exposure addition (smaller, but real).
        val bwFilm = FilmCatalog.byId("trix400")
        val mono = base.copyOf()
        for (y in 68..91) for (x in 68..91) {
            val o = (y * w + x) * 3
            mono[o] = 0.95f; mono[o + 1] = 0.95f; mono[o + 2] = 0.95f
        }
        FilmEffects.applyHalation(mono, w, h, bwFilm.halation, isColor = false)
        val monoNear = (80 * w + 62) * 3
        assertTrue("B&W halation should still add luminance near an edge", mono[monoNear] > background + 0.002f)
    }

    private data class Stats(val mean: Float, val std: Float, val neighbourCorrelation: Float)

    private fun lumaStats(rgb: FloatArray, size: Int): Stats {
        val values = FloatArray(size * size)
        var mean = 0.0
        for (i in values.indices) {
            val r = rgb[i * 3]; val g = rgb[i * 3 + 1]; val b = rgb[i * 3 + 2]
            values[i] = (0.2126f * r + 0.7152f * g + 0.0722f * b)
            mean += values[i]
        }
        mean /= values.size
        var variance = 0.0
        var covariance = 0.0
        var count = 0
        for (y in 0 until size) for (x in 0 until size) {
            val i = y * size + x
            val d = values[i] - mean
            variance += d * d
            if (x + 1 < size) {
                covariance += d * (values[i + 1] - mean)
                count++
            }
        }
        variance /= values.size
        covariance /= count
        val std = sqrt(variance)
        return Stats(mean.toFloat(), std.toFloat(), (covariance / (variance + 1e-12)).toFloat())
    }
}
