package com.android.xrayfa.ui.theme

import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.android.xrayfa.shared.ui.theme.ThemeReveal
import com.android.xrayfa.shared.ui.theme.XrayDarkColorScheme
import com.android.xrayfa.shared.ui.theme.XrayLightColorScheme

@Composable
fun V2rayForAndroidUITheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = resolveAndroidColorScheme(LocalContext.current, darkTheme, dynamicColor)

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = { ThemeReveal(content = content) }
    )
}

/** The Android UI, notifications, and RemoteViews widgets resolve the same theme tokens. */
internal fun resolveAndroidColorScheme(
    context: Context,
    darkTheme: Boolean,
    dynamicColor: Boolean = true,
): ColorScheme = when {
    dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
        (if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context))
            .withSubtleDynamicSurfaces()
    darkTheme -> XrayDarkColorScheme
    else -> XrayLightColorScheme
}
