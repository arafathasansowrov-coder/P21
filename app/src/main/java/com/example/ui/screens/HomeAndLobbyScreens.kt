package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AnnouncementRecord
import com.example.data.MatchRecord
import com.example.data.UserPrivate
import com.example.engine.BoardPreset
import com.example.ui.UiState
import com.example.ui.components.P21Card
import com.example.ui.components.P21DangerButton
import com.example.ui.components.P21EmeraldButton
import com.example.ui.components.P21GoldButton
import com.example.ui.components.P21SecondaryButton
import com.example.ui.components.StatMiniTile
import com.example.ui.theme.CoralText
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.IvoryMuted
import com.example.ui.theme.MutedGold
import com.example.ui.theme.SlateLight
import com.example.ui.theme.WarmIvory

enum class MatchOpponentMode {
  MULTIPLAYER,
  BOT,
  PASS_AND_PLAY
}

@Composable
fun HomeScreen(
  userState: UiState<UserPrivate?>,
  announcementsState: UiState<List<AnnouncementRecord>>,
  myMatchesState: UiState<List<MatchRecord>>,
  isAdmin: Boolean,
  isBusy: Boolean,
  onPlayBot: () -> Unit,
  onPlayPassAndPlay: () -> Unit,
  onQuickMatch: () -> Unit,
  onNavigateCreate: () -> Unit,
  onNavigateJoin: () -> Unit,
  onNavigateLobby: () -> Unit,
  onNavigateLeaderboard: () -> Unit,
  onNavigateHistory: () -> Unit,
  onNavigateFriends: () -> Unit,
  onNavigateRules: () -> Unit,
  onNavigateAdmin: () -> Unit,
  onResumeMatch: (String) -> Unit
) {
  val user = (userState as? UiState.Success)?.data
  val announcements = (announcementsState as? UiState.Success)?.data.orEmpty()
  val activeMatches = (myMatchesState as? UiState.Success)?.data
    .orEmpty()
    .filter { it.status != "completed" }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(16.dp),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = 760.dp)
        .fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
      if (userState is UiState.Loading && user == null) {
        P21Card {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            CircularProgressIndicator(modifier = Modifier.size(24.dp), color = MutedGold)
            Text("Loading your P-21 profile...", color = WarmIvory)
          }
          P21EmeraldButton(
            text = "Pass & Play Offline (1v1)",
            onClick = onPlayPassAndPlay,
            modifier = Modifier.fillMaxWidth(),
            testTag = "home_offline_pass_play_button"
          )
        }
      } else if (userState is UiState.Error) {
        P21Card(borderColor = CoralText) {
          Text(userState.message, color = CoralText, style = MaterialTheme.typography.bodyMedium)
          P21EmeraldButton(
            text = "Pass & Play Offline (1v1)",
            onClick = onPlayPassAndPlay,
            modifier = Modifier.fillMaxWidth(),
            testTag = "home_offline_pass_play_button"
          )
        }
      }

      if (user != null) {
        P21Card {
          Text(
            text = "Welcome back, ${user.avatar} ${user.username}",
            style = MaterialTheme.typography.headlineMedium,
            color = WarmIvory
          )
          if (user.suspended) {
            Text(
              text = "Your account is currently suspended.",
              color = CoralText,
              style = MaterialTheme.typography.labelLarge
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            StatMiniTile(
              value = user.rating.toString(),
              label = "ELO Rating",
              highlight = true,
              modifier = Modifier.weight(1f)
            )
            StatMiniTile(
              value = user.wins.toString(),
              label = "Wins",
              modifier = Modifier.weight(1f)
            )
            StatMiniTile(
              value = user.bestWord.ifBlank { "—" },
              label = "Best Word",
              modifier = Modifier.weight(1f)
            )
          }

          Spacer(Modifier.height(4.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            P21GoldButton(
              text = "vs LexiconBot",
              onClick = onPlayBot,
              enabled = !isBusy && !user.suspended,
              modifier = Modifier.weight(1f),
              testTag = "play_bot_button"
            )
            P21EmeraldButton(
              text = "Quick Match",
              onClick = onQuickMatch,
              enabled = !isBusy && !user.suspended,
              modifier = Modifier.weight(1f),
              testTag = "quick_match_button"
            )
          }
          P21EmeraldButton(
            text = "Pass & Play Offline (1v1 Same Device)",
            onClick = onPlayPassAndPlay,
            enabled = !isBusy,
            modifier = Modifier.fillMaxWidth(),
            testTag = "home_offline_pass_play_button"
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            P21SecondaryButton(
              text = "Create Room",
              onClick = onNavigateCreate,
              modifier = Modifier.weight(1f),
              testTag = "home_create_room_button"
            )
            P21SecondaryButton(
              text = "Join Code",
              onClick = onNavigateJoin,
              modifier = Modifier.weight(1f),
              testTag = "home_join_code_button"
            )
          }
        }
      }

      if (announcements.isNotEmpty()) {
        val latest = announcements.first()
        P21Card(borderColor = EmeraldAccent.copy(alpha = 0.7f)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Icon(Icons.Default.Campaign, contentDescription = "Announcement", tint = EmeraldAccent)
            Text(latest.title, style = MaterialTheme.typography.titleMedium, color = WarmIvory)
          }
          Text(latest.message, style = MaterialTheme.typography.bodyMedium, color = IvoryMuted)
        }
      }

      P21Card {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("Active Matches", style = MaterialTheme.typography.titleLarge, color = WarmIvory)
          P21SecondaryButton(
            text = "Public Lobby",
            onClick = onNavigateLobby,
            testTag = "home_browse_lobby_button"
          )
        }

        if (activeMatches.isEmpty()) {
          Text(
            text = "No active matches right now. Challenge LexiconBot or join the public lobby!",
            style = MaterialTheme.typography.bodyMedium,
            color = IvoryMuted
          )
        } else {
          activeMatches.forEach { match ->
            MatchListItemRow(
              match = match,
              actionLabel = "Resume",
              actionTestTag = "resume_match_${match.id}",
              onAction = { onResumeMatch(match.id) }
            )
          }
        }
      }

      P21Card {
        Text("Quick Navigation", style = MaterialTheme.typography.titleLarge, color = WarmIvory)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          P21SecondaryButton(
            text = "Leaderboards",
            onClick = onNavigateLeaderboard,
            modifier = Modifier.weight(1f),
            testTag = "home_leaderboard_button"
          )
          P21SecondaryButton(
            text = "Match History",
            onClick = onNavigateHistory,
            modifier = Modifier.weight(1f),
            testTag = "home_history_button"
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          P21SecondaryButton(
            text = "Friends",
            onClick = onNavigateFriends,
            modifier = Modifier.weight(1f),
            testTag = "home_friends_button"
          )
          P21SecondaryButton(
            text = "Rules & Scoring",
            onClick = onNavigateRules,
            modifier = Modifier.weight(1f),
            testTag = "home_rules_button"
          )
        }
        if (isAdmin) {
          P21DangerButton(
            text = "Admin Console",
            onClick = onNavigateAdmin,
            modifier = Modifier.fillMaxWidth(),
            testTag = "home_admin_button"
          )
        }
      }
    }
  }
}

