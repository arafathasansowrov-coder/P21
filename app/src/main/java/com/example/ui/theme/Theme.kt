package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val P21DarkColorScheme = darkColorScheme(
  primary = ArenaMint,
  onPrimary = ArenaObsidian,
  primaryContainer = ArenaNavActiveBg,
  onPrimaryContainer = ArenaMintBright,
  secondary = ArenaViolet,
  onSecondary = ArenaObsidian,
  secondaryContainer = ArenaVioletSoft,
  onSecondaryContainer = ArenaViolet,
  tertiary = ArenaTile,
  onTertiary = ArenaTextPrimary,
  background = ArenaObsidian,
  onBackground = ArenaTextPrimary,
  surface = ArenaPanel,
  onSurface = ArenaTextPrimary,
  surfaceVariant = ArenaTile,
  onSurfaceVariant = ArenaTextSecondary,
  outline = ArenaBorder,
  outlineVariant = ArenaBorder,
  error = CoralDanger,
  onError = ArenaTextPrimary,
  errorContainer = CoralSoft,
  onErrorContainer = CoralText
)

val P21Shapes = Shapes(
  small = RoundedCornerShape(8.dp),
  medium = RoundedCornerShape(15.dp),
  large = RoundedCornerShape(18.dp)
)

@Composable
fun P21Theme(
  content: @Composable () -> Unit
) {
  MaterialTheme(
    colorScheme = P21DarkColorScheme,
    typography = P21Typography,
    shapes = P21Shapes,
    content = content
  )
}
