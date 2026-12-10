package com.example.engine

import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

enum class BoardPreset(val key: String, val rows: Int, val cols: Int, val label: String) {
  PRESET_4X5("4x5", 4, 5, "Quick Blitz"),
  PRESET_5X6("5x6", 5, 6, "Compact"),
  PRESET_6X6("6x6", 6, 6, "Standard P-21"),
  PRESET_8X8("8x8", 8, 8, "Tactical"),
  PRESET_10X10("10x10", 10, 10, "Grand Board");

  companion object {
    fun fromKey(key: String): BoardPreset =
      entries.firstOrNull { it.key == key } ?: PRESET_6X6
  }
}

data class CellCoord(val row: Int, val col: Int, val letter: String)

data class EngineMove(
  val moveNumber: Int,
  val playerId: String,
  val word: String,
  val startRow: Int,
  val startCol: Int,
  val direction: String,
  val pointsEarned: Int,
  val basePoints: Int,
  val intersectionBonus: Int,
  val lengthBonus: Int,
  val formationBonus: Int,
  val formedWords: List<String>,
  val newlyPlacedCells: List<CellCoord>,
  val intersectingCells: List<CellCoord>,
  val clientMoveId: String? = null,
  val createdAtMs: Long = System.currentTimeMillis()
)

data class EngineMatchState(
  val id: String,
  val rows: Int,
  val cols: Int,
  val board: List<List<String>>,
  val playerIds: List<String>,
  val scores: Map<String, Int>,
  val currentTurnPlayerId: String,
  val status: String, // "waiting", "active", "completed"
  val winnerId: String? = null,
  val isDraw: Boolean = false,
  val endReason: String? = null,
  val endOfferBy: String? = null,
  val usedWords: List<String> = emptyList(),
  val moves: List<EngineMove> = emptyList(),
  val processedMoveIds: List<String> = emptyList()
)

data class MoveInput(
  val playerId: String,
  val word: String,
  val startRow: Int,
  val startCol: Int,
  val direction: String,
  val clientMoveId: String? = null
)

sealed interface MoveEvaluationResult {
  data class Success(
    val board: List<List<String>>,
    val move: EngineMove,
    val match: EngineMatchState,
    val idempotent: Boolean = false
  ) : MoveEvaluationResult

  data class Failure(val code: String, val error: String) : MoveEvaluationResult
}

sealed interface EndMatchResult {
  data class Success(val match: EngineMatchState, val accepted: Boolean = false) : EndMatchResult
  data class Failure(val code: String, val error: String) : EndMatchResult
}

data class BotMove(
  val word: String,
  val startRow: Int,
  val startCol: Int,
  val direction: String,
  val points: Int
)

enum class GhostCellState {
  NEW,
  INTERSECT,
  CONFLICT
}

data class GhostCell(val row: Int, val col: Int, val letter: String, val state: GhostCellState)

data class GhostPreviewResult(
  val cells: Map<Pair<Int, Int>, GhostCell> = emptyMap(),
  val isValid: Boolean = false,
  val isCheckingOnline: Boolean = false,
  val errorCode: String? = null,
  val errorMessage: String? = null,
  val projectedPoints: Int = 0,
  val formedWords: List<String> = emptyList(),
  val intersectingCount: Int = 0
)

object P21Engine {

  const val BOT_PLAYER_ID = "bot_p21"

  fun createEmptyBoard(rows: Int = 6, cols: Int = 6): List<List<String>> {
    require(rows in 4..10 && cols in 4..10) { "INVALID_BOARD_DIMENSIONS" }
    return List(rows) { List(cols) { "" } }
  }

  fun boardToFlatCells(board: List<List<String>>): List<String> = board.flatten()

  fun flatCellsToBoard(cells: List<String>, rows: Int, cols: Int): List<List<String>> {
    if (cells.size != rows * cols) return createEmptyBoard(rows, cols)
    return List(rows) { r ->
      List(cols) { c -> cells[r * cols + c] }
    }
  }

  fun cloneMutableBoard(board: List<List<String>>): MutableList<MutableList<String>> =
    board.map { it.toMutableList() }.toMutableList()

