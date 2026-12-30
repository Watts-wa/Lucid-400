package com.example.lucid400.camera

import com.example.lucid400.model.SettingsState
import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/** In-memory professional exposure choices. Null means the corresponding control is on Auto. */
data class ProExposureState(
    val ev: Float = 0f,
    /** True while EV is the camera's automatic exposure compensation (0 EV). */
    val evAuto: Boolean = true,
    val shutterNs: Long? = null,
    val iso: Int? = null,
)

/** The subset the Camera2 worker needs; it combines this with the fixed-ISO (film ISO) lock. */
data class ProExposureConfig(
    val enabled: Boolean = false,
    val ev: Float = 0f,
    val evAuto: Boolean = true,
    val shutterNs: Long? = null,
    val iso: Int? = null,
)

/** Live exposure actually used by the preview/capture request, reported back for the read-outs. */
data class ExposureReadout(
    val iso: Int? = null,
    val exposureTimeNs: Long? = null,
)

/**
 * Pure rules for the professional controls. Keeping the hardware-range maths here makes the
 * Camera2 worker, the ViewModel and the Compose panel agree on the same bounds and tick values.
 */
object ProExposurePolicy {

    const val TARGET_PREVIEW_LUMA = 112f

    private val STANDARD_ISO = intArrayOf(
        25, 32, 40, 50, 64, 80, 100, 125, 160, 200, 250, 320, 400, 500, 640, 800,
        1000, 1250, 1600, 2000, 2500, 3200, 4000, 5000, 6400, 8000, 10000,
        12800, 16000, 20000, 25600, 32000, 40000, 51200, 64000, 80000, 102400,
    )

    /** Common 1/3-stop shutter speeds, fastest first, in seconds. */
    private val STANDARD_SHUTTER_SECONDS = doubleArrayOf(
        1.0 / 100000, 1.0 / 50000, 1.0 / 25000, 1.0 / 16000, 1.0 / 12500, 1.0 / 10000,
        1.0 / 8000, 1.0 / 6400, 1.0 / 5000, 1.0 / 4000, 1.0 / 3200, 1.0 / 2500,
        1.0 / 2000, 1.0 / 1600, 1.0 / 1250, 1.0 / 1000, 1.0 / 800, 1.0 / 640,
        1.0 / 500, 1.0 / 400, 1.0 / 320, 1.0 / 250, 1.0 / 200, 1.0 / 160,
        1.0 / 125, 1.0 / 100, 1.0 / 80, 1.0 / 60, 1.0 / 50, 1.0 / 40,
        1.0 / 30, 1.0 / 25, 1.0 / 20, 1.0 / 15, 1.0 / 13, 1.0 / 10,
        1.0 / 8, 1.0 / 6, 1.0 / 5, 1.0 / 4, 0.3, 0.4, 0.5, 0.6, 0.8,
        1.0, 1.3, 1.6, 2.0, 2.5, 3.2, 4.0, 5.0, 6.0, 8.0, 10.0, 13.0,
        15.0, 20.0, 25.0, 30.0,
    )

    fun hardwareEvValues(caps: DeviceCapabilities?): List<Float> {
        if (caps == null) return emptyList()
        val step = caps.aeCompensationStep
        if (!step.isFinite() || step <= 0f) return emptyList()
        if (caps.aeCompensationMaxSteps < caps.aeCompensationMinSteps) return emptyList()
        val values = (caps.aeCompensationMinSteps..caps.aeCompensationMaxSteps)
            .map { roundEv(it * step) }
            .distinct()
            .sorted()
        return if (values.any { abs(it) < 1e-4f }) values else (values + 0f).sorted()
    }

    fun quantizeEv(value: Float, caps: DeviceCapabilities?): Float {
        val values = hardwareEvValues(caps)
        if (values.isEmpty()) return 0f
        return values.minByOrNull { abs(it - value) } ?: 0f
    }

