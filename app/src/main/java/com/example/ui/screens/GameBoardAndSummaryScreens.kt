package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.example.data.MatchRecord
import com.example.data.MoveRecord
import com.example.data.UserPrivate
import com.example.engine.GhostPreviewResult
import com.example.engine.P21Engine
import com.example.ui.BoardSelectionState
import com.example.ui.UiState
import com.example.ui.components.ArenaTagPill
import com.example.ui.components.P21BoardGrid
import com.example.ui.components.P21Card
import com.example.ui.components.P21DangerButton
import com.example.ui.components.P21EmeraldButton
import com.example.ui.components.P21GoldButton
import com.example.ui.components.P21SecondaryButton
import com.example.ui.theme.ArenaAvatarBg
import com.example.ui.theme.ArenaBorder
import com.example.ui.theme.ArenaDivider
import com.example.ui.theme.ArenaMint
import com.example.ui.theme.ArenaObsidian
import com.example.ui.theme.ArenaTextMuted
import com.example.ui.theme.ArenaTextPrimary
import com.example.ui.theme.ArenaTextSecondary
import com.example.ui.theme.ArenaViolet
import com.example.ui.theme.ArenaVioletSoft
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.CoralSoft
import com.example.ui.theme.CoralText
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.GoldSoft
import com.example.ui.theme.IvoryMuted
import com.example.ui.theme.MutedGold
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateLight
import com.example.ui.theme.WarmIvory
import kotlin.math.roundToInt

