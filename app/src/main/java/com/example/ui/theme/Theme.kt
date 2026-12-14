package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val NavalDarkColorScheme = darkColorScheme(
  primary = RadarCyan,
  onPrimary = AbyssalNavy,
  primaryContainer = RadarCyanDim,
  onPrimaryContainer = CrispFoam,
  secondary = SignalAmber,
  onSecondary = AbyssalNavy,
  secondaryContainer = Color(0xFF451A03),
  onSecondaryContainer = Color(0xFFFDE68A),
  tertiary = EmeraldConfirm,
  onTertiary = AbyssalNavy,
  background = AbyssalNavy,
  onBackground = CrispFoam,
  surface = SonarSlate,
  onSurface = CrispFoam,
  surfaceVariant = ElevatedBridge,
  onSurfaceVariant = SteelMist,
  outline = GridLineBlue,
  outlineVariant = Color(0xFF172D47),
  error = TorpedoCoral,
  onError = Color.White,
  errorContainer = Color(0xFF4C0519),
  onErrorContainer = Color(0xFFFECDD3),
)

private val NavalShapes = Shapes(
  small = RoundedCornerShape(10.dp),
  medium = RoundedCornerShape(16.dp),
  large = RoundedCornerShape(22.dp),
  extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun BattleshipTheme(
  content: @Composable () -> Unit,
) {
  MaterialTheme(
    colorScheme = NavalDarkColorScheme,
    typography = BattleshipTypography,
    shapes = NavalShapes,
    content = content,
  )
}