  fun countEmptyCells(board: List<List<String>>): Int {
    var empty = 0
    for (row in board) {
      for (cell in row) {
        if (cell.isEmpty()) empty++
      }
    }
    return empty
  }

  private data class ContiguousWord(
    val word: String,
    val startRow: Int,
    val startCol: Int,
    val cells: List<CellCoord>
  )

  private fun getContiguousWord(
    board: List<List<String>>,
    row: Int,
    col: Int,
    dr: Int,
    dc: Int
  ): ContiguousWord {
    val rows = board.size
    val cols = board[0].size
    var r = row
    var c = col
    while (r - dr in 0 until rows && c - dc in 0 until cols && board[r - dr][c - dc].isNotEmpty()) {
      r -= dr
      c -= dc
    }
    val startRow = r
    val startCol = c
    val letters = StringBuilder()
    val cells = mutableListOf<CellCoord>()
    while (r in 0 until rows && c in 0 until cols && board[r][c].isNotEmpty()) {
      val ch = board[r][c]
      letters.append(ch)
      cells.add(CellCoord(r, c, ch))
      r += dr
      c += dc
    }
    return ContiguousWord(letters.toString(), startRow, startCol, cells)
  }

  fun evaluateMove(
    match: EngineMatchState,
    input: MoveInput,
    wordValidator: (String) -> Boolean = P21Dictionary::validateEnglishWord
  ): MoveEvaluationResult {
    if (match.status != "active") {
      return MoveEvaluationResult.Failure("MATCH_NOT_ACTIVE", "Match is not active.")
    }
    if (match.currentTurnPlayerId != input.playerId) {
      return MoveEvaluationResult.Failure("NOT_YOUR_TURN", "It is not your turn.")
    }
    if (!input.clientMoveId.isNullOrBlank() && match.processedMoveIds.contains(input.clientMoveId)) {
      val existing = match.moves.firstOrNull { it.clientMoveId == input.clientMoveId }
        ?: EngineMove(
          moveNumber = match.moves.size,
          playerId = input.playerId,
          word = input.word.trim().uppercase(),
          startRow = input.startRow,
          startCol = input.startCol,
          direction = input.direction.uppercase(),
          pointsEarned = 0,
          basePoints = 0,
          intersectionBonus = 0,
          lengthBonus = 0,
          formationBonus = 0,
          formedWords = emptyList(),
          newlyPlacedCells = emptyList(),
          intersectingCells = emptyList(),
          clientMoveId = input.clientMoveId
        )
      return MoveEvaluationResult.Success(match.board, existing, match, idempotent = true)
    }

    val normalizedWord = input.word.trim().uppercase()
    if (!Regex("^[A-Z]{2,}$").matches(normalizedWord)) {
      return MoveEvaluationResult.Failure(
        "INVALID_WORD_FORMAT",
        "Word must contain at least 2 English letters (A–Z only)."
      )
    }
    if (!wordValidator(normalizedWord)) {
      return MoveEvaluationResult.Failure(
        "INVALID_ENGLISH_WORD",
        "\"$normalizedWord\" is not a valid English word."
      )
    }

    val dir = input.direction.ifBlank { "H" }.uppercase()
    if (dir != "H" && dir != "V") {
      return MoveEvaluationResult.Failure("INVALID_DIRECTION", "Direction must be H or V.")
    }

    val rows = match.rows
    val cols = match.cols
    if (input.startRow < 0 || input.startCol < 0) {
      return MoveEvaluationResult.Failure("OUT_OF_BOUNDS", "Start coordinates are out of bounds.")
    }

    val dr = if (dir == "V") 1 else 0
    val dc = if (dir == "H") 1 else 0
    val endRow = input.startRow + dr * (normalizedWord.length - 1)
    val endCol = input.startCol + dc * (normalizedWord.length - 1)
    if (endRow >= rows || endCol >= cols) {
      return MoveEvaluationResult.Failure("OUT_OF_BOUNDS", "Word extends beyond board boundaries.")
    }

    val usedWords = match.usedWords.map { it.uppercase() }.toSet()
    if (usedWords.contains(normalizedWord)) {
      return MoveEvaluationResult.Failure(
        "DUPLICATE_WORD",
        "\"$normalizedWord\" has already been played in this match."
      )
    }

    val board = cloneMutableBoard(match.board)
    val newlyPlacedCells = mutableListOf<CellCoord>()
    val intersectingCells = mutableListOf<CellCoord>()

    for (i in normalizedWord.indices) {
      val r = input.startRow + dr * i
      val c = input.startCol + dc * i
      val ch = normalizedWord[i].toString()
      val existing = board[r][c]
      if (existing.isNotEmpty() && existing != ch) {
        return MoveEvaluationResult.Failure(
          "LETTER_CONFLICT",
          "Letter conflict at (${r + 1}, ${c + 1}): \"$existing\" cannot be overwritten by \"$ch\"."
        )
      }
      if (existing == ch) {
        intersectingCells.add(CellCoord(r, c, ch))
      } else {
        board[r][c] = ch
        newlyPlacedCells.add(CellCoord(r, c, ch))
      }
    }

    if (newlyPlacedCells.isEmpty()) {
      return MoveEvaluationResult.Failure(
        "NO_NEW_TILES",
        "You must place at least one new letter on the board."
      )
    }

    // Validate primary contiguous line (extensions)
    val formedWords = mutableListOf<String>()
    val primaryLine = getContiguousWord(board, input.startRow, input.startCol, dr, dc)
    if (primaryLine.word.length > normalizedWord.length) {
      if (!wordValidator(primaryLine.word)) {
        return MoveEvaluationResult.Failure(
          "INVALID_FORMATION",
          "Adjacent extension forms invalid word \"${primaryLine.word}\"."
        )
      }
      formedWords.add(primaryLine.word)
    }

    // Validate perpendicular formations caused by newly placed tiles
    val perpDr = if (dir == "H") 1 else 0
    val perpDc = if (dir == "H") 0 else 1
    for (cell in newlyPlacedCells) {
      val perp = getContiguousWord(board, cell.row, cell.col, perpDr, perpDc)
      if (perp.word.length >= 2) {
        if (!wordValidator(perp.word)) {
          return MoveEvaluationResult.Failure(
            "INVALID_FORMATION",
            "Perpendicular placement forms invalid word \"${perp.word}\"."
          )
        }
        formedWords.add(perp.word)
      }
    }

    // Scoring
    val basePoints = normalizedWord.length
    val intersectionBonus = intersectingCells.size
    val lengthBonus = when {
      normalizedWord.length >= 7 -> 4
      normalizedWord.length >= 5 -> 2
      else -> 0
    }
    val formationBonus = formedWords.sumOf { it.length }
    val pointsEarned = basePoints + intersectionBonus + lengthBonus + formationBonus

    val move = EngineMove(
      moveNumber = match.moves.size + 1,
      playerId = input.playerId,
      word = normalizedWord,
      startRow = input.startRow,
      startCol = input.startCol,
      direction = dir,
      pointsEarned = pointsEarned,
      basePoints = basePoints,
      intersectionBonus = intersectionBonus,
      lengthBonus = lengthBonus,
      formationBonus = formationBonus,
      formedWords = formedWords,
      newlyPlacedCells = newlyPlacedCells,
      intersectingCells = intersectingCells,
      clientMoveId = input.clientMoveId
    )

    val immutableBoard = board.map { it.toList() }
    return MoveEvaluationResult.Success(immutableBoard, move, match, idempotent = false)
  }