@Composable
fun GameBoardScreen(
  currentUserId: String,
  matchState: UiState<MatchRecord?>,
  moves: List<MoveRecord>,
  movesError: String?,
  boardState: BoardSelectionState,
  ghostPreview: GhostPreviewResult,
  remainingSeconds: Int,
  spectatorMode: Boolean,
  onCellTapped: (Int, Int) -> Unit,
  onCellDragged: (Int, Int) -> Unit,
  onToggleDirection: () -> Unit,
  onWordChanged: (String) -> Unit,
  onSubmitWord: () -> Unit,
  onOfferOrAcceptDraw: () -> Unit,
  onDeclineDraw: () -> Unit = {},
  onResign: () -> Unit,
  onClaimTimeout: () -> Unit,
  onResetBoard: (() -> Unit)? = null,
  onCopyToast: (String) -> Unit,
  onMatchCompletedAutoNavigate: (String) -> Unit,
  onOpenSummary: (String) -> Unit
) {
  val context = LocalContext.current

  when (matchState) {
    is UiState.Loading -> {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
      ) {
        CircularProgressIndicator(color = MutedGold)
      }
      return
    }
    is UiState.Error -> {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
      ) {
        P21Card(borderColor = CoralDanger) {
          Text(matchState.message, color = CoralText)
        }
      }
      return
    }
    is UiState.Success -> {
      val match = matchState.data
      if (match == null) {
        Column(
          modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally
        ) {
          P21Card {
            Text("Match not found or loading...", color = IvoryMuted)
          }
        }
        return
      }

      LaunchedEffect(match.id, match.status, spectatorMode) {
        if (match.status == "completed" && !spectatorMode) {
          onMatchCompletedAutoNavigate(match.id)
        }
      }

      val isLocalPassAndPlay = match.visibility == "offline" && !match.vsBot
      val isLocalMatch = match.visibility == "offline"
      val isActualSpectator = spectatorMode || (!isLocalMatch && !match.playerIds.contains(currentUserId))
      val isMyTurn = !isActualSpectator &&
        match.status == "active" &&
        (isLocalPassAndPlay || match.currentTurnPlayerId == currentUserId)

      var rootCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
      var boardGridBounds by remember { mutableStateOf<Rect?>(null) }
      var isDraggingWord by remember { mutableStateOf(false) }
      var dragWindowPos by remember { mutableStateOf(Offset.Zero) }

      Box(
        modifier = Modifier
          .fillMaxSize()
          .onGloballyPositioned { rootCoords = it }
      ) {
        BoxWithConstraints(
          modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp)
        ) {
          val isWide = maxWidth >= 780.dp
          if (isWide) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(16.dp),
              verticalAlignment = Alignment.Top
            ) {
              Column(
                modifier = Modifier.weight(1.25f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
              ) {
                ScoreAndBoardSection(
                  context = context,
                  match = match,
                  moveCount = moves.size,
                  boardState = boardState,
                  ghostPreview = ghostPreview,
                  remainingSeconds = remainingSeconds,
                  isActualSpectator = isActualSpectator,
                  isMyTurn = isMyTurn,
                  isDraggingWord = isDraggingWord,
                  boardGridBounds = boardGridBounds,
                  onGridBoundsChanged = { boardGridBounds = it },
                  onWordDragChanged = { dragging, winPos ->
                    isDraggingWord = dragging
                    if (winPos != null) dragWindowPos = winPos
                  },
                  onCellTapped = onCellTapped,
                  onCellDragged = onCellDragged,
                  onToggleDirection = onToggleDirection,
                  onWordChanged = onWordChanged,
                  onSubmitWord = onSubmitWord,
                  onClaimTimeout = onClaimTimeout,
                  onResetBoard = onResetBoard,
                  onCopyToast = onCopyToast
                )
              }
              Column(
                modifier = Modifier.weight(0.9f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
              ) {
                MoveHistoryAndControlsSection(
                  currentUserId = currentUserId,
                  match = match,
                  moves = moves,
                  movesError = movesError,
                  isActualSpectator = isActualSpectator,
                  onOfferOrAcceptDraw = onOfferOrAcceptDraw,
                  onDeclineDraw = onDeclineDraw,
                  onResign = onResign,
                  onOpenSummary = onOpenSummary
                )
              }
            }
          } else {
            Column(
              modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxWidth()
                .align(Alignment.TopCenter),
              verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
              ScoreAndBoardSection(
                context = context,
                match = match,
                moveCount = moves.size,
                boardState = boardState,
                ghostPreview = ghostPreview,
                remainingSeconds = remainingSeconds,
                isActualSpectator = isActualSpectator,
                isMyTurn = isMyTurn,
                isDraggingWord = isDraggingWord,
                boardGridBounds = boardGridBounds,
                onGridBoundsChanged = { boardGridBounds = it },
                onWordDragChanged = { dragging, winPos ->
                  isDraggingWord = dragging
                  if (winPos != null) dragWindowPos = winPos
                },
                onCellTapped = onCellTapped,
                onCellDragged = onCellDragged,
                onToggleDirection = onToggleDirection,
                onWordChanged = onWordChanged,
                onSubmitWord = onSubmitWord,
                onClaimTimeout = onClaimTimeout,
                onResetBoard = onResetBoard,
                onCopyToast = onCopyToast
              )
              MoveHistoryAndControlsSection(
                currentUserId = currentUserId,
                match = match,
                moves = moves,
                movesError = movesError,
                isActualSpectator = isActualSpectator,
                onOfferOrAcceptDraw = onOfferOrAcceptDraw,
                onDeclineDraw = onDeclineDraw,
                onResign = onResign,
                onOpenSummary = onOpenSummary
              )
            }
          }
        }

        if (isDraggingWord && boardState.wordInput.isNotEmpty()) {
          val rootWinPos = rootCoords?.positionInWindow() ?: Offset.Zero
          val rel = dragWindowPos - rootWinPos
          val badgeBorder = when {
            ghostPreview.isValid -> EmeraldAccent
            ghostPreview.isCheckingOnline -> MutedGold
            else -> CoralDanger
          }
          val badgeBg = when {
            ghostPreview.isValid -> DeepNavy.copy(alpha = 0.94f)
            ghostPreview.isCheckingOnline -> SlateCard.copy(alpha = 0.94f)
            else -> DeepNavy.copy(alpha = 0.94f)
          }
          Surface(
            modifier = Modifier
              .offset {
                IntOffset(
                  x = (rel.x - 100f).roundToInt().coerceAtLeast(8),
                  y = (rel.y - 160f).roundToInt().coerceAtLeast(8)
                )
              },
            shape = RoundedCornerShape(12.dp),
            color = badgeBg,
            border = BorderStroke(2.dp, badgeBorder),
            shadowElevation = 8.dp
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
              horizontalArrangement = Arrangement.spacedBy(4.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              boardState.wordInput.forEach { ch ->
                Box(
                  modifier = Modifier
                    .size(26.dp)
                    .background(
                      if (ghostPreview.isValid) EmeraldSoft else CoralSoft,
                      RoundedCornerShape(6.dp)
                    )
                    .border(
                      1.dp,
                      if (ghostPreview.isValid) EmeraldAccent else CoralDanger,
                      RoundedCornerShape(6.dp)
                    ),
                  contentAlignment = Alignment.Center
                ) {
                  Text(
                    text = ch.toString(),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Black,
                    color = if (ghostPreview.isValid) EmeraldAccent else CoralText
                  )
                }
              }
              Text(
                text = if (ghostPreview.isValid) "+${ghostPreview.projectedPoints}" else "Invalid",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (ghostPreview.isValid) EmeraldAccent else CoralText,
                modifier = Modifier.padding(start = 4.dp)
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ScoreAndBoardSection(
  context: Context,
  match: MatchRecord,
  moveCount: Int,
  boardState: BoardSelectionState,
  ghostPreview: GhostPreviewResult,
  remainingSeconds: Int,
  isActualSpectator: Boolean,
  isMyTurn: Boolean,
  isDraggingWord: Boolean,
  boardGridBounds: Rect?,
  onGridBoundsChanged: (Rect) -> Unit,
  onWordDragChanged: (Boolean, Offset?) -> Unit,
  onCellTapped: (Int, Int) -> Unit,
  onCellDragged: (Int, Int) -> Unit,
  onToggleDirection: () -> Unit,
  onWordChanged: (String) -> Unit,
  onSubmitWord: () -> Unit,
  onClaimTimeout: () -> Unit,
  onResetBoard: (() -> Unit)?,
  onCopyToast: (String) -> Unit
) {
  val p1 = match.playerIds.getOrNull(0)
  val p2 = match.playerIds.getOrNull(1)
  val isLocalPassAndPlay = match.visibility == "offline" && !match.vsBot
  val isLocalMatch = match.visibility == "offline"
  val activePlayerId = match.currentTurnPlayerId
  val activePlayerName = match.playerNames[activePlayerId] ?: "Player"
  val activePlayerAvatar = match.playerAvatars[activePlayerId] ?: "♟️"
  val hasTimer = match.turnTimerSec > 0L && remainingSeconds >= 0

  P21Card(contentPadding = 16.dp) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Column {
        Text(
          text = "MATCH ARENA",
          style = MaterialTheme.typography.labelSmall,
          color = ArenaTextMuted
        )
        Text(
          text = "Word Grid",
          style = MaterialTheme.typography.titleLarge,
          color = ArenaTextPrimary
        )
      }
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        ArenaTagPill(text = "${match.rows} × ${match.cols}")
        if (onResetBoard != null && isLocalMatch) {
          Surface(
            onClick = onResetBoard,
            shape = RoundedCornerShape(8.dp),
            color = ArenaAvatarBg,
            border = BorderStroke(1.dp, ArenaBorder),
            modifier = Modifier.testTag("reset_board_button")
          ) {
            Text(
              text = "↻ Reset",
              style = MaterialTheme.typography.labelSmall,
              color = ArenaMint,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
          }
        }
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      PlayerScoreChip(
        avatar = p1?.let { match.playerAvatars[it] } ?: "♟️",
        name = p1?.let { match.playerNames[it] } ?: "You",
        score = p1?.let { match.scores[it] } ?: 0L,
        isActiveTurn = match.status == "active" && match.currentTurnPlayerId == p1,
        subtitle = if (match.status == "active" && match.currentTurnPlayerId == p1) "Active Turn" else "Waiting",
        accentColor = ArenaMint,
        modifier = Modifier.weight(1f)
      )

      val urgent = match.status == "active" && hasTimer && remainingSeconds in 0..15
      Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (urgent) CoralSoft else SlateLight,
        border = BorderStroke(1.dp, if (urgent) CoralDanger else ArenaBorder)
      ) {
        Text(
          text = when {
            match.status != "active" -> match.status.uppercase()
            hasTimer -> "${remainingSeconds}s"
            else -> "No Limit"
          },
          style = MaterialTheme.typography.labelMedium,
          color = if (urgent) CoralText else ArenaMint,
          modifier = Modifier
            .padding(horizontal = 12.dp, vertical = 7.dp)
            .testTag("turn_timer_pill")
        )
      }

      PlayerScoreChip(
        avatar = p2?.let { match.playerAvatars[it] } ?: "⏳",
        name = p2?.let { match.playerNames[it] } ?: "Waiting...",
        score = p2?.let { match.scores[it] } ?: 0L,
        isActiveTurn = p2 != null && match.status == "active" && match.currentTurnPlayerId == p2,
        subtitle = when {
          p2 == null -> "Open Slot"
          match.status == "active" && match.currentTurnPlayerId == p2 -> "Active Turn"
          else -> "Waiting"
        },
        accentColor = ArenaViolet,
        modifier = Modifier.weight(1f)
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      if (isLocalMatch) {
        Text(
          text = if (match.vsBot) "Solo vs LexiconBot" else "Pass & Play · 1 Device",
          style = MaterialTheme.typography.labelMedium,
          color = MutedGold,
          fontWeight = FontWeight.SemiBold
        )
      } else {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = "Room: ${match.roomCode}",
            style = MaterialTheme.typography.labelMedium,
            color = MutedGold
          )
          IconButton(
            onClick = {
              val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
              clipboard?.setPrimaryClip(ClipData.newPlainText("Room Code", match.roomCode))
              onCopyToast("Room code ${match.roomCode} copied!")
            },
            modifier = Modifier
              .size(48.dp)
              .testTag("copy_room_code_button")
          ) {
            Icon(
              Icons.Default.ContentCopy,
              contentDescription = "Copy room code",
              tint = IvoryMuted,
              modifier = Modifier.size(18.dp)
            )
          }
        }
      }
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        if (match.status == "active") {
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = if (isLocalMatch) GoldSoft else EmeraldSoft,
            border = BorderStroke(
              1.dp,
              if (isLocalMatch) MutedGold.copy(alpha = 0.55f) else EmeraldAccent.copy(alpha = 0.5f)
            )
          ) {
            Text(
              text = when {
                isLocalPassAndPlay -> "● OFFLINE 1v1"
                isLocalMatch && match.vsBot -> "● OFFLINE BOT"
                else -> "● LIVE"
              },
              style = MaterialTheme.typography.labelSmall,
              color = if (isLocalMatch) MutedGold else EmeraldAccent,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
            )
          }
        }
        Text(
          text = "${match.rows}×${match.cols} · " +
            (if (isLocalMatch) "LOCAL" else match.visibility.uppercase()) +
            if (isActualSpectator) " · SPECTATING" else "",
          style = MaterialTheme.typography.labelSmall,
          color = if (isActualSpectator) EmeraldAccent else IvoryMuted
        )
      }
    }

    if (isLocalPassAndPlay && match.status == "active") {
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .testTag("pass_and_play_turn_banner"),
        shape = RoundedCornerShape(10.dp),
        color = GoldSoft,
        border = BorderStroke(1.dp, MutedGold.copy(alpha = 0.65f))
      ) {
        Text(
          text = "$activePlayerAvatar $activePlayerName's Turn · Pass device for Move #${moveCount + 1}",
          style = MaterialTheme.typography.labelLarge,
          color = WarmIvory,
          fontWeight = FontWeight.SemiBold,
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
      }
    }

    P21BoardGrid(
      board = match.toBoardGrid(),
      selectedRow = boardState.selectedRow,
      selectedCol = boardState.selectedCol,
      ghostPreview = ghostPreview,
      interactive = !isActualSpectator && match.status == "active",
      onCellClick = onCellTapped,
      onCellDrag = onCellDragged,
      onGridBoundsChanged = onGridBoundsChanged
    )

    if (!isActualSpectator && match.status == "active") {
      val explicitError = boardState.lastMoveError
      val previewStatusText = when {
        explicitError != null -> explicitError
        boardState.wordInput.isEmpty() -> null
        ghostPreview.isValid -> buildString {
          append("Valid placement (+${ghostPreview.projectedPoints} pts)")
          if (ghostPreview.formedWords.isNotEmpty()) {
            append(" · Bonus: ${ghostPreview.formedWords.joinToString(", ")}")
          }
        }
        else -> ghostPreview.errorMessage
      }

      if (previewStatusText != null) {
        val isErrorBanner = explicitError != null || (!ghostPreview.isValid && !ghostPreview.isCheckingOnline)
        val isPendingBanner = explicitError == null && ghostPreview.isCheckingOnline
        val bannerBg = when {
          isErrorBanner -> CoralSoft
          isPendingBanner -> GoldSoft
          else -> EmeraldSoft
        }
        val bannerBorder = when {
          isErrorBanner -> CoralDanger
          isPendingBanner -> MutedGold
          else -> EmeraldAccent
        }
        val bannerTextColor = when {
          isErrorBanner -> CoralText
          isPendingBanner -> MutedGold
          else -> EmeraldAccent
        }
        Surface(
          modifier = Modifier
            .fillMaxWidth()
            .testTag("placement_status_banner"),
          shape = RoundedCornerShape(10.dp),
          color = bannerBg,
          border = BorderStroke(1.dp, bannerBorder)
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Icon(
              imageVector = if (isErrorBanner) Icons.Default.ErrorOutline else Icons.Default.CheckCircle,
              contentDescription = if (isErrorBanner) "Validation Error" else "Valid Placement",
              tint = bannerTextColor,
              modifier = Modifier.size(18.dp)
            )
            Text(
              text = previewStatusText,
              style = MaterialTheme.typography.labelMedium,
              color = bannerTextColor,
              modifier = Modifier.weight(1f)
            )
          }
        }
      }

      if (isMyTurn && boardState.wordInput.isNotEmpty()) {
        var stripCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
        val stripRows = match.rows.toInt().coerceIn(4, 10)
        val stripCols = match.cols.toInt().coerceIn(4, 10)
        val stripColor = when {
          ghostPreview.isValid -> EmeraldSoft
          ghostPreview.isCheckingOnline -> GoldSoft
          else -> CoralSoft
        }
        val stripBorder = when {
          ghostPreview.isValid -> EmeraldAccent
          ghostPreview.isCheckingOnline -> MutedGold
          else -> CoralDanger
        }
        Surface(
          modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { stripCoords = it }
            .pointerInput(stripRows, stripCols, boardState.wordInput, boardGridBounds) {
              detectDragGestures(
                onDragStart = { localOffset ->
                  val winPos = stripCoords?.localToWindow(localOffset)
                  onWordDragChanged(true, winPos)
                },
                onDrag = { change, _ ->
                  change.consume()
                  val winPos = stripCoords?.localToWindow(change.position)
                  onWordDragChanged(true, winPos)
                  if (winPos != null && boardGridBounds != null && boardGridBounds.width > 0f && boardGridBounds.height > 0f) {
                    val fx = ((winPos.x - boardGridBounds.left) / boardGridBounds.width).coerceIn(0f, 0.999f)
                    val fy = ((winPos.y - boardGridBounds.top) / boardGridBounds.height).coerceIn(0f, 0.999f)
                    val col = (fx * stripCols).toInt().coerceIn(0, stripCols - 1)
                    val row = (fy * stripRows).toInt().coerceIn(0, stripRows - 1)
                    onCellDragged(row, col)
                  }
                },
                onDragEnd = { onWordDragChanged(false, null) },
                onDragCancel = { onWordDragChanged(false, null) }
              )
            }
            .testTag("draggable_word_strip"),
          shape = RoundedCornerShape(12.dp),
          color = if (isDraggingWord) stripColor else SlateLight,
          border = BorderStroke(1.dp, if (isDraggingWord) stripBorder else MutedGold.copy(alpha = 0.4f))
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Icon(
                imageVector = Icons.Default.DragIndicator,
                contentDescription = "Drag word onto board",
                tint = MutedGold,
                modifier = Modifier.size(20.dp)
              )
              Text(
                text = "Drag \"${boardState.wordInput}\" (${boardState.direction}) onto board",
                style = MaterialTheme.typography.labelMedium,
                color = WarmIvory
              )
            }
            Text(
              text = if (ghostPreview.isValid) "+${ghostPreview.projectedPoints} pts" else "Rule check",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = if (ghostPreview.isValid) EmeraldAccent else CoralText
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Surface(
          onClick = onToggleDirection,
          modifier = Modifier
            .defaultMinSize(minHeight = 52.dp)
            .testTag("direction_toggle_button"),
          shape = RoundedCornerShape(12.dp),
          color = GoldSoft,
          border = BorderStroke(1.dp, MutedGold.copy(alpha = 0.45f))
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            Icon(
              imageVector = if (boardState.direction == "H") Icons.Default.SwapHoriz else Icons.Default.SwapVert,
              contentDescription = "Toggle Direction",
              tint = MutedGold
            )
            Text(
              text = boardState.direction,
              color = MutedGold,
              style = MaterialTheme.typography.labelLarge
            )
          }
        }

        OutlinedTextField(
          value = boardState.wordInput,
          onValueChange = onWordChanged,
          enabled = isMyTurn && !boardState.isSubmitting,
          singleLine = true,
          placeholder = {
            Text(
              when {
                boardState.isBotThinking -> "LexiconBot thinking..."
                isLocalPassAndPlay -> "$activePlayerName: Type English word..."
                isMyTurn -> "Type English word..."
                else -> "Waiting for opponent..."
              }
            )
          },
          keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Characters,
            imeAction = ImeAction.Send
          ),
          keyboardActions = KeyboardActions(onSend = { if (isMyTurn) onSubmitWord() }),
          modifier = Modifier
            .weight(1f)
            .testTag("word_input_field"),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MutedGold,
            unfocusedBorderColor = SlateLight,
            focusedTextColor = WarmIvory,
            unfocusedTextColor = WarmIvory
          )
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = "Origin: Row ${boardState.selectedRow + 1}, Col ${boardState.selectedCol + 1} · Tap cell to flip H/V or drag across grid",
          style = MaterialTheme.typography.labelSmall,
          color = IvoryMuted,
          modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.size(8.dp))
        P21GoldButton(
          text = if (boardState.isSubmitting) "Playing..." else "Play Word",
          onClick = onSubmitWord,
          enabled = isMyTurn && !boardState.isSubmitting && boardState.wordInput.isNotBlank(),
          testTag = "play_word_button"
        )
      }

      if (hasTimer && remainingSeconds == 0 && !match.vsBot && (!isMyTurn || isLocalPassAndPlay)) {
        P21DangerButton(
          text = "Claim Turn Timeout Victory",
          onClick = onClaimTimeout,
          modifier = Modifier.fillMaxWidth(),
          testTag = "claim_timeout_button"
        )
      }
    } else if (match.status == "waiting") {
      Text(
        text = "Waiting for an opponent to join using room code ${match.roomCode}...",
        color = MutedGold,
        style = MaterialTheme.typography.bodyMedium
      )
    }
  }
}

