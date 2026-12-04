package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val HospitalLightColorScheme =
  lightColorScheme(
    primary = HospitalNavy,
    onPrimary = PureWhite,
    primaryContainer = IceSurface,
    onPrimaryContainer = HospitalNavyDark,
    secondary = ClinicalBlue,
    onSecondary = PureWhite,
    secondaryContainer = ClinicalBlueLight,
    onSecondaryContainer = HospitalNavyDark,
    background = CoolGreyBackground,
    onBackground = TextPrimary,
    surface = PureWhite,
    onSurface = TextPrimary,
    surfaceVariant = SoftGreySurface,
    onSurfaceVariant = TextSecondary,
    outline = SlateBorder,
    error = ErrorRed,
    onError = PureWhite,
    errorContainer = ErrorRedContainer,
    onErrorContainer = ErrorRed,
  )

@Composable
fun PolicySearchTheme(
  content: @Composable () -> Unit,
) {
  MaterialTheme(
    colorScheme = HospitalLightColorScheme,
    typography = Typography,
    content = content,
  )
}