  fun applyMoveToMatch(
    match: EngineMatchState,
    input: MoveInput,
    wordValidator: (String) -> Boolean = P21Dictionary::validateEnglishWord
  ): MoveEvaluationResult {
    val result = evaluateMove(match, input, wordValidator)
    if (result !is MoveEvaluationResult.Success || result.idempotent) {
      return result
    }

    val updatedScores = match.scores.toMutableMap().apply {
      this[input.playerId] = (this[input.playerId] ?: 0) + result.move.pointsEarned
    }
    val nextPlayer = match.playerIds.firstOrNull { it != input.playerId } ?: match.currentTurnPlayerId
    val updatedUsedWords = match.usedWords + result.move.word + result.move.formedWords
    val updatedMoves = match.moves + result.move
    val updatedProcessedIds = if (!input.clientMoveId.isNullOrBlank()) {
      match.processedMoveIds + input.clientMoveId
    } else {
      match.processedMoveIds
    }

    var updatedMatch = match.copy(
      board = result.board,
      scores = updatedScores,
      usedWords = updatedUsedWords,
      moves = updatedMoves,
      processedMoveIds = updatedProcessedIds,
      endOfferBy = null,
      currentTurnPlayerId = nextPlayer
    )

    if (countEmptyCells(updatedMatch.board) == 0) {
      updatedMatch = finalizeMatchByScore(updatedMatch, "board_full")
    }

    return MoveEvaluationResult.Success(result.board, result.move, updatedMatch, idempotent = false)
  }