@Composable
fun LobbyScreen(
  currentUserId: String,
  publicMatchesState: UiState<List<MatchRecord>>,
  isBusy: Boolean,
  onSkillMatchmake: () -> Unit,
  onNavigateCreate: () -> Unit,
  onJoinPlayer: (String) -> Unit,
  onJoinSpectator: (String) -> Unit
) {
  val matches = (publicMatchesState as? UiState.Success)?.data
    .orEmpty()
    .filter { it.status != "completed" }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(16.dp),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = 760.dp)
        .fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text("Public Lobby", style = MaterialTheme.typography.headlineMedium, color = WarmIvory)
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        P21GoldButton(
          text = "Skill Matchmake",
          onClick = onSkillMatchmake,
          enabled = !isBusy,
          modifier = Modifier.weight(1f),
          testTag = "lobby_matchmake_button"
        )
        P21SecondaryButton(
          text = "Create Room",
          onClick = onNavigateCreate,
          modifier = Modifier.weight(1f),
          testTag = "lobby_create_button"
        )
      }

      when (publicMatchesState) {
        is UiState.Loading -> {
          P21Card {
            CircularProgressIndicator(color = MutedGold, modifier = Modifier.size(24.dp))
          }
        }
        is UiState.Error -> {
          P21Card(borderColor = CoralText) {
            Text(publicMatchesState.message, color = CoralText)
          }
        }
        is UiState.Success -> {
          P21Card {
            if (matches.isEmpty()) {
              Text(
                text = "No public rooms open right now. Create one or start Skill Matchmake!",
                color = IvoryMuted,
                style = MaterialTheme.typography.bodyMedium
              )
            } else {
              matches.forEach { match ->
                P21Card(
                  borderColor = MutedGold.copy(alpha = 0.25f),
                  contentPadding = 12.dp
                ) {
                  val playersTitle = match.playerIds.joinToString(" vs ") { pid ->
                    val av = match.playerAvatars[pid] ?: "♟️"
                    val nm = match.playerNames[pid] ?: "Player"
                    val rt = match.playerRatings[pid] ?: 1200L
                    "$av $nm ($rt)"
                  }
                  Text(playersTitle, style = MaterialTheme.typography.titleMedium, color = WarmIvory)
                  Text(
                    text = "${match.rows}×${match.cols} Grid · ${match.status.uppercase()} · Code: ${match.roomCode}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = IvoryMuted
                  )
                  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (match.status == "waiting" && !match.playerIds.contains(currentUserId)) {
                      P21GoldButton(
                        text = "Join",
                        onClick = { onJoinPlayer(match.id) },
                        enabled = !isBusy,
                        testTag = "lobby_join_${match.id}"
                      )
                    } else if (match.playerIds.contains(currentUserId)) {
                      P21GoldButton(
                        text = "Open",
                        onClick = { onJoinPlayer(match.id) },
                        testTag = "lobby_open_${match.id}"
                      )
                    }
                    if (match.allowSpectators && !match.playerIds.contains(currentUserId)) {
                      P21SecondaryButton(
                        text = "Watch",
                        onClick = { onJoinSpectator(match.id) },
                        enabled = !isBusy,
                        testTag = "lobby_watch_${match.id}"
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun CreateMatchScreen(
  isBusy: Boolean,
  offlineOnly: Boolean = false,
  defaultPlayer1Name: String = "Player 1",
  initialMode: MatchOpponentMode = if (offlineOnly) MatchOpponentMode.PASS_AND_PLAY else MatchOpponentMode.MULTIPLAYER,
  onCreateMatch: (BoardPreset, Boolean, String, Boolean, Long) -> Unit,
  onCreateOfflineMatch: (BoardPreset, String, String, Long) -> Unit,
  onCancel: () -> Unit
) {
  var selectedPreset by remember { mutableStateOf(BoardPreset.PRESET_6X6) }
  var opponentMode by remember(offlineOnly, initialMode) {
    mutableStateOf(if (offlineOnly) MatchOpponentMode.PASS_AND_PLAY else initialMode)
  }
  var player1Name by remember(defaultPlayer1Name) {
    mutableStateOf(defaultPlayer1Name.ifBlank { "Player 1" })
  }
  var player2Name by remember { mutableStateOf("Player 2") }
  var visibility by remember { mutableStateOf("public") }
  var turnTimerSec by remember(opponentMode) {
    mutableLongStateOf(if (opponentMode == MatchOpponentMode.PASS_AND_PLAY) 0L else 90L)
  }
  var allowSpectators by remember { mutableStateOf(true) }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(16.dp),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = 560.dp)
        .fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      P21Card {
        Text(
          text = if (offlineOnly) "Offline 1v1 (Pass & Play)" else "Create Match",
          style = MaterialTheme.typography.headlineMedium,
          color = WarmIvory
        )
        if (offlineOnly) {
          Text(
            text = "Take turns one by one on the same device. No internet or sign-in required.",
            style = MaterialTheme.typography.bodyMedium,
            color = IvoryMuted
          )
        }

        Text("Board Size Preset", style = MaterialTheme.typography.labelLarge, color = IvoryMuted)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          BoardPreset.entries.chunked(2).forEach { rowPresets ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              rowPresets.forEach { preset ->
                FilterChip(
                  selected = selectedPreset == preset,
                  onClick = { selectedPreset = preset },
                  label = { Text("${preset.key} (${preset.label})") },
                  modifier = Modifier
                    .weight(1f)
                    .testTag("preset_${preset.key}"),
                  colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MutedGold,
                    selectedLabelColor = DeepNavy
                  )
                )
              }
              if (rowPresets.size == 1) Spacer(Modifier.weight(1f))
            }
          }
        }

        if (!offlineOnly) {
          Text("Opponent Mode", style = MaterialTheme.typography.labelLarge, color = IvoryMuted)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
              selected = opponentMode == MatchOpponentMode.MULTIPLAYER,
              onClick = {
                opponentMode = MatchOpponentMode.MULTIPLAYER
                if (turnTimerSec == 0L) turnTimerSec = 90L
              },
              label = { Text("Online 1v1") },
              modifier = Modifier
                .weight(1f)
                .testTag("mode_human"),
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MutedGold,
                selectedLabelColor = DeepNavy
              )
            )
            FilterChip(
              selected = opponentMode == MatchOpponentMode.BOT,
              onClick = {
                opponentMode = MatchOpponentMode.BOT
                if (turnTimerSec == 0L) turnTimerSec = 90L
              },
              label = { Text("vs LexiconBot") },
              modifier = Modifier
                .weight(1f)
                .testTag("mode_bot"),
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MutedGold,
                selectedLabelColor = DeepNavy
              )
            )
          }
          FilterChip(
            selected = opponentMode == MatchOpponentMode.PASS_AND_PLAY,
            onClick = {
              opponentMode = MatchOpponentMode.PASS_AND_PLAY
              turnTimerSec = 0L
            },
            label = { Text("Offline Pass & Play (1 Device)") },
            modifier = Modifier
              .fillMaxWidth()
              .testTag("mode_pass_and_play"),
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = EmeraldAccent,
              selectedLabelColor = DeepNavy
            )
          )
        }

        if (opponentMode == MatchOpponentMode.PASS_AND_PLAY) {
          Text("Local Players", style = MaterialTheme.typography.labelLarge, color = IvoryMuted)
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            OutlinedTextField(
              value = player1Name,
              onValueChange = { player1Name = it.take(20) },
              label = { Text("Player 1") },
              singleLine = true,
              modifier = Modifier
                .weight(1f)
                .testTag("offline_p1_name_input"),
              colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MutedGold,
                unfocusedBorderColor = SlateLight,
                focusedTextColor = WarmIvory,
                unfocusedTextColor = WarmIvory
              )
            )
            OutlinedTextField(
              value = player2Name,
              onValueChange = { player2Name = it.take(20) },
              label = { Text("Player 2") },
              singleLine = true,
              modifier = Modifier
                .weight(1f)
                .testTag("offline_p2_name_input"),
              colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MutedGold,
                unfocusedBorderColor = SlateLight,
                focusedTextColor = WarmIvory,
                unfocusedTextColor = WarmIvory
              )
            )
          }
        } else {
          Text("Visibility", style = MaterialTheme.typography.labelLarge, color = IvoryMuted)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
              selected = visibility == "public",
              onClick = { visibility = "public" },
              label = { Text("Public") },
              modifier = Modifier
                .weight(1f)
                .testTag("visibility_public"),
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MutedGold,
                selectedLabelColor = DeepNavy
              )
            )
            FilterChip(
              selected = visibility == "private",
              onClick = { visibility = "private" },
              label = { Text("Private Code") },
              modifier = Modifier
                .weight(1f)
                .testTag("visibility_private"),
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MutedGold,
                selectedLabelColor = DeepNavy
              )
            )
          }
        }

        Text("Turn Timer", style = MaterialTheme.typography.labelLarge, color = IvoryMuted)
        val timerOptions = if (opponentMode == MatchOpponentMode.PASS_AND_PLAY) {
          listOf(0L to "No Limit", 45L to "45s", 90L to "90s", 180L to "3m")
        } else {
          listOf(45L to "45s", 90L to "90s", 180L to "3m")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          timerOptions.forEach { (sec, label) ->
            FilterChip(
              selected = turnTimerSec == sec,
              onClick = { turnTimerSec = sec },
              label = { Text(label) },
              modifier = Modifier
                .weight(1f)
                .testTag("timer_$sec"),
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MutedGold,
                selectedLabelColor = DeepNavy
              )
            )
          }
        }

        if (opponentMode != MatchOpponentMode.PASS_AND_PLAY) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text("Allow Spectators", style = MaterialTheme.typography.bodyLarge, color = WarmIvory)
            Switch(
              checked = allowSpectators,
              onCheckedChange = { allowSpectators = it },
              modifier = Modifier.testTag("allow_spectators_switch"),
              colors = SwitchDefaults.colors(
                checkedThumbColor = DeepNavy,
                checkedTrackColor = MutedGold
              )
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          P21GoldButton(
            text = when {
              isBusy -> "Creating..."
              opponentMode == MatchOpponentMode.PASS_AND_PLAY -> "Start Offline 1v1"
              else -> "Create Room"
            },
            onClick = {
              if (opponentMode == MatchOpponentMode.PASS_AND_PLAY) {
                onCreateOfflineMatch(selectedPreset, player1Name, player2Name, turnTimerSec)
              } else {
                onCreateMatch(
                  selectedPreset,
                  opponentMode == MatchOpponentMode.BOT,
                  visibility,
                  allowSpectators,
                  turnTimerSec
                )
              }
            },
            enabled = !isBusy,
            modifier = Modifier.weight(1f),
            testTag = "create_room_submit_button"
          )
          P21SecondaryButton(
            text = "Cancel",
            onClick = onCancel,
            modifier = Modifier.weight(1f),
            testTag = "create_room_cancel_button"
          )
        }
      }
    }
  }
}

