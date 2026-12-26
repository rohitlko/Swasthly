package com.rohitlko.swasthly.ui.components

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import com.rohitlko.swasthly.data.food.pictures
import com.rohitlko.swasthly.domain.current


/** While the keyboard is open, big pictures make room. */
@Composable
internal fun isTyping(): Boolean {
    val keyboard = WindowInsets.ime
    val density = LocalDensity.current
    val isOpen by remember(keyboard, density) { derivedStateOf { keyboard.getBottom(density) > 0 } }
    return isOpen
}
