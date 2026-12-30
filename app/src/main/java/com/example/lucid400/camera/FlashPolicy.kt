package com.example.lucid400.camera

import com.example.lucid400.model.FlashMode

/** Pure decisions behind the Camera2 flash state machine, kept testable without camera hardware. */
object FlashPolicy {

    fun effective(
        requested: FlashMode,
        flashAvailable: Boolean,
        autoSupported: Boolean,
        onSupported: Boolean,
        manualExposureActive: Boolean,
        suppressed: Boolean,
    ): FlashMode {
        // AE_MODE_OFF (used for fixed ISO, manual ISO, or manual shutter) cannot drive the LED's
        // flash exposure, so a manual exposure request always wins over the flash preference.
        if (!flashAvailable || suppressed || manualExposureActive) return FlashMode.OFF
        return when (requested) {
            FlashMode.AUTO -> if (autoSupported) FlashMode.AUTO else FlashMode.OFF
            FlashMode.ON -> if (onSupported) FlashMode.ON else FlashMode.OFF
            FlashMode.OFF -> FlashMode.OFF
        }
    }

    /**
     * ON always goes through an AE precapture for proper flash exposure. AUTO only needs it when
     * the preview AE already reports that the scene requires flash; otherwise the still request can
     * use the camera's normal auto-flash decision without a two-second precapture wait.
     */
    fun needsPrecapture(mode: FlashMode, flashRequired: Boolean): Boolean =
        mode == FlashMode.ON || (mode == FlashMode.AUTO && flashRequired)
}
