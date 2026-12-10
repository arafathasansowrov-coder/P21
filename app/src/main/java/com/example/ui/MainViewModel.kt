package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.P21SoundFx
import com.example.data.AnnouncementRecord
import com.example.data.FriendshipRecord
import com.example.data.LeaderboardPeriod
import com.example.data.LocalOfflineMatch
import com.example.data.LocalPassAndPlayStore
import com.example.data.MatchRecord
import com.example.data.MoveRecord
import com.example.data.NotificationRecord
import com.example.data.P21Repository
import com.example.data.PublicProfile
import com.example.data.ReportRecord
import com.example.data.UserPrivate
import com.example.engine.BoardPreset
import com.example.engine.GhostPreviewResult
import com.example.engine.MoveEvaluationResult
import com.example.engine.P21Dictionary
import com.example.engine.P21Engine
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>
  data class Success<T>(val data: T) : UiState<T>
  data class Error(val message: String) : UiState<Nothing>
}

data class ToastMessage(
  val text: String,
  val isError: Boolean = false
)

data class BoardSelectionState(
  val selectedRow: Int = 0,
  val selectedCol: Int = 0,
  val direction: String = "H",
  val wordInput: String = "",
  val isSpectator: Boolean = false,
  val isSubmitting: Boolean = false,
  val isBotThinking: Boolean = false,
  val lastMoveError: String? = null
)

