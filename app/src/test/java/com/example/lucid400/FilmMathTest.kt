package com.example.lucid400

import com.example.lucid400.film.FilmMath
import com.example.lucid400.film.DevelopOptions
import com.example.lucid400.camera.FocusMapping
import com.example.lucid400.camera.FlashPolicy
import com.example.lucid400.model.FilmAspect
import com.example.lucid400.model.FilmCatalog
import com.example.lucid400.model.FlashMode
import com.example.lucid400.model.FilmType
import com.example.lucid400.model.SettingsState
import com.example.lucid400.model.WatermarkInk
import com.example.lucid400.model.WatermarkStyle
import com.example.lucid400.ui.components.canisterArtwork
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class FilmCatalogTest {

    @Test
    fun catalog_has_the_nineteen_requested_stocks_in_order() {
        val ids = FilmCatalog.films.map { it.id }
        assertEquals(19, ids.size)
        assertEquals(ids.size, ids.toSet().size)
        assertEquals(
            listOf(
                "portra400", "gold200", "ektar100", "ultramax400", "superiax400",
                "pro400h", "velvia50", "provia100f", "ektachrome100", "trix400",
                "hp5plus400", "acros100ii", "cinestill800t", "delta100", "lomochromepurple",
                "luckyc400", "luckyc200", "luckyshd100", "luckyshd400",
            ),
            ids,
        )
        assertEquals(listOf("Portra 400", "Gold 200", "Ektar 100", "UltraMax 400"), FilmCatalog.films.take(4).map { it.name })
        assertTrue(FilmCatalog.films.any { it.name == "Ektachrome E100" })
        assertTrue(FilmCatalog.films.any { it.label.contains("全能 400") })
        assertTrue(FilmCatalog.films.any { it.label.contains("乐凯 C200") })
    }

    @Test
    fun every_preset_is_complete_versioned_and_physically_plausible() {
        for (film in FilmCatalog.films) {
            assertEquals("1.0.0", film.version)
            assertTrue("${film.id}: toe stops", film.tone.toeStops in 1.5f..4.5f)
            assertTrue("${film.id}: toe floor", film.tone.toeFloor in 0f..0.05f)
            assertTrue("${film.id}: slope", film.tone.slope in 0.1f..0.3f)
            assertTrue("${film.id}: shoulder", film.tone.shoulderStops in 1.5f..4.5f)
            assertTrue("${film.id}: dmax", film.tone.densityMax in 1.4f..2.3f)
            // The linear region must fit between toe and shoulder for a well-formed H&D curve.
            val sToe = 0.5f - film.tone.slope * film.tone.toeStops
            assertTrue("${film.id}: toe invalid $sToe", sToe > film.tone.toeFloor + 0.005f)
            val sShoulder = 0.5f + film.tone.slope * film.tone.shoulderStops
            assertTrue("${film.id}: shoulder invalid $sShoulder", sShoulder < 0.99f)
            assertTrue("${film.id}: scan gamma", film.tone.scanGamma in 0.6f..1.2f)
            assertTrue("${film.id}: black lift", film.tone.blackLift in 0f..0.02f)
            assertTrue("${film.id}: grain intensity", film.grain.intensity in 0.015f..0.09f)
            assertTrue("${film.id}: grain size", film.grain.size in 0.8f..2.5f)
            assertTrue("${film.id}: grain correlation", film.grain.rgbCorrelation in 0f..1f)
            assertTrue("${film.id}: halation radius", film.halation.radius in 0.0015f..0.015f)
            assertTrue("${film.id}: halation threshold", film.halation.threshold in 0.5f..0.95f)
            assertTrue("${film.id}: halation color components", film.halation.color.size == 3)
            assertTrue("${film.id}: matrix values", film.color.matrix.size == 9 && film.color.matrix.all { it.isFinite() })
            assertTrue("${film.id}: toe tint", film.color.shadowTint.size == 3)
            assertTrue("${film.id}: mid tint", film.color.midTint.size == 3)
            assertTrue("${film.id}: highlight tint", film.color.highlightTint.size == 3)
            assertEquals("${film.id}: bw mix size", 3, film.color.bwMix.size)
            assertEquals("${film.id}: bw mix sums to one", 1f, film.color.bwMix.sum(), 0.001f)
            assertTrue("${film.id}: sources", film.sources.isNotEmpty())
            assertTrue("${film.id}: style notes", film.style.length > 15 && film.traits.length > 15)
            assertTrue("${film.id}: color sensitivity note", film.colorSensitivity.length > 10)
            assertTrue("${film.id}: distinct label", film.label.isNotBlank())
        }
    }

    @Test
    fun print_scan_mapping_gives_usable_midtones_deep_but_lifted_shadows_and_soft_highlights() {
        for (film in FilmCatalog.films) {
            val tone = film.tone
            val black = FilmMath.displaySrgb(0.18f / 64f, tone)
            val low = FilmMath.displaySrgb(0.18f / 32f, tone)
            val mid = FilmMath.displaySrgb(0.18f, tone)
            val high2 = FilmMath.displaySrgb(0.18f * 4f, tone)
            val high4 = FilmMath.displaySrgb(0.18f * 16f, tone)
            val extreme = FilmMath.displaySrgb(0.18f * 512f, tone)
            assertTrue("${film.id}: midtone encoded $mid should be in a pleasing range", mid in 0.30f..0.58f)
            assertTrue("${film.id}: shadows should be clearly below mid ($low vs $mid)", low < mid - 0.14f)
            assertTrue("${film.id}: highlights should be clearly above mid ($high2 vs $mid)", high2 > mid + 0.16f && high2 < 0.985f)
            assertTrue("${film.id}: deepest toe lifted but dark ($black)", black < 0.12f && black >= 0f)
            // The shoulder keeps rising into highlight headroom instead of hitting a hard ceiling early.
            assertTrue("${film.id}: highlights not hard clipped ($high2 < $high4 < 1; extreme $extreme)", high4 > high2 && high4 < 1f && extreme <= 1f)
            // Monotonic display response.
            var prev = -1f
            for (stops in -10..10) {
                val v = FilmMath.displaySrgb(0.18f * Math.pow(2.0, stops.toDouble()).toFloat(), tone)
                assertTrue("${film.id}: display not monotonic at $stops stops ($prev -> $v)", v >= prev - 1e-6f)
                prev = v
            }
        }
    }

    @Test
    fun physical_orientation_is_applied_to_capture_rotation_without_rotating_the_ui() {
        // Back sensor mounted at 90°: portrait -> 90°, device turned CCW 90° -> 0° (landscape).
        assertEquals(90, FilmMath.captureRotationDegrees(90, 0, isFrontFacing = false))
        assertEquals(0, FilmMath.captureRotationDegrees(90, 90, isFrontFacing = false))
        assertEquals(270, FilmMath.captureRotationDegrees(90, 180, isFrontFacing = false))
        assertEquals(180, FilmMath.captureRotationDegrees(90, 270, isFrontFacing = false))
        // Front sensors use the additive Camera2 convention.
        assertEquals(0, FilmMath.captureRotationDegrees(270, 90, isFrontFacing = true))
        assertEquals(270, FilmMath.captureRotationDegrees(270, 0, isFrontFacing = true))
    }

    @Test
    fun every_stock_has_its_own_canister_artwork_resource() {
        val resources = FilmCatalog.films.map { film -> canisterArtwork(film.id) }
        assertEquals("each of the 19 stocks needs its own canister image", 19, resources.toSet().size)
    }

    @Test
    fun watermark_colour_offers_white_or_orange_and_reaches_the_develop_options() {
        assertEquals(WatermarkInk.WHITE, SettingsState().watermarkInk)
        assertEquals(listOf("WHITE", "ORANGE"), WatermarkInk.entries.map { it.name })
        assertTrue(WatermarkInk.WHITE.argb != WatermarkInk.ORANGE.argb)
        assertEquals("LUCID 400", SettingsState().signatureName)
        assertEquals("纯日期", WatermarkStyle.DATE_STAMP.label)
        assertEquals("gold200", FilmCatalog.DEFAULT_FILM_ID)
        assertEquals("Gold 200", SettingsState().film.name)
        assertEquals(FilmAspect.RATIO_3_2, SettingsState().aspect)
        assertEquals(WatermarkStyle.DATE_STAMP, SettingsState().watermark)
        assertFalse(SettingsState().saveRawDng)
        assertFalse(SettingsState().proMode)
        assertFalse(SettingsState().cropLensesEnabled)
        assertFalse(SettingsState().tapFocusEnabled)
        assertFalse(SettingsState().mirrorFrontCamera)
        assertEquals(FlashMode.OFF, SettingsState().flashMode)
        assertEquals(FlashMode.AUTO, FlashMode.OFF.next())
        assertEquals(FlashMode.ON, FlashMode.AUTO.next())
        assertEquals(FlashMode.OFF, FlashMode.ON.next())

        val settings = SettingsState(
            watermark = WatermarkStyle.FILM_BORDER,
            watermarkInk = WatermarkInk.ORANGE,
            signatureName = "Watts",
            saveRawDng = false,
        )
        val options = DevelopOptions.from(settings, seed = 7, frameNumber = 42)
        assertEquals(WatermarkStyle.FILM_BORDER, options.watermark)
        assertEquals(WatermarkInk.ORANGE, options.watermarkInk)
        assertEquals("Watts", options.signatureName)
        assertFalse(options.saveRawDng)
    }

    @Test
    fun front_mirror_is_opt_in_and_maps_to_mirrored_exif_orientations() {
        val options = DevelopOptions.from(
            SettingsState(mirrorFrontCamera = true),
            seed = 11,
            isFrontFacing = true,
            mirrorHorizontal = true,
        )
        assertTrue(options.mirrorHorizontal)
        assertTrue(options.isFrontFacing)

        // Unmirrored DNG orientation tags stay as before.
        assertEquals(1, FilmMath.exifOrientation(0, mirrored = false))
        assertEquals(6, FilmMath.exifOrientation(90, mirrored = false))
        assertEquals(3, FilmMath.exifOrientation(180, mirrored = false))
        assertEquals(8, FilmMath.exifOrientation(270, mirrored = false))
        // Horizontal mirror after the capture rotation: 2 / 5 / 4 / 7.
        assertEquals(2, FilmMath.exifOrientation(0, mirrored = true))
        assertEquals(5, FilmMath.exifOrientation(90, mirrored = true))
        assertEquals(4, FilmMath.exifOrientation(180, mirrored = true))
        assertEquals(7, FilmMath.exifOrientation(270, mirrored = true))
        assertEquals(2, FilmMath.exifOrientation(-360, mirrored = true))
    }

    @Test
    fun focus_mapping_undoes_preview_rotation_and_clamps_to_the_active_array() {
        val rotation90 = FocusMapping.previewToSensor(0.2f, 0.3f, 90)
        assertEquals(0.3f, rotation90.x, 0.0001f)
        assertEquals(0.8f, rotation90.y, 0.0001f)
        val rotation270 = FocusMapping.previewToSensor(0.2f, 0.3f, 270)
        assertEquals(0.7f, rotation270.x, 0.0001f)
        assertEquals(0.2f, rotation270.y, 0.0001f)

        val region = FocusMapping.focusRegion(
            nx = 0f, ny = 0f, sensorOrientation = 90,
            activeLeft = 0, activeTop = 0, activeWidth = 4000, activeHeight = 3000,
            fraction = 0.2f,
        )
        assertEquals(600, region[2] - region[0])
        assertEquals(600, region[3] - region[1])
        assertTrue(region[0] >= 0 && region[1] >= 0)
        assertTrue(region[2] <= 4000 && region[3] <= 3000)
    }

    @Test
    fun flash_policy_guards_unsupported_and_fixed_iso_cases_and_precapture_rules() {
        assertEquals(FlashMode.OFF, FlashPolicy.effective(FlashMode.ON, false, true, true, false, false))
        assertEquals(FlashMode.OFF, FlashPolicy.effective(FlashMode.ON, true, true, true, true, false))
        assertEquals(FlashMode.OFF, FlashPolicy.effective(FlashMode.AUTO, true, false, true, false, false))
        assertEquals(FlashMode.OFF, FlashPolicy.effective(FlashMode.ON, true, true, false, false, false))
        assertEquals(FlashMode.OFF, FlashPolicy.effective(FlashMode.ON, true, true, true, false, true))
        assertEquals(FlashMode.AUTO, FlashPolicy.effective(FlashMode.AUTO, true, true, true, false, false))
        assertEquals(FlashMode.ON, FlashPolicy.effective(FlashMode.ON, true, true, true, false, false))

        assertTrue(FlashPolicy.needsPrecapture(FlashMode.ON, flashRequired = false))
        assertTrue(FlashPolicy.needsPrecapture(FlashMode.AUTO, flashRequired = true))
        assertFalse(FlashPolicy.needsPrecapture(FlashMode.AUTO, flashRequired = false))
        assertFalse(FlashPolicy.needsPrecapture(FlashMode.OFF, flashRequired = true))
    }

    @Test
    fun black_and_white_stocks_use_spectral_mix_not_identity_neutral_recipe() {
        val bw = FilmCatalog.films.filter { it.type == FilmType.BLACK_AND_WHITE }
        assertEquals(6, bw.size)
        for (film in bw) {
            assertFalse(film.isColor)
            assertEquals(1f, film.grain.rgbCorrelation, 0.0001f)
            val mix = film.color.bwMix
            // Not equal-channel grayscale: different colours must map to different grays.
            assertTrue(abs(mix[0] - mix[1]) > 0.15f)
            assertTrue(abs(mix[1] - mix[2]) > 0.15f)
        }
    }

    @Test
    fun highest_iso_or_slower_grain_expectations_are_respected() {
        val delta = FilmCatalog.byId("delta100")
        val triX = FilmCatalog.byId("trix400")
        val cineStill = FilmCatalog.byId("cinestill800t")
        assertTrue(triX.grain.intensity > delta.grain.intensity)
        assertTrue(triX.grain.size > delta.grain.size)
        assertTrue(cineStill.grain.intensity > delta.grain.intensity)
        assertTrue(FilmCatalog.byId("cinestill800t").halation.strength > FilmCatalog.byId("ektar100").halation.strength * 4f)
        assertTrue(FilmCatalog.byId("velvia50").color.saturation > FilmCatalog.byId("portra400").color.saturation)
        assertTrue(FilmCatalog.byId("pro400h").tone.slope < FilmCatalog.byId("velvia50").tone.slope)
    }

    @Test
    fun all_thirty_eight_curves_are_monotonic_bounded_and_preserve_highlights() {
        for (film in FilmCatalog.films) {
            var previous = -1f
            var u = -14f
            while (u <= 12f) {
                val s = FilmMath.normalizedDensity(u, film.tone)
                assertTrue("${film.id}: $s at $u out of range", s in 0f..1f)
                assertTrue("${film.id}: not monotonic at $u ($previous -> $s)", s >= previous - 1e-6f)
                previous = s
                u += 0.05f
            }
            val low = FilmMath.developChannel(0.0001f, film.tone)
            val mid = FilmMath.developChannel(0.18f, film.tone)
            val high = FilmMath.developChannel(2.0f, film.tone)
            val brighter = FilmMath.developChannel(16f, film.tone)
            assertTrue("${film.id}: low<mid", low < mid)
            assertTrue("${film.id}: mid<high", mid < high)
            assertTrue("${film.id}: high<max", high < 1f && brighter <= 1f)
            // Shoulder compresses instead of clipping: more exposure still increases the output.
            assertTrue("${film.id}: shoulder still rising", brighter > high)
            assertTrue("${film.id}: shadows not crushed to zero", low > 0.0005f)
        }
    }

}
