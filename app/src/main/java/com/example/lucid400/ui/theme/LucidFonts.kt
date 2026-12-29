package com.example.lucid400.ui.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.example.lucid400.R

/**
 * Consolas is a proprietary Microsoft font and cannot be redistributed inside this GPL app.
 * Inconsolata (SIL OFL 1.1) is used instead as the open-source, Consolas-style monospace face for the
 * wordmark, About title and image watermarks.
 */
val ConsolasStyle = FontFamily(
    Font(R.font.inconsolata_regular, FontWeight.Normal),
    Font(R.font.inconsolata_regular, FontWeight.Medium),
    Font(R.font.inconsolata_bold, FontWeight.SemiBold),
    Font(R.font.inconsolata_bold, FontWeight.Bold),
)
