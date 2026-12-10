package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.FriendshipRecord
import com.example.data.LeaderboardPeriod
import com.example.data.MatchRecord
import com.example.data.NotificationRecord
import com.example.data.P21Avatars
import com.example.data.PublicProfile
import com.example.data.UserPrivate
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
import com.example.ui.theme.GoldSoft
import com.example.ui.theme.IvoryMuted
import com.example.ui.theme.MutedGold
import com.example.ui.theme.SlateLight
import com.example.ui.theme.WarmIvory

@Composable
fun HistoryScreen(
  myMatchesState: UiState<List<MatchRecord>>,
  publicMatchesState: UiState<List<MatchRecord>>,
  onOpenReplay: (String) -> Unit,
  onOpenMatch: (String) -> Unit
) {
  val mine = (myMatchesState as? UiState.Success)?.data.orEmpty()
  val pub = (publicMatchesState as? UiState.Success)?.data.orEmpty()
  val combined = remember(mine, pub) {
    (mine + pub).distinctBy { it.id }
      .sortedByDescending { it.updatedAt ?: it.createdAt }
  }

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
      Text("Match History", style = MaterialTheme.typography.headlineMedium, color = WarmIvory)

      if (myMatchesState is UiState.Loading && combined.isEmpty()) {
        P21Card { CircularProgressIndicator(color = MutedGold) }
      } else if (combined.isEmpty()) {
        P21Card {
          Text("No matches recorded yet.", color = IvoryMuted, style = MaterialTheme.typography.bodyMedium)
        }
      } else {
        combined.forEach { m ->
          val p1 = m.playerIds.getOrNull(0)
          val p2 = m.playerIds.getOrNull(1)
          val scoreStr = "${p1?.let { m.scores[it] } ?: 0L} – ${p2?.let { m.scores[it] } ?: 0L}"
          val namesStr = "${p1?.let { m.playerNames[it] } ?: "P1"} vs ${p2?.let { m.playerNames[it] } ?: "—"}"
          P21Card(contentPadding = 14.dp) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = "${m.roomCode} (${m.rows}×${m.cols}) · ${m.status.uppercase()}",
                  style = MaterialTheme.typography.labelLarge,
                  color = MutedGold
                )
                Text(text = namesStr, style = MaterialTheme.typography.bodyLarge, color = WarmIvory)
                Text(text = "Score: $scoreStr", style = MaterialTheme.typography.bodyMedium, color = IvoryMuted)
              }
              if (m.status == "completed") {
                P21SecondaryButton(
                  text = "Replay",
                  onClick = { onOpenReplay(m.id) },
                  testTag = "history_replay_${m.id}"
                )
              } else {
                P21GoldButton(
                  text = "Open",
                  onClick = { onOpenMatch(m.id) },
                  testTag = "history_open_${m.id}"
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun LeaderboardScreen(
  selectedPeriod: LeaderboardPeriod,
  leaderboardState: UiState<List<PublicProfile>>,
  onSelectPeriod: (LeaderboardPeriod) -> Unit,
  onRefresh: () -> Unit
) {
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
        Text("Leaderboards", style = MaterialTheme.typography.headlineMedium, color = WarmIvory)
        P21SecondaryButton(
          text = "Refresh",
          onClick = onRefresh,
          testTag = "leaderboard_refresh_button"
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        LeaderboardPeriod.entries.forEach { period ->
          FilterChip(
            selected = selectedPeriod == period,
            onClick = { onSelectPeriod(period) },
            label = { Text(period.label) },
            modifier = Modifier
              .weight(1f)
              .testTag("lb_period_${period.name.lowercase()}"),
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = MutedGold,
              selectedLabelColor = DeepNavy
            )
          )
        }
      }

      when (leaderboardState) {
        is UiState.Loading -> P21Card { CircularProgressIndicator(color = MutedGold) }
        is UiState.Error -> P21Card(borderColor = CoralText) { Text(leaderboardState.message, color = CoralText) }
        is UiState.Success -> {
          val entries = leaderboardState.data
          P21Card {
            if (entries.isEmpty()) {
              Text("No ranked players recorded for this period yet.", color = IvoryMuted)
            } else {
              entries.forEachIndexed { idx, profile ->
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color = DeepNavy.copy(alpha = 0.65f)
                ) {
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(10.dp),
                      modifier = Modifier.weight(1f)
                    ) {
                      Text(
                        text = "#${idx + 1}",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (idx < 3) MutedGold else IvoryMuted,
                        fontWeight = FontWeight.Black
                      )
                      Column {
                        Text(
                          text = "${profile.avatar} ${profile.username}",
                          style = MaterialTheme.typography.titleMedium,
                          color = WarmIvory
                        )
                        Text(
                          text = "${profile.wins}W / ${profile.losses}L / ${profile.draws}D · Best: ${profile.bestWord.ifBlank { "—" }}",
                          style = MaterialTheme.typography.labelSmall,
                          color = IvoryMuted
                        )
                      }
                    }
                    Text(
                      text = profile.rating.toString(),
                      style = MaterialTheme.typography.titleLarge,
                      color = MutedGold,
                      fontWeight = FontWeight.ExtraBold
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
  userState: UiState<UserPrivate?>,
  onSelectAvatar: (String) -> Unit,
  onSaveUsername: (String) -> Unit,
  onOpenSettings: () -> Unit,
  onSignOut: () -> Unit
) {
  val user = (userState as? UiState.Success)?.data
  var usernameEdit by remember(user?.username) { mutableStateOf(user?.username.orEmpty()) }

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
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      if (user == null) {
        P21Card { CircularProgressIndicator(color = MutedGold) }
      } else {
        P21Card {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "${user.avatar} ${user.username}",
              style = MaterialTheme.typography.headlineMedium,
              color = WarmIvory
            )
            Surface(
              shape = RoundedCornerShape(999.dp),
              color = GoldSoft
            ) {
              Text(
                text = "Rating ${user.rating}",
                color = MutedGold,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
              )
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            StatMiniTile(user.gamesPlayed.toString(), "Games", Modifier.weight(1f))
            StatMiniTile(user.wins.toString(), "Wins", Modifier.weight(1f))
            StatMiniTile(user.bestWord.ifBlank { "—" }, "Best Word", Modifier.weight(1f), highlight = true)
          }

          Text("Display Username", style = MaterialTheme.typography.labelLarge, color = IvoryMuted)
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            OutlinedTextField(
              value = usernameEdit,
              onValueChange = { usernameEdit = it.take(24) },
              singleLine = true,
              modifier = Modifier
                .weight(1f)
                .testTag("profile_username_input"),
              colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MutedGold,
                unfocusedBorderColor = SlateLight,
                focusedTextColor = WarmIvory,
                unfocusedTextColor = WarmIvory
              )
            )
            P21GoldButton(
              text = "Save",
              onClick = { onSaveUsername(usernameEdit) },
              enabled = usernameEdit.trim().length in 2..24 && usernameEdit.trim() != user.username,
              testTag = "profile_save_username_button"
            )
          }

          Text("Choose Avatar", style = MaterialTheme.typography.labelLarge, color = IvoryMuted)
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            P21Avatars.ALL.forEachIndexed { idx, av ->
              val selected = user.avatar == av
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (selected) GoldSoft else SlateLight,
                border = BorderStroke(
                  width = if (selected) 2.dp else 1.dp,
                  color = if (selected) MutedGold else SlateLight
                ),
                modifier = Modifier
                  .size(48.dp)
                  .testTag("avatar_pick_$idx")
                  .clickable { onSelectAvatar(av) }
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Text(text = av, fontSize = 22.sp)
                }
              }
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            P21SecondaryButton(
              text = "Settings",
              onClick = onOpenSettings,
              modifier = Modifier.weight(1f),
              testTag = "profile_settings_button"
            )
            P21DangerButton(
              text = "Sign Out",
              onClick = onSignOut,
              modifier = Modifier.weight(1f),
              testTag = "profile_sign_out_button"
            )
          }
        }
      }
    }
  }
}