  fun finalizeMatchByScore(match: EngineMatchState, reason: String = "board_full"): EngineMatchState {
    val p1 = match.playerIds.getOrNull(0)
    val p2 = match.playerIds.getOrNull(1)
    val s1 = if (p1 != null) (match.scores[p1] ?: 0) else 0
    val s2 = if (p2 != null) (match.scores[p2] ?: 0) else 0
    return if (s1 == s2) {
      match.copy(status = "completed", endReason = reason, isDraw = true, winnerId = null)
    } else {
      match.copy(
        status = "completed",
        endReason = reason,
        isDraw = false,
        winnerId = if (s1 > s2) p1 else p2
      )
    }
  }

  fun resignMatch(match: EngineMatchState, playerId: String): EndMatchResult {
    if (match.status != "active") {
      return EndMatchResult.Failure("MATCH_NOT_ACTIVE", "Match is not active.")
    }
    if (!match.playerIds.contains(playerId)) {
      return EndMatchResult.Failure("NOT_A_PLAYER", "Only match participants can resign.")
    }
    val opponentId = match.playerIds.firstOrNull { it != playerId }
    val updated = match.copy(
      status = "completed",
      endReason = "resignation",
      winnerId = opponentId,
      isDraw = false
    )
    return EndMatchResult.Success(updated)
  }

  fun offerOrAcceptEnd(match: EngineMatchState, playerId: String): EndMatchResult {
    if (match.status != "active") {
      return EndMatchResult.Failure("MATCH_NOT_ACTIVE", "Match is not active.")
    }
    if (!match.playerIds.contains(playerId)) {
      return EndMatchResult.Failure("NOT_A_PLAYER", "Only match participants can offer or accept a draw.")
    }
    if (match.endOfferBy.isNullOrBlank()) {
      return EndMatchResult.Success(match.copy(endOfferBy = playerId), accepted = false)
    }
    if (match.endOfferBy == playerId) {
      return EndMatchResult.Failure(
        "ALREADY_OFFERED",
        "You already offered to end the match. Waiting for opponent."
      )
    }
    val updated = match.copy(
      status = "completed",
      endReason = "mutual_agreement",
      isDraw = true,
      winnerId = null,
      endOfferBy = null
    )
    return EndMatchResult.Success(updated, accepted = true)
  }

  fun timeoutMatch(
    match: EngineMatchState,
    timedOutPlayerId: String? = null,
    reason: String = "timeout"
  ): EndMatchResult {
    if (match.status != "active") {
      return EndMatchResult.Failure("MATCH_NOT_ACTIVE", "Match is not active.")
    }
    val target = timedOutPlayerId ?: match.currentTurnPlayerId
    if (!match.playerIds.contains(target)) {
      return EndMatchResult.Failure("NOT_A_PLAYER", "Invalid timed out player.")
    }
    val winnerId = match.playerIds.firstOrNull { it != target }
    val updated = match.copy(
      status = "completed",
      endReason = reason,
      winnerId = winnerId,
      isDraw = false
    )
    return EndMatchResult.Success(updated)
  }

