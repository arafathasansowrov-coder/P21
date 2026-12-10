package com.example.data

import com.example.engine.BoardPreset
import com.example.engine.EndMatchResult
import com.example.engine.MoveEvaluationResult
import com.example.engine.MoveInput
import com.example.engine.P21Dictionary
import com.example.engine.P21Engine
import java.util.UUID

data class LocalOfflineMatch(
  val match: MatchRecord,
  val moves: List<MoveRecord> = emptyList(),
  val updatedAtMs: Long = System.currentTimeMillis()
)

data class OfflineSubmitSuccess(
  val bundle: LocalOfflineMatch,
  val move: MoveRecord
)

data class OfflineBotTurnResult(
  val bundle: LocalOfflineMatch,
  val move: MoveRecord?
)

object LocalPassAndPlayStore {

  fun createMatch(
    preset: BoardPreset,
    player1Name: String,
    player2Name: String,
    player1Id: String = "local_p1",
    player1Avatar: String = "♟️",
    player2Avatar: String = "🦊",
    turnTimerSec: Long = 0L,
    vsBot: Boolean = false
  ): LocalOfflineMatch {
    val cleanP1 = player1Name.trim().ifBlank { "Player 1" }.take(20)
    val cleanP2 = if (vsBot) "LexiconBot" else player2Name.trim().ifBlank { "Player 2" }.take(20)
    val p1Id = player1Id.ifBlank { "local_p1" }
    val p2Id = if (vsBot) {
      P21Engine.BOT_PLAYER_ID
    } else if (p1Id == "local_p2") {
      "local_p2_alt"
    } else {
      "local_p2"
    }
    val p2Avatar = if (vsBot) "🤖" else player2Avatar.ifBlank { "🦊" }
    val now = System.currentTimeMillis()
    val matchId = "local_${UUID.randomUUID().toString().replace("-", "").take(10)}"
    val emptyGrid = P21Engine.createEmptyBoard(preset.rows, preset.cols)

    val match = MatchRecord(
      id = matchId,
      roomCode = if (vsBot) "BOT" else "1V1",
      visibility = "offline",
      allowSpectators = false,
      rows = preset.rows.toLong(),
      cols = preset.cols.toLong(),
      boardCells = P21Engine.boardToFlatCells(emptyGrid),
      playerIds = listOf(p1Id, p2Id),
      playerNames = mapOf(p1Id to cleanP1, p2Id to cleanP2),
      playerAvatars = mapOf(p1Id to player1Avatar.ifBlank { "♟️" }, p2Id to p2Avatar),
      playerRatings = emptyMap(),
      spectatorIds = emptyList(),
      scores = mapOf(p1Id to 0L, p2Id to 0L),
      currentTurnPlayerId = p1Id,
      status = "active",
      winnerId = null,
      drawResult = false,
      endReason = null,
      endOfferBy = null,
      turnTimerSec = turnTimerSec.coerceAtLeast(0L),
      turnStartedAtMs = now,
      vsBot = vsBot,
      moveCount = 0L,
      usedWords = emptyList(),
      processedMoveIds = emptyList(),
      ratingDeltas = emptyMap(),
      createdBy = p1Id
    )
    return LocalOfflineMatch(match = match, moves = emptyList(), updatedAtMs = now)
  }

  suspend fun submitMove(
    bundle: LocalOfflineMatch,
    word: String,
    startRow: Int,
    startCol: Int,
    direction: String,
    clientMoveId: String? = null
  ): Result<OfflineSubmitSuccess> {
    val cleanWord = word.trim().uppercase()
    if (!Regex("^[A-Z]{2,}$").matches(cleanWord)) {
      return Result.failure(IllegalArgumentException("Word must contain at least 2 English letters (A–Z only)."))
    }
    val validWord = P21Dictionary.validateEnglishWordAsync(cleanWord, allowOnlineFallback = true)
    if (!validWord) {
      return Result.failure(IllegalArgumentException("\"$cleanWord\" is not a valid English word."))
    }
    return submitMoveSync(
      bundle = bundle,
      word = cleanWord,
      startRow = startRow,
      startCol = startCol,
      direction = direction,
      clientMoveId = clientMoveId
    )
  }

