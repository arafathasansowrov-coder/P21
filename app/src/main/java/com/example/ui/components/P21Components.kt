package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.GhostCellState
import com.example.engine.GhostPreviewResult
import com.example.ui.theme.ArenaBorder
import com.example.ui.theme.ArenaControlBg
import com.example.ui.theme.ArenaControlBorder
import com.example.ui.theme.ArenaFilledTile
import com.example.ui.theme.ArenaHeroBorder
import com.example.ui.theme.ArenaHeroEnd
import com.example.ui.theme.ArenaHeroMid
import com.example.ui.theme.ArenaHeroStart
import com.example.ui.theme.ArenaMint
import com.example.ui.theme.ArenaMintBright
import com.example.ui.theme.ArenaNavActiveBg
import com.example.ui.theme.ArenaObsidian
import com.example.ui.theme.ArenaPanel
import com.example.ui.theme.ArenaTextMuted
import com.example.ui.theme.ArenaTextPrimary
import com.example.ui.theme.ArenaTextSecondary
import com.example.ui.theme.ArenaTile
import com.example.ui.theme.ArenaTileBorder
import com.example.ui.theme.ArenaViolet
import com.example.ui.theme.ArenaVioletSoft
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.CoralSoft
import com.example.ui.theme.CoralText

@Composable
fun P21Card(
  modifier: Modifier = Modifier,
  borderColor: Color = ArenaBorder,
  contentPadding: Dp = 18.dp,
  content: @Composable ColumnScope.() -> Unit
) {
  Card(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(15.dp),
    colors = CardDefaults.cardColors(containerColor = ArenaPanel),
    border = BorderStroke(1.dp, borderColor),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(contentPadding),
      verticalArrangement = Arrangement.spacedBy(10.dp),
      content = content
    )
  }
}

@Composable
fun P21GoldButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  testTag: String = ""
) {
  Button(
    onClick = onClick,
    enabled = enabled,
    modifier = modifier
      .defaultMinSize(minHeight = 48.dp)
      .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier),
    shape = RoundedCornerShape(10.dp),
    colors = ButtonDefaults.buttonColors(
      containerColor = ArenaMint,
      contentColor = ArenaObsidian,
      disabledContainerColor = ArenaMint.copy(alpha = 0.28f),
      disabledContentColor = ArenaObsidian.copy(alpha = 0.6f)
    ),
    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp)
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelLarge,
      fontWeight = FontWeight.Bold
    )
  }
}

@Composable
fun P21SecondaryButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  testTag: String = ""
) {
  OutlinedButton(
    onClick = onClick,
    enabled = enabled,
    modifier = modifier
      .defaultMinSize(minHeight = 48.dp)
      .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier),
    shape = RoundedCornerShape(10.dp),
    border = BorderStroke(1.dp, ArenaControlBorder),
    colors = ButtonDefaults.outlinedButtonColors(
      containerColor = ArenaControlBg,
      contentColor = ArenaMint,
      disabledContainerColor = ArenaTile.copy(alpha = 0.5f),
      disabledContentColor = ArenaTextMuted
    ),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
  ) {
    Text(text = text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
  }
}

@Composable
fun P21EmeraldButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  testTag: String = ""
) {
  OutlinedButton(
    onClick = onClick,
    enabled = enabled,
    modifier = modifier
      .defaultMinSize(minHeight = 48.dp)
      .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier),
    shape = RoundedCornerShape(10.dp),
    border = BorderStroke(1.dp, ArenaViolet.copy(alpha = 0.6f)),
    colors = ButtonDefaults.outlinedButtonColors(
      containerColor = ArenaVioletSoft,
      contentColor = ArenaViolet,
      disabledContainerColor = ArenaTile.copy(alpha = 0.5f),
      disabledContentColor = ArenaTextMuted
    ),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
  ) {
    Text(text = text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
  }
}

@Composable
fun P21DangerButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  testTag: String = ""
) {
  OutlinedButton(
    onClick = onClick,
    enabled = enabled,
    modifier = modifier
      .defaultMinSize(minHeight = 48.dp)
      .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier),
    shape = RoundedCornerShape(10.dp),
    border = BorderStroke(1.dp, CoralDanger),
    colors = ButtonDefaults.outlinedButtonColors(
      containerColor = CoralSoft,
      contentColor = CoralText
    ),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
  ) {
    Text(text = text, style = MaterialTheme.typography.labelLarge)
  }
}

@Composable
fun P21BrandBadge(modifier: Modifier = Modifier) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(10.dp),
    color = ArenaNavActiveBg,
    border = BorderStroke(1.dp, ArenaHeroBorder)
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(
        text = buildAnnotatedString {
          withStyle(SpanStyle(color = ArenaTextPrimary, fontWeight = FontWeight.Black)) {
            append("P")
          }
          withStyle(SpanStyle(color = ArenaMint, fontWeight = FontWeight.Black)) {
            append("21")
          }
        },
        fontSize = 18.sp,
        letterSpacing = (-1).sp
      )
    }
  }
}