    fun nearestEvIndex(values: List<Float>, value: Float): Int {
        if (values.isEmpty()) return 0
        return values.indices.minByOrNull { abs(values[it] - value) } ?: 0
    }

    /** Number of Camera2 AE compensation steps for the chosen EV value. */
    fun aeCompensationStepsFor(ev: Float, caps: DeviceCapabilities?): Int {
        if (caps == null) return 0
        val step = caps.aeCompensationStep
        if (!step.isFinite() || step <= 0f) return 0
        val raw = (ev / step).roundToInt()
        return raw.coerceIn(
            minOf(caps.aeCompensationMinSteps, caps.aeCompensationMaxSteps),
            maxOf(caps.aeCompensationMinSteps, caps.aeCompensationMaxSteps),
        )
    }

    /** Standard ISO values inside the Camera2 range, plus the exact hardware endpoints. */
    fun isoValues(caps: DeviceCapabilities?): List<Int> {
        if (caps == null) return emptyList()
        val low = caps.isoMin.takeIf { it > 0 }
        val high = caps.isoMax.takeIf { it > 0 && it >= (low ?: 1) }
        if (low == null || high == null) return emptyList()
        val values = STANDARD_ISO.filter { it in low..high }.toMutableList()
        values += low
        values += high
        return values.distinct().sorted()
    }

    /** Common shutter speeds inside the Camera2 range, plus the exact hardware endpoints. */
    fun shutterValuesNs(caps: DeviceCapabilities?): List<Long> {
        if (caps == null) return emptyList()
        val low = caps.exposureTimeMinNs.takeIf { it > 0L }
        val high = caps.exposureTimeMaxNs.takeIf { it > 0L && it >= (low ?: 1L) }
        if (low == null || high == null) return emptyList()
        val values = ArrayList<Long>(STANDARD_SHUTTER_SECONDS.size + 2)
        for (seconds in STANDARD_SHUTTER_SECONDS) {
            val ns = (seconds * 1_000_000_000.0).roundToLong()
            if (ns in low..high) values += ns
        }
        values += low
        values += high
        return values.distinct().sorted()
    }

    fun nearestIso(values: List<Int>, value: Int): Int? =
        values.minByOrNull { abs(it - value) }

    fun nearestIsoIndex(values: List<Int>, value: Int): Int {
        if (values.isEmpty()) return 0
        return values.indices.minByOrNull { abs(values[it] - value) } ?: 0
    }

    fun nearestShutterIndex(values: List<Long>, value: Long): Int {
        if (values.isEmpty()) return 0
        return values.indices.minByOrNull { abs(values[it] - value) } ?: 0
    }

    fun manualIsoAllowed(caps: DeviceCapabilities?): Boolean =
        caps?.manualSensorSupported == true && isoValues(caps).isNotEmpty()

    fun manualShutterAllowed(caps: DeviceCapabilities?): Boolean =
        caps?.manualSensorSupported == true && shutterValuesNs(caps).isNotEmpty()

    fun fixedIsoActive(settings: SettingsState, caps: DeviceCapabilities?): Boolean =
        settings.fixedIso && caps?.manualSensorSupported == true

    /** ISO the camera must use manually, or null when sensitivity is auto. */
    fun effectiveManualIso(
        settings: SettingsState,
        state: ProExposureState,
        caps: DeviceCapabilities?,
    ): Int? {
        if (caps == null || !caps.manualSensorSupported) return null
        if (settings.fixedIso) {
            val low = caps.isoMin.takeIf { it > 0 } ?: return null
            val high = caps.isoMax.takeIf { it > 0 && it >= low } ?: return null
            return settings.film.iso.coerceIn(low, high)
        }
        if (!settings.proMode) return null
        val requested = state.iso ?: return null
        return nearestIso(isoValues(caps), requested)
    }