@Composable
fun FriendsScreen(
  currentUserId: String,
  friendshipsState: UiState<List<FriendshipRecord>>,
  onSendRequest: (String) -> Unit,
  onRespondRequest: (String, Boolean) -> Unit
) {
  var targetName by remember { mutableStateOf("") }
  val friendships = (friendshipsState as? UiState.Success)?.data.orEmpty()

  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(16.dp),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = 680.dp)
        .fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      Text("Friends & Social", style = MaterialTheme.typography.headlineMedium, color = WarmIvory)

      P21Card {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          OutlinedTextField(
            value = targetName,
            onValueChange = { targetName = it.take(24) },
            placeholder = { Text("Enter player username...") },
            singleLine = true,
            modifier = Modifier
              .weight(1f)
              .testTag("friend_username_input"),
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = MutedGold,
              unfocusedBorderColor = SlateLight,
              focusedTextColor = WarmIvory,
              unfocusedTextColor = WarmIvory
            )
          )
          P21GoldButton(
            text = "Send",
            onClick = {
              onSendRequest(targetName)
              targetName = ""
            },
            enabled = targetName.trim().length >= 2,
            testTag = "send_friend_request_button"
          )
        }
      }

      P21Card {
        if (friendships.isEmpty()) {
          Text("No friends or requests yet.", color = IvoryMuted)
        } else {
          friendships.forEach { fr ->
            val isIncoming = fr.addresseeId == currentUserId
            val otherName = if (isIncoming) fr.requesterName else fr.addresseeName
            val otherAvatar = if (isIncoming) fr.requesterAvatar else fr.addresseeAvatar
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = DeepNavy.copy(alpha = 0.65f)
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text("$otherAvatar $otherName", style = MaterialTheme.typography.titleMedium, color = WarmIvory)
                  Text(
                    text = fr.status.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (fr.status == "accepted") EmeraldAccent else MutedGold
                  )
                }
                if (fr.status == "pending" && isIncoming) {
                  Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    P21EmeraldButton(
                      text = "Accept",
                      onClick = { onRespondRequest(fr.id, true) },
                      testTag = "accept_friend_${fr.id}"
                    )
                    P21DangerButton(
                      text = "Decline",
                      onClick = { onRespondRequest(fr.id, false) },
                      testTag = "decline_friend_${fr.id}"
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

@Composable
fun NotificationsScreen(
  notificationsState: UiState<List<NotificationRecord>>,
  onMarkRead: (String) -> Unit
) {
  val items = (notificationsState as? UiState.Success)?.data.orEmpty()

  Column(
    modifier = Modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(16.dp),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = 680.dp)
        .fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      Text("Notifications", style = MaterialTheme.typography.headlineMedium, color = WarmIvory)
      P21Card {
        if (items.isEmpty()) {
          Text("You are all caught up.", color = IvoryMuted)
        } else {
          items.forEach { n ->
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = DeepNavy.copy(alpha = 0.65f)
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(n.title, style = MaterialTheme.typography.titleMedium, color = WarmIvory)
                  Text(n.message, style = MaterialTheme.typography.bodyMedium, color = IvoryMuted)
                }
                if (!n.read) {
                  P21SecondaryButton(
                    text = "Mark Read",
                    onClick = { onMarkRead(n.id) },
                    testTag = "mark_notif_read_${n.id}"
                  )
                } else {
                  Text("Read", style = MaterialTheme.typography.labelSmall, color = IvoryMuted)
                }
              }
            }
          }
        }
      }
    }
  }
}
