package com.rohitlko.swasthly.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em

private val standard = Typography()

/** The phone's own font, with stronger titles and slightly tighter big numbers. */
internal val AppTypography = standard.copy(
    displayMedium = standard.displayMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.02).em),
    displaySmall = standard.displaySmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.02).em),
    headlineMedium = standard.headlineMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.01).em),
    headlineSmall = standard.headlineSmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.01).em),
    titleLarge = standard.titleLarge.copy(fontWeight = FontWeight.SemiBold),
    titleMedium = standard.titleMedium.copy(fontWeight = FontWeight.SemiBold),
)
