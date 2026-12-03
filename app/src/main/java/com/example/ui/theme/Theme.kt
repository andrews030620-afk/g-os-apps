package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.preferences.ThemeMode

private val RelayLightColorScheme =
  lightColorScheme(
    primary = SlateTealPrimaryLight,
    onPrimary = SlateTealOnPrimaryLight,
    primaryContainer = SlateTealPrimaryContainerLight,
    onPrimaryContainer = SlateTealOnPrimaryContainerLight,
    secondary = SlateTealSecondaryLight,
    onSecondary = SlateTealOnSecondaryLight,
    secondaryContainer = SlateTealSecondaryContainerLight,
    onSecondaryContainer = SlateTealOnSecondaryContainerLight,
    tertiary = SlateTealTertiaryLight,
    onTertiary = SlateTealOnTertiaryLight,
    tertiaryContainer = SlateTealTertiaryContainerLight,
    onTertiaryContainer = SlateTealOnTertiaryContainerLight,
    background = SlateTealBackgroundLight,
    onBackground = SlateTealOnSurfaceLight,
    surface = SlateTealSurfaceLight,
    onSurface = SlateTealOnSurfaceLight,
    surfaceVariant = SlateTealSurfaceContainerLight,
    onSurfaceVariant = SlateTealOnSurfaceVariantLight,
    surfaceContainerLowest = SlateTealSurfaceContainerLowestLight,
    surfaceContainerLow = SlateTealSurfaceContainerLowLight,
    surfaceContainer = SlateTealSurfaceContainerLight,
    surfaceContainerHigh = SlateTealSurfaceContainerHighLight,
    outline = SlateTealOutlineLight,
    outlineVariant = SlateTealOutlineVariantLight,
  )

private val RelayDarkColorScheme =
  darkColorScheme(
    primary = SlateTealPrimaryDark,
    onPrimary = SlateTealOnPrimaryDark,
    primaryContainer = SlateTealPrimaryContainerDark,
    onPrimaryContainer = SlateTealOnPrimaryContainerDark,
    secondary = SlateTealSecondaryDark,
    onSecondary = SlateTealOnSecondaryDark,
    secondaryContainer = SlateTealSecondaryContainerDark,
    onSecondaryContainer = SlateTealOnSecondaryContainerDark,
    tertiary = SlateTealTertiaryDark,
    onTertiary = SlateTealOnTertiaryDark,
    tertiaryContainer = SlateTealTertiaryContainerDark,
    onTertiaryContainer = SlateTealOnTertiaryContainerDark,
    background = SlateTealBackgroundDark,
    onBackground = SlateTealOnSurfaceDark,
    surface = SlateTealSurfaceDark,
    onSurface = SlateTealOnSurfaceDark,
    surfaceVariant = SlateTealSurfaceContainerDark,
    onSurfaceVariant = SlateTealOnSurfaceVariantDark,
    surfaceContainerLowest = SlateTealSurfaceContainerLowestDark,
    surfaceContainerLow = SlateTealSurfaceContainerLowDark,
    surfaceContainer = SlateTealSurfaceContainerDark,
    surfaceContainerHigh = SlateTealSurfaceContainerHighDark,
    outline = SlateTealOutlineDark,
    outlineVariant = SlateTealOutlineVariantDark,
  )

val RelayShapes =
  Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
  )

@Composable
fun RelayTheme(
  themeMode: ThemeMode = ThemeMode.SYSTEM,
  dynamicColor: Boolean = true,
  content: @Composable () -> Unit,
) {
  val isDark =
    when (themeMode) {
      ThemeMode.SYSTEM -> isSystemInDarkTheme()
      ThemeMode.LIGHT -> false
      ThemeMode.DARK -> true
    }

  val colorScheme =
    when {
      dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
        val context = LocalContext.current
        if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
      }
      isDark -> RelayDarkColorScheme
      else -> RelayLightColorScheme
    }

  MaterialTheme(
    colorScheme = colorScheme,
    typography = RelayTypography,
    shapes = RelayShapes,
    content = content,
  )
}
