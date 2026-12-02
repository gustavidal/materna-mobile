package com.techbridge.materna.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.colorResource
import com.techbridge.materna.R

@Composable
fun MaternaTheme(content: @Composable () -> Unit) {
    val colorScheme = lightColorScheme(
        primary = colorResource(R.color.main_pink),
        onPrimary = colorResource(R.color.white),
        primaryContainer = colorResource(R.color.pink_beige),
        onPrimaryContainer = colorResource(R.color.main_text_color),
        secondary = colorResource(R.color.secundary_gray),
        onSecondary = colorResource(R.color.white),
        tertiary = colorResource(R.color.success_green),
        onTertiary = colorResource(R.color.white),
        background = colorResource(R.color.background_cream),
        onBackground = colorResource(R.color.main_text_color),
        surface = colorResource(R.color.white),
        onSurface = colorResource(R.color.main_text_color),
        surfaceVariant = colorResource(R.color.background_gray),
        onSurfaceVariant = colorResource(R.color.secundary_gray),
        surfaceTint = colorResource(R.color.main_pink),
        inverseSurface = colorResource(R.color.main_text_color),
        inverseOnSurface = colorResource(R.color.white),
        error = colorResource(R.color.error_red),
        onError = colorResource(R.color.white),
        outline = colorResource(R.color.border),
        outlineVariant = colorResource(R.color.border),
        scrim = colorResource(R.color.black)
    )

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}