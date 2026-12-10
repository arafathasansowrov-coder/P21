package com.example.data

import androidx.annotation.Keep
import com.example.engine.CellCoord
import com.example.engine.EngineMatchState
import com.example.engine.EngineMove
import com.example.engine.P21Engine
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserPrivate(
  @DocumentId val id: String = "",
  val userId: String = "",
  val username: String = "",
  val avatar: String = "♟️",
  val role: String = "player",
  val rating: Long = 1200L,
  val gamesPlayed: Long = 0L,
  val wins: Long = 0L,
  val losses: Long = 0L,
  val draws: Long = 0L,
  val bestWord: String = "",
  val bestWordScore: Long = 0L,
  val soundEnabled: Boolean = true,
  val suspended: Boolean = false,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppliedMatchMarker(
  @DocumentId val id: String = "",
  val userId: String = "",
  val matchId: String = "",
  val delta: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PublicProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val username: String = "",
  val lowercaseUsername: String = "",
  val avatar: String = "♟️",
  val rating: Long = 1200L,
  val gamesPlayed: Long = 0L,
  val wins: Long = 0L,
  val losses: Long = 0L,
  val draws: Long = 0L,
  val bestWord: String = "",
  val bestWordScore: Long = 0L,
  val suspended: Boolean = false,
  @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RoomCodeIndex(
  @DocumentId val id: String = "",
  val matchId: String = "",
  val creatorId: String = "",
  val visibility: String = "public",
  val allowSpectators: Boolean = true,
  @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MatchRecord(
  @DocumentId val id: String = "",
  val roomCode: String = "",
  val visibility: String = "public",
  val allowSpectators: Boolean = true,
  val rows: Long = 6L,
  val cols: Long = 6L,
  val boardCells: List<String> = emptyList(),
  val playerIds: List<String> = emptyList(),
  val playerNames: Map<String, String> = emptyMap(),
  val playerAvatars: Map<String, String> = emptyMap(),
  val playerRatings: Map<String, Long> = emptyMap(),
  val spectatorIds: List<String> = emptyList(),
  val scores: Map<String, Long> = emptyMap(),
  val currentTurnPlayerId: String = "",
  val status: String = "waiting",
  val winnerId: String? = null,
  val drawResult: Boolean = false,
  val endReason: String? = null,
  val endOfferBy: String? = null,
  val turnTimerSec: Long = 90L,
  val turnStartedAtMs: Long = 0L,
  val vsBot: Boolean = false,
  val moveCount: Long = 0L,
  val usedWords: List<String> = emptyList(),
  val processedMoveIds: List<String> = emptyList(),
  val ratingDeltas: Map<String, Long> = emptyMap(),
  val createdBy: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
) {
  fun toBoardGrid(): List<List<String>> =
    P21Engine.flatCellsToBoard(boardCells, rows.toInt().coerceIn(4, 10), cols.toInt().coerceIn(4, 10))

  fun toEngineState(moves: List<MoveRecord> = emptyList()): EngineMatchState =
    EngineMatchState(
      id = id,
      rows = rows.toInt().coerceIn(4, 10),
      cols = cols.toInt().coerceIn(4, 10),
      board = toBoardGrid(),
      playerIds = playerIds,
      scores = scores.mapValues { it.value.toInt() },
      currentTurnPlayerId = currentTurnPlayerId,
      status = status,
      winnerId = winnerId,
      isDraw = drawResult,
      endReason = endReason,
      endOfferBy = endOfferBy,
      usedWords = usedWords,
      moves = moves.map { it.toEngineMove() },
      processedMoveIds = processedMoveIds
    )
}

@Keep
@IgnoreExtraProperties
data class MoveRecord(
  @DocumentId val id: String = "",
  val moveNumber: Long = 0L,
  val playerId: String = "",
  val word: String = "",
  val startRow: Long = 0L,
  val startCol: Long = 0L,
  val direction: String = "H",
  val pointsEarned: Long = 0L,
  val basePoints: Long = 0L,
  val intersectionBonus: Long = 0L,
  val lengthBonus: Long = 0L,
  val formationBonus: Long = 0L,
  val formedWords: List<String> = emptyList(),
  val clientMoveId: String? = null,
  val visibility: String = "public",
  val playerIds: List<String> = emptyList(),
  @ServerTimestamp val createdAt: Timestamp? = null
) {
  fun toEngineMove(): EngineMove =
    EngineMove(
      moveNumber = moveNumber.toInt(),
      playerId = playerId,
      word = word,
      startRow = startRow.toInt(),
      startCol = startCol.toInt(),
      direction = direction,
      pointsEarned = pointsEarned.toInt(),
      basePoints = basePoints.toInt(),
      intersectionBonus = intersectionBonus.toInt(),
      lengthBonus = lengthBonus.toInt(),
      formationBonus = formationBonus.toInt(),
      formedWords = formedWords,
      newlyPlacedCells = emptyList<CellCoord>(),
      intersectingCells = emptyList<CellCoord>(),
      clientMoveId = clientMoveId
    )
}

@Keep
@IgnoreExtraProperties
data class FriendshipRecord(
  @DocumentId val id: String = "",
  val requesterId: String = "",
  val addresseeId: String = "",
  val participantIds: List<String> = emptyList(),
  val requesterName: String = "",
  val requesterAvatar: String = "♟️",
  val addresseeName: String = "",
  val addresseeAvatar: String = "♟️",
  val status: String = "pending",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NotificationRecord(
  @DocumentId val id: String = "",
  val type: String = "",
  val title: String = "",
  val message: String = "",
  val refId: String? = null,
  val read: Boolean = false,
  val senderId: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AnnouncementRecord(
  @DocumentId val id: String = "",
  val title: String = "",
  val message: String = "",
  val authorId: String = "",
  val active: Boolean = true,
  @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ReportRecord(
  @DocumentId val id: String = "",
  val reporterId: String = "",
  val reporterName: String = "",
  val targetUsername: String = "",
  val reason: String = "",
  val status: String = "open",
  @ServerTimestamp val createdAt: Timestamp? = null
)

enum class LeaderboardPeriod(val label: String) {
  DAILY("Daily"),
  WEEKLY("Weekly"),
  MONTHLY("Monthly"),
  ALL_TIME("All Time")
}

object P21Avatars {
  val ALL = listOf("♟️", "👑", "🦊", "🦉", "🐉", "⚡", "🎯", "🌟", "🛡️", "🎲")
}
