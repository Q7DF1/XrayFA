package com.android.xrayfa.shared.ui.theme

import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals

class DangerColorsTest {

    @Test
    fun staticLightAndDarkSchemesExposeExplicitErrorContainers() {
        assertEquals(Color(0xFFBA1A1A), XrayLightColorScheme.error)
        assertEquals(Color(0xFFFFFFFF), XrayLightColorScheme.onError)
        assertEquals(Color(0xFFFFDAD6), XrayLightColorScheme.errorContainer)
        assertEquals(Color(0xFF410002), XrayLightColorScheme.onErrorContainer)

        assertEquals(Color(0xFFFFB4AB), XrayDarkColorScheme.error)
        assertEquals(Color(0xFF690005), XrayDarkColorScheme.onError)
        assertEquals(Color(0xFF93000A), XrayDarkColorScheme.errorContainer)
        assertEquals(Color(0xFFFFDAD6), XrayDarkColorScheme.onErrorContainer)
    }

    @Test
    fun dangerTokensDeriveFromUnderlyingColorScheme() {
        val customError = Color(0xFFB3261E)
        val customOnError = Color(0xFFFFFFFF)
        val customErrorContainer = Color(0xFFF9DEDC)
        val customOnErrorContainer = Color(0xFF410E0B)
        val customScheme = lightColorScheme(
            error = customError,
            onError = customOnError,
            errorContainer = customErrorContainer,
            onErrorContainer = customOnErrorContainer,
        )

        val danger = customScheme.danger
        assertEquals(customError, danger.content)
        assertEquals(customError, danger.container)
        assertEquals(customOnError, danger.onContainer)
        assertEquals(customErrorContainer, danger.tonalContainer)
        assertEquals(customOnErrorContainer, danger.onTonalContainer)
        assertEquals(customErrorContainer.copy(alpha = 0.35f), danger.subtleContainer)
    }
}
