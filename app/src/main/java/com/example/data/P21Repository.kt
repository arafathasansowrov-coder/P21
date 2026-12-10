package com.example.data

import android.content.Context
import com.example.R
import com.example.engine.BoardPreset
import com.example.engine.EndMatchResult
import com.example.engine.MoveEvaluationResult
import com.example.engine.MoveInput
import com.example.engine.P21Dictionary
import com.example.engine.P21Engine
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class P21Repository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth
) {
  constructor(context: Context) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private fun requireUserId(): String =
    auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

  fun isTokenAdmin(): Boolean {
    val user = auth.currentUser ?: return false
    return user.email == ADMIN_EMAIL && user.isEmailVerified
  }

  suspend fun ensureUserProvisioned(firebaseUser: FirebaseUser): Result<UserPrivate> {
    val uid = firebaseUser.uid
    val userPath = "users/$uid"
    return try {
      val userRef = db.collection("users").document(uid)
      val publicRef = db.collection("publicProfiles").document(uid)
      val userSnap = userRef.get().await()
      val publicSnap = publicRef.get().await()

      val rawName = firebaseUser.displayName?.trim().orEmpty()
      val safeName = when {
        rawName.length >= 2 -> rawName.take(24)
        else -> "Player_${uid.takeLast(4)}".take(24)
      }
      val avatar = "♟️"

      if (!userSnap.exists() || !publicSnap.exists()) {
        val batch = db.batch()
        if (!userSnap.exists()) {
          val userData = mapOf(
            "userId" to uid,
            "username" to safeName,
            "avatar" to avatar,
            "role" to "player",
            "rating" to 1200L,
            "gamesPlayed" to 0L,
            "wins" to 0L,
            "losses" to 0L,
            "draws" to 0L,
            "bestWord" to "",
            "bestWordScore" to 0L,
            "soundEnabled" to true,
            "suspended" to false,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
          )
          batch.set(userRef, userData)
        }
        if (!publicSnap.exists()) {
          val existing = userSnap.toObject(UserPrivate::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          val pubName = existing?.username?.takeIf { it.length >= 2 } ?: safeName
          val pubData = mapOf(
            "userId" to uid,
            "username" to pubName,
            "lowercaseUsername" to pubName.lowercase(),
            "avatar" to (existing?.avatar ?: avatar),
            "rating" to (existing?.rating ?: 1200L),
            "gamesPlayed" to (existing?.gamesPlayed ?: 0L),
            "wins" to (existing?.wins ?: 0L),
            "losses" to (existing?.losses ?: 0L),
            "draws" to (existing?.draws ?: 0L),
            "bestWord" to (existing?.bestWord ?: ""),
            "bestWordScore" to (existing?.bestWordScore ?: 0L),
            "suspended" to (existing?.suspended ?: false),
            "updatedAt" to FieldValue.serverTimestamp()
          )
          batch.set(publicRef, pubData)
        }
        batch.commit().await()
      }

      val fresh = userRef.get().await()
        .toObject(UserPrivate::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        ?: UserPrivate(id = uid, userId = uid, username = safeName, avatar = avatar)
      Result.success(fresh)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, userPath)
      Result.failure(e)
    }
  }

  fun observeCurrentUser(uid: String): Flow<UserPrivate?> = flow {
    if (uid.isBlank()) {
      emit(null)
      return@flow
    }
    val path = "users/$uid"
    emitAll(
      db.collection("users").document(uid)
        .snapshots()
        .map { snap -> snap.toObject(UserPrivate::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        .catch { error ->
          logStreamErrorIfActive(error, OperationType.GET, path, uid)
          throw error
        }
    )
  }

  fun observeActiveAnnouncements(uid: String): Flow<List<AnnouncementRecord>> = flow {
    val path = "announcements"
    emitAll(
      db.collection("announcements")
        .whereEqualTo("active", true)
        .snapshots()
        .map { snap ->
          snap.toObjects(AnnouncementRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }
        .catch { error ->
          logStreamErrorIfActive(error, OperationType.LIST, path, uid)
          throw error
        }
    )
  }

  fun observeMyMatches(uid: String): Flow<List<MatchRecord>> = flow {
    val path = "matches"
    emitAll(
      db.collection("matches")
        .whereArrayContains("playerIds", uid)
        .snapshots()
        .map { snap ->
          snap.toObjects(MatchRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
        }
        .catch { error ->
          logStreamErrorIfActive(error, OperationType.LIST, path, uid)
          throw error
        }
    )
  }

  fun observePublicMatches(uid: String): Flow<List<MatchRecord>> = flow {
    val path = "matches"
    emitAll(
      db.collection("matches")
        .whereEqualTo("visibility", "public")
        .snapshots()
        .map { snap ->
          snap.toObjects(MatchRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
        }
        .catch { error ->
          logStreamErrorIfActive(error, OperationType.LIST, path, uid)
          throw error
        }
    )
  }

  fun observeMatch(matchId: String, uid: String): Flow<MatchRecord?> = flow {
    val path = "matches/$matchId"
    emitAll(
      db.collection("matches").document(matchId)
        .snapshots()
        .map { snap ->
          if (!snap.exists()) null
          else snap.toObject(MatchRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        .catch { error ->
          logStreamErrorIfActive(error, OperationType.GET, path, uid)
          throw error
        }
    )
  }

  fun observeMatchMoves(matchId: String, visibility: String, isPlayer: Boolean, uid: String): Flow<List<MoveRecord>> = flow {
    val path = "matches/$matchId/moves"
    val base = db.collection("matches").document(matchId).collection("moves")
    val query = when {
      visibility == "public" -> base.whereEqualTo("visibility", "public")
      isPlayer -> base.whereArrayContains("playerIds", uid)
      else -> base
    }
    emitAll(
      query.snapshots()
        .map { snap ->
          snap.toObjects(MoveRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedBy { it.moveNumber }
        }
        .catch { error ->
          logStreamErrorIfActive(error, OperationType.LIST, path, uid)
          throw error
        }
    )
  }

  fun observeFriendships(uid: String): Flow<List<FriendshipRecord>> = flow {
    val path = "friendships"
    emitAll(
      db.collection("friendships")
        .whereArrayContains("participantIds", uid)
        .snapshots()
        .map { snap ->
          snap.toObjects(FriendshipRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
        }
        .catch { error ->
          logStreamErrorIfActive(error, OperationType.LIST, path, uid)
          throw error
        }
    )
  }

  fun observeNotifications(uid: String): Flow<List<NotificationRecord>> = flow {
    val path = "users/$uid/notifications"
    emitAll(
      db.collection("users").document(uid).collection("notifications")
        .snapshots()
        .map { snap ->
          snap.toObjects(NotificationRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }
        .catch { error ->
          logStreamErrorIfActive(error, OperationType.LIST, path, uid)
          throw error
        }
    )
  }

  fun observeAdminReports(uid: String): Flow<List<ReportRecord>> = flow {
    val path = "reports"
    emitAll(
      db.collection("reports")
        .snapshots()
        .map { snap ->
          snap.toObjects(ReportRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }
        .catch { error ->
          logStreamErrorIfActive(error, OperationType.LIST, path, uid)
          throw error
        }
    )
  }

  fun observeAdminUsers(uid: String): Flow<List<UserPrivate>> = flow {
    val path = "users"
    emitAll(
      db.collection("users")
        .snapshots()
        .map { snap ->
          snap.toObjects(UserPrivate::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.rating }
        }
        .catch { error ->
          logStreamErrorIfActive(error, OperationType.LIST, path, uid)
          throw error
        }
    )
  }

  suspend fun fetchLeaderboard(period: LeaderboardPeriod): Result<List<PublicProfile>> {
    val path = "publicProfiles"
    return try {
      requireUserId()
      val snap = db.collection("publicProfiles")
        .whereEqualTo("suspended", false)
        .get()
        .await()
      val all = snap.toObjects(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        .filter { it.userId != P21Engine.BOT_PLAYER_ID }

      val nowSec = Timestamp.now().seconds
      val cutoffSec = when (period) {
        LeaderboardPeriod.DAILY -> nowSec - 86_400L
        LeaderboardPeriod.WEEKLY -> nowSec - 7 * 86_400L
        LeaderboardPeriod.MONTHLY -> nowSec - 30 * 86_400L
        LeaderboardPeriod.ALL_TIME -> 0L
      }
      val filtered = if (cutoffSec > 0L) {
        all.filter { (it.updatedAt?.seconds ?: nowSec) >= cutoffSec }
      } else {
        all
      }
      val sorted = filtered
        .sortedWith(compareByDescending<PublicProfile> { it.rating }.thenByDescending { it.wins })
        .take(50)
      Result.success(sorted)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.LIST, path)
      Result.failure(e)
    }
  }

  suspend fun createMatch(
    user: UserPrivate,
    preset: BoardPreset,
    vsBot: Boolean,
    visibility: String,
    allowSpectators: Boolean,
    turnTimerSec: Long
  ): Result<String> {
    var path = "matches"
    return try {
      val uid = requireUserId()
      check(!user.suspended) { "Account is suspended." }
      val cleanVisibility = if (visibility == "private") "private" else "public"
      val matchId = "m_${UUID.randomUUID().toString().replace("-", "").take(10)}"
      val roomCode = generateUniqueRoomCode()
      path = "matches/$matchId"

      val emptyCells = P21Engine.boardToFlatCells(P21Engine.createEmptyBoard(preset.rows, preset.cols))
      val playerIds = if (vsBot) listOf(uid, P21Engine.BOT_PLAYER_ID) else listOf(uid)
      val playerNames = buildMap {
        put(uid, user.username)
        if (vsBot) put(P21Engine.BOT_PLAYER_ID, "LexiconBot")
      }
      val playerAvatars = buildMap {
        put(uid, user.avatar)
        if (vsBot) put(P21Engine.BOT_PLAYER_ID, "🤖")
      }
      val playerRatings = buildMap {
        put(uid, user.rating)
        if (vsBot) put(P21Engine.BOT_PLAYER_ID, 1200L)
      }
      val scores = buildMap {
        put(uid, 0L)
        if (vsBot) put(P21Engine.BOT_PLAYER_ID, 0L)
      }

      val matchData = mapOf(
        "roomCode" to roomCode,
        "visibility" to cleanVisibility,
        "allowSpectators" to allowSpectators,
        "rows" to preset.rows.toLong(),
        "cols" to preset.cols.toLong(),
        "boardCells" to emptyCells,
        "playerIds" to playerIds,
        "playerNames" to playerNames,
        "playerAvatars" to playerAvatars,
        "playerRatings" to playerRatings,
        "spectatorIds" to emptyList<String>(),
        "scores" to scores,
        "currentTurnPlayerId" to uid,
        "status" to if (vsBot) "active" else "waiting",
        "drawResult" to false,
        "turnTimerSec" to turnTimerSec.coerceIn(15L, 600L),
        "turnStartedAtMs" to System.currentTimeMillis(),
        "vsBot" to vsBot,
        "moveCount" to 0L,
        "usedWords" to emptyList<String>(),
        "processedMoveIds" to emptyList<String>(),
        "ratingDeltas" to emptyMap<String, Long>(),
        "createdBy" to uid,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
      )

      val roomIndexData = mapOf(
        "matchId" to matchId,
        "creatorId" to uid,
        "visibility" to cleanVisibility,
        "allowSpectators" to allowSpectators,
        "createdAt" to FieldValue.serverTimestamp()
      )

      val batch = db.batch()
      batch.set(db.collection("matches").document(matchId), matchData)
      batch.set(db.collection("roomCodes").document(roomCode), roomIndexData)
      batch.commit().await()

      Result.success(matchId)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun quickMatchmake(user: UserPrivate, preset: BoardPreset = BoardPreset.PRESET_6X6): Result<Pair<String, Boolean>> {
    val path = "matches"
    return try {
      val uid = requireUserId()
      check(!user.suspended) { "Account is suspended." }
      val snap = db.collection("matches")
        .whereEqualTo("visibility", "public")
        .get()
        .await()

      val candidates = snap.toObjects(MatchRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        .filter { m ->
          m.status == "waiting" &&
            m.playerIds.size == 1 &&
            !m.playerIds.contains(uid) &&
            !m.vsBot
        }
        .sortedWith(
          compareBy<MatchRecord> {
            // Prefer exact preset first, then closest rating
            if (it.rows.toInt() == preset.rows && it.cols.toInt() == preset.cols) 0 else 1
          }.thenBy {
            val hostId = it.playerIds.firstOrNull()
            val hostRating = hostId?.let { id -> it.playerRatings[id] } ?: 1200L
            abs(hostRating - user.rating)
          }
        )

      for (candidate in candidates) {
        val joinRes = joinMatchById(user, candidate.id, asSpectator = false)
        if (joinRes.isSuccess) {
          return Result.success(candidate.id to true)
        }
      }

      val createdId = createMatch(
        user = user,
        preset = preset,
        vsBot = false,
        visibility = "public",
        allowSpectators = true,
        turnTimerSec = 90L
      ).getOrThrow()
      Result.success(createdId to false)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.LIST, path)
      Result.failure(e)
    }
  }

  suspend fun joinMatchByRoomCode(
    user: UserPrivate,
    rawCode: String,
    asSpectator: Boolean
  ): Result<String> {
    val cleanCode = rawCode.trim().uppercase()
    val path = "roomCodes/$cleanCode"
    return try {
      requireUserId()
      require(cleanCode.isNotBlank() && Regex("^[A-Z0-9_-]{4,12}$").matches(cleanCode)) {
        "Enter a valid room code."
      }
      val snap = db.collection("roomCodes").document(cleanCode).get().await()
      if (!snap.exists()) {
        return Result.failure(IllegalArgumentException("Room code \"$cleanCode\" not found."))
      }
      val matchId = snap.getString("matchId")
        ?: return Result.failure(IllegalStateException("Room index is missing match ID."))
      joinMatchById(user, matchId, asSpectator)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.GET, path)
      Result.failure(e)
    }
  }

  suspend fun joinMatchById(
    user: UserPrivate,
    matchId: String,
    asSpectator: Boolean
  ): Result<String> {
    val path = "matches/$matchId"
    return try {
      val uid = requireUserId()
      check(!user.suspended) { "Account is suspended." }
      require(matchId.isNotBlank()) { "Invalid match ID." }

      val matchRef = db.collection("matches").document(matchId)
      db.runTransaction { tx ->
        val snap = tx.get(matchRef)
        if (!snap.exists()) throw IllegalArgumentException("Match not found.")
        val match = snap.toObject(MatchRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: throw IllegalStateException("Could not read match.")

        if (asSpectator) {
          if (!match.allowSpectators) {
            throw IllegalStateException("Spectators are not allowed in this match.")
          }
          if (match.playerIds.contains(uid)) {
            return@runTransaction
          }
          if (!match.spectatorIds.contains(uid)) {
            tx.update(
              matchRef,
              mapOf(
                "spectatorIds" to (match.spectatorIds + uid),
                "updatedAt" to FieldValue.serverTimestamp()
              )
            )
          }
          return@runTransaction
        }

        if (match.playerIds.contains(uid)) {
          return@runTransaction
        }
        if (match.status != "waiting" || match.playerIds.size >= 2) {
          throw IllegalStateException("Match is already full or started.")
        }

        val updatedPlayerIds = match.playerIds + uid
        val updatedNames = match.playerNames + (uid to user.username)
        val updatedAvatars = match.playerAvatars + (uid to user.avatar)
        val updatedRatings = match.playerRatings + (uid to user.rating)
        val updatedScores = match.scores + (uid to 0L)

        tx.update(
          matchRef,
          mapOf(
            "playerIds" to updatedPlayerIds,
            "playerNames" to updatedNames,
            "playerAvatars" to updatedAvatars,
            "playerRatings" to updatedRatings,
            "scores" to updatedScores,
            "status" to "active",
            "turnStartedAtMs" to System.currentTimeMillis(),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        )
      }.await()

      Result.success(matchId)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun submitMove(
    matchId: String,
    user: UserPrivate,
    word: String,
    startRow: Int,
    startCol: Int,
    direction: String,
    clientMoveId: String
  ): Result<MoveEvaluationResult.Success> {
    val path = "matches/$matchId"
    return try {
      val uid = requireUserId()
      check(!user.suspended) { "Account is suspended." }
      val cleanWord = word.trim().uppercase()
      val isOnlineValid = P21Dictionary.validateEnglishWordAsync(cleanWord, allowOnlineFallback = true)
      if (!isOnlineValid) {
        return Result.failure(IllegalArgumentException("\"$cleanWord\" is not a valid English word."))
      }

      val matchRef = db.collection("matches").document(matchId)
      val evalResult = db.runTransaction { tx ->
        val snap = tx.get(matchRef)
        if (!snap.exists()) throw IllegalArgumentException("Match not found.")
        val match = snap.toObject(MatchRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: throw IllegalStateException("Failed to deserialize match.")

        if (!match.playerIds.contains(uid)) {
          throw IllegalStateException("Only match players can submit moves (spectators are read-only).")
        }

        val engineState = match.toEngineState().copy(
          moves = List(match.moveCount.toInt()) { idx ->
            com.example.engine.EngineMove(
              moveNumber = idx + 1,
              playerId = uid,
              word = "",
              startRow = 0,
              startCol = 0,
              direction = "H",
              pointsEarned = 0,
              basePoints = 0,
              intersectionBonus = 0,
              lengthBonus = 0,
              formationBonus = 0,
              formedWords = emptyList(),
              newlyPlacedCells = emptyList(),
              intersectingCells = emptyList(),
              clientMoveId = match.processedMoveIds.getOrNull(idx)
            )
          }
        )

        val result = P21Engine.applyMoveToMatch(
          engineState,
          MoveInput(
            playerId = uid,
            word = cleanWord,
            startRow = startRow,
            startCol = startCol,
            direction = direction,
            clientMoveId = clientMoveId
          )
        )

        when (result) {
          is MoveEvaluationResult.Failure -> throw IllegalArgumentException(result.error)
          is MoveEvaluationResult.Success -> {
            if (!result.idempotent) {
              val move = result.move
              val updatedMatch = result.match
              val moveDocRef = matchRef.collection("moves").document(move.moveNumber.toString())
              val movePayload = buildMap<String, Any> {
                put("moveNumber", move.moveNumber.toLong())
                put("playerId", move.playerId)
                put("word", move.word)
                put("startRow", move.startRow.toLong())
                put("startCol", move.startCol.toLong())
                put("direction", move.direction)
                put("pointsEarned", move.pointsEarned.toLong())
                put("basePoints", move.basePoints.toLong())
                put("intersectionBonus", move.intersectionBonus.toLong())
                put("lengthBonus", move.lengthBonus.toLong())
                put("formationBonus", move.formationBonus.toLong())
                put("formedWords", move.formedWords)
                if (!move.clientMoveId.isNullOrBlank()) put("clientMoveId", move.clientMoveId)
                put("visibility", match.visibility)
                put("playerIds", match.playerIds)
                put("createdAt", FieldValue.serverTimestamp())
              }
              tx.set(moveDocRef, movePayload)

              val deltas = computeCompletionDeltas(match, updatedMatch)
              val updatePayload = buildMap<String, Any?> {
                put("boardCells", P21Engine.boardToFlatCells(updatedMatch.board))
                put("scores", updatedMatch.scores.mapValues { it.value.toLong() })
                put("currentTurnPlayerId", updatedMatch.currentTurnPlayerId)
                put("status", updatedMatch.status)
                if (updatedMatch.winnerId != null) put("winnerId", updatedMatch.winnerId)
                put("drawResult", updatedMatch.isDraw)
                if (updatedMatch.endReason != null) put("endReason", updatedMatch.endReason)
                if (match.endOfferBy != null) put("endOfferBy", null)
                put("turnStartedAtMs", System.currentTimeMillis())
                put("moveCount", (match.moveCount + 1L))
                put("usedWords", updatedMatch.usedWords)
                put("processedMoveIds", updatedMatch.processedMoveIds)
                put("ratingDeltas", deltas)
                put("updatedAt", FieldValue.serverTimestamp())
              }
              tx.update(matchRef, updatePayload)
            }
            result
          }
        }
      }.await()

      if (!evalResult.idempotent && evalResult.move.pointsEarned > user.bestWordScore) {
        updateBestWordIfHigher(uid, evalResult.move.word, evalResult.move.pointsEarned.toLong())
      }

      Result.success(evalResult)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun triggerBotMove(matchId: String): Result<com.example.engine.EngineMove?> {
    val path = "matches/$matchId"
    return try {
      val uid = requireUserId()
      val matchRef = db.collection("matches").document(matchId)
      val snap = matchRef.get().await()
      val initialMatch = snap.toObject(MatchRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        ?: return Result.failure(IllegalArgumentException("Match not found."))

      if (!initialMatch.vsBot ||
        initialMatch.status != "active" ||
        initialMatch.currentTurnPlayerId != P21Engine.BOT_PLAYER_ID ||
        !initialMatch.playerIds.contains(uid)
      ) {
        return Result.success(null)
      }

      val botCandidate = withContext(Dispatchers.Default) {
        P21Engine.findBotMove(initialMatch.toEngineState(), P21Engine.BOT_PLAYER_ID)
      }

      val playedMove = db.runTransaction { tx ->
        val txSnap = tx.get(matchRef)
        val match = txSnap.toObject(MatchRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: throw IllegalStateException("Match missing.")
        if (!match.vsBot || match.status != "active" || match.currentTurnPlayerId != P21Engine.BOT_PLAYER_ID) {
          return@runTransaction null
        }

        if (botCandidate == null) {
          val endRes = P21Engine.timeoutMatch(match.toEngineState(), P21Engine.BOT_PLAYER_ID, "no_moves")
          if (endRes is EndMatchResult.Success) {
            tx.update(
              matchRef,
              buildMap<String, Any?> {
                put("status", endRes.match.status)
                if (endRes.match.winnerId != null) put("winnerId", endRes.match.winnerId)
                put("drawResult", endRes.match.isDraw)
                if (endRes.match.endReason != null) put("endReason", endRes.match.endReason)
                put("updatedAt", FieldValue.serverTimestamp())
              }
            )
          }
          return@runTransaction null
        }

        val botMoveId = "bot_${System.currentTimeMillis()}"
        val res = P21Engine.applyMoveToMatch(
          match.toEngineState(),
          MoveInput(
            playerId = P21Engine.BOT_PLAYER_ID,
            word = botCandidate.word,
            startRow = botCandidate.startRow,
            startCol = botCandidate.startCol,
            direction = botCandidate.direction,
            clientMoveId = botMoveId
          )
        )

        if (res is MoveEvaluationResult.Success && !res.idempotent) {
          val move = res.move.copy(moveNumber = (match.moveCount + 1L).toInt())
          val updatedMatch = res.match
          val moveDocRef = matchRef.collection("moves").document(move.moveNumber.toString())
          val movePayload = buildMap<String, Any> {
            put("moveNumber", move.moveNumber.toLong())
            put("playerId", P21Engine.BOT_PLAYER_ID)
            put("word", move.word)
            put("startRow", move.startRow.toLong())
            put("startCol", move.startCol.toLong())
            put("direction", move.direction)
            put("pointsEarned", move.pointsEarned.toLong())
            put("basePoints", move.basePoints.toLong())
            put("intersectionBonus", move.intersectionBonus.toLong())
            put("lengthBonus", move.lengthBonus.toLong())
            put("formationBonus", move.formationBonus.toLong())
            put("formedWords", move.formedWords)
            put("clientMoveId", botMoveId)
            put("visibility", match.visibility)
            put("playerIds", match.playerIds)
            put("createdAt", FieldValue.serverTimestamp())
          }
          tx.set(moveDocRef, movePayload)

          val updatePayload = buildMap<String, Any?> {
            put("boardCells", P21Engine.boardToFlatCells(updatedMatch.board))
            put("scores", updatedMatch.scores.mapValues { it.value.toLong() })
            put("currentTurnPlayerId", updatedMatch.currentTurnPlayerId)
            put("status", updatedMatch.status)
            if (updatedMatch.winnerId != null) put("winnerId", updatedMatch.winnerId)
            put("drawResult", updatedMatch.isDraw)
            if (updatedMatch.endReason != null) put("endReason", updatedMatch.endReason)
            put("turnStartedAtMs", System.currentTimeMillis())
            put("moveCount", (match.moveCount + 1L))
            put("usedWords", updatedMatch.usedWords)
            put("processedMoveIds", updatedMatch.processedMoveIds)
            put("updatedAt", FieldValue.serverTimestamp())
          }
          tx.update(matchRef, updatePayload)
          move
        } else {
          null
        }
      }.await()

      Result.success(playedMove)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun resignMatch(matchId: String): Result<Unit> {
    val path = "matches/$matchId"
    return try {
      val uid = requireUserId()
      val matchRef = db.collection("matches").document(matchId)
      db.runTransaction { tx ->
        val snap = tx.get(matchRef)
        val match = snap.toObject(MatchRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: throw IllegalArgumentException("Match not found.")
        when (val res = P21Engine.resignMatch(match.toEngineState(), uid)) {
          is EndMatchResult.Failure -> throw IllegalStateException(res.error)
          is EndMatchResult.Success -> {
            val deltas = computeCompletionDeltas(match, res.match)
            tx.update(
              matchRef,
              buildMap<String, Any?> {
                put("status", res.match.status)
                if (res.match.winnerId != null) put("winnerId", res.match.winnerId)
                put("drawResult", res.match.isDraw)
                if (res.match.endReason != null) put("endReason", res.match.endReason)
                put("ratingDeltas", deltas)
                put("updatedAt", FieldValue.serverTimestamp())
              }
            )
          }
        }
      }.await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun offerOrAcceptDraw(matchId: String): Result<Boolean> {
    val path = "matches/$matchId"
    return try {
      val uid = requireUserId()
      val matchRef = db.collection("matches").document(matchId)
      val accepted = db.runTransaction { tx ->
        val snap = tx.get(matchRef)
        val match = snap.toObject(MatchRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: throw IllegalArgumentException("Match not found.")
        when (val res = P21Engine.offerOrAcceptEnd(match.toEngineState(), uid)) {
          is EndMatchResult.Failure -> throw IllegalStateException(res.error)
          is EndMatchResult.Success -> {
            val deltas = computeCompletionDeltas(match, res.match)
            tx.update(
              matchRef,
              buildMap<String, Any?> {
                put("status", res.match.status)
                put("drawResult", res.match.isDraw)
                if (res.match.endReason != null) put("endReason", res.match.endReason)
                put("endOfferBy", res.match.endOfferBy)
                put("ratingDeltas", deltas)
                put("updatedAt", FieldValue.serverTimestamp())
              }
            )
            res.accepted
          }
        }
      }.await()
      Result.success(accepted)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun claimTimeout(matchId: String, reason: String = "timer_expired"): Result<Unit> {
    val path = "matches/$matchId"
    return try {
      requireUserId()
      val matchRef = db.collection("matches").document(matchId)
      db.runTransaction { tx ->
        val snap = tx.get(matchRef)
        val match = snap.toObject(MatchRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: throw IllegalArgumentException("Match not found.")
        if (match.status != "active") return@runTransaction
        when (val res = P21Engine.timeoutMatch(match.toEngineState(), match.currentTurnPlayerId, reason)) {
          is EndMatchResult.Failure -> throw IllegalStateException(res.error)
          is EndMatchResult.Success -> {
            val deltas = computeCompletionDeltas(match, res.match)
            tx.update(
              matchRef,
              buildMap<String, Any?> {
                put("status", res.match.status)
                if (res.match.winnerId != null) put("winnerId", res.match.winnerId)
                put("drawResult", res.match.isDraw)
                if (res.match.endReason != null) put("endReason", res.match.endReason)
                put("ratingDeltas", deltas)
                put("updatedAt", FieldValue.serverTimestamp())
              }
            )
          }
        }
      }.await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun claimCompletedMatchRating(match: MatchRecord): Result<Unit> {
    if (match.status != "completed" || match.vsBot || match.playerIds.size < 2) {
      return Result.success(Unit)
    }
    val uid = auth.currentUser?.uid ?: return Result.success(Unit)
    if (!match.playerIds.contains(uid)) return Result.success(Unit)
    val path = "users/$uid/appliedMatches/${match.id}"
    return try {
      val markerRef = db.collection("users").document(uid).collection("appliedMatches").document(match.id)
      val userRef = db.collection("users").document(uid)
      val pubRef = db.collection("publicProfiles").document(uid)

      val delta = (match.ratingDeltas[uid] ?: run {
        val otherId = match.playerIds.firstOrNull { it != uid }
        val rSelf = (match.playerRatings[uid] ?: 1200L).toInt()
        val rOther = (otherId?.let { match.playerRatings[it] } ?: 1200L).toInt()
        val score = when {
          match.drawResult -> 0.5
          match.winnerId == uid -> 1.0
          else -> 0.0
        }
        P21Engine.calculateEloDelta(rSelf, rOther, score).toLong()
      })

      db.runTransaction { tx ->
        val markerSnap = tx.get(markerRef)
        if (markerSnap.exists()) return@runTransaction
        val userSnap = tx.get(userRef)
        val user = userSnap.toObject(UserPrivate::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: return@runTransaction

        val newRating = max(100L, user.rating + delta)
        val newGames = user.gamesPlayed + 1L
        val newWins = user.wins + if (!match.drawResult && match.winnerId == uid) 1L else 0L
        val newLosses = user.losses + if (!match.drawResult && match.winnerId != uid) 1L else 0L
        val newDraws = user.draws + if (match.drawResult) 1L else 0L

        tx.set(
          markerRef,
          mapOf(
            "userId" to uid,
            "matchId" to match.id,
            "delta" to delta,
            "createdAt" to FieldValue.serverTimestamp()
          )
        )
        tx.update(
          userRef,
          mapOf(
            "rating" to newRating,
            "gamesPlayed" to newGames,
            "wins" to newWins,
            "losses" to newLosses,
            "draws" to newDraws,
            "updatedAt" to FieldValue.serverTimestamp()
          )
        )
        tx.update(
          pubRef,
          mapOf(
            "rating" to newRating,
            "gamesPlayed" to newGames,
            "wins" to newWins,
            "losses" to newLosses,
            "draws" to newDraws,
            "updatedAt" to FieldValue.serverTimestamp()
          )
        )
      }.await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun updateProfile(
    username: String? = null,
    avatar: String? = null,
    soundEnabled: Boolean? = null
  ): Result<Unit> {
    val uid = auth.currentUser?.uid
    val path = "users/${uid ?: "unauthenticated"}"
    return try {
      val activeUid = requireUserId()
      val userUpdates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
      val pubUpdates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())

      if (username != null) {
        val clean = username.trim()
        require(clean.length in 2..24) { "Username must be 2–24 characters." }
        userUpdates["username"] = clean
        pubUpdates["username"] = clean
        pubUpdates["lowercaseUsername"] = clean.lowercase()
      }
      if (avatar != null) {
        val cleanAvatar = avatar.trim().take(16)
        require(cleanAvatar.isNotEmpty()) { "Choose a valid avatar." }
        userUpdates["avatar"] = cleanAvatar
        pubUpdates["avatar"] = cleanAvatar
      }
      if (soundEnabled != null) {
        userUpdates["soundEnabled"] = soundEnabled
      }

      val batch = db.batch()
      batch.update(db.collection("users").document(activeUid), userUpdates)
      if (pubUpdates.size > 1) {
        batch.update(db.collection("publicProfiles").document(activeUid), pubUpdates)
      }
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun sendFriendRequest(
    currentUser: UserPrivate,
    targetUsername: String,
    existingFriendships: List<FriendshipRecord>
  ): Result<Unit> {
    val path = "friendships"
    return try {
      val uid = requireUserId()
      val lower = targetUsername.trim().lowercase()
      require(lower.length >= 2) { "Enter a valid player username." }

      val q = db.collection("publicProfiles")
        .whereEqualTo("suspended", false)
        .whereEqualTo("lowercaseUsername", lower)
        .limit(1)
        .get()
        .await()

      val target = q.toObjects(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        .firstOrNull()
        ?: return Result.failure(IllegalArgumentException("Player \"$targetUsername\" not found."))

      if (target.userId == uid) {
        return Result.failure(IllegalArgumentException("You cannot send a friend request to yourself."))
      }

      val alreadyExists = existingFriendships.any {
        it.participantIds.contains(target.userId) && it.status != "declined"
      }
      if (alreadyExists) {
        return Result.failure(IllegalStateException("Friend request or friendship already exists."))
      }

      val friendshipId = listOf(uid, target.userId).sorted().joinToString("_")
      val notifId = "n_${UUID.randomUUID().toString().replace("-", "").take(10)}"

      val batch = db.batch()
      batch.set(
        db.collection("friendships").document(friendshipId),
        mapOf(
          "requesterId" to uid,
          "addresseeId" to target.userId,
          "participantIds" to listOf(uid, target.userId),
          "requesterName" to currentUser.username.take(24),
          "requesterAvatar" to currentUser.avatar.take(16),
          "addresseeName" to target.username.take(24),
          "addresseeAvatar" to target.avatar.take(16),
          "status" to "pending",
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp()
        )
      )
      batch.set(
        db.collection("users").document(target.userId).collection("notifications").document(notifId),
        mapOf(
          "type" to "friend_request",
          "title" to "Friend Request",
          "message" to "${currentUser.username} sent you a friend request.",
          "refId" to friendshipId,
          "read" to false,
          "senderId" to uid,
          "createdAt" to FieldValue.serverTimestamp()
        )
      )
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun respondToFriendRequest(friendshipId: String, accept: Boolean): Result<Unit> {
    val path = "friendships/$friendshipId"
    return try {
      requireUserId()
      db.collection("friendships").document(friendshipId)
        .update(
          mapOf(
            "status" to if (accept) "accepted" else "declined",
            "updatedAt" to FieldValue.serverTimestamp()
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun markNotificationRead(notifId: String): Result<Unit> {
    val uid = auth.currentUser?.uid
    val path = "users/${uid ?: "unauthenticated"}/notifications/$notifId"
    return try {
      val activeUid = requireUserId()
      db.collection("users").document(activeUid)
        .collection("notifications").document(notifId)
        .update(mapOf("read" to true))
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun submitReport(
    currentUser: UserPrivate,
    targetUsername: String,
    reason: String
  ): Result<Unit> {
    val reportId = "rep_${UUID.randomUUID().toString().replace("-", "").take(10)}"
    val path = "reports/$reportId"
    return try {
      val uid = requireUserId()
      val cleanTarget = targetUsername.trim().take(24)
      val cleanReason = reason.trim().take(500)
      require(cleanTarget.isNotEmpty()) { "Enter a target username to report." }
      require(cleanReason.isNotEmpty()) { "Describe the issue before submitting." }

      db.collection("reports").document(reportId)
        .set(
          mapOf(
            "reporterId" to uid,
            "reporterName" to currentUser.username.take(24),
            "targetUsername" to cleanTarget,
            "reason" to cleanReason,
            "status" to "open",
            "createdAt" to FieldValue.serverTimestamp()
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun publishAnnouncement(title: String, message: String): Result<Unit> {
    val annId = "ann_${UUID.randomUUID().toString().replace("-", "").take(10)}"
    val path = "announcements/$annId"
    return try {
      val uid = requireUserId()
      val cleanTitle = title.trim().take(100)
      val cleanMessage = message.trim().take(500)
      require(cleanTitle.isNotEmpty() && cleanMessage.isNotEmpty()) {
        "Title and message are required."
      }
      db.collection("announcements").document(annId)
        .set(
          mapOf(
            "title" to cleanTitle,
            "message" to cleanMessage,
            "authorId" to uid,
            "active" to true,
            "createdAt" to FieldValue.serverTimestamp()
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun toggleUserSuspension(targetUid: String, suspend: Boolean): Result<Unit> {
    val path = "users/$targetUid"
    return try {
      requireUserId()
      val batch = db.batch()
      batch.update(
        db.collection("users").document(targetUid),
        mapOf("suspended" to suspend, "updatedAt" to FieldValue.serverTimestamp())
      )
      batch.update(
        db.collection("publicProfiles").document(targetUid),
        mapOf("suspended" to suspend, "updatedAt" to FieldValue.serverTimestamp())
      )
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun resolveReport(reportId: String): Result<Unit> {
    val path = "reports/$reportId"
    return try {
      requireUserId()
      db.collection("reports").document(reportId)
        .update(mapOf("status" to "resolved"))
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  private suspend fun updateBestWordIfHigher(uid: String, word: String, points: Long) {
    try {
      val batch = db.batch()
      batch.update(
        db.collection("users").document(uid),
        mapOf(
          "bestWord" to word.take(32),
          "bestWordScore" to points,
          "updatedAt" to FieldValue.serverTimestamp()
        )
      )
      batch.update(
        db.collection("publicProfiles").document(uid),
        mapOf(
          "bestWord" to word.take(32),
          "bestWordScore" to points,
          "updatedAt" to FieldValue.serverTimestamp()
        )
      )
      batch.commit().await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
    }
  }

  private fun computeCompletionDeltas(
    original: MatchRecord,
    updated: com.example.engine.EngineMatchState
  ): Map<String, Long> {
    if (updated.status != "completed" || original.vsBot || original.playerIds.size < 2) {
      return original.ratingDeltas
    }
    val p1 = original.playerIds[0]
    val p2 = original.playerIds[1]
    val r1 = (original.playerRatings[p1] ?: 1200L).toInt()
    val r2 = (original.playerRatings[p2] ?: 1200L).toInt()
    val s1 = when {
      updated.isDraw -> 0.5
      updated.winnerId == p1 -> 1.0
      else -> 0.0
    }
    val s2 = when {
      updated.isDraw -> 0.5
      updated.winnerId == p2 -> 1.0
      else -> 0.0
    }
    return mapOf(
      p1 to P21Engine.calculateEloDelta(r1, r2, s1).toLong(),
      p2 to P21Engine.calculateEloDelta(r2, r1, s2).toLong()
    )
  }

  private suspend fun generateUniqueRoomCode(): String {
    val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    repeat(6) {
      val code = buildString {
        repeat(6) {
          append(chars[Random.nextInt(chars.length)])
        }
      }
      val exists = try {
        db.collection("roomCodes").document(code).get().await().exists()
      } catch (_: Exception) {
        false
      }
      if (!exists) return code
    }
    return UUID.randomUUID().toString().replace("-", "").uppercase().take(6)
  }

  private fun logStreamErrorIfActive(
    error: Throwable,
    opType: OperationType,
    path: String,
    uid: String
  ) {
    val firestoreError = generateSequence(error) { it.cause }
      .filterIsInstance<FirebaseFirestoreException>()
      .firstOrNull()
    if (firestoreError == null && error is CancellationException) return
    val toLog = firestoreError ?: (error as? Exception) ?: return
    if (auth.currentUser?.uid == uid) {
      handleFirestoreError(toLog, opType, path)
    }
  }

  companion object {
    const val ADMIN_EMAIL = "arafathasansowrov@gmail.com"
  }
}
