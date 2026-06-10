package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

import androidx.compose.ui.graphics.Color

private val DarkColorScheme =
  darkColorScheme(
    primary = BentoBluePrimaryDark,
    secondary = BentoBlueLightDark,
    tertiary = BentoTextSecondaryDark,
    background = BentoBgDark,
    surface = BentoCardBgDark,
    outline = BentoBorderDark,
    onPrimary = Color.Black,
    onSecondary = Color.White,
    onBackground = BentoTextPrimaryDark,
    onSurface = BentoTextPrimaryDark
  )

private val LightColorScheme =
  lightColorScheme(
    primary = BentoBluePrimary,
    secondary = BentoBlueDark,
    tertiary = BentoTextSecondary,
    background = BentoBg,
    surface = BentoCardBg,
    outline = BentoBorder,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = BentoTextPrimary,
    onSurface = BentoTextPrimary
  )

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  // Dynamic color disabled by default to always show custom Bento theme branding
  dynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  val colorScheme =
    when {
      dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
        val context = LocalContext.current
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
      }

      darkTheme -> DarkColorScheme
      else -> LightColorScheme
    }

  MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}