@Composable
fun JoinRoomScreen(
  isBusy: Boolean,
  onJoinByCode: (String, Boolean) -> Unit
) {
  var roomCode by remember { mutableStateOf("") }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(16.dp),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = 480.dp)
        .fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      P21Card {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Icon(Icons.Default.Key, contentDescription = null, tint = MutedGold)
          Text("Join Private or Public Room", style = MaterialTheme.typography.headlineSmall, color = WarmIvory)
        }

        OutlinedTextField(
          value = roomCode,
          onValueChange = { roomCode = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(8) },
          label = { Text("6-Character Room Code") },
          placeholder = { Text("e.g. A7K9P2") },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("join_room_code_input"),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MutedGold,
            unfocusedBorderColor = SlateLight,
            focusedTextColor = WarmIvory,
            unfocusedTextColor = WarmIvory
          )
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          P21GoldButton(
            text = "Join as Player",
            onClick = { onJoinByCode(roomCode, false) },
            enabled = !isBusy && roomCode.length >= 4,
            modifier = Modifier.weight(1f),
            testTag = "join_as_player_button"
          )
          P21SecondaryButton(
            text = "Watch",
            onClick = { onJoinByCode(roomCode, true) },
            enabled = !isBusy && roomCode.length >= 4,
            modifier = Modifier.weight(1f),
            testTag = "join_as_spectator_button"
          )
        }
      }
    }
  }
}

@Composable
fun MatchListItemRow(
  match: MatchRecord,
  actionLabel: String,
  actionTestTag: String,
  onAction: () -> Unit
) {
  P21Card(
    borderColor = MutedGold.copy(alpha = 0.25f),
    contentPadding = 12.dp
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "${match.rows}×${match.cols} · Code: ${match.roomCode}",
          style = MaterialTheme.typography.titleMedium,
          color = MutedGold
        )
        val playersText = match.playerIds.joinToString(" vs ") { pid ->
          match.playerNames[pid] ?: "Player"
        }
        Text(
          text = playersText.ifBlank { "Waiting for opponent" },
          style = MaterialTheme.typography.bodyMedium,
          color = WarmIvory
        )
      }
      P21GoldButton(
        text = actionLabel,
        onClick = onAction,
        testTag = actionTestTag
      )
    }
  }
}
