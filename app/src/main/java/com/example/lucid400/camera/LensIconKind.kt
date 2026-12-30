package com.example.lucid400.camera

/** The three barrel-length variants used by the bottom-right side-view lens icon. */
enum class LensIconKind { ULTRA_WIDE, MAIN, TELEPHOTO }

fun lensIconKind(lens: LensOption): LensIconKind = when {
    lens.displayName.contains("超广角") -> LensIconKind.ULTRA_WIDE
    lens.displayName.contains("长焦") -> LensIconKind.TELEPHOTO
    else -> LensIconKind.MAIN
}