  fun submitMoveSync(
    bundle: LocalOfflineMatch,
    word: String,
    startRow: Int,
    startCol: Int,
    direction: String,
    clientMoveId: String? = null,
    wordValidator: (String) -> Boolean = P21Dictionary::validateEnglishWord
  ): Result<OfflineSubmitSuccess> {
    val match = bundle.match
    val actorId = match.currentTurnPlayerId
    val engineState = match.toEngineState(bundle.moves)
    val eval = P21Engine.applyMoveToMatch(
      match = engineState,
      input = MoveInput(
        playerId = actorId,
        word = word,
        startRow = startRow,
        startCol = startCol,
        direction = direction,
        clientMoveId = clientMoveId
      ),
      wordValidator = wordValidator
    )
    if (eval is MoveEvaluationResult.Failure) {
      return Result.failure(IllegalArgumentException(eval.error))
    }
    eval as MoveEvaluationResult.Success
    val updatedEngine = eval.match
    val now = System.currentTimeMillis()
    val newMoveRecord = MoveRecord(
      id = eval.move.moveNumber.toString(),
      moveNumber = eval.move.moveNumber.toLong(),
      playerId = eval.move.playerId,
      word = eval.move.word,
      startRow = eval.move.startRow.toLong(),
      startCol = eval.move.startCol.toLong(),
      direction = eval.move.direction,
      pointsEarned = eval.move.pointsEarned.toLong(),
      basePoints = eval.move.basePoints.toLong(),
      intersectionBonus = eval.move.intersectionBonus.toLong(),
      lengthBonus = eval.move.lengthBonus.toLong(),
      formationBonus = eval.move.formationBonus.toLong(),
      formedWords = eval.move.formedWords,
      clientMoveId = eval.move.clientMoveId,
      visibility = "offline",
      playerIds = match.playerIds
    )

    val updatedMatch = match.copy(
      boardCells = P21Engine.boardToFlatCells(updatedEngine.board),
      scores = updatedEngine.scores.mapValues { it.value.toLong() },
      currentTurnPlayerId = updatedEngine.currentTurnPlayerId,
      status = updatedEngine.status,
      winnerId = updatedEngine.winnerId,
      drawResult = updatedEngine.isDraw,
      endReason = updatedEngine.endReason,
      endOfferBy = null,
      turnStartedAtMs = now,
      moveCount = updatedEngine.moves.size.toLong(),
      usedWords = updatedEngine.usedWords,
      processedMoveIds = updatedEngine.processedMoveIds
    )
    val updatedMoves = if (eval.idempotent) bundle.moves else bundle.moves + newMoveRecord
    val updatedBundle = LocalOfflineMatch(
      match = updatedMatch,
      moves = updatedMoves,
      updatedAtMs = now
    )
    return Result.success(OfflineSubmitSuccess(updatedBundle, newMoveRecord))
  }

  fun submitBotMove(bundle: LocalOfflineMatch): Result<OfflineBotTurnResult> {
    val match = bundle.match
    if (!match.vsBot || match.status != "active" || match.currentTurnPlayerId != P21Engine.BOT_PLAYER_ID) {
      return Result.failure(IllegalStateException("Not LexiconBot's turn."))
    }
    val botMove = P21Engine.findBotMove(match.toEngineState(bundle.moves), P21Engine.BOT_PLAYER_ID)
    if (botMove == null) {
      val endRes = P21Engine.timeoutMatch(
        match = match.toEngineState(bundle.moves),
        timedOutPlayerId = P21Engine.BOT_PLAYER_ID,
        reason = "no_moves"
      )
      if (endRes is EndMatchResult.Failure) {
        return Result.failure(IllegalStateException(endRes.error))
      }
      endRes as EndMatchResult.Success
      val now = System.currentTimeMillis()
      val endedMatch = match.copy(
        status = endRes.match.status,
        winnerId = endRes.match.winnerId,
        drawResult = endRes.match.isDraw,
        endReason = endRes.match.endReason,
        endOfferBy = null
      )
      return Result.success(OfflineBotTurnResult(bundle.copy(match = endedMatch, updatedAtMs = now), null))
    }

    return submitMoveSync(
      bundle = bundle,
      word = botMove.word,
      startRow = botMove.startRow,
      startCol = botMove.startCol,
      direction = botMove.direction,
      clientMoveId = "local_bot_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}"
    ).map { OfflineBotTurnResult(it.bundle, it.move) }
  }