@Composable
fun ArenaTagPill(
  text: String,
  modifier: Modifier = Modifier,
  accentColor: Color = ArenaMint,
  backgroundColor: Color = ArenaNavActiveBg,
  borderColor: Color = ArenaHeroBorder
) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(999.dp),
    color = backgroundColor,
    border = BorderStroke(1.dp, borderColor)
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall,
      color = accentColor,
      fontWeight = FontWeight.ExtraBold,
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
    )
  }
}

@Composable
fun ArenaHeroBanner(
  tagText: String = "GAME SESSION",
  subtitle: String = "Every letter matters. Every move counts.",
  modifier: Modifier = Modifier
) {
  BoxWithConstraints(
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(18.dp))
      .background(
        Brush.linearGradient(
          colors = listOf(ArenaHeroStart, ArenaHeroMid, ArenaHeroEnd)
        )
      )
      .border(1.dp, ArenaHeroBorder, RoundedCornerShape(18.dp))
      .padding(horizontal = 24.dp, vertical = 22.dp)
  ) {
    val showSymbol = maxWidth >= 340.dp
    val isWideHero = maxWidth >= 500.dp
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Box(
            modifier = Modifier
              .size(7.dp)
              .clip(CircleShape)
              .background(ArenaMint)
          )
          Text(
            text = tagText,
            style = MaterialTheme.typography.labelSmall,
            color = ArenaMint,
            fontWeight = FontWeight.ExtraBold
          )
        }
        Text(
          text = buildAnnotatedString {
            withStyle(SpanStyle(color = ArenaTextPrimary)) {
              append("Think. Build.\n")
            }
            withStyle(SpanStyle(color = ArenaMint)) {
              append("Dominate.")
            }
          },
          fontSize = if (isWideHero) 38.sp else 30.sp,
          lineHeight = if (isWideHero) 42.sp else 34.sp,
          fontWeight = FontWeight.Black,
          letterSpacing = (-1.2).sp
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodyMedium,
          color = ArenaTextSecondary
        )
      }

      if (showSymbol) {
        Text(
          text = buildAnnotatedString {
            withStyle(SpanStyle(color = ArenaTextPrimary)) {
              append("P")
            }
            withStyle(SpanStyle(color = ArenaMint)) {
              append("21")
            }
          },
          fontSize = if (isWideHero) 84.sp else 64.sp,
          fontWeight = FontWeight.Black,
          letterSpacing = (-5).sp,
          modifier = Modifier
            .alpha(0.75f)
            .padding(start = 12.dp)
        )
      }
    }
  }
}

private fun mapOffsetToGridCell(
  offset: Offset,
  gridSize: IntSize,
  rows: Int,
  cols: Int
): Pair<Int, Int>? {
  if (gridSize.width <= 0 || gridSize.height <= 0 || rows <= 0 || cols <= 0) return null
  val col = ((offset.x / gridSize.width.toFloat()) * cols).toInt().coerceIn(0, cols - 1)
  val row = ((offset.y / gridSize.height.toFloat()) * rows).toInt().coerceIn(0, rows - 1)
  return row to col
}

