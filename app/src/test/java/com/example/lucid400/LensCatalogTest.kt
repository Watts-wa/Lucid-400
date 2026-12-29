package com.example.lucid400

import com.example.lucid400.camera.LensCatalog
import com.example.lucid400.camera.LensProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regression cases modelled on the five-camera report from the OPPO Find X9 screenshot:
 * ultrawide + main + two duplicate main aliases + telephoto. The old list-index naming turned the
 * duplicate 6.1 mm mains into "telephoto" entries.
 */
class LensCatalogTest {

    private fun lens(
        id: String,
        focalMm: Float,
        equivalentMm: Float,
        aperture: Float,
        front: Boolean = false,
        raw: Boolean = true,
        manual: Boolean = true,
        rawPixels: Long = 4096L * 3072L,
        jpegPixels: Long = rawPixels,
        eligible: Boolean = true,
    ) = LensProfile(
        cameraId = id,
        focalLengthMm = focalMm,
        equivalentFocalLengthMm = equivalentMm,
        aperture = aperture,
        isFrontFacing = front,
        rawSupported = raw,
        rawPixels = rawPixels,
        jpegPixels = jpegPixels,
        manualSensorSupported = manual,
        eligible = eligible,
    )

    @Test
    fun duplicate_main_camera_aliases_are_collapsed_and_not_named_as_telephoto() {
        val reported = listOf(
            lens("uw", 2.3f, 15f, 2.0f),
            lens("main", 6.1f, 23f, 1.6f, rawPixels = 12_600_000L, jpegPixels = 12_600_000L),
            lens("main_alias_a", 6.1f, 23.4f, 1.6f, manual = false),
            lens("main_alias_b", 6.1f, 22.8f, 1.6f, rawPixels = 8_000_000L),
            lens("tele", 13.9f, 70f, 2.6f),
            lens("front", 3.5f, 24f, 2.0f, front = true, rawPixels = 8_000_000L),
        )

        val deduped = LensCatalog.deduplicate(reported)
        assertEquals(4, deduped.size)
        assertEquals(setOf("uw", "main", "tele", "front"), deduped.map { it.cameraId }.toSet())

        val catalog = LensCatalog.classify(deduped)
        assertEquals(listOf("uw", "main", "tele", "front"), catalog.orderedIds)
        assertEquals("主摄", catalog.displayNames["main"])
        assertEquals("超广角", catalog.displayNames["uw"])
        assertEquals("长焦", catalog.displayNames["tele"])
        assertEquals("前置", catalog.displayNames["front"])
        assertEquals("main", catalog.mainId)
        assertEquals("only one rear lens may be called 主摄", 1, catalog.displayNames.count { it.value == "主摄" })
        assertFalse(catalog.displayNames.values.any { it == "后置长焦" })
        assertNotNull(catalog.mainId)
    }

    @Test
    fun main_is_chosen_by_field_of_view_not_by_list_position() {
        // No ultrawide: a main + tele device must still call the 23 mm lens 主摄.
        val deduped = LensCatalog.deduplicate(
            listOf(
                lens("tele", 13.9f, 70f, 2.6f),
                lens("main", 6.1f, 23f, 1.6f),
            )
        )
        val catalog = LensCatalog.classify(deduped)
        assertEquals(listOf("main", "tele"), catalog.orderedIds)
        assertEquals("main", catalog.mainId)
        assertEquals("主摄", catalog.displayNames["main"])
        assertEquals("长焦", catalog.displayNames["tele"])
    }

    @Test
    fun a_front_camera_is_never_mistaken_for_the_rear_main_lens() {
        val deduped = LensCatalog.deduplicate(
            listOf(
                lens("front", 3.5f, 24f, 2.0f, front = true),
                lens("main", 6.1f, 23f, 1.6f),
            )
        )
        val catalog = LensCatalog.classify(deduped)
        assertEquals("main", catalog.mainId)
        assertEquals(listOf("main", "front"), catalog.orderedIds)
        assertTrue(catalog.displayNames["main"] == "主摄")
        assertTrue(catalog.displayNames["front"] == "前置")
    }
}
