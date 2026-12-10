package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.MatchRecord
import com.example.data.ReportRecord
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
import com.example.ui.theme.IvoryMuted
import com.example.ui.theme.MutedGold
import com.example.ui.theme.SlateLight
import com.example.ui.theme.WarmIvory

@Composable
fun SettingsScreen(
  userState: UiState<UserPrivate?>,
  isAdmin: Boolean,
  offlineOnly: Boolean = false,
  offlineSoundEnabled: Boolean = true,
  onToggleSound: () -> Unit,
  onOpenRules: () -> Unit,
  onOpenAdmin: () -> Unit,
  onSubmitReport: (String, String) -> Unit
) {
  val user = (userState as? UiState.Success)?.data
  val soundChecked = if (offlineOnly) offlineSoundEnabled else (user?.soundEnabled ?: true)
  var repTarget by remember { mutableStateOf("") }
  var repReason by remember { mutableStateOf("") }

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
      verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
      P21Card {
        Text("Settings", style = MaterialTheme.typography.headlineMedium, color = WarmIvory)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Enable Sound Effects", style = MaterialTheme.typography.titleMedium, color = WarmIvory)
            Text("Board taps, valid word chimes, and victory fanfare", style = MaterialTheme.typography.bodyMedium, color = IvoryMuted)
          }
          Switch(
            checked = soundChecked,
            onCheckedChange = { onToggleSound() },
            modifier = Modifier.testTag("settings_sound_switch"),
            colors = SwitchDefaults.colors(
              checkedThumbColor = DeepNavy,
              checkedTrackColor = MutedGold
            )
          )
        }
        P21SecondaryButton(
          text = "Rules & Scoring",
          onClick = onOpenRules,
          modifier = Modifier.fillMaxWidth(),
          testTag = "settings_rules_button"
        )
        if (!offlineOnly && isAdmin) {
          P21DangerButton(
            text = "Open Admin Console",
            onClick = onOpenAdmin,
            modifier = Modifier.fillMaxWidth(),
            testTag = "settings_admin_button"
          )
        }
      }

      if (offlineOnly) {
        P21Card {
          Text("Arena Engine", style = MaterialTheme.typography.titleLarge, color = WarmIvory)
          Text(
            text = "Running offline on-device with full English lexicon + inflection engine, ghost tile validation, 5 board presets (4×5 to 10×10), 1v1 Pass & Play, and LexiconBot.",
            style = MaterialTheme.typography.bodyMedium,
            color = IvoryMuted
          )
        }
      } else {
        P21Card {
          Text("Report a Player", style = MaterialTheme.typography.titleLarge, color = WarmIvory)
          OutlinedTextField(
            value = repTarget,
            onValueChange = { repTarget = it.take(24) },
            label = { Text("Username to report") },
            singleLine = true,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("report_target_input"),
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = MutedGold,
              unfocusedBorderColor = SlateLight,
              focusedTextColor = WarmIvory,
              unfocusedTextColor = WarmIvory
            )
          )
          OutlinedTextField(
            value = repReason,
            onValueChange = { repReason = it.take(500) },
            label = { Text("Describe the issue...") },
            minLines = 3,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("report_reason_input"),
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = MutedGold,
              unfocusedBorderColor = SlateLight,
              focusedTextColor = WarmIvory,
              unfocusedTextColor = WarmIvory
            )
          )
          P21DangerButton(
            text = "Submit Report",
            onClick = {
              onSubmitReport(repTarget, repReason)
              repTarget = ""
              repReason = ""
            },
            enabled = repTarget.isNotBlank() && repReason.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
            testTag = "submit_report_button"
          )
        }
      }
    }
  }
}