data class MatchNavigationEvent(
  val matchId: String,
  val asSpectator: Boolean
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
  private val repository: P21Repository,
  val currentUserId: String
) : ViewModel() {

  val soundFx = P21SoundFx()

  private val _toastMessages = MutableSharedFlow<ToastMessage>(extraBufferCapacity = 16)
  val toastMessages: SharedFlow<ToastMessage> = _toastMessages.asSharedFlow()

  private val _matchNavEvents = MutableSharedFlow<MatchNavigationEvent>(extraBufferCapacity = 8)
  val matchNavEvents: SharedFlow<MatchNavigationEvent> = _matchNavEvents.asSharedFlow()

  val currentUser: StateFlow<UiState<UserPrivate?>> =
    repository.observeCurrentUser(currentUserId)
      .toUiState("Failed to load profile")
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  val announcements: StateFlow<UiState<List<AnnouncementRecord>>> =
    repository.observeActiveAnnouncements(currentUserId)
      .toUiState("Failed to load announcements")
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  private val _localMatches = MutableStateFlow<Map<String, LocalOfflineMatch>>(emptyMap())

  val myMatches: StateFlow<UiState<List<MatchRecord>>> = combine(
    repository.observeMyMatches(currentUserId).toUiState("Failed to load your matches"),
    _localMatches
  ) { remoteUi, locals ->
    val localList = locals.values
      .sortedByDescending { it.updatedAtMs }
      .map { it.match }
    when (remoteUi) {
      is UiState.Success -> UiState.Success(localList + remoteUi.data)
      is UiState.Loading -> if (localList.isNotEmpty()) UiState.Success(localList) else UiState.Loading
      is UiState.Error -> if (localList.isNotEmpty()) UiState.Success(localList) else remoteUi
    }
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  val publicMatches: StateFlow<UiState<List<MatchRecord>>> =
    repository.observePublicMatches(currentUserId)
      .toUiState("Failed to load public lobby")
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  val friendships: StateFlow<UiState<List<FriendshipRecord>>> =
    repository.observeFriendships(currentUserId)
      .toUiState("Failed to load friends")
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  val notifications: StateFlow<UiState<List<NotificationRecord>>> =
    repository.observeNotifications(currentUserId)
      .toUiState("Failed to load notifications")
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

  val isAdmin: StateFlow<Boolean> = currentUser
    .map { state ->
      val userRoleAdmin = (state as? UiState.Success)?.data?.role == "admin"
      userRoleAdmin || repository.isTokenAdmin()
    }
    .distinctUntilChanged()
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), repository.isTokenAdmin())

  val adminReports: StateFlow<UiState<List<ReportRecord>>> = isAdmin
    .flatMapLatest { admin ->
      if (!admin) flowOf(UiState.Success(emptyList()))
      else repository.observeAdminReports(currentUserId).toUiState("Failed to load reports")
    }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

  val adminUsers: StateFlow<UiState<List<UserPrivate>>> = isAdmin
    .flatMapLatest { admin ->
      if (!admin) flowOf(UiState.Success(emptyList()))
      else repository.observeAdminUsers(currentUserId).toUiState("Failed to load users")
    }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

  private val _activeMatchId = MutableStateFlow<String?>(null)
  val activeMatchId: StateFlow<String?> = _activeMatchId.asStateFlow()

  val activeMatch: StateFlow<UiState<MatchRecord?>> = _activeMatchId
    .flatMapLatest { id ->
      when {
        id.isNullOrBlank() -> flowOf(UiState.Success(null))
        id.startsWith("local_") -> _localMatches.map { map -> UiState.Success(map[id]?.match) }
        else -> repository.observeMatch(id, currentUserId).toUiState("Failed to load match")
      }
    }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(null))

  private val _activeMovesError = MutableStateFlow<String?>(null)
  val activeMovesError: StateFlow<String?> = _activeMovesError.asStateFlow()

  val activeMoves: StateFlow<List<MoveRecord>> = activeMatch
    .map { (it as? UiState.Success)?.data }
    .distinctUntilChanged { old, new ->
      old?.id == new?.id &&
        old?.visibility == new?.visibility &&
        old?.playerIds == new?.playerIds &&
        old?.spectatorIds == new?.spectatorIds
    }
    .flatMapLatest { match ->
      if (match == null) {
        _activeMovesError.value = null
        flowOf(emptyList())
      } else if (match.id.startsWith("local_")) {
        _activeMovesError.value = null
        _localMatches.map { map -> map[match.id]?.moves.orEmpty() }
      } else {
        val isPlayer = match.playerIds.contains(currentUserId)
        repository.observeMatchMoves(match.id, match.visibility, isPlayer, currentUserId)
          .map { moves ->
            _activeMovesError.value = null
            moves
          }
          .catch { err ->
            val firestoreError = generateSequence(err) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
            if (firestoreError == null && err is CancellationException) throw err
            val rootError = firestoreError ?: err
            val msg = rootError.message ?: "Failed to synchronize match moves"
            Log.w(TAG, "Error observing moves", rootError)
            _activeMovesError.value = msg
            emitToast(msg, isError = true)
            emit(emptyList())
          }
      }
    }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  private val _boardState = MutableStateFlow(BoardSelectionState())
  val boardState: StateFlow<BoardSelectionState> = _boardState.asStateFlow()

  private val _onlineDictVersion = MutableStateFlow(0)
  private val _isCheckingWord = MutableStateFlow(false)

  val ghostPreviewResult: StateFlow<GhostPreviewResult> = combine(
    activeMatch,
    _boardState,
    _onlineDictVersion,
    _isCheckingWord
  ) { matchUi, bs, _, isChecking ->
    val match = (matchUi as? UiState.Success)?.data ?: return@combine GhostPreviewResult()
    if (bs.isSpectator || match.status != "active") return@combine GhostPreviewResult()
    val actorId = if (match.visibility == "offline") match.currentTurnPlayerId else currentUserId
    P21Engine.evaluateGhostPlacement(
      match = match.toEngineState(),
      playerId = actorId,
      word = bs.wordInput,
      startRow = bs.selectedRow,
      startCol = bs.selectedCol,
      direction = bs.direction,
      isCheckingOnline = isChecking
    )
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), GhostPreviewResult())

  private val _remainingSeconds = MutableStateFlow(90)
  val remainingSeconds: StateFlow<Int> = _remainingSeconds.asStateFlow()

  private val _leaderboardPeriod = MutableStateFlow(LeaderboardPeriod.ALL_TIME)
  val leaderboardPeriod: StateFlow<LeaderboardPeriod> = _leaderboardPeriod.asStateFlow()

  private val _leaderboard = MutableStateFlow<UiState<List<PublicProfile>>>(UiState.Loading)
  val leaderboard: StateFlow<UiState<List<PublicProfile>>> = _leaderboard.asStateFlow()

  private val _replayIndex = MutableStateFlow(0)
  val replayIndex: StateFlow<Int> = _replayIndex.asStateFlow()

  private val _isReplayPlaying = MutableStateFlow(false)
  val isReplayPlaying: StateFlow<Boolean> = _isReplayPlaying.asStateFlow()

  private val _isBusyAction = MutableStateFlow(false)
  val isBusyAction: StateFlow<Boolean> = _isBusyAction.asStateFlow()

  private var replayJob: Job? = null
  private var botTriggerJob: Job? = null
  private val claimedMatches = mutableSetOf<String>()

  init {
    provisionAccountIfNeeded()
    observeSoundPreference()
    observeOnlineDictionaryLookups()
    observeCountdownReactively()
    observeBotAndCompletionHooks()
    refreshLeaderboard()
  }

  private fun provisionAccountIfNeeded() {
    val firebaseUser = Firebase.auth.currentUser ?: return
    viewModelScope.launch {
      val res = repository.ensureUserProvisioned(firebaseUser)
      if (res.isFailure) {
        emitToast(res.exceptionOrNull()?.message ?: "Failed to initialize profile", isError = true)
      }
    }
  }

  private fun observeSoundPreference() {
    viewModelScope.launch {
      currentUser.collectLatest { state ->
        val user = (state as? UiState.Success)?.data
        if (user != null) {
          soundFx.enabled = user.soundEnabled
        }
      }
    }
  }

  private fun observeOnlineDictionaryLookups() {
    viewModelScope.launch {
      _boardState
        .map { it.wordInput }
        .distinctUntilChanged()
        .collectLatest { word ->
          val trimmed = word.trim().uppercase()
          if (trimmed.length < 2 || P21Dictionary.peekCachedValidation(trimmed) != null) {
            _isCheckingWord.value = false
            return@collectLatest
          }
          _isCheckingWord.value = true
          delay(250L)
          P21Dictionary.validateEnglishWordAsync(trimmed, allowOnlineFallback = true)
          _isCheckingWord.value = false
          _onlineDictVersion.value += 1
        }
    }
  }

  private fun observeCountdownReactively() {
    viewModelScope.launch {
      activeMatch
        .map { (it as? UiState.Success)?.data }
        .distinctUntilChanged { old, new ->
          old?.id == new?.id &&
            old?.status == new?.status &&
            old?.moveCount == new?.moveCount &&
            old?.currentTurnPlayerId == new?.currentTurnPlayerId &&
            old?.turnStartedAtMs == new?.turnStartedAtMs &&
            old?.turnTimerSec == new?.turnTimerSec
        }
        .collectLatest { match ->
          if (match == null || match.status != "active") {
            _remainingSeconds.value = 0
            return@collectLatest
          }
          if (match.turnTimerSec <= 0L) {
            _remainingSeconds.value = -1
            return@collectLatest
          }
          val observedAtMs = System.currentTimeMillis()
          val timerSec = match.turnTimerSec.toInt().coerceAtLeast(1)
          val effectiveStartMs = if (match.turnStartedAtMs <= 0L || match.turnStartedAtMs > observedAtMs) {
            observedAtMs
          } else {
            match.turnStartedAtMs
          }
          while (true) {
            val elapsedSec = ((System.currentTimeMillis() - effectiveStartMs) / 1000L)
              .toInt()
              .coerceAtLeast(0)
            _remainingSeconds.value = (timerSec - elapsedSec).coerceAtLeast(0)
            delay(250L)
          }
        }
    }
  }

  private fun observeBotAndCompletionHooks() {
    viewModelScope.launch {
      activeMatch.collectLatest { state ->
        val match = (state as? UiState.Success)?.data ?: return@collectLatest
        if (match.status == "completed" &&
          match.visibility != "offline" &&
          !claimedMatches.contains(match.id)
        ) {
          claimedMatches.add(match.id)
          repository.claimCompletedMatchRating(match).onFailure { err ->
            claimedMatches.remove(match.id)
            emitToast(err.message ?: "Failed to update match rating", isError = true)
          }
        }
        if (match.vsBot &&
          match.status == "active" &&
          match.currentTurnPlayerId == P21Engine.BOT_PLAYER_ID &&
          !_boardState.value.isSpectator
        ) {
          botTriggerJob?.cancel()
          botTriggerJob = viewModelScope.launch {
            _boardState.value = _boardState.value.copy(isBotThinking = true)
            delay(600L)
            val res = repository.triggerBotMove(match.id)
            _boardState.value = _boardState.value.copy(isBotThinking = false)
            res.onSuccess { move ->
              if (move != null) {
                soundFx.playClick()
                emitToast("LexiconBot played ${move.word} (+${move.pointsEarned})")
              }
            }.onFailure { err ->
              soundFx.playError()
              val msg = err.message ?: "LexiconBot move failed"
              _boardState.value = _boardState.value.copy(lastMoveError = msg)
              emitToast(msg, isError = true)
            }
          }
        }
      }
    }
  }

  fun openMatch(matchId: String, asSpectator: Boolean = false) {
    _activeMatchId.value = matchId
    _activeMovesError.value = null
    _boardState.value = BoardSelectionState(isSpectator = asSpectator)
    _replayIndex.value = 0
    stopReplayAutoPlay()
  }

  fun onBoardCellTapped(row: Int, col: Int) {
    val current = _boardState.value
    if (current.isSpectator) return
    val match = (activeMatch.value as? UiState.Success)?.data
    val maxRow = ((match?.rows?.toInt() ?: 10) - 1).coerceAtLeast(0)
    val maxCol = ((match?.cols?.toInt() ?: 10) - 1).coerceAtLeast(0)
    val r = row.coerceIn(0, maxRow)
    val c = col.coerceIn(0, maxCol)
    soundFx.playClick()
    _boardState.value = if (current.selectedRow == r && current.selectedCol == c) {
      current.copy(direction = if (current.direction == "H") "V" else "H", lastMoveError = null)
    } else {
      current.copy(selectedRow = r, selectedCol = c, lastMoveError = null)
    }
  }

  fun onBoardCellDragged(row: Int, col: Int) {
    val current = _boardState.value
    if (current.isSpectator) return
    val match = (activeMatch.value as? UiState.Success)?.data ?: return
    val maxRow = (match.rows.toInt() - 1).coerceAtLeast(0)
    val maxCol = (match.cols.toInt() - 1).coerceAtLeast(0)
    val clampedRow = row.coerceIn(0, maxRow)
    val clampedCol = col.coerceIn(0, maxCol)
    if (current.selectedRow != clampedRow || current.selectedCol != clampedCol || current.lastMoveError != null) {
      if (current.selectedRow != clampedRow || current.selectedCol != clampedCol) {
        soundFx.playClick()
      }
      _boardState.value = current.copy(
        selectedRow = clampedRow,
        selectedCol = clampedCol,
        lastMoveError = null
      )
    }
  }

  fun toggleDirection() {
    soundFx.playClick()
    val current = _boardState.value
    _boardState.value = current.copy(
      direction = if (current.direction == "H") "V" else "H",
      lastMoveError = null
    )
  }

  fun updateWordInput(raw: String) {
    val filtered = raw.uppercase().filter { it in 'A'..'Z' }.take(12)
    _boardState.value = _boardState.value.copy(wordInput = filtered, lastMoveError = null)
  }

  fun submitWordMove() {
    val match = (activeMatch.value as? UiState.Success)?.data ?: return
    val bs = _boardState.value
    if (bs.wordInput.length < 2) {
      val msg = "Enter at least 2 English letters."
      soundFx.playError()
      _boardState.value = bs.copy(lastMoveError = msg)
      emitToast(msg, isError = true)
      return
    }
    if (bs.isSubmitting) return

    if (match.visibility == "offline") {
      val bundle = _localMatches.value[match.id] ?: return
      viewModelScope.launch {
        _boardState.value = _boardState.value.copy(isSubmitting = true, lastMoveError = null)
        val clientMoveId = "local_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}"
        val res = LocalPassAndPlayStore.submitMove(
          bundle = bundle,
          word = bs.wordInput,
          startRow = bs.selectedRow,
          startCol = bs.selectedCol,
          direction = bs.direction,
          clientMoveId = clientMoveId
        )
        _boardState.value = _boardState.value.copy(isSubmitting = false)
        res.onSuccess { success ->
          _localMatches.value = _localMatches.value + (match.id to success.bundle)
          _boardState.value = _boardState.value.copy(wordInput = "", lastMoveError = null)
          val updatedMatch = success.bundle.match
          if (updatedMatch.status == "completed") {
            soundFx.playWin()
            emitToast("+${success.move.pointsEarned} pts for ${success.move.word}! Match complete!")
          } else {
            soundFx.playSuccess()
            val nextName = updatedMatch.playerNames[updatedMatch.currentTurnPlayerId] ?: "Next Player"
            emitToast("+${success.move.pointsEarned} pts! Pass device to $nextName.")
          }
        }.onFailure { err ->
          val msg = err.message ?: "Invalid move"
          soundFx.playError()
          _boardState.value = _boardState.value.copy(lastMoveError = msg)
          emitToast(msg, isError = true)
        }
      }
      return
    }

    val user = (currentUser.value as? UiState.Success)?.data ?: return
    viewModelScope.launch {
      _boardState.value = _boardState.value.copy(isSubmitting = true, lastMoveError = null)
      val clientMoveId = "cm_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}"
      val res = repository.submitMove(
        matchId = match.id,
        user = user,
        word = bs.wordInput,
        startRow = bs.selectedRow,
        startCol = bs.selectedCol,
        direction = bs.direction,
        clientMoveId = clientMoveId
      )
      _boardState.value = _boardState.value.copy(isSubmitting = false)
      res.onSuccess { success ->
        _boardState.value = _boardState.value.copy(wordInput = "", lastMoveError = null)
        if (success.match.status == "completed") {
          soundFx.playWin()
        } else {
          soundFx.playSuccess()
        }
        emitToast("+${success.move.pointsEarned} pts for ${success.move.word}!")
      }.onFailure { err ->
        val msg = err.message ?: "Invalid move"
        soundFx.playError()
        _boardState.value = _boardState.value.copy(lastMoveError = msg)
        emitToast(msg, isError = true)
      }
    }
  }

  fun createOfflinePassAndPlayMatch(
    preset: BoardPreset = BoardPreset.PRESET_6X6,
    player1Name: String = "",
    player2Name: String = "Player 2",
    turnTimerSec: Long = 0L
  ) {
    val user = (currentUser.value as? UiState.Success)?.data
    val authName = Firebase.auth.currentUser?.displayName?.trim().orEmpty()
    val fallbackP1 = user?.username?.takeIf { it.isNotBlank() }
      ?: authName.takeIf { it.length >= 2 }
      ?: "Player 1"
    val bundle = LocalPassAndPlayStore.createMatch(
      preset = preset,
      player1Name = player1Name.ifBlank { fallbackP1 },
      player2Name = player2Name.ifBlank { "Player 2" },
      player1Id = currentUserId.ifBlank { "local_p1" },
      player1Avatar = user?.avatar ?: "♟️",
      turnTimerSec = turnTimerSec
    )
    _localMatches.value = _localMatches.value + (bundle.match.id to bundle)
    soundFx.playSuccess()
    openMatch(bundle.match.id, asSpectator = false)
    val firstName = bundle.match.playerNames[bundle.match.currentTurnPlayerId] ?: "Player 1"
    emitToast("Offline 1v1 started! $firstName goes first.")
    _matchNavEvents.tryEmit(MatchNavigationEvent(bundle.match.id, false))
  }

  fun createMatch(
    preset: BoardPreset,
    vsBot: Boolean,
    visibility: String,
    allowSpectators: Boolean,
    turnTimerSec: Long
  ) {
    val user = (currentUser.value as? UiState.Success)?.data ?: return
    if (_isBusyAction.value) return
    viewModelScope.launch {
      _isBusyAction.value = true
      val res = repository.createMatch(user, preset, vsBot, visibility, allowSpectators, turnTimerSec)
      _isBusyAction.value = false
      res.onSuccess { matchId ->
        soundFx.playSuccess()
        openMatch(matchId, asSpectator = false)
        _matchNavEvents.tryEmit(MatchNavigationEvent(matchId, false))
      }.onFailure { err ->
        soundFx.playError()
        emitToast(err.message ?: "Could not create match", isError = true)
      }
    }
  }

  fun quickMatchmake(preset: BoardPreset = BoardPreset.PRESET_6X6) {
    val user = (currentUser.value as? UiState.Success)?.data ?: return
    if (_isBusyAction.value) return
    viewModelScope.launch {
      _isBusyAction.value = true
      val res = repository.quickMatchmake(user, preset)
      _isBusyAction.value = false
      res.onSuccess { (matchId, matched) ->
        soundFx.playSuccess()
        emitToast(if (matched) "Opponent found!" else "Waiting room created! Share the code or wait.")
        openMatch(matchId, asSpectator = false)
        _matchNavEvents.tryEmit(MatchNavigationEvent(matchId, false))
      }.onFailure { err ->
        soundFx.playError()
        emitToast(err.message ?: "Matchmaking failed", isError = true)
      }
    }
  }

  fun joinMatchById(matchId: String, asSpectator: Boolean) {
    val user = (currentUser.value as? UiState.Success)?.data ?: return
    if (_isBusyAction.value) return
    viewModelScope.launch {
      _isBusyAction.value = true
      val res = repository.joinMatchById(user, matchId, asSpectator)
      _isBusyAction.value = false
      res.onSuccess { id ->
        soundFx.playSuccess()
        openMatch(id, asSpectator = asSpectator)
        _matchNavEvents.tryEmit(MatchNavigationEvent(id, asSpectator))
      }.onFailure { err ->
        soundFx.playError()
        emitToast(err.message ?: "Could not join match", isError = true)
      }
    }
  }

  fun joinMatchByRoomCode(roomCode: String, asSpectator: Boolean) {
    val user = (currentUser.value as? UiState.Success)?.data ?: return
    if (_isBusyAction.value) return
    viewModelScope.launch {
      _isBusyAction.value = true
      val res = repository.joinMatchByRoomCode(user, roomCode, asSpectator)
      _isBusyAction.value = false
      res.onSuccess { id ->
        soundFx.playSuccess()
        openMatch(id, asSpectator = asSpectator)
        _matchNavEvents.tryEmit(MatchNavigationEvent(id, asSpectator))
      }.onFailure { err ->
        soundFx.playError()
        emitToast(err.message ?: "Could not join room", isError = true)
      }
    }
  }

  fun resignActiveMatch() {
    val match = (activeMatch.value as? UiState.Success)?.data ?: return
    if (match.visibility == "offline") {
      val bundle = _localMatches.value[match.id] ?: return
      val activeName = match.playerNames[match.currentTurnPlayerId] ?: "Player"
      LocalPassAndPlayStore.resignActivePlayer(bundle)
        .onSuccess { updated ->
          _localMatches.value = _localMatches.value + (match.id to updated)
          soundFx.playError()
          emitToast("$activeName resigned the match.")
        }
        .onFailure { err ->
          emitToast(err.message ?: "Could not resign", isError = true)
        }
      return
    }
    viewModelScope.launch {
      val res = repository.resignMatch(match.id)
      res.onSuccess {
        soundFx.playError()
        emitToast("You resigned the match.")
      }.onFailure { err ->
        emitToast(err.message ?: "Could not resign", isError = true)
      }
    }
  }

  fun offerOrAcceptDraw() {
    val match = (activeMatch.value as? UiState.Success)?.data ?: return
    if (match.visibility == "offline") {
      val bundle = _localMatches.value[match.id] ?: return
      LocalPassAndPlayStore.offerOrAcceptDraw(bundle)
        .onSuccess { (updated, accepted) ->
          _localMatches.value = _localMatches.value + (match.id to updated)
          if (accepted) {
            soundFx.playWin()
            emitToast("Mutual draw accepted!")
          } else {
            soundFx.playClick()
            val nextId = updated.match.playerIds.firstOrNull { it != updated.match.endOfferBy }
            val nextName = nextId?.let { updated.match.playerNames[it] } ?: "Opponent"
            emitToast("Draw proposed — pass to $nextName to accept or continue.")
          }
        }
        .onFailure { err ->
          emitToast(err.message ?: "Draw action failed", isError = true)
        }
      return
    }
    viewModelScope.launch {
      val res = repository.offerOrAcceptDraw(match.id)
      res.onSuccess { accepted ->
        soundFx.playClick()
        emitToast(if (accepted) "Draw accepted!" else "Draw offer sent to opponent.")
      }.onFailure { err ->
        emitToast(err.message ?: "Draw action failed", isError = true)
      }
    }
  }

  fun declineDrawOffer() {
    val match = (activeMatch.value as? UiState.Success)?.data ?: return
    if (match.visibility != "offline") return
    val bundle = _localMatches.value[match.id] ?: return
    _localMatches.value = _localMatches.value + (match.id to LocalPassAndPlayStore.declineDraw(bundle))
    soundFx.playClick()
    emitToast("Draw declined — continue playing.")
  }

  fun claimActiveTimeout() {
    val match = (activeMatch.value as? UiState.Success)?.data ?: return
    if (match.status != "active" || match.turnTimerSec <= 0L || _remainingSeconds.value > 0) return
    if (match.visibility == "offline") {
      val bundle = _localMatches.value[match.id] ?: return
      LocalPassAndPlayStore.claimTimeout(bundle)
        .onSuccess { updated ->
          _localMatches.value = _localMatches.value + (match.id to updated)
          soundFx.playWin()
          emitToast("Turn timer expired — match ended.")
        }
        .onFailure { err ->
          emitToast(err.message ?: "Timeout claim failed", isError = true)
        }
      return
    }
    viewModelScope.launch {
      val res = repository.claimTimeout(match.id, "timer_expired")
      res.onSuccess {
        soundFx.playWin()
        emitToast("Turn timer expired — match ended.")
      }.onFailure { err ->
        emitToast(err.message ?: "Timeout claim failed", isError = true)
      }
    }
  }

  fun setLeaderboardPeriod(period: LeaderboardPeriod) {
    _leaderboardPeriod.value = period
    refreshLeaderboard()
  }

  fun refreshLeaderboard() {
    viewModelScope.launch {
      _leaderboard.value = UiState.Loading
      val res = repository.fetchLeaderboard(_leaderboardPeriod.value)
      res.onSuccess { entries ->
        _leaderboard.value = UiState.Success(entries)
      }.onFailure { err ->
        _leaderboard.value = UiState.Error(err.message ?: "Failed to load leaderboard")
      }
    }
  }

  fun updateAvatar(avatar: String) {
    viewModelScope.launch {
      repository.updateProfile(avatar = avatar).onSuccess {
        soundFx.playClick()
        emitToast("Avatar updated!")
      }.onFailure { err ->
        emitToast(err.message ?: "Failed to update avatar", isError = true)
      }
    }
  }

  fun updateUsername(username: String) {
    viewModelScope.launch {
      repository.updateProfile(username = username).onSuccess {
        soundFx.playSuccess()
        emitToast("Username updated!")
      }.onFailure { err ->
        emitToast(err.message ?: "Failed to update username", isError = true)
      }
    }
  }

  fun toggleSound() {
    val user = (currentUser.value as? UiState.Success)?.data ?: return
    val next = !user.soundEnabled
    soundFx.enabled = next
    viewModelScope.launch {
      repository.updateProfile(soundEnabled = next).onFailure { err ->
        emitToast(err.message ?: "Failed to save sound preference", isError = true)
      }
    }
  }

  fun sendFriendRequest(targetUsername: String) {
    val user = (currentUser.value as? UiState.Success)?.data ?: return
    val existing = (friendships.value as? UiState.Success)?.data ?: emptyList()
    viewModelScope.launch {
      repository.sendFriendRequest(user, targetUsername, existing).onSuccess {
        soundFx.playSuccess()
        emitToast("Friend request sent!")
      }.onFailure { err ->
        soundFx.playError()
        emitToast(err.message ?: "Could not send request", isError = true)
      }
    }
  }

  fun respondToFriendRequest(friendshipId: String, accept: Boolean) {
    viewModelScope.launch {
      repository.respondToFriendRequest(friendshipId, accept).onSuccess {
        soundFx.playClick()
        emitToast(if (accept) "Friend request accepted!" else "Friend request declined.")
      }.onFailure { err ->
        emitToast(err.message ?: "Action failed", isError = true)
      }
    }
  }

  fun markNotificationRead(notifId: String) {
    viewModelScope.launch {
      repository.markNotificationRead(notifId).onFailure { err ->
        soundFx.playError()
        emitToast(err.message ?: "Could not mark notification read", isError = true)
      }
    }
  }

  fun submitReport(targetUsername: String, reason: String) {
    val user = (currentUser.value as? UiState.Success)?.data ?: return
    viewModelScope.launch {
      repository.submitReport(user, targetUsername, reason).onSuccess {
        soundFx.playSuccess()
        emitToast("Report submitted to moderators.")
      }.onFailure { err ->
        soundFx.playError()
        emitToast(err.message ?: "Could not submit report", isError = true)
      }
    }
  }

  fun publishAnnouncement(title: String, message: String) {
    viewModelScope.launch {
      repository.publishAnnouncement(title, message).onSuccess {
        soundFx.playSuccess()
        emitToast("Announcement published!")
      }.onFailure { err ->
        emitToast(err.message ?: "Publish failed", isError = true)
      }
    }
  }

  fun toggleUserSuspension(targetUid: String, suspend: Boolean) {
    viewModelScope.launch {
      repository.toggleUserSuspension(targetUid, suspend).onSuccess {
        soundFx.playClick()
        emitToast(if (suspend) "Account suspended." else "Account unsuspended.")
      }.onFailure { err ->
        emitToast(err.message ?: "Suspension update failed", isError = true)
      }
    }
  }

  fun resolveReport(reportId: String) {
    viewModelScope.launch {
      repository.resolveReport(reportId).onSuccess {
        soundFx.playClick()
        emitToast("Report marked resolved.")
      }.onFailure { err ->
        emitToast(err.message ?: "Failed to resolve report", isError = true)
      }
    }
  }

  // --- Replay controls ---
  fun resetReplay() {
    stopReplayAutoPlay()
    _replayIndex.value = 0
  }

  fun stepReplayPrev() {
    soundFx.playClick()
    stopReplayAutoPlay()
    _replayIndex.value = (_replayIndex.value - 1).coerceAtLeast(0)
  }

  fun stepReplayNext() {
    val total = activeMoves.value.size
    soundFx.playClick()
    stopReplayAutoPlay()
    _replayIndex.value = (_replayIndex.value + 1).coerceAtMost(total)
  }

  fun toggleReplayAutoPlay() {
    if (_isReplayPlaying.value) {
      stopReplayAutoPlay()
    } else {
      val total = activeMoves.value.size
      if (_replayIndex.value >= total) _replayIndex.value = 0
      _isReplayPlaying.value = true
      replayJob = viewModelScope.launch {
        while (_isReplayPlaying.value) {
          delay(900L)
          val maxMoves = activeMoves.value.size
          if (_replayIndex.value >= maxMoves) {
            _isReplayPlaying.value = false
            break
          }
          _replayIndex.value += 1
          soundFx.playClick()
        }
      }
    }
  }

  fun stopReplayAutoPlay() {
    replayJob?.cancel()
    replayJob = null
    _isReplayPlaying.value = false
  }

  fun emitToast(text: String, isError: Boolean = false) {
    _toastMessages.tryEmit(ToastMessage(text, isError))
  }

  private fun <T> Flow<T>.toUiState(fallbackMessage: String): Flow<UiState<T>> =
    map<T, UiState<T>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, fallbackMessage, rootError)
        emit(UiState.Error(rootError.message ?: fallbackMessage))
      }

  override fun onCleared() {
    super.onCleared()
    replayJob?.cancel()
    botTriggerJob?.cancel()
  }

  private companion object {
    const val TAG = "MainViewModel"
  }
}