@Composable
private fun PlayerScoreChip(
  avatar: String,
  name: String,
  score: Long,
  isActiveTurn: Boolean,
  subtitle: String,
  accentColor: Color,
  modifier: Modifier = Modifier
) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(12.dp),
    color = ArenaObsidian.copy(alpha = 0.72f),
    border = BorderStroke(
      width = if (isActiveTurn) 2.dp else 1.dp,
      color = if (isActiveTurn) accentColor else ArenaBorder
    )
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "$avatar $name",
          style = MaterialTheme.typography.labelLarge,
          color = ArenaTextPrimary,
          maxLines = 1
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.labelSmall,
          color = if (isActiveTurn) accentColor else ArenaTextMuted
        )
      }
      Text(
        text = score.toString(),
        style = MaterialTheme.typography.titleLarge,
        color = accentColor,
        fontWeight = FontWeight.Black
      )
    }
  }
}

@Composable
private fun MoveHistoryAndControlsSection(
  currentUserId: String,
  match: MatchRecord,
  moves: List<MoveRecord>,
  movesError: String?,
  isActualSpectator: Boolean,
  onOfferOrAcceptDraw: () -> Unit,
  onDeclineDraw: () -> Unit,
  onResign: () -> Unit,
  onOpenSummary: (String) -> Unit
) {
  val p1 = match.playerIds.getOrNull(0)
  val p2 = match.playerIds.getOrNull(1)

  P21Card(contentPadding = 16.dp) {
    Text(
      text = "MATCH STATUS",
      style = MaterialTheme.typography.labelSmall,
      color = ArenaTextMuted
    )
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Box(
        modifier = Modifier
          .size(8.dp)
          .clip(CircleShape)
          .background(if (match.status == "active") ArenaMint else ArenaViolet)
      )
      Text(
        text = if (match.status == "active") "In Progress" else match.status.replaceFirstChar { it.uppercase() },
        style = MaterialTheme.typography.titleLarge,
        color = ArenaTextPrimary
      )
    }

    Box(
      modifier = Modifier
        .fillMaxWidth()
        .padding(vertical = 4.dp)
        .background(ArenaDivider)
        .size(height = 1.dp, width = 1.dp)
    )

    listOfNotNull(
      p1?.let { Triple(it, ArenaMint, "You") },
      p2?.let { Triple(it, ArenaViolet, "Opponent") }
    ).forEach { (pid, color, fallback) ->
      val pName = match.playerNames[pid] ?: fallback
      val pScore = match.scores[pid] ?: 0L
      val isTurn = match.status == "active" && match.currentTurnPlayerId == pid
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Box(
          modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(if (color == ArenaMint) ArenaAvatarBg else ArenaVioletSoft),
          contentAlignment = Alignment.Center
        ) {
          Text(
            text = pName.firstOrNull()?.uppercase() ?: "P",
            style = MaterialTheme.typography.titleMedium,
            color = color,
            fontWeight = FontWeight.ExtraBold
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(pName, style = MaterialTheme.typography.labelLarge, color = ArenaTextPrimary)
          Text(
            text = if (isTurn) "Current turn" else "Waiting",
            style = MaterialTheme.typography.labelSmall,
            color = if (isTurn) color else ArenaTextMuted
          )
        }
        Text(
          text = pScore.toString(),
          style = MaterialTheme.typography.titleLarge,
          color = color,
          fontWeight = FontWeight.Black
        )
      }
    }
  }

  P21Card(contentPadding = 16.dp) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Column {
        Text(
          text = "MOVE HISTORY (${moves.size})",
          style = MaterialTheme.typography.labelSmall,
          color = ArenaTextMuted
        )
        Text(
          text = "Recent Activity",
          style = MaterialTheme.typography.titleLarge,
          color = ArenaTextPrimary
        )
      }
      if (match.status == "completed") {
        P21GoldButton(
          text = "Summary",
          onClick = { onOpenSummary(match.id) },
          testTag = "open_summary_button"
        )
      }
    }

    if (!movesError.isNullOrBlank()) {
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .testTag("moves_sync_error_banner"),
        shape = RoundedCornerShape(10.dp),
        color = CoralSoft,
        border = BorderStroke(1.dp, CoralDanger)
      ) {
        Text(
          text = movesError,
          style = MaterialTheme.typography.labelMedium,
          color = CoralText,
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
      }
    }

    if (moves.isEmpty() && movesError.isNullOrBlank()) {
      Text(
        "Your moves will appear here.",
        style = MaterialTheme.typography.bodyMedium,
        color = ArenaTextSecondary
      )
    } else if (moves.isNotEmpty()) {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        moves.reversed().take(12).forEach { mv ->
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = DeepNavy.copy(alpha = 0.65f),
            border = BorderStroke(1.dp, ArenaBorder)
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "${mv.word} (${mv.direction} @ ${mv.startRow + 1},${mv.startCol + 1})",
                  style = MaterialTheme.typography.labelLarge,
                  color = WarmIvory
                )
                if (mv.formedWords.isNotEmpty()) {
                  Text(
                    text = "+${mv.formedWords.joinToString(", ")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldAccent
                  )
                }
              }
              Text(
                text = "+${mv.pointsEarned}",
                style = MaterialTheme.typography.titleMedium,
                color = MutedGold,
                fontWeight = FontWeight.Bold
              )
            }
          }
        }
      }
    }
  }

  if (!isActualSpectator && match.status == "active") {
    val isLocalPassAndPlay = match.visibility == "offline" && !match.vsBot
    val activePlayerName = match.playerNames[match.currentTurnPlayerId] ?: "Player"
    P21Card(contentPadding = 16.dp) {
      Text(
        text = "MATCH CONTROLS",
        style = MaterialTheme.typography.labelSmall,
        color = ArenaTextMuted
      )
      if (isLocalPassAndPlay) {
        if (match.endOfferBy != null) {
          val otherId = match.playerIds.firstOrNull { it != match.endOfferBy }
          val otherName = otherId?.let { match.playerNames[it] } ?: "Opponent"
          P21EmeraldButton(
            text = "Accept Draw ($otherName)",
            onClick = onOfferOrAcceptDraw,
            modifier = Modifier.fillMaxWidth(),
            testTag = "accept_draw_button"
          )
          P21SecondaryButton(
            text = "Continue Playing",
            onClick = onDeclineDraw,
            modifier = Modifier.fillMaxWidth(),
            testTag = "decline_draw_button"
          )
        } else {
          P21SecondaryButton(
            text = "Propose Draw",
            onClick = onOfferOrAcceptDraw,
            modifier = Modifier.fillMaxWidth(),
            testTag = "offer_draw_button"
          )
        }
        P21DangerButton(
          text = "Resign ($activePlayerName)",
          onClick = onResign,
          modifier = Modifier.fillMaxWidth(),
          testTag = "resign_match_button"
        )
      } else {
        if (!match.vsBot) {
          if (match.endOfferBy != null && match.endOfferBy != currentUserId) {
            P21EmeraldButton(
              text = "Accept Draw Offer",
              onClick = onOfferOrAcceptDraw,
              modifier = Modifier.fillMaxWidth(),
              testTag = "accept_draw_button"
            )
          } else {
            P21SecondaryButton(
              text = if (match.endOfferBy == currentUserId) "Draw Offered (Waiting...)" else "Offer Draw",
              onClick = onOfferOrAcceptDraw,
              enabled = match.endOfferBy != currentUserId,
              modifier = Modifier.fillMaxWidth(),
              testTag = "offer_draw_button"
            )
          }
        }
        P21DangerButton(
          text = "Resign Match",
          onClick = onResign,
          modifier = Modifier.fillMaxWidth(),
          testTag = "resign_match_button"
        )
      }
    }
  }
}

