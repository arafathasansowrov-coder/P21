package com.example.data

import com.example.engine.BoardPreset
import com.example.engine.P21Engine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalPassAndPlayStoreTest {

  @Test
  fun `1_createMatch_initializes_offline_pass_and_play_state`() {
    val bundle = LocalPassAndPlayStore.createMatch(
      preset = BoardPreset.PRESET_4X5,
      player1Name = "Alice",
      player2Name = "Bob",
      turnTimerSec = 0L
    )
    val match = bundle.match
    assertTrue(match.id.startsWith("local_"))
    assertEquals("offline", match.visibility)
    assertEquals("active", match.status)
    assertFalse(match.allowSpectators)
    assertFalse(match.vsBot)
    assertEquals(4L, match.rows)
    assertEquals(5L, match.cols)
    assertEquals(0L, match.turnTimerSec)
    assertEquals(2, match.playerIds.size)
    val p1 = match.playerIds[0]
    val p2 = match.playerIds[1]
    assertEquals("Alice", match.playerNames[p1])
    assertEquals("Bob", match.playerNames[p2])
    assertEquals(p1, match.currentTurnPlayerId)
  }

  @Test
  fun `2_alternating_turns_intersection_and_invalid_move_preserves_turn`() {
    var bundle = LocalPassAndPlayStore.createMatch(
      preset = BoardPreset.PRESET_6X6,
      player1Name = "P1",
      player2Name = "P2"
    )
    val p1 = bundle.match.playerIds[0]
    val p2 = bundle.match.playerIds[1]

    // Player 1 plays PLAY horizontally at (0, 0)
    val r1 = LocalPassAndPlayStore.submitMoveSync(bundle, "PLAY", 0, 0, "H", "m1")
    assertTrue(r1.isSuccess)
    bundle = r1.getOrThrow().bundle
    assertEquals(4L, bundle.match.scores[p1])
    assertEquals(p2, bundle.match.currentTurnPlayerId)
    assertEquals(1, bundle.moves.size)

    // Invalid duplicate move by Player 2 does not steal turn or award points
    val dup = LocalPassAndPlayStore.submitMoveSync(bundle, "PLAY", 2, 0, "H", "m_bad")
    assertTrue(dup.isFailure)
    assertEquals(p2, bundle.match.currentTurnPlayerId)
    assertEquals(0L, bundle.match.scores[p2])
    assertEquals(1, bundle.moves.size)

    // Player 2 intersects 'L' at (0, 1) vertically with LIFE -> 4 + 1 intersection = 5 pts
    val r2 = LocalPassAndPlayStore.submitMoveSync(bundle, "LIFE", 0, 1, "V", "m2")
    assertTrue(r2.isSuccess)
    bundle = r2.getOrThrow().bundle
    assertEquals(5L, bundle.match.scores[p2])
    assertEquals(p1, bundle.match.currentTurnPlayerId)
    assertEquals(2, bundle.moves.size)
  }

  @Test
  fun `3_two_step_draw_offer_decline_and_accept`() {
    var bundle = LocalPassAndPlayStore.createMatch(
      preset = BoardPreset.PRESET_6X6,
      player1Name = "Alice",
      player2Name = "Bob"
    )
    val p1 = bundle.match.playerIds[0]

    val offer = LocalPassAndPlayStore.offerOrAcceptDraw(bundle)
    assertTrue(offer.isSuccess)
    val (offeredBundle, accepted1) = offer.getOrThrow()
    assertFalse(accepted1)
    assertEquals(p1, offeredBundle.match.endOfferBy)
    assertEquals("active", offeredBundle.match.status)

    val declined = LocalPassAndPlayStore.declineDraw(offeredBundle)
    assertNull(declined.match.endOfferBy)
    assertEquals("active", declined.match.status)

    val offerAgain = LocalPassAndPlayStore.offerOrAcceptDraw(declined).getOrThrow().first
    val accept = LocalPassAndPlayStore.offerOrAcceptDraw(offerAgain)
    assertTrue(accept.isSuccess)
    val (finalBundle, accepted2) = accept.getOrThrow()
    assertTrue(accepted2)
    assertEquals("completed", finalBundle.match.status)
    assertTrue(finalBundle.match.drawResult)
    assertEquals("mutual_agreement", finalBundle.match.endReason)
    assertNull(finalBundle.match.winnerId)
  }

  @Test
  fun `4_resignActivePlayer_awards_win_to_opponent`() {
    var bundle = LocalPassAndPlayStore.createMatch(
      preset = BoardPreset.PRESET_6X6,
      player1Name = "Alice",
      player2Name = "Bob"
    )
    val p1 = bundle.match.playerIds[0]
    val p2 = bundle.match.playerIds[1]

    bundle = LocalPassAndPlayStore.submitMoveSync(bundle, "STAR", 0, 0, "H").getOrThrow().bundle
    assertEquals(p2, bundle.match.currentTurnPlayerId)

    val resigned = LocalPassAndPlayStore.resignActivePlayer(bundle)
    assertTrue(resigned.isSuccess)
    val finished = resigned.getOrThrow().match
    assertEquals("completed", finished.status)
    assertEquals(p1, finished.winnerId)
    assertFalse(finished.drawResult)
    assertEquals("resignation", finished.endReason)
  }

  @Test
  fun `5_claimTimeout_fails_when_unlimited_and_succeeds_when_timed`() {
    val unlimited = LocalPassAndPlayStore.createMatch(
      preset = BoardPreset.PRESET_6X6,
      player1Name = "Alice",
      player2Name = "Bob",
      turnTimerSec = 0L
    )
    assertTrue(LocalPassAndPlayStore.claimTimeout(unlimited).isFailure)

    val timed = LocalPassAndPlayStore.createMatch(
      preset = BoardPreset.PRESET_6X6,
      player1Name = "Alice",
      player2Name = "Bob",
      turnTimerSec = 45L
    )
    val p2 = timed.match.playerIds[1]
    val timeoutRes = LocalPassAndPlayStore.claimTimeout(timed)
    assertTrue(timeoutRes.isSuccess)
    val finished = timeoutRes.getOrThrow().match
    assertEquals("completed", finished.status)
    assertEquals(p2, finished.winnerId)
    assertEquals("timer_expired", finished.endReason)
  }

  @Test
  fun `6_board_full_completion_determines_winner`() {
    var bundle = LocalPassAndPlayStore.createMatch(
      preset = BoardPreset.PRESET_4X5,
      player1Name = "Alice",
      player2Name = "Bob"
    )
    val p2 = bundle.match.playerIds[1]

    val rowsWords = listOf("APPLE", "BRAVE", "CRISP", "STONE")
    rowsWords.forEachIndexed { rowIdx, word ->
      val res = LocalPassAndPlayStore.submitMoveSync(
        bundle = bundle,
        word = word,
        startRow = rowIdx,
        startCol = 0,
        direction = "H",
        wordValidator = { true }
      )
      assertTrue("Row $rowIdx failed", res.isSuccess)
      bundle = res.getOrThrow().bundle
    }

    val match = bundle.match
    assertEquals("completed", match.status)
    assertEquals("board_full", match.endReason)
    assertFalse(match.drawResult)
    // Last player (P2) gets huge formation bonuses on rows 1 & 3
    assertEquals(p2, match.winnerId)
  }

  @Test
  fun `7_offline_bot_mode_initializes_plays_move_disallows_draw_and_supports_resign`() {
    var bundle = LocalPassAndPlayStore.createMatch(
      preset = BoardPreset.PRESET_6X6,
      player1Name = "SoloPlayer",
      player2Name = "Ignored",
      turnTimerSec = 0L,
      vsBot = true
    )
    val match = bundle.match
    assertEquals("offline", match.visibility)
    assertEquals("BOT", match.roomCode)
    assertTrue(match.vsBot)
    assertEquals(P21Engine.BOT_PLAYER_ID, match.playerIds[1])
    assertEquals("LexiconBot", match.playerNames[P21Engine.BOT_PLAYER_ID])
    val p1 = match.playerIds[0]
    assertEquals(p1, match.currentTurnPlayerId)

    // Draw offers are disallowed in offline bot mode
    assertTrue(LocalPassAndPlayStore.offerOrAcceptDraw(bundle).isFailure)

    // Human plays STAR
    bundle = LocalPassAndPlayStore.submitMoveSync(bundle, "STAR", 0, 0, "H").getOrThrow().bundle
    assertEquals(P21Engine.BOT_PLAYER_ID, bundle.match.currentTurnPlayerId)

    // LexiconBot plays a valid move and returns turn to human
    val botResult = LocalPassAndPlayStore.submitBotMove(bundle)
    assertTrue(botResult.isSuccess)
    val botTurn = botResult.getOrThrow()
    assertNotNull(botTurn.move)
    bundle = botTurn.bundle
    assertEquals(2, bundle.moves.size)
    assertTrue((bundle.match.scores[P21Engine.BOT_PLAYER_ID] ?: 0L) > 0L)
    assertEquals(p1, bundle.match.currentTurnPlayerId)

    // Resigning awards victory to LexiconBot
    val resigned = LocalPassAndPlayStore.resignActivePlayer(bundle).getOrThrow()
    assertEquals("completed", resigned.match.status)
    assertEquals(P21Engine.BOT_PLAYER_ID, resigned.match.winnerId)
    assertEquals("resignation", resigned.match.endReason)
  }
}
