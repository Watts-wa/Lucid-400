package com.example.lucid400

import com.example.lucid400.camera.CameraPipeline
import com.example.lucid400.camera.CropLensCatalog
import com.example.lucid400.camera.DeviceCapabilities
import com.example.lucid400.camera.LensOption
import com.example.lucid400.camera.ProExposurePolicy
import com.example.lucid400.camera.ProExposureState
import com.example.lucid400.camera.RawFormat
import com.example.lucid400.film.DigitalCrop
import com.example.lucid400.model.SettingsState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ExposureAndCropTest {

    private fun caps(
        isoMin: Int = 100,
        isoMax: Int = 3200,
        exposureMinNs: Long = 100_000L,
        exposureMaxNs: Long = 1_000_000_000L,
        aeMinSteps: Int = -9,
        aeMaxSteps: Int = 9,
        aeStep: Float = 1f / 3f,
        manual: Boolean = true,
        flash: Boolean = true,
    ): DeviceCapabilities = DeviceCapabilities(
        manufacturer = "Test",
        model = "Camera",
        cameraId = "0",
        pipeline = CameraPipeline.RAW_DNG,
        lensLabel = "后置 · 6.0 mm · f/1.8",
        focalLengthMm = 6f,
        equivalentFocalLengthMm = 24f,
        aperture = 1.8f,
        rawSupported = true,
        rawFormat = RawFormat.RAW10,
        rawWidth = 4000,
        rawHeight = 3000,
        jpegWidth = 4000,
        jpegHeight = 3000,
        previewWidth = 1280,
        previewHeight = 960,
        sensorOrientation = 90,
        cfaArrangement = 0,
        sensorBits = 10,
        hardwareLevel = "FULL",
        isoRange = "$isoMin–$isoMax",
        isoMin = isoMin,
        isoMax = isoMax,
        exposureTimeMinNs = exposureMinNs,
        exposureTimeMaxNs = exposureMaxNs,
        aeCompensationMinSteps = aeMinSteps,
        aeCompensationMaxSteps = aeMaxSteps,
        aeCompensationStep = aeStep,
        manualSensorSupported = manual,
        flashAvailable = flash,
        afRegionsSupported = true,
        rawFormatsAvailable = listOf("RAW10"),
        rawCapabilityFlag = true,
        dngCreatorAvailable = true,
        detectedAt = 0L,
    )

    private fun lens(
        id: String,
        name: String,
        equivalent: Float,
        front: Boolean = false,
        capabilities: DeviceCapabilities? = caps(),
    ) = LensOption(
        cameraId = id,
        displayName = name,
        lensLabel = "后置 · ${equivalent}mm",
        focalLengthMm = equivalent / 3.9f,
        equivalentFocalLengthMm = equivalent,
        aperture = 1.8f,
        rawSupported = true,
        rawLabel = "RAW10 4000×3000",
        isoRange = "100–3200",
        manualSensorSupported = true,
        isFrontFacing = front,
        eligible = true,
        unsupportedReason = null,
        capabilities = capabilities,
    )

    @Test
    fun pro_ranges_are_derived_from_the_camera_and_clamped_at_the_ends() {
        val c = caps(
            isoMin = 100, isoMax = 3200,
            exposureMinNs = 1_000_000L, exposureMaxNs = 1_000_000_000L,
            aeMinSteps = -12, aeMaxSteps = 12, aeStep = 0.5f,
            manual = true,
        )
        val isos = ProExposurePolicy.isoValues(c)
        assertEquals(100, isos.first())
        assertEquals(3200, isos.last())
        assertTrue(isos.contains(125))
        assertTrue(isos.contains(1600))
        assertFalse(isos.contains(6400))
        assertTrue(ProExposurePolicy.isoValues(c).all { it in 100..3200 })

        val shutters = ProExposurePolicy.shutterValuesNs(c)
        assertEquals(1_000_000L, shutters.first())
        assertEquals(1_000_000_000L, shutters.last())
        assertTrue(shutters.contains(100_000_000L))
        assertTrue(shutters.all { it in 1_000_000L..1_000_000_000L })

        val evs = ProExposurePolicy.hardwareEvValues(c)
        assertEquals(-6f, evs.first(), 0.001f)
        assertEquals(6f, evs.last(), 0.001f)
        assertTrue(evs.any { abs(it) < 0.001f })
        assertEquals(6f, ProExposurePolicy.quantizeEv(99f, c), 0.001f)
        assertEquals(-6f, ProExposurePolicy.quantizeEv(-99f, c), 0.001f)
        assertEquals(12, ProExposurePolicy.aeCompensationStepsFor(6f, c))
        assertEquals(-12, ProExposurePolicy.aeCompensationStepsFor(-6f, c))
    }

    @Test
    fun pro_manual_controls_require_manual_sensor_and_keep_fixed_iso_authoritative() {
        val manualCaps = caps(manual = true)
        val pro = SettingsState(proMode = true)
        val fixed = pro.copy(fixedIso = true)
        val manualState = ProExposureState(iso = 800, shutterNs = 20_000_000L)

        assertTrue(ProExposurePolicy.manualIsoAllowed(manualCaps))
        assertTrue(ProExposurePolicy.manualShutterAllowed(manualCaps))
        assertFalse(ProExposurePolicy.evEnabled(pro, manualState, manualCaps))
        assertFalse(ProExposurePolicy.flashUsable(pro, manualState, manualCaps))

        val isoOnly = manualState.copy(shutterNs = null)
        assertTrue(ProExposurePolicy.evEnabled(pro, isoOnly, manualCaps))
        assertFalse(ProExposurePolicy.flashUsable(pro, isoOnly, manualCaps))
        assertEquals(800, ProExposurePolicy.effectiveManualIso(pro, isoOnly, manualCaps))
        assertNull(ProExposurePolicy.effectiveManualShutter(pro, isoOnly, manualCaps))

        // Fixed ISO is the film ISO and wins over the pro ISO value. The shutter stays automatic
        // here, so EV (which biases the auto-shutter loop) is still available.
        assertEquals(
            SettingsState().film.iso,
            ProExposurePolicy.effectiveManualIso(fixed, ProExposureState(iso = 800), manualCaps),
        )
        assertTrue(ProExposurePolicy.evEnabled(fixed, ProExposureState(), manualCaps))
        assertTrue(ProExposurePolicy.flashUsable(pro, ProExposureState(), manualCaps))
        assertFalse(ProExposurePolicy.flashUsable(fixed, ProExposureState(), manualCaps))
        assertFalse(ProExposurePolicy.evEnabled(fixed, manualState, manualCaps))

        val noManual = caps(manual = false, flash = true)
        assertFalse(ProExposurePolicy.manualIsoAllowed(noManual))
        assertFalse(ProExposurePolicy.manualShutterAllowed(noManual))
        assertNull(ProExposurePolicy.effectiveManualIso(pro, manualState, noManual))
        assertNull(ProExposurePolicy.effectiveManualShutter(pro, manualState, noManual))
        assertTrue(ProExposurePolicy.flashUsable(pro, ProExposureState(), noManual))
        val sanitized = ProExposurePolicy.sanitize(manualState, pro, noManual)
        assertNull(sanitized.iso)
        assertNull(sanitized.shutterNs)
        assertFalse(ProExposurePolicy.evEnabled(SettingsState(proMode = false), manualState, manualCaps))
    }

    @Test
    fun pro_sanitize_quantises_to_hardware_ticks_and_resets_when_disabled() {
        val c = caps(
            isoMin = 100, isoMax = 3200,
            exposureMinNs = 1_000_000L, exposureMaxNs = 1_000_000_000L,
        )
        val pro = SettingsState(proMode = true)
        val sanitized = ProExposurePolicy.sanitize(
            ProExposureState(ev = 99f, evAuto = false, iso = 999_999, shutterNs = Long.MAX_VALUE),
            pro,
            c,
        )
        assertEquals(ProExposurePolicy.hardwareEvValues(c).last(), sanitized.ev, 0.001f)
        assertEquals(3200, sanitized.iso)
        assertEquals(1_000_000_000L, sanitized.shutterNs)
        assertEquals(ProExposureState(), ProExposurePolicy.sanitize(
            ProExposureState(ev = 2f, evAuto = false, iso = 800, shutterNs = 1000L),
            SettingsState(proMode = false),
            c,
        ))
        assertTrue(
            ProExposurePolicy.targetPreviewLuma(2f) > ProExposurePolicy.targetPreviewLuma(0f) &&
                ProExposurePolicy.targetPreviewLuma(0f) > ProExposurePolicy.targetPreviewLuma(-2f)
        )
        assertEquals("+3", ProExposurePolicy.formatEv(3f))
        assertEquals("-3", ProExposurePolicy.formatEv(-3f))
        assertEquals("0", ProExposurePolicy.formatEv(-0.01f))
    }

    @Test
    fun crop_lens_catalog_only_adds_virtual_focals_when_native_lenses_do_not_cover_them() {
        fun targets(native: List<LensOption>): List<Int> =
            CropLensCatalog.expand(native, allowCrop = true)
                .filter { it.isCrop }
                .mapNotNull { it.equivalentFocalLengthMm?.toInt() }

        val main24 = lens("main", "主摄", 24f)
        assertEquals(listOf(35, 50), targets(listOf(main24)))
        assertEquals(listOf<Int>(), CropLensCatalog.expand(listOf(main24), allowCrop = false).filter { it.isCrop }.map { it.equivalentFocalLengthMm })

        assertEquals(
            listOf(35, 50, 100),
            targets(listOf(main24, lens("tele80", "长焦", 80f))),
        )
        assertEquals(
            listOf(35, 50, 100),
            targets(listOf(main24, lens("tele70", "长焦", 70f), lens("tele90", "长焦", 90f))),
        )
        assertEquals(
            listOf(35, 50),
            targets(listOf(main24, lens("tele120", "长焦", 120f))),
        )
        assertEquals(
            listOf(35),
            targets(listOf(main24, lens("native50", "长焦", 50f))),
        )
        assertEquals(
            listOf(35, 50),
            targets(listOf(main24, lens("native100", "长焦", 100f))),
        )
        assertEquals(
            listOf<Int>(),
            targets(listOf(main24, lens("native35", "长焦", 35f), lens("native50", "长焦", 50f))),
        )
        assertEquals(
            listOf(35, 50),
            targets(listOf(main24, lens("tele95", "长焦", 95f))),
        )
        // Main wider than 50 but already 35: 35 is native, 50 is a valid crop.
        val main35 = lens("main35", "主摄", 35f)
        assertEquals(listOf(50), targets(listOf(main35)))
        // The 100 mm crop derives from the selected 70–90 mm telephoto, not from the main lens.
        val withTele = CropLensCatalog.expand(listOf(main24, lens("tele80", "长焦", 80f)), true)
        val crop100 = withTele.first { it.isCrop && it.equivalentFocalLengthMm == 100f }
        assertEquals("tele80", crop100.cameraId)
        assertEquals(80f, crop100.baseEquivalentFocalLengthMm ?: 0f, 0.001f)
        assertEquals(1.25f, crop100.cropFactor, 0.001f)
        assertEquals("裁切", crop100.displayName)
        assertTrue(crop100.id.startsWith("tele80#crop-"))
    }

    @Test
    fun crop_lens_catalog_keeps_native_order_and_front_lenses_when_disabled() {
        val front = lens("front", "前置", 26f, front = true)
        val main = lens("main", "主摄", 24f)
        val tele = lens("tele", "长焦", 80f)
        val native = listOf(main, tele, front)
        assertEquals(native, CropLensCatalog.expand(native, allowCrop = false))
        val expanded = CropLensCatalog.expand(native, allowCrop = true)
        assertEquals(listOf(24f, 35f, 50f, 80f, 100f, 26f), expanded.map { it.equivalentFocalLengthMm })
        assertTrue(expanded.last().isFrontFacing)
        assertFalse(expanded.last().isCrop)
    }

    @Test
    fun digital_crop_takes_the_centre_and_keeps_the_final_aspect_inside_the_hardware_range() {
        assertEquals(
            DigitalCrop.Region(1000, 750, 2000, 1500),
            DigitalCrop.region(4000, 3000, 2f),
        )
        assertEquals(
            DigitalCrop.Region(0, 0, 4000, 3000),
            DigitalCrop.region(4000, 3000, 1f),
        )
        assertEquals(
            DigitalCrop.Region(0, 0, 4000, 3000),
            DigitalCrop.region(4000, 3000, 0.5f),
        )
        val aspect = DigitalCrop.aspectRegion(2000, 1500, 3f / 2f)
        assertEquals(2000, aspect.width)
        assertEquals(1333, aspect.height)
        assertEquals(83, aspect.y)
        assertEquals(0, aspect.x)
        // A tele crop followed by the 3:2 output crop produces a smaller final image.
        val focal = DigitalCrop.region(4000, 3000, 1.25f)
        val final = DigitalCrop.aspectRegion(focal.width, focal.height, 3f / 2f)
        assertNotNull(final)
        assertTrue(final.width < 4000)
        assertTrue(final.height < 3000)
    }
}