  fun calculateEloDelta(ratingA: Int, ratingB: Int, scoreA: Double, kFactor: Int = 24): Int {
    val expectedA = 1.0 / (1.0 + 10.0.pow((ratingB - ratingA) / 400.0))
    return (kFactor * (scoreA - expectedA)).roundToInt()
  }

  fun findBotMove(match: EngineMatchState, botPlayerId: String = BOT_PLAYER_ID): BotMove? {
    if (match.status != "active" || match.currentTurnPlayerId != botPlayerId) return null
    val maxDim = max(match.rows, match.cols)
    val words = P21Dictionary.getAllBaseWords()
      .filter { it.length in 3..maxDim }
      .sortedByDescending { it.length }

    val candidates = mutableListOf<Pair<Int, Int>>()
    for (r in 0 until match.rows) {
      for (c in 0 until match.cols) {
        candidates.add(r to c)
      }
    }
    candidates.shuffle()

    val dirs = listOf("H", "V")
    var best: BotMove? = null
    val wordSample = words.take(220)
    val posSample = candidates.take(22)

    for (word in wordSample) {
      for (dir in dirs) {
        for ((r, c) in posSample) {
          val res = evaluateMove(
            match,
            MoveInput(
              playerId = botPlayerId,
              word = word,
              startRow = r,
              startCol = c,
              direction = dir
            )
          )
          if (res is MoveEvaluationResult.Success) {
            if (best == null || res.move.pointsEarned > best.points) {
              best = BotMove(word, r, c, dir, res.move.pointsEarned)
              if (best.points >= 7) return best
            }
          }
        }
      }
    }

    // Fallback full scan on short words if random sample found nothing
    if (best == null) {
      val shortWords = words.filter { it.length <= 4 }.take(120)
      for (word in shortWords) {
        for (dir in dirs) {
          for ((r, c) in candidates) {
            val res = evaluateMove(
              match,
              MoveInput(botPlayerId, word, r, c, dir)
            )
            if (res is MoveEvaluationResult.Success) {
              return BotMove(word, r, c, dir, res.move.pointsEarned)
            }
          }
        }
      }
    }

    return best
  }

  fun computeGhostPreview(
    board: List<List<String>>,
    word: String,
    startRow: Int,
    startCol: Int,
    direction: String
  ): Map<Pair<Int, Int>, GhostCell> {
    val clean = word.trim().uppercase()
    if (clean.isEmpty()) return emptyMap()
    val rows = board.size
    val cols = board.firstOrNull()?.size ?: 0
    val dr = if (direction == "V") 1 else 0
    val dc = if (direction == "H") 1 else 0
    val result = mutableMapOf<Pair<Int, Int>, GhostCell>()
    for (i in clean.indices) {
      val r = startRow + dr * i
      val c = startCol + dc * i
      if (r in 0 until rows && c in 0 until cols) {
        val existing = board[r][c]
        val ch = clean[i].toString()
        val state = when {
          existing.isEmpty() -> GhostCellState.NEW
          existing == ch -> GhostCellState.INTERSECT
          else -> GhostCellState.CONFLICT
        }
        result[r to c] = GhostCell(r, c, ch, state)
      }
    }
    return result
  }