@Composable
fun SummaryScreen(
  currentUserId: String,
  userState: UiState<UserPrivate?>,
  matchState: UiState<MatchRecord?>,
  onWatchReplay: (String) -> Unit,
  onNewMatch: () -> Unit,
  onGoHome: () -> Unit
) {
  val match = (matchState as? UiState.Success)?.data
  val user = (userState as? UiState.Success)?.data

  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(16.dp),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = 580.dp)
        .fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
      if (match == null) {
        P21Card {
          CircularProgressIndicator(color = MutedGold)
        }
      } else {
        val p1 = match.playerIds.getOrNull(0)
        val p2 = match.playerIds.getOrNull(1)
        val winnerHeadline = when {
          match.drawResult -> "Draw Match!"
          match.winnerId != null -> "${match.playerNames[match.winnerId] ?: "Winner"} Wins!"
          else -> "Match Completed"
        }
        val delta = match.ratingDeltas[currentUserId]

        P21Card(contentPadding = 24.dp) {
          Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Icon(
              imageVector = Icons.Default.EmojiEvents,
              contentDescription = "Match Result",
              tint = if (match.winnerId == currentUserId || match.drawResult) MutedGold else IvoryMuted,
              modifier = Modifier.size(48.dp)
            )
            Text(
              text = winnerHeadline,
              style = MaterialTheme.typography.headlineMedium,
              color = WarmIvory,
              textAlign = TextAlign.Center
            )
            Text(
              text = "Reason: ${(match.endReason ?: "completed").replace('_', ' ')}",
              style = MaterialTheme.typography.bodyMedium,
              color = IvoryMuted
            )
            if (delta != null && !match.vsBot && match.visibility != "offline") {
              val sign = if (delta >= 0) "+$delta" else "$delta"
              Text(
                text = "Rating Change: $sign (Now ${user?.rating ?: 1200L})",
                style = MaterialTheme.typography.titleMedium,
                color = MutedGold
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              if (p1 != null) {
                P21Card(modifier = Modifier.weight(1f), contentPadding = 12.dp) {
                  Text(
                    text = "${match.playerAvatars[p1] ?: "♟️"} ${match.playerNames[p1] ?: "P1"}",
                    style = MaterialTheme.typography.titleMedium,
                    color = WarmIvory
                  )
                  Text(
                    text = "${match.scores[p1] ?: 0L}",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MutedGold
                  )
                }
              }
              if (p2 != null) {
                P21Card(modifier = Modifier.weight(1f), contentPadding = 12.dp) {
                  Text(
                    text = "${match.playerAvatars[p2] ?: "♟️"} ${match.playerNames[p2] ?: "P2"}",
                    style = MaterialTheme.typography.titleMedium,
                    color = WarmIvory
                  )
                  Text(
                    text = "${match.scores[p2] ?: 0L}",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MutedGold
                  )
                }
              }
            }

            P21GoldButton(
              text = "Watch Step-by-Step Replay",
              onClick = { onWatchReplay(match.id) },
              modifier = Modifier.fillMaxWidth(),
              testTag = "summary_watch_replay_button"
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              P21SecondaryButton(
                text = "New Match",
                onClick = onNewMatch,
                modifier = Modifier.weight(1f),
                testTag = "summary_new_match_button"
              )
              P21SecondaryButton(
                text = "Home",
                onClick = onGoHome,
                modifier = Modifier.weight(1f),
                testTag = "summary_home_button"
              )
            }
          }
        }
      }
    }
  }
}