@Composable
fun P21BoardGrid(
  board: List<List<String>>,
  selectedRow: Int,
  selectedCol: Int,
  ghostPreview: GhostPreviewResult,
  interactive: Boolean,
  onCellClick: (Int, Int) -> Unit,
  onCellDrag: (Int, Int) -> Unit = { _, _ -> },
  onGridBoundsChanged: ((Rect) -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  val rows = board.size
  val cols = board.firstOrNull()?.size ?: 0
  if (rows == 0 || cols == 0) return

  var gridSize by remember(rows, cols) { mutableStateOf(IntSize.Zero) }

  BoxWithConstraints(
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(12.dp))
      .background(ArenaObsidian.copy(alpha = 0.85f))
      .border(1.dp, ArenaBorder, RoundedCornerShape(12.dp))
      .padding(8.dp),
    contentAlignment = Alignment.Center
  ) {
    val gap = if (cols >= 9) 3.dp else 5.dp
    val availableWidth = maxWidth - (gap * (cols - 1)) - 4.dp
    val maxTileCap = if (cols >= 9) 42.dp else if (cols >= 7) 48.dp else 56.dp
    val tileSize = (availableWidth / cols).coerceIn(24.dp, maxTileCap)
    val letterFontSize = (tileSize.value * 0.45f).sp

    Column(
      modifier = Modifier
        .onSizeChanged { gridSize = it }
        .onGloballyPositioned { coords -> onGridBoundsChanged?.invoke(coords.boundsInWindow()) }
        .then(
          if (interactive) {
            Modifier.pointerInput(rows, cols, interactive) {
              detectDragGestures(
                onDragStart = { offset ->
                  mapOffsetToGridCell(offset, gridSize, rows, cols)?.let { (r, c) ->
                    onCellDrag(r, c)
                  }
                },
                onDrag = { change, _ ->
                  change.consume()
                  mapOffsetToGridCell(change.position, gridSize, rows, cols)?.let { (r, c) ->
                    onCellDrag(r, c)
                  }
                }
              )
            }
          } else {
            Modifier
          }
        ),
      verticalArrangement = Arrangement.spacedBy(gap),
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      for (r in 0 until rows) {
        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
          for (c in 0 until cols) {
            val existing = board[r][c]
            val ghost = ghostPreview.cells[r to c]
            val isOrigin = interactive && r == selectedRow && c == selectedCol

            val bgBrush = when {
              ghost != null && ghostPreview.isValid -> {
                if (ghost.state == GhostCellState.INTERSECT) {
                  Brush.linearGradient(
                    listOf(ArenaMint.copy(alpha = 0.34f), ArenaFilledTile)
                  )
                } else {
                  Brush.linearGradient(listOf(ArenaFilledTile, ArenaFilledTile))
                }
              }
              ghost != null && ghostPreview.isCheckingOnline ->
                Brush.linearGradient(listOf(ArenaVioletSoft, ArenaVioletSoft))
              ghost != null ->
                Brush.linearGradient(listOf(CoralSoft, CoralSoft))
              existing.isNotEmpty() ->
                Brush.linearGradient(listOf(ArenaFilledTile, ArenaFilledTile))
              else ->
                Brush.linearGradient(listOf(ArenaTile, ArenaTile))
            }

            val borderColor = when {
              ghost != null && ghostPreview.isValid -> ArenaMint
              ghost != null && ghostPreview.isCheckingOnline -> ArenaViolet
              ghost != null -> CoralDanger
              isOrigin -> ArenaMintBright
              existing.isNotEmpty() -> ArenaMint
              else -> ArenaTileBorder
            }
            val borderWidth = if (isOrigin || ghost != null) 2.dp else 1.dp

            val textColor = when {
              ghost != null && ghostPreview.isValid ->
                if (ghost.state == GhostCellState.INTERSECT) ArenaTextPrimary else ArenaMint
              ghost != null && ghostPreview.isCheckingOnline -> ArenaViolet
              ghost != null -> CoralText
              existing.isNotEmpty() -> ArenaMint
              else -> ArenaTextMuted
            }

            val displayLetter = if (ghost != null) ghost.letter else existing
            val cellDesc = buildString {
              append("Row ${r + 1} Column ${c + 1} ")
              append(if (displayLetter.isNotEmpty()) "letter $displayLetter" else "empty")
              if (ghost != null) {
                append(
                  when {
                    ghostPreview.isValid -> " valid preview"
                    ghostPreview.isCheckingOnline -> " checking dictionary"
                    else -> " invalid placement"
                  }
                )
              }
            }

            Box(
              modifier = Modifier
                .size(tileSize)
                .clip(RoundedCornerShape(if (cols >= 9) 5.dp else 6.dp))
                .background(bgBrush)
                .border(borderWidth, borderColor, RoundedCornerShape(if (cols >= 9) 5.dp else 6.dp))
                .testTag("board_cell_${r}_${c}")
                .semantics { contentDescription = cellDesc }
                .then(
                  if (interactive) {
                    Modifier.clickable(role = Role.Button) { onCellClick(r, c) }
                  } else {
                    Modifier
                  }
                )
            ) {
              if (cols <= 8) {
                Text(
                  text = "${r + 1},${c + 1}",
                  fontSize = 8.sp,
                  color = if (existing.isNotEmpty() && ghost == null) {
                    ArenaMint.copy(alpha = 0.45f)
                  } else {
                    ArenaTextMuted.copy(alpha = 0.45f)
                  },
                  modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 3.dp, top = 1.dp)
                )
              }
              if (displayLetter.isNotEmpty()) {
                Text(
                  text = displayLetter,
                  color = textColor,
                  fontSize = letterFontSize,
                  fontWeight = FontWeight.Black,
                  textAlign = TextAlign.Center,
                  modifier = Modifier.align(Alignment.Center)
                )
              }
              if (ghost != null && ghost.state == GhostCellState.CONFLICT && existing.isNotEmpty()) {
                Text(
                  text = "≠$existing",
                  fontSize = 8.sp,
                  fontWeight = FontWeight.Bold,
                  color = CoralText,
                  modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 3.dp, bottom = 1.dp)
                )
              } else if (ghost != null && ghostPreview.isValid && ghost.state == GhostCellState.INTERSECT) {
                Text(
                  text = "+",
                  fontSize = 9.sp,
                  fontWeight = FontWeight.ExtraBold,
                  color = ArenaMintBright,
                  modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 3.dp, bottom = 1.dp)
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun StatMiniTile(
  value: String,
  label: String,
  modifier: Modifier = Modifier,
  highlight: Boolean = false
) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(12.dp),
    color = ArenaTile,
    border = BorderStroke(1.dp, if (highlight) ArenaHeroBorder else ArenaBorder)
  ) {
    Column(
      modifier = Modifier.padding(vertical = 10.dp, horizontal = 12.dp),
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      Text(
        text = value,
        style = MaterialTheme.typography.titleLarge,
        color = if (highlight) ArenaMint else ArenaTextPrimary,
        fontWeight = FontWeight.ExtraBold
      )
      Spacer(Modifier.height(2.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = ArenaTextMuted
      )
    }
  }
}