  fun evaluateGhostPlacement(
    match: EngineMatchState,
    playerId: String,
    word: String,
    startRow: Int,
    startCol: Int,
    direction: String,
    isCheckingOnline: Boolean = false,
    ignoreTurnCheck: Boolean = false,
    wordValidator: (String) -> Boolean = P21Dictionary::validateEnglishWord
  ): GhostPreviewResult {
    val clean = word.trim().uppercase()
    if (clean.isEmpty()) return GhostPreviewResult()

    val rows = match.rows
    val cols = match.cols
    val dir = direction.ifBlank { "H" }.uppercase()
    val dr = if (dir == "V") 1 else 0
    val dc = if (dir == "H") 1 else 0

    val previewCells = computeGhostPreview(match.board, clean, startRow, startCol, dir)

    fun fail(
      code: String,
      message: String,
      checking: Boolean = false
    ): GhostPreviewResult = GhostPreviewResult(
      cells = previewCells,
      isValid = false,
      isCheckingOnline = checking,
      errorCode = code,
      errorMessage = message
    )

    if (match.status != "active") {
      return fail("MATCH_NOT_ACTIVE", "Match is not active.")
    }
    if (!ignoreTurnCheck && match.currentTurnPlayerId != playerId) {
      return fail("NOT_YOUR_TURN", "Waiting for opponent's turn.")
    }
    if (!Regex("^[A-Z]{2,}$").matches(clean)) {
      return fail("INVALID_WORD_FORMAT", "Word must be at least 2 English letters (A–Z only).")
    }
    if (dir != "H" && dir != "V") {
      return fail("INVALID_DIRECTION", "Direction must be H or V.")
    }
    val endRow = startRow + dr * (clean.length - 1)
    val endCol = startCol + dc * (clean.length - 1)
    if (startRow < 0 || startCol < 0 || endRow >= rows || endCol >= cols) {
      return fail("OUT_OF_BOUNDS", "Word extends beyond the ${rows}×${cols} board.")
    }

    val board = cloneMutableBoard(match.board)
    val newlyPlacedCells = mutableListOf<CellCoord>()
    val intersectingCells = mutableListOf<CellCoord>()

    for (i in clean.indices) {
      val r = startRow + dr * i
      val c = startCol + dc * i
      val ch = clean[i].toString()
      val existing = board[r][c]
      if (existing.isNotEmpty() && existing != ch) {
        return fail(
          "LETTER_CONFLICT",
          "Conflict at (${r + 1}, ${c + 1}): \"$existing\" cannot become \"$ch\"."
        )
      }
      if (existing == ch) {
        intersectingCells.add(CellCoord(r, c, ch))
      } else {
        board[r][c] = ch
        newlyPlacedCells.add(CellCoord(r, c, ch))
      }
    }

    if (newlyPlacedCells.isEmpty()) {
      return fail("NO_NEW_TILES", "Must place at least one new letter on the board.")
    }

    val usedWords = match.usedWords.map { it.uppercase() }.toSet()
    if (usedWords.contains(clean)) {
      return fail("DUPLICATE_WORD", "\"$clean\" has already been played in this match.")
    }

    if (!wordValidator(clean)) {
      return if (isCheckingOnline) {
        fail("CHECKING_DICTIONARY", "Checking English dictionary for \"$clean\"...", checking = true)
      } else {
        fail("INVALID_ENGLISH_WORD", "\"$clean\" is not a valid English word.")
      }
    }

    val formedWords = mutableListOf<String>()
    val primaryLine = getContiguousWord(board, startRow, startCol, dr, dc)
    if (primaryLine.word.length > clean.length) {
      if (!wordValidator(primaryLine.word)) {
        return fail(
          "INVALID_FORMATION",
          "Adjacent extension forms invalid word \"${primaryLine.word}\"."
        )
      }
      formedWords.add(primaryLine.word)
    }

    val perpDr = if (dir == "H") 1 else 0
    val perpDc = if (dir == "H") 0 else 1
    for (cell in newlyPlacedCells) {
      val perp = getContiguousWord(board, cell.row, cell.col, perpDr, perpDc)
      if (perp.word.length >= 2) {
        if (!wordValidator(perp.word)) {
          return fail(
            "INVALID_FORMATION",
            "Perpendicular placement forms invalid word \"${perp.word}\"."
          )
        }
        formedWords.add(perp.word)
      }
    }

    val basePoints = clean.length
    val intersectionBonus = intersectingCells.size
    val lengthBonus = when {
      clean.length >= 7 -> 4
      clean.length >= 5 -> 2
      else -> 0
    }
    val formationBonus = formedWords.sumOf { it.length }
    val projectedPoints = basePoints + intersectionBonus + lengthBonus + formationBonus

    return GhostPreviewResult(
      cells = previewCells,
      isValid = true,
      isCheckingOnline = false,
      errorCode = null,
      errorMessage = null,
      projectedPoints = projectedPoints,
      formedWords = formedWords,
      intersectingCount = intersectionBonus
    )
  }
}
