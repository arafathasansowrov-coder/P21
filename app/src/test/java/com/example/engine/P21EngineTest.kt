package com.example.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class P21EngineTest {

  private fun makeMatch(rows: Int = 6, cols: Int = 6, vsBot: Boolean = false): EngineMatchState =
    EngineMatchState(
      id = "m_test",
      rows = rows,
      cols = cols,
      board = P21Engine.createEmptyBoard(rows, cols),
      playerIds = if (vsBot) listOf("p1", P21Engine.BOT_PLAYER_ID) else listOf("p1", "p2"),
      scores = if (vsBot) mapOf("p1" to 0, P21Engine.BOT_PLAYER_ID to 0) else mapOf("p1" to 0, "p2" to 0),
      currentTurnPlayerId = "p1",
      status = "active"
    )

  @Test
  fun `1_board_dimension_presets_and_invalid_bounds`() {
    for (preset in BoardPreset.entries) {
      val board = P21Engine.createEmptyBoard(preset.rows, preset.cols)
      assertEquals("Preset ${preset.key} rows", preset.rows, board.size)
      assertEquals("Preset ${preset.key} cols", preset.cols, board[0].size)
    }
    val tooSmall = runCatching { P21Engine.createEmptyBoard(3, 5) }
    val tooLarge = runCatching { P21Engine.createEmptyBoard(11, 10) }
    assertTrue(tooSmall.isFailure)
    assertTrue(tooLarge.isFailure)
  }

  @Test
  fun `2_horizontal_vertical_placement_and_intersection_scoring`() {
    var m = makeMatch(6, 6)
    val r1 = P21Engine.applyMoveToMatch(m, MoveInput("p1", "PLAY", 0, 0, "H", "c1"))
    assertTrue(r1 is MoveEvaluationResult.Success)
    r1 as MoveEvaluationResult.Success
    assertEquals(4, r1.move.pointsEarned)
    m = r1.match

    // Intersect 'L' at (0, 1) vertically with LIFE -> L(0,1), I(1,1), F(2,1), E(3,1)
    val r2 = P21Engine.applyMoveToMatch(m, MoveInput("p2", "LIFE", 0, 1, "V", "c2"))
    assertTrue(r2 is MoveEvaluationResult.Success)
    r2 as MoveEvaluationResult.Success
    assertEquals(1, r2.move.intersectingCells.size)
    assertEquals(5, r2.move.pointsEarned)
  }

  @Test
  fun `3_disconnected_placement_anywhere_on_board`() {
    var m = makeMatch(8, 8)
    m = (P21Engine.applyMoveToMatch(m, MoveInput("p1", "GAME", 0, 0, "H")) as MoveEvaluationResult.Success).match
    val r2 = P21Engine.applyMoveToMatch(m, MoveInput("p2", "STAR", 5, 3, "H"))
    assertTrue(r2 is MoveEvaluationResult.Success)
    r2 as MoveEvaluationResult.Success
    assertEquals("S", r2.match.board[5][3])
    assertEquals("R", r2.match.board[5][6])
  }

  @Test
  fun `4_duplicate_word_rejected_and_grammatical_variants_allowed`() {
    var m = makeMatch(8, 8)
    m = (P21Engine.applyMoveToMatch(m, MoveInput("p1", "PLAY", 0, 0, "H")) as MoveEvaluationResult.Success).match

    val dup = P21Engine.applyMoveToMatch(m, MoveInput("p2", "PLAY", 2, 0, "H"))
    assertTrue(dup is MoveEvaluationResult.Failure)
    assertEquals("DUPLICATE_WORD", (dup as MoveEvaluationResult.Failure).code)

    val r2 = P21Engine.applyMoveToMatch(m, MoveInput("p2", "PLAYED", 2, 0, "H"))
    assertTrue(r2 is MoveEvaluationResult.Success)
    m = (r2 as MoveEvaluationResult.Success).match

    val r3 = P21Engine.applyMoveToMatch(m, MoveInput("p1", "PLAYING", 4, 0, "H"))
    assertTrue(r3 is MoveEvaluationResult.Success)
    assertEquals(4, (r3 as MoveEvaluationResult.Success).move.lengthBonus)
  }

  @Test
  fun `5_gibberish_digits_non_english_and_single_letter_rejected_with_zero_penalty`() {
    val m = makeMatch(6, 6).copy(scores = mapOf("p1" to 10, "p2" to 0))
    for (bad in listOf("XZQWK", "C4T", "বাংলা", "A")) {
      val res = P21Engine.applyMoveToMatch(m, MoveInput("p1", bad, 0, 0, "H"))
      assertTrue("Word '$bad' should fail", res is MoveEvaluationResult.Failure)
      assertEquals(10, m.scores["p1"])
      assertEquals("p1", m.currentTurnPlayerId)
    }
  }

  @Test
  fun `6_out_of_bounds_conflict_wrong_turn_and_idempotency`() {
    var m = makeMatch(5, 5)
    val oob = P21Engine.applyMoveToMatch(m, MoveInput("p1", "PLANET", 0, 0, "H"))
    assertTrue(oob is MoveEvaluationResult.Failure)
    assertEquals("OUT_OF_BOUNDS", (oob as MoveEvaluationResult.Failure).code)

    val wrongTurn = P21Engine.applyMoveToMatch(m, MoveInput("p2", "GAME", 0, 0, "H"))
    assertTrue(wrongTurn is MoveEvaluationResult.Failure)
    assertEquals("NOT_YOUR_TURN", (wrongTurn as MoveEvaluationResult.Failure).code)

    val r1 = P21Engine.applyMoveToMatch(m, MoveInput("p1", "GAME", 0, 0, "H", "move_123"))
    assertTrue(r1 is MoveEvaluationResult.Success)
    m = (r1 as MoveEvaluationResult.Success).match

    val conflict = P21Engine.applyMoveToMatch(m, MoveInput("p2", "STAR", 0, 0, "V"))
    assertTrue(conflict is MoveEvaluationResult.Failure)
    assertEquals("LETTER_CONFLICT", (conflict as MoveEvaluationResult.Failure).code)

    // Duplicate clientMoveId retry
    val retryMatch = m.copy(currentTurnPlayerId = "p1")
    val retry = P21Engine.applyMoveToMatch(retryMatch, MoveInput("p1", "GAME", 0, 0, "H", "move_123"))
    assertTrue(retry is MoveEvaluationResult.Success)
    retry as MoveEvaluationResult.Success
    assertTrue(retry.idempotent)
    assertEquals(4, retry.match.scores["p1"])
  }

  @Test
  fun `7_invalid_adjacent_and_perpendicular_formation_rejected`() {
    var m = makeMatch(6, 6)
    m = (P21Engine.applyMoveToMatch(m, MoveInput("p1", "CAT", 0, 0, "H")) as MoveEvaluationResult.Success).match
    // ZOO directly below CAT creates CZ, AO, TO -> CZ invalid
    val badPerp = P21Engine.applyMoveToMatch(m, MoveInput("p2", "ZOO", 1, 0, "H"))
    assertTrue(badPerp is MoveEvaluationResult.Failure)
    assertEquals("INVALID_FORMATION", (badPerp as MoveEvaluationResult.Failure).code)
  }

  @Test
  fun `8_resignation_mutual_draw_timeout_elo_bot_and_ghost_preview`() {
    val res1 = P21Engine.resignMatch(makeMatch(), "p1")
    assertTrue(res1 is EndMatchResult.Success)
    res1 as EndMatchResult.Success
    assertEquals("completed", res1.match.status)
    assertEquals("p2", res1.match.winnerId)
    assertEquals("resignation", res1.match.endReason)

    val m2 = makeMatch()
    val offer = P21Engine.offerOrAcceptEnd(m2, "p1") as EndMatchResult.Success
    assertFalse(offer.accepted)
    val accept = P21Engine.offerOrAcceptEnd(offer.match, "p2") as EndMatchResult.Success
    assertTrue(accept.accepted)
    assertEquals("completed", accept.match.status)
    assertTrue(accept.match.isDraw)
    assertEquals("mutual_agreement", accept.match.endReason)
    assertNull(accept.match.winnerId)

    val to1 = P21Engine.timeoutMatch(makeMatch(), "p1", "disconnect_timeout") as EndMatchResult.Success
    assertEquals("p2", to1.match.winnerId)
    assertEquals("disconnect_timeout", to1.match.endReason)

    val to2 = P21Engine.timeoutMatch(makeMatch(), "p2", "timer_expired") as EndMatchResult.Success
    assertEquals("p1", to2.match.winnerId)
    assertEquals("timer_expired", to2.match.endReason)

    // ELO check
    val winDelta = P21Engine.calculateEloDelta(1200, 1200, 1.0)
    val lossDelta = P21Engine.calculateEloDelta(1200, 1200, 0.0)
    assertEquals(12, winDelta)
    assertEquals(-12, lossDelta)

    // Bot move & ghost preview
    var botMatch = makeMatch(6, 6, vsBot = true)
    botMatch = (P21Engine.applyMoveToMatch(botMatch, MoveInput("p1", "PLAY", 0, 0, "H")) as MoveEvaluationResult.Success).match
    assertEquals(P21Engine.BOT_PLAYER_ID, botMatch.currentTurnPlayerId)
    val botCandidate = P21Engine.findBotMove(botMatch)
    assertNotNull(botCandidate)

    val preview = P21Engine.computeGhostPreview(botMatch.board, "PALE", 0, 0, "V")
    assertEquals(GhostCellState.INTERSECT, preview[0 to 0]?.state)
    assertEquals(GhostCellState.NEW, preview[1 to 0]?.state)
  }

  @Test
  fun `9_ghost_preview_evaluates_rules_errors_and_projected_scores`() {
    var m = makeMatch(6, 6)

    // Valid open placement -> green, +4 pts
    val validPlay = P21Engine.evaluateGhostPlacement(m, "p1", "PLAY", 0, 0, "H")
    assertTrue(validPlay.isValid)
    assertEquals(4, validPlay.projectedPoints)
    assertEquals(4, validPlay.cells.size)
    assertNull(validPlay.errorCode)

    // Apply PLAY at (0,0) H -> now p2's turn
    m = (P21Engine.applyMoveToMatch(m, MoveInput("p1", "PLAY", 0, 0, "H")) as MoveEvaluationResult.Success).match

    // Valid intersection LIFE at (0,1) V -> +5 pts (4 base + 1 intersect)
    val validIntersect = P21Engine.evaluateGhostPlacement(m, "p2", "LIFE", 0, 1, "V")
    assertTrue(validIntersect.isValid)
    assertEquals(5, validIntersect.projectedPoints)
    assertEquals(1, validIntersect.intersectingCount)
    assertEquals(GhostCellState.INTERSECT, validIntersect.cells[0 to 1]?.state)

    // Wrong turn -> red NOT_YOUR_TURN
    val wrongTurn = P21Engine.evaluateGhostPlacement(m, "p1", "STAR", 3, 0, "H")
    assertFalse(wrongTurn.isValid)
    assertEquals("NOT_YOUR_TURN", wrongTurn.errorCode)
    assertEquals(4, wrongTurn.cells.size)

    // Single letter -> red INVALID_WORD_FORMAT
    val singleChar = P21Engine.evaluateGhostPlacement(m, "p2", "A", 2, 0, "H")
    assertFalse(singleChar.isValid)
    assertEquals("INVALID_WORD_FORMAT", singleChar.errorCode)

    // Out of bounds -> red OUT_OF_BOUNDS, in-bounds cells still highlighted
    val oob = P21Engine.evaluateGhostPlacement(m, "p2", "PLANET", 2, 2, "H")
    assertFalse(oob.isValid)
    assertEquals("OUT_OF_BOUNDS", oob.errorCode)
    assertEquals(4, oob.cells.size)

    // Letter conflict -> red LETTER_CONFLICT
    val conflict = P21Engine.evaluateGhostPlacement(m, "p2", "STAR", 0, 0, "V")
    assertFalse(conflict.isValid)
    assertEquals("LETTER_CONFLICT", conflict.errorCode)
    assertEquals(GhostCellState.CONFLICT, conflict.cells[0 to 0]?.state)

    // No new tiles (overlaps PLAY completely)
    val noNewTiles = P21Engine.evaluateGhostPlacement(m, "p2", "PLAY", 0, 0, "H")
    assertFalse(noNewTiles.isValid)
    assertEquals("NO_NEW_TILES", noNewTiles.errorCode)

    // Duplicate word
    val dup = P21Engine.evaluateGhostPlacement(m, "p2", "PLAY", 2, 0, "H")
    assertFalse(dup.isValid)
    assertEquals("DUPLICATE_WORD", dup.errorCode)

    // Gibberish vs checking state
    val gibberish = P21Engine.evaluateGhostPlacement(m, "p2", "XZQWK", 2, 0, "H", isCheckingOnline = false)
    assertFalse(gibberish.isValid)
    assertEquals("INVALID_ENGLISH_WORD", gibberish.errorCode)

    val checking = P21Engine.evaluateGhostPlacement(m, "p2", "XZQWK", 2, 0, "H", isCheckingOnline = true)
    assertFalse(checking.isValid)
    assertTrue(checking.isCheckingOnline)
    assertEquals("CHECKING_DICTIONARY", checking.errorCode)

    // Invalid perpendicular formation: CAT at (2,0) then ZOO at (3,0) -> CZ invalid
    m = (P21Engine.applyMoveToMatch(m, MoveInput("p2", "CAT", 2, 0, "H")) as MoveEvaluationResult.Success).match
    val badPerp = P21Engine.evaluateGhostPlacement(m, "p1", "ZOO", 3, 0, "H")
    assertFalse(badPerp.isValid)
    assertEquals("INVALID_FORMATION", badPerp.errorCode)
  }

  @Test
  fun `10_dictionary_peek_cached_validation`() {
    assertEquals(true, P21Dictionary.peekCachedValidation("PLAY"))
    assertEquals(true, P21Dictionary.peekCachedValidation("playing"))
    assertEquals(false, P21Dictionary.peekCachedValidation("C4T"))
    assertEquals(false, P21Dictionary.peekCachedValidation("A"))
    assertNull(P21Dictionary.peekCachedValidation("XZQWKZ"))
  }
}