  fun resignActivePlayer(bundle: LocalOfflineMatch): Result<LocalOfflineMatch> {
    val match = bundle.match
    val actorId = if (match.vsBot) {
      match.playerIds.firstOrNull { it != P21Engine.BOT_PLAYER_ID } ?: match.currentTurnPlayerId
    } else {
      match.currentTurnPlayerId
    }
    val res = P21Engine.resignMatch(match.toEngineState(bundle.moves), actorId)
    if (res is EndMatchResult.Failure) {
      return Result.failure(IllegalStateException(res.error))
    }
    res as EndMatchResult.Success
    val now = System.currentTimeMillis()
    val updated = match.copy(
      status = res.match.status,
      winnerId = res.match.winnerId,
      drawResult = res.match.isDraw,
      endReason = res.match.endReason,
      endOfferBy = null
    )
    return Result.success(bundle.copy(match = updated, updatedAtMs = now))
  }

  fun offerOrAcceptDraw(bundle: LocalOfflineMatch): Result<Pair<LocalOfflineMatch, Boolean>> {
    val match = bundle.match
    if (match.vsBot) {
      return Result.failure(IllegalStateException("Draw offers are not available vs LexiconBot."))
    }
    val responderId = if (match.endOfferBy.isNullOrBlank()) {
      match.currentTurnPlayerId
    } else {
      match.playerIds.firstOrNull { it != match.endOfferBy } ?: match.currentTurnPlayerId
    }
    val res = P21Engine.offerOrAcceptEnd(match.toEngineState(bundle.moves), responderId)
    if (res is EndMatchResult.Failure) {
      return Result.failure(IllegalStateException(res.error))
    }
    res as EndMatchResult.Success
    val now = System.currentTimeMillis()
    val updated = match.copy(
      status = res.match.status,
      winnerId = res.match.winnerId,
      drawResult = res.match.isDraw,
      endReason = res.match.endReason,
      endOfferBy = res.match.endOfferBy
    )
    return Result.success(bundle.copy(match = updated, updatedAtMs = now) to res.accepted)
  }

  fun declineDraw(bundle: LocalOfflineMatch): LocalOfflineMatch {
    if (bundle.match.endOfferBy == null) return bundle
    return bundle.copy(
      match = bundle.match.copy(endOfferBy = null),
      updatedAtMs = System.currentTimeMillis()
    )
  }

  fun claimTimeout(bundle: LocalOfflineMatch): Result<LocalOfflineMatch> {
    val match = bundle.match
    if (match.turnTimerSec <= 0L) {
      return Result.failure(IllegalStateException("This offline match has no turn timer."))
    }
    val res = P21Engine.timeoutMatch(
      match = match.toEngineState(bundle.moves),
      timedOutPlayerId = match.currentTurnPlayerId,
      reason = "timer_expired"
    )
    if (res is EndMatchResult.Failure) {
      return Result.failure(IllegalStateException(res.error))
    }
    res as EndMatchResult.Success
    val now = System.currentTimeMillis()
    val updated = match.copy(
      status = res.match.status,
      winnerId = res.match.winnerId,
      drawResult = res.match.isDraw,
      endReason = res.match.endReason,
      endOfferBy = null
    )
    return Result.success(bundle.copy(match = updated, updatedAtMs = now))
  }
}