@Composable
fun ReplayScreen(
  matchState: UiState<MatchRecord?>,
  moves: List<MoveRecord>,
  replayIndex: Int,
  isPlaying: Boolean,
  onPrev: () -> Unit,
  onTogglePlay: () -> Unit,
  onNext: () -> Unit,
  backLabel: String = "History",
  onBackHistory: () -> Unit
) {
  val match = (matchState as? UiState.Success)?.data

  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(16.dp),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = 640.dp)
        .fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      if (match == null) {
        P21Card { CircularProgressIndicator(color = MutedGold) }
      } else {
        val rows = match.rows.toInt().coerceIn(4, 10)
        val cols = match.cols.toInt().coerceIn(4, 10)
        val board = P21Engine.cloneMutableBoard(P21Engine.createEmptyBoard(rows, cols))
        val clampedIdx = replayIndex.coerceIn(0, moves.size)
        for (i in 0 until clampedIdx) {
          val mv = moves[i]
          val dr = if (mv.direction == "V") 1 else 0
          val dc = if (mv.direction == "H") 1 else 0
          for (k in mv.word.indices) {
            val r = mv.startRow.toInt() + dr * k
            val c = mv.startCol.toInt() + dc * k
            if (r in 0 until rows && c in 0 until cols) {
              board[r][c] = mv.word[k].toString()
            }
          }
        }
        val activeMove = if (clampedIdx > 0) moves[clampedIdx - 1] else null

        P21Card(contentPadding = 16.dp) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "Match Replay ($clampedIdx / ${moves.size})",
              style = MaterialTheme.typography.titleLarge,
              color = WarmIvory
            )
            P21SecondaryButton(
              text = backLabel,
              onClick = onBackHistory,
              testTag = "replay_back_history_button"
            )
          }

          P21BoardGrid(
            board = board.map { it.toList() },
            selectedRow = -1,
            selectedCol = -1,
            ghostPreview = GhostPreviewResult(),
            interactive = false,
            onCellClick = { _, _ -> }
          )

          Text(
            text = if (activeMove != null) {
              "Move #${activeMove.moveNumber}: ${activeMove.word} (+${activeMove.pointsEarned} pts)"
            } else {
              "Initial Empty Board"
            },
            style = MaterialTheme.typography.bodyLarge,
            color = MutedGold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            P21SecondaryButton(
              text = "Prev",
              onClick = onPrev,
              enabled = clampedIdx > 0,
              modifier = Modifier.weight(1f),
              testTag = "replay_prev_button"
            )
            P21GoldButton(
              text = if (isPlaying) "Pause" else "Auto-Play",
              onClick = onTogglePlay,
              enabled = moves.isNotEmpty(),
              modifier = Modifier.weight(1.2f),
              testTag = "replay_autoplay_button"
            )
            P21SecondaryButton(
              text = "Next",
              onClick = onNext,
              enabled = clampedIdx < moves.size,
              modifier = Modifier.weight(1f),
              testTag = "replay_next_button"
            )
          }
        }
      }
    }
  }
}
