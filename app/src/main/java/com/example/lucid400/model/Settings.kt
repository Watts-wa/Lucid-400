package com.example.lucid400.model

import android.content.Context
import android.content.SharedPreferences

enum class FlashMode(val label: String) {
    OFF("关闭"),
    AUTO("自动"),
    ON("开启");

    fun next(): FlashMode = entries[(ordinal + 1) % entries.size]
}

data class SettingsState(
    val selectedFilmId: String = FilmCatalog.DEFAULT_FILM_ID,
    val aspect: FilmAspect = FilmAspect.RATIO_3_2,
    val shutterSound: Boolean = true,
    val shutterColor: ShutterColor = ShutterColor.SILVER,
    val watermark: WatermarkStyle = WatermarkStyle.DATE_STAMP,
    val watermarkInk: WatermarkInk = WatermarkInk.WHITE,
    val signatureName: String = "LUCID 400",
    /** Keep the untouched Camera2 RAW as a DNG alongside the developed JPEG. Off by default. */
    val saveRawDng: Boolean = false,
    /** Pro shooting panel: manual EV / shutter / ISO, plus the live exposure controls. */
    val proMode: Boolean = false,
    /** Offer software-cropped 35 / 50 / (telephoto-derived) 100 mm virtual focal lengths. */
    val cropLensesEnabled: Boolean = false,
    val fixedIso: Boolean = false,
    val flashMode: FlashMode = FlashMode.OFF,
    /** Tap the viewfinder to focus at that point. Off by default; the camera keeps its normal AF when off. */
    val tapFocusEnabled: Boolean = false,
    /** Mirror the live preview and developed JPEG for the front camera. Rear cameras are unaffected. */
    val mirrorFrontCamera: Boolean = false,
    val halationEnabled: Boolean = true,
    val vignetteEnabled: Boolean = true,
    val edgeSofteningEnabled: Boolean = true,
    val chromaticAberrationEnabled: Boolean = true,
    val frameJitterEnabled: Boolean = false,
    val flickerEnabled: Boolean = false,
    val dustEnabled: Boolean = false,
    val scratchesEnabled: Boolean = false,
) {
    val film: FilmStock get() = FilmCatalog.byId(selectedFilmId)
}

class SettingsStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): SettingsState {
        val defaults = SettingsState()
        return SettingsState(
            selectedFilmId = prefs.getString(KEY_FILM, defaults.selectedFilmId)
                ?.takeIf { FilmCatalog.exists(it) } ?: defaults.selectedFilmId,
            aspect = enum(prefs.getString(KEY_ASPECT, null), defaults.aspect),
            shutterSound = prefs.getBoolean(KEY_SOUND, defaults.shutterSound),
            shutterColor = enum(prefs.getString(KEY_SHUTTER_COLOR, null), defaults.shutterColor),
            watermark = enum(prefs.getString(KEY_WATERMARK, null), defaults.watermark),
            watermarkInk = enum(prefs.getString(KEY_WATERMARK_INK, null), defaults.watermarkInk),
            signatureName = prefs.getString(KEY_SIGNATURE_NAME, defaults.signatureName)
                ?.take(24) ?: defaults.signatureName,
            saveRawDng = prefs.getBoolean(KEY_SAVE_RAW_DNG, defaults.saveRawDng),
            proMode = prefs.getBoolean(KEY_PRO_MODE, defaults.proMode),
            cropLensesEnabled = prefs.getBoolean(KEY_CROP_LENSES, defaults.cropLensesEnabled),
            fixedIso = prefs.getBoolean(KEY_FIXED_ISO, defaults.fixedIso),
            flashMode = enum(prefs.getString(KEY_FLASH_MODE, null), defaults.flashMode),
            tapFocusEnabled = prefs.getBoolean(KEY_TAP_FOCUS, defaults.tapFocusEnabled),
            mirrorFrontCamera = prefs.getBoolean(KEY_MIRROR_FRONT, defaults.mirrorFrontCamera),
            halationEnabled = prefs.getBoolean(KEY_HALATION, defaults.halationEnabled),
            vignetteEnabled = prefs.getBoolean(KEY_VIGNETTE, defaults.vignetteEnabled),
            edgeSofteningEnabled = prefs.getBoolean(KEY_SOFTENING, defaults.edgeSofteningEnabled),
            chromaticAberrationEnabled = prefs.getBoolean(KEY_CA, defaults.chromaticAberrationEnabled),
            frameJitterEnabled = prefs.getBoolean(KEY_JITTER, defaults.frameJitterEnabled),
            flickerEnabled = prefs.getBoolean(KEY_FLICKER, defaults.flickerEnabled),
            dustEnabled = prefs.getBoolean(KEY_DUST, defaults.dustEnabled),
            scratchesEnabled = prefs.getBoolean(KEY_SCRATCHES, defaults.scratchesEnabled),
        )
    }

    fun save(state: SettingsState) {
        prefs.edit()
            .putString(KEY_FILM, state.selectedFilmId)
            .putString(KEY_ASPECT, state.aspect.name)
            .putBoolean(KEY_SOUND, state.shutterSound)
            .putString(KEY_SHUTTER_COLOR, state.shutterColor.name)
            .putString(KEY_WATERMARK, state.watermark.name)
            .putString(KEY_WATERMARK_INK, state.watermarkInk.name)
            .putString(KEY_SIGNATURE_NAME, state.signatureName.take(24))
            .putBoolean(KEY_SAVE_RAW_DNG, state.saveRawDng)
            .putBoolean(KEY_PRO_MODE, state.proMode)
            .putBoolean(KEY_CROP_LENSES, state.cropLensesEnabled)
            .putBoolean(KEY_FIXED_ISO, state.fixedIso)
            .putString(KEY_FLASH_MODE, state.flashMode.name)
            .putBoolean(KEY_TAP_FOCUS, state.tapFocusEnabled)
            .putBoolean(KEY_MIRROR_FRONT, state.mirrorFrontCamera)
            .putBoolean(KEY_HALATION, state.halationEnabled)
            .putBoolean(KEY_VIGNETTE, state.vignetteEnabled)
            .putBoolean(KEY_SOFTENING, state.edgeSofteningEnabled)
            .putBoolean(KEY_CA, state.chromaticAberrationEnabled)
            .putBoolean(KEY_JITTER, state.frameJitterEnabled)
            .putBoolean(KEY_FLICKER, state.flickerEnabled)
            .putBoolean(KEY_DUST, state.dustEnabled)
            .putBoolean(KEY_SCRATCHES, state.scratchesEnabled)
            .apply()
    }

    private inline fun <reified T : Enum<T>> enum(value: String?, fallback: T): T =
        value?.let { runCatching { enumValueOf<T>(it) }.getOrNull() } ?: fallback

    companion object {
        const val PREFS_NAME = "lucid400_prefs"
        private const val KEY_FILM = "selected_film"
        private const val KEY_ASPECT = "aspect"
        private const val KEY_SOUND = "shutter_sound"
        private const val KEY_SHUTTER_COLOR = "shutter_color"
        private const val KEY_WATERMARK = "watermark"
        private const val KEY_WATERMARK_INK = "watermark_ink"
        private const val KEY_SIGNATURE_NAME = "signature_name"
        private const val KEY_SAVE_RAW_DNG = "save_raw_dng"
        private const val KEY_PRO_MODE = "pro_mode"
        private const val KEY_CROP_LENSES = "crop_lenses"
        private const val KEY_FIXED_ISO = "fixed_iso"
        private const val KEY_FLASH_MODE = "flash_mode_v2"
        private const val KEY_TAP_FOCUS = "tap_focus"
        private const val KEY_MIRROR_FRONT = "mirror_front_camera"
        private const val KEY_HALATION = "fx_halation"
        private const val KEY_VIGNETTE = "fx_vignette"
        private const val KEY_SOFTENING = "fx_softening"
        private const val KEY_CA = "fx_ca"
        private const val KEY_JITTER = "fx_jitter"
        private const val KEY_FLICKER = "fx_flicker"
        private const val KEY_DUST = "fx_dust"
        private const val KEY_SCRATCHES = "fx_scratches"
    }
}