    /** Shutter time the camera must use manually, or null when exposure time is auto. */
    fun effectiveManualShutter(
        settings: SettingsState,
        state: ProExposureState,
        caps: DeviceCapabilities?,
    ): Long? {
        if (!settings.proMode || caps == null || !caps.manualSensorSupported) return null
        val requested = state.shutterNs ?: return null
        val values = shutterValuesNs(caps)
        if (values.isEmpty()) return null
        return values.getOrNull(nearestShutterIndex(values, requested))
    }

    /** EV can only affect exposure while at least one of ISO / shutter is still automatic. */
    fun evEnabled(
        settings: SettingsState,
        state: ProExposureState,
        caps: DeviceCapabilities?,
    ): Boolean {
        if (!settings.proMode) return false
        if (hardwareEvValues(caps).isEmpty()) return false
        val isoManual = effectiveManualIso(settings, state, caps) != null
        val shutterManual = effectiveManualShutter(settings, state, caps) != null
        return !(isoManual && shutterManual)
    }

    fun flashUsable(
        settings: SettingsState,
        state: ProExposureState,
        caps: DeviceCapabilities?,
    ): Boolean = caps?.flashAvailable == true &&
        effectiveManualIso(settings, state, caps) == null &&
        effectiveManualShutter(settings, state, caps) == null

    fun sanitize(
        state: ProExposureState,
        settings: SettingsState,
        caps: DeviceCapabilities?,
    ): ProExposureState {
        if (!settings.proMode) return ProExposureState()
        val evValues = hardwareEvValues(caps)
        val evAuto = state.evAuto || evValues.isEmpty()
        val ev = if (evAuto) 0f else quantizeEv(state.ev, caps)
        val iso = if (manualIsoAllowed(caps)) {
            state.iso?.let { nearestIso(isoValues(caps), it) }
        } else null
        val shutter = if (manualShutterAllowed(caps)) {
            state.shutterNs?.let { ns ->
                shutterValuesNs(caps).let { values -> values.getOrNull(nearestShutterIndex(values, ns)) }
            }
        } else null
        return state.copy(ev = ev, evAuto = evAuto, iso = iso, shutterNs = shutter)
    }

    fun toConfig(state: ProExposureState, enabled: Boolean): ProExposureConfig =
        ProExposureConfig(
            enabled = enabled,
            ev = if (state.evAuto) 0f else state.ev,
            evAuto = state.evAuto,
            shutterNs = state.shutterNs,
            iso = state.iso,
        )

    /**
     * Convert the mid-grey preview target through a 2.2-ish display transfer before applying EV in
     * linear light and encoding it back. This keeps +EV visibly brighter and -EV visibly darker for
     * the custom auto-shutter / auto-ISO loops, where Camera2 AE is not controlling the exposure.
     */
    fun targetPreviewLuma(ev: Float): Float {
        val encoded = (TARGET_PREVIEW_LUMA / 255f).coerceIn(0f, 1f)
        val linear = if (encoded <= 0.04045f) encoded / 12.92f
        else ((encoded + 0.055f) / 1.055f).pow(2.4f)
        val adjusted = (linear * 2f.pow(ev.coerceIn(-4f, 4f))).coerceIn(0.012f, 1f)
        val out = if (adjusted <= 0.0031308f) adjusted * 12.92f
        else 1.055f * adjusted.pow(1f / 2.4f) - 0.055f
        return (out * 255f).coerceIn(16f, 245f)
    }

    fun formatEv(ev: Float): String {
        val rounded = (ev * 10f).roundToInt() / 10f
        if (abs(rounded) < 0.05f) return "0"
        val whole = rounded.roundToInt().toFloat()
        return if (abs(rounded - whole) < 0.05f) {
            String.format(Locale.US, "%+d", whole.toInt())
        } else {
            String.format(Locale.US, "%+.1f", rounded)
        }
    }

    private fun roundEv(value: Float): Float {
        val rounded = (value * 100f).roundToInt() / 100f
        return if (abs(rounded) < 0.005f) 0f else rounded
    }
}