@Composable
fun AdminConsoleScreen(
  isAdmin: Boolean,
  usersState: UiState<List<UserPrivate>>,
  matchesState: UiState<List<MatchRecord>>,
  reportsState: UiState<List<ReportRecord>>,
  onPublishAnnouncement: (String, String) -> Unit,
  onToggleSuspend: (String, Boolean) -> Unit,
  onResolveReport: (String) -> Unit
) {
  if (!isAdmin) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      P21Card(borderColor = CoralText) {
        Text("Admin privileges required.", color = CoralText)
      }
    }
    return
  }

  val users = (usersState as? UiState.Success)?.data.orEmpty()
  val matches = (matchesState as? UiState.Success)?.data.orEmpty()
  val reports = (reportsState as? UiState.Success)?.data.orEmpty()

  var title by remember { mutableStateOf("") }
  var message by remember { mutableStateOf("") }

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
      Text("Admin Console", style = MaterialTheme.typography.headlineMedium, color = WarmIvory)

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        StatMiniTile(users.size.toString(), "Total Accounts", Modifier.weight(1f), highlight = true)
        StatMiniTile(matches.size.toString(), "Public Matches", Modifier.weight(1f))
      }

      P21Card {
        Text("Publish Global Announcement", style = MaterialTheme.typography.titleLarge, color = WarmIvory)
        OutlinedTextField(
          value = title,
          onValueChange = { title = it.take(100) },
          label = { Text("Title") },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_announcement_title"),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MutedGold,
            unfocusedBorderColor = SlateLight,
            focusedTextColor = WarmIvory,
            unfocusedTextColor = WarmIvory
          )
        )
        OutlinedTextField(
          value = message,
          onValueChange = { message = it.take(500) },
          label = { Text("Message") },
          minLines = 2,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_announcement_message"),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MutedGold,
            unfocusedBorderColor = SlateLight,
            focusedTextColor = WarmIvory,
            unfocusedTextColor = WarmIvory
          )
        )
        P21GoldButton(
          text = "Publish Announcement",
          onClick = {
            onPublishAnnouncement(title, message)
            title = ""
            message = ""
          },
          enabled = title.isNotBlank() && message.isNotBlank(),
          modifier = Modifier.fillMaxWidth(),
          testTag = "admin_publish_button"
        )
      }

      P21Card {
        Text("Moderation Reports (${reports.size})", style = MaterialTheme.typography.titleLarge, color = WarmIvory)
        if (reports.isEmpty()) {
          Text("No reports submitted.", color = IvoryMuted)
        } else {
          reports.forEach { rep ->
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
                  Text(
                    text = "${rep.targetUsername} (${rep.status.uppercase()})",
                    style = MaterialTheme.typography.titleMedium,
                    color = WarmIvory
                  )
                  Text(rep.reason, style = MaterialTheme.typography.bodyMedium, color = IvoryMuted)
                  Text("Reported by ${rep.reporterName}", style = MaterialTheme.typography.labelSmall, color = MutedGold)
                }
                if (rep.status == "open") {
                  P21EmeraldButton(
                    text = "Resolve",
                    onClick = { onResolveReport(rep.id) },
                    testTag = "resolve_report_${rep.id}"
                  )
                }
              }
            }
          }
        }
      }

      P21Card {
        Text("Account Moderation (${users.size})", style = MaterialTheme.typography.titleLarge, color = WarmIvory)
        users.forEach { u ->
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
                Text("${u.avatar} ${u.username}", style = MaterialTheme.typography.titleMedium, color = WarmIvory)
                Text(
                  text = "Rating ${u.rating} · ${if (u.suspended) "SUSPENDED" else "ACTIVE"}",
                  style = MaterialTheme.typography.labelSmall,
                  color = if (u.suspended) CoralText else EmeraldAccent
                )
              }
              if (u.suspended) {
                P21EmeraldButton(
                  text = "Restore",
                  onClick = { onToggleSuspend(u.userId, false) },
                  testTag = "restore_user_${u.userId}"
                )
              } else {
                P21DangerButton(
                  text = "Suspend",
                  onClick = { onToggleSuspend(u.userId, true) },
                  testTag = "suspend_user_${u.userId}"
                )
              }
            }
          }
        }
      }
    }
  }
}
