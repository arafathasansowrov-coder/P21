package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.P21SoundFx
import com.example.data.LocalOfflineMatch
import com.example.data.LocalPassAndPlayStore
import com.example.data.MatchRecord
import com.example.data.MoveRecord
import com.example.engine.BoardPreset
import com.example.engine.GhostPreviewResult
import com.example.engine.P21Dictionary
import com.example.engine.P21Engine
import java.util.UUID
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class OfflinePassAndPlayViewModel : ViewModel() {

  val soundFx = P21SoundFx()

  private val _soundEnabled = MutableStateFlow(true)
  val soundEnabled: StateFlow<Boolean> = _soundEnabled.asStateFlow()

  private val _toastMessages = MutableSharedFlow<ToastMessage>(extraBufferCapacity = 16)
  val toastMessages: SharedFlow<ToastMessage> = _toastMessages.asSharedFlow()

  private val _bundle = MutableStateFlow<LocalOfflineMatch?>(null)

  private val _history = MutableStateFlow<List<LocalOfflineMatch>>(emptyList())
  val offlineHistory: StateFlow<List<LocalOfflineMatch>> = _history.asStateFlow()

  private fun setBundleAndRecordHistory(updated: LocalOfflineMatch) {
    _bundle.value = updated
    val list = _history.value.filterNot { it.match.id == updated.match.id }
    _history.value = listOf(updated) + list
  }

  val activeMatch: StateFlow<UiState<MatchRecord?>> = _bundle
    .map { UiState.Success(it?.match) }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(null))

  val activeMoves: StateFlow<List<MoveRecord>> = _bundle
    .map { it?.moves.orEmpty() }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  private val _boardState = MutableStateFlow(BoardSelectionState())
  val boardState: StateFlow<BoardSelectionState> = _boardState.asStateFlow()

  private val _onlineDictVersion = MutableStateFlow(0)
  private val _isCheckingWord = MutableStateFlow(false)

  val ghostPreviewResult: StateFlow<GhostPreviewResult> = combine(
    _bundle,
    _boardState,
    _onlineDictVersion,
    _isCheckingWord
  ) { bundle, bs, _, isChecking ->
    val match = bundle?.match ?: return@combine GhostPreviewResult()
    if (match.status != "active") return@combine GhostPreviewResult()
    if (match.vsBot && match.currentTurnPlayerId == P21Engine.BOT_PLAYER_ID) {
      return@combine GhostPreviewResult()
    }
    P21Engine.evaluateGhostPlacement(
      match = match.toEngineState(bundle.moves),
      playerId = match.currentTurnPlayerId,
      word = bs.wordInput,
      startRow = bs.selectedRow,
      startCol = bs.selectedCol,
      direction = bs.direction,
      isCheckingOnline = isChecking
    )
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), GhostPreviewResult())

  private val _remainingSeconds = MutableStateFlow(-1)
  val remainingSeconds: StateFlow<Int> = _remainingSeconds.asStateFlow()

  private val _replayIndex = MutableStateFlow(0)
  val replayIndex: StateFlow<Int> = _replayIndex.asStateFlow()

  private val _isReplayPlaying = MutableStateFlow(false)
  val isReplayPlaying: StateFlow<Boolean> = _isReplayPlaying.asStateFlow()

  private var replayJob: Job? = null
  private var botTriggerJob: Job? = null

  init {
    observeDictionaryLookups()
    observeCountdownReactively()
    observeBotTurns()
  }

  private fun observeBotTurns() {
    viewModelScope.launch {
      _bundle
        .map { it?.match }
        .distinctUntilChanged { old, new ->
          old?.id == new?.id &&
            old?.status == new?.status &&
            old?.moveCount == new?.moveCount &&
            old?.currentTurnPlayerId == new?.currentTurnPlayerId
        }
        .collectLatest { match ->
          botTriggerJob?.cancel()
          if (
            match != null &&
            match.vsBot &&
            match.status == "active" &&
            match.currentTurnPlayerId == P21Engine.BOT_PLAYER_ID
          ) {
            botTriggerJob = launch {
              _boardState.value = _boardState.value.copy(isBotThinking = true)
              delay(550L)
              val latestBundle = _bundle.value ?: run {
                _boardState.value = _boardState.value.copy(isBotThinking = false)
                return@launch
              }
              LocalPassAndPlayStore.submitBotMove(latestBundle)
                .onSuccess { res ->
                  setBundleAndRecordHistory(res.bundle)
                  val botMove = res.move
                  if (botMove != null) {
                    if (res.bundle.match.status == "completed") {
                      soundFx.playWin()
                    } else {
                      soundFx.playSuccess()
                    }
                    emitToast("LexiconBot played ${botMove.word} (+${botMove.pointsEarned} pts)")
                  } else {
                    emitToast("LexiconBot has no valid moves — you win!")
                  }
                }
                .onFailure { err ->
                  emitToast(err.message ?: "LexiconBot move failed", isError = true)
                }
              _boardState.value = _boardState.value.copy(isBotThinking = false)
            }
          } else {
            _boardState.value = _boardState.value.copy(isBotThinking = false)
          }
        }
    }
  }

  private fun observeDictionaryLookups() {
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
      _bundle
        .map { it?.match }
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

  fun startNewMatch(
    preset: BoardPreset = BoardPreset.PRESET_6X6,
    player1Name: String = "Player 1",
    player2Name: String = "Player 2",
    turnTimerSec: Long = 0L,
    vsBot: Boolean = false
  ): String {
    stopReplayAutoPlay()
    botTriggerJob?.cancel()
    val created = LocalPassAndPlayStore.createMatch(
      preset = preset,
      player1Name = player1Name,
      player2Name = player2Name,
      turnTimerSec = turnTimerSec,
      vsBot = vsBot
    )
    setBundleAndRecordHistory(created)
    _boardState.value = BoardSelectionState()
    _replayIndex.value = 0
    soundFx.playSuccess()
    val firstName = created.match.playerNames[created.match.currentTurnPlayerId] ?: "Player 1"
    emitToast(
      if (vsBot) {
        "Offline match vs LexiconBot started! Your move."
      } else {
        "Offline 1v1 started! $firstName goes first."
      }
    )
    return created.match.id
  }

  fun openOfflineMatch(matchId: String): Boolean {
    val found = _history.value.firstOrNull { it.match.id == matchId } ?: return false
    stopReplayAutoPlay()
    botTriggerJob?.cancel()
    _bundle.value = found
    _boardState.value = BoardSelectionState()
    _replayIndex.value = 0
    return true
  }

  fun resetActiveBoard() {
    val current = _bundle.value?.match
    if (current == null) {
      startNewMatch(
        preset = BoardPreset.PRESET_10X10,
        player1Name = "You",
        player2Name = "Opponent",
        turnTimerSec = 90L,
        vsBot = true
      )
      return
    }
    val preset = BoardPreset.entries.firstOrNull {
      it.rows.toLong() == current.rows && it.cols.toLong() == current.cols
    } ?: BoardPreset.PRESET_6X6
    val p1Id = current.playerIds.getOrNull(0)
    val p2Id = current.playerIds.getOrNull(1)
    val p1Name = p1Id?.let { current.playerNames[it] } ?: "You"
    val p2Name = p2Id?.let { current.playerNames[it] } ?: "Opponent"
    startNewMatch(
      preset = preset,
      player1Name = p1Name,
      player2Name = p2Name,
      turnTimerSec = current.turnTimerSec,
      vsBot = current.vsBot
    )
  }

  fun toggleSound() {
    val next = !_soundEnabled.value
    _soundEnabled.value = next
    soundFx.enabled = next
    if (next) soundFx.playClick()
  }

  fun onBoardCellTapped(row: Int, col: Int) {
    val current = _boardState.value
    val match = _bundle.value?.match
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
    val match = _bundle.value?.match ?: return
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
    val bundle = _bundle.value ?: return
    val bs = _boardState.value
    if (bs.wordInput.length < 2) {
      val msg = "Enter at least 2 English letters."
      soundFx.playError()
      _boardState.value = bs.copy(lastMoveError = msg)
      emitToast(msg, isError = true)
      return
    }
    if (bs.isSubmitting) return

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
        setBundleAndRecordHistory(success.bundle)
        _boardState.value = _boardState.value.copy(wordInput = "", lastMoveError = null)
        val updatedMatch = success.bundle.match
        if (updatedMatch.status == "completed") {
          soundFx.playWin()
          emitToast("+${success.move.pointsEarned} pts for ${success.move.word}! Match complete.")
        } else if (updatedMatch.vsBot) {
          soundFx.playSuccess()
          emitToast("+${success.move.pointsEarned} pts for ${success.move.word}!")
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
  }

  fun offerOrAcceptDraw() {
    val bundle = _bundle.value ?: return
    LocalPassAndPlayStore.offerOrAcceptDraw(bundle)
      .onSuccess { (updated, accepted) ->
        setBundleAndRecordHistory(updated)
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
  }

  fun declineDrawOffer() {
    val bundle = _bundle.value ?: return
    setBundleAndRecordHistory(LocalPassAndPlayStore.declineDraw(bundle))
    soundFx.playClick()
    emitToast("Draw declined — continue playing.")
  }

  fun resignActiveMatch() {
    val bundle = _bundle.value ?: return
    val activeName = bundle.match.playerNames[bundle.match.currentTurnPlayerId] ?: "Player"
    LocalPassAndPlayStore.resignActivePlayer(bundle)
      .onSuccess { updated ->
        setBundleAndRecordHistory(updated)
        soundFx.playError()
        emitToast("$activeName resigned the match.")
      }
      .onFailure { err ->
        emitToast(err.message ?: "Could not resign", isError = true)
      }
  }

  fun claimActiveTimeout() {
    val bundle = _bundle.value ?: return
    if (bundle.match.turnTimerSec <= 0L || _remainingSeconds.value > 0) return
    LocalPassAndPlayStore.claimTimeout(bundle)
      .onSuccess { updated ->
        setBundleAndRecordHistory(updated)
        soundFx.playWin()
        emitToast("Turn timer expired — match ended.")
      }
      .onFailure { err ->
        emitToast(err.message ?: "Timeout claim failed", isError = true)
      }
  }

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

  override fun onCleared() {
    super.onCleared()
    replayJob?.cancel()
    botTriggerJob?.cancel()
  }
}
