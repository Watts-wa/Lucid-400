package com.example.lucid400.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.lucid400.R
import com.example.lucid400.model.FilmStock

/**
 * Per-stock 35 mm canister artwork. Each of the 19 presets uses its own transparent illustration;
 * the label text is part of the artwork, so no text or procedural drawing is layered on top.
 */
@Composable
fun FilmCanisterIcon(
    film: FilmStock,
    modifier: Modifier = Modifier,
    large: Boolean = false,
) {
    Image(
        painter = painterResource(canisterArtwork(film.id)),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = modifier,
    )
}

@DrawableRes
internal fun canisterArtwork(filmId: String): Int = when (filmId) {
    "gold200" -> R.drawable.film_gold200
    "ektar100" -> R.drawable.film_ektar100
    "ultramax400" -> R.drawable.film_ultramax400
    "superiax400" -> R.drawable.film_superiax400
    "pro400h" -> R.drawable.film_pro400h
    "velvia50" -> R.drawable.film_velvia50
    "provia100f" -> R.drawable.film_provia100f
    "ektachrome100" -> R.drawable.film_ektachrome100
    "trix400" -> R.drawable.film_trix400
    "hp5plus400" -> R.drawable.film_hp5plus400
    "acros100ii" -> R.drawable.film_acros100ii
    "cinestill800t" -> R.drawable.film_cinestill800t
    "delta100" -> R.drawable.film_delta100
    "lomochromepurple" -> R.drawable.film_lomochromepurple
    "luckyc400" -> R.drawable.film_luckyc400
    "luckyc200" -> R.drawable.film_luckyc200
    "luckyshd100" -> R.drawable.film_luckyshd100
    "luckyshd400" -> R.drawable.film_luckyshd400
    else -> R.drawable.film_portra400
}
