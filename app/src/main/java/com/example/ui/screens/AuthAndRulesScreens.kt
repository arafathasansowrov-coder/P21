package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.MatchRecord
import com.example.engine.BoardPreset
import com.example.ui.components.ArenaHeroBanner
import com.example.ui.components.ArenaTagPill
import com.example.ui.components.P21Card
import com.example.ui.components.P21EmeraldButton
import com.example.ui.components.P21GoldButton
import com.example.ui.components.P21SecondaryButton
import com.example.ui.theme.ArenaBorder
import com.example.ui.theme.ArenaFooterText
import com.example.ui.theme.ArenaHeroBorder
import com.example.ui.theme.ArenaMint
import com.example.ui.theme.ArenaNavActiveBg
import com.example.ui.theme.ArenaObsidian
import com.example.ui.theme.ArenaTextMuted
import com.example.ui.theme.ArenaTextPrimary
import com.example.ui.theme.ArenaTextSecondary
import com.example.ui.theme.ArenaTile
import com.example.ui.theme.ArenaViolet

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AuthScreen(
  onOpenOfflinePassAndPlay: () -> Unit,
  onPlayOfflineBot: (BoardPreset) -> Unit,
  onResumeActiveMatch: (() -> Unit)? = null,
  activeMatch: MatchRecord? = null,
  onOpenRules: () -> Unit
) {
  var selectedBotPreset by remember { mutableStateOf(BoardPreset.PRESET_10X10) }

  BoxWithConstraints(
    modifier = Modifier
      .fillMaxSize()
      .background(ArenaObsidian)
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 16.dp, vertical = 14.dp)
  ) {
    val isWide = maxWidth >= 780.dp

    Column(
      modifier = Modifier
        .widthIn(max = 1040.dp)
        .fillMaxWidth()
        .align(Alignment.TopCenter),
      verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
      ArenaHeroBanner(
        tagText = "GAME SESSION",
        subtitle = "Every letter matters. Every move counts."
      )

      if (activeMatch != null && activeMatch.status == "active" && onResumeActiveMatch != null) {
        val p1 = activeMatch.playerIds.getOrNull(0)
        val p2 = activeMatch.playerIds.getOrNull(1)
        val playersTitle = "${p1?.let { activeMatch.playerNames[it] } ?: "You"} vs ${p2?.let { activeMatch.playerNames[it] } ?: "Opponent"}"
        P21Card(borderColor = ArenaHeroBorder, contentPadding = 16.dp) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                Box(
                  modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(ArenaMint)
                )
                Text(
                  text = "ACTIVE MATCH · ${activeMatch.rows}×${activeMatch.cols}",
                  style = MaterialTheme.typography.labelSmall,
                  color = ArenaMint
                )
              }
              Text(
                text = playersTitle,
                style = MaterialTheme.typography.titleLarge,
                color = ArenaTextPrimary
              )
              Text(
                text = "${activeMatch.moveCount} moves played · Score ${p1?.let { activeMatch.scores[it] } ?: 0} – ${p2?.let { activeMatch.scores[it] } ?: 0}",
                style = MaterialTheme.typography.bodyMedium,
                color = ArenaTextSecondary
              )
            }
            Spacer(Modifier.size(10.dp))
            P21GoldButton(
              text = "Resume",
              onClick = onResumeActiveMatch,
              testTag = "dashboard_resume_match_button"
            )
          }
        }
      }

      if (isWide) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(18.dp),
          verticalAlignment = Alignment.Top
        ) {
          ArenaQuickPlayCard(
            selectedBotPreset = selectedBotPreset,
            onSelectBotPreset = { selectedBotPreset = it },
            onOpenOfflinePassAndPlay = onOpenOfflinePassAndPlay,
            onPlayOfflineBot = { onPlayOfflineBot(selectedBotPreset) },
            modifier = Modifier.weight(1.25f)
          )
          ArenaModesAndRulesCard(
            onOpenRules = onOpenRules,
            modifier = Modifier.weight(0.95f)
          )
        }
      } else {
        ArenaQuickPlayCard(
          selectedBotPreset = selectedBotPreset,
          onSelectBotPreset = { selectedBotPreset = it },
          onOpenOfflinePassAndPlay = onOpenOfflinePassAndPlay,
          onPlayOfflineBot = { onPlayOfflineBot(selectedBotPreset) }
        )
        ArenaModesAndRulesCard(
          onOpenRules = onOpenRules
        )
      }

      Text(
        text = "P-21 ARENA · OFFLINE WORD STRATEGY",
        style = MaterialTheme.typography.labelSmall,
        color = ArenaFooterText,
        modifier = Modifier
          .align(Alignment.CenterHorizontally)
          .padding(top = 6.dp, bottom = 8.dp)
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ArenaQuickPlayCard(
  selectedBotPreset: BoardPreset,
  onSelectBotPreset: (BoardPreset) -> Unit,
  onOpenOfflinePassAndPlay: () -> Unit,
  onPlayOfflineBot: () -> Unit,
  modifier: Modifier = Modifier
) {
  P21Card(modifier = modifier, contentPadding = 20.dp) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Column {
        Text(
          text = "MATCH ARENA",
          style = MaterialTheme.typography.labelSmall,
          color = ArenaTextMuted
        )
        Text(
          text = "Start a Word Session",
          style = MaterialTheme.typography.titleLarge,
          color = ArenaTextPrimary
        )
      }
      ArenaTagPill(text = "${selectedBotPreset.rows} × ${selectedBotPreset.cols}")
    }

    Text(
      text = "Place English words anywhere on the grid, intersect existing tiles for bonus points, and play offline 1v1 on one device or solo vs LexiconBot.",
      style = MaterialTheme.typography.bodyMedium,
      color = ArenaTextSecondary
    )

    Text(
      text = "BOARD PRESET",
      style = MaterialTheme.typography.labelSmall,
      color = ArenaTextMuted
    )
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      BoardPreset.entries.forEach { preset ->
        val selected = selectedBotPreset == preset
        FilterChip(
          selected = selected,
          onClick = { onSelectBotPreset(preset) },
          label = { Text(preset.key, fontWeight = FontWeight.Bold) },
          modifier = Modifier.testTag("dashboard_preset_${preset.key}"),
          colors = FilterChipDefaults.filterChipColors(
            containerColor = ArenaTile,
            labelColor = ArenaTextSecondary,
            selectedContainerColor = ArenaNavActiveBg,
            selectedLabelColor = ArenaMint
          ),
          border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = ArenaBorder,
            selectedBorderColor = ArenaMint
          )
        )
      }
    }

    Spacer(Modifier.height(2.dp))

    P21GoldButton(
      text = "Pass & Play Offline (1v1)",
      onClick = onOpenOfflinePassAndPlay,
      modifier = Modifier.fillMaxWidth(),
      testTag = "auth_offline_pass_play_button"
    )

    P21EmeraldButton(
      text = "Play vs LexiconBot (${selectedBotPreset.key})",
      onClick = onPlayOfflineBot,
      modifier = Modifier.fillMaxWidth(),
      testTag = "auth_offline_bot_button"
    )
  }
}

@Composable
private fun ArenaModesAndRulesCard(
  onOpenRules: () -> Unit,
  modifier: Modifier = Modifier
) {
  P21Card(modifier = modifier, contentPadding = 20.dp) {
    Text(
      text = "ARENA FEATURES",
      style = MaterialTheme.typography.labelSmall,
      color = ArenaTextMuted
    )
    Text(
      text = "Tactical Word Strategy",
      style = MaterialTheme.typography.titleLarge,
      color = ArenaTextPrimary
    )

    FeatureRowTile(
      icon = Icons.Default.GridOn,
      title = "5 Grid Presets + Live Preview",
      subtitle = "4×5 Blitz up to 10×10 Grand Board with instant valid/invalid ghost tiles.",
      accentColor = ArenaMint
    )
    FeatureRowTile(
      icon = Icons.Default.SmartToy,
      title = "1v1 Pass & Play or LexiconBot",
      subtitle = "Alternate turns on one screen or challenge the offline lexicon bot.",
      accentColor = ArenaViolet
    )

    Spacer(Modifier.height(2.dp))

    P21SecondaryButton(
      text = "Read Game Rules & Scoring",
      onClick = onOpenRules,
      modifier = Modifier.fillMaxWidth(),
      testTag = "auth_rules_button"
    )
  }
}

@Composable
private fun FeatureRowTile(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  title: String,
  subtitle: String,
  accentColor: androidx.compose.ui.graphics.Color
) {
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = ArenaObsidian.copy(alpha = 0.65f),
    border = BorderStroke(1.dp, ArenaBorder)
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(12.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalAlignment = Alignment.Top
    ) {
      Box(
        modifier = Modifier
          .size(36.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(accentColor.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
      ) {
        Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(20.dp))
      }
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = ArenaTextPrimary)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = ArenaTextSecondary)
      }
    }
  }
}

@Composable
fun RulesScreen(
  onBack: () -> Unit
) {
  BackHandler(onBack = onBack)

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(ArenaObsidian)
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
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        IconButton(
          onClick = onBack,
          modifier = Modifier
            .size(48.dp)
            .testTag("rules_back_button")
        ) {
          Icon(
            Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "Back",
            tint = ArenaTextPrimary
          )
        }
        Icon(
          Icons.AutoMirrored.Filled.MenuBook,
          contentDescription = null,
          tint = ArenaMint
        )
        Text(
          text = "How to Play P-21",
          style = MaterialTheme.typography.headlineMedium,
          color = ArenaTextPrimary
        )
      }

      RuleItemCard(
        number = "1",
        title = "Place Anywhere on the Grid",
        body = "Unlike traditional crossword games, you can place a valid English word (2+ letters, horizontal H or vertical V) anywhere on the grid—even disconnected from existing tiles."
      )
      RuleItemCard(
        number = "2",
        title = "Intersect for Bonus Points",
        body = "Each letter scores +1 point. Reusing existing letters earns +1 intersection bonus per shared tile. Words of 5–6 letters earn +2 length bonus; 7+ letters earn +4. Formed adjacent/perpendicular words also add 1 pt per letter."
      )
      RuleItemCard(
        number = "3",
        title = "Strict Adjacency Rule",
        body = "Any perpendicular or extended letter sequence formed by your placement must also be a valid English word, or the move is rejected as INVALID FORMATION with zero penalty."
      )
      RuleItemCard(
        number = "4",
        title = "No Exact Repeats",
        body = "The exact same word cannot be played twice in one match, though grammatical variants (e.g. PLAY, PLAYED, PLAYING) are allowed."
      )
      RuleItemCard(
        number = "5",
        title = "Board Presets & Winning",
        body = "Play on 4×5 Quick Blitz, 5×6 Compact, 6×6 Standard P-21, 8×8 Tactical, or 10×10 Grand Board. Matches end when the board is full (highest score wins), a player resigns, a turn timer expires, or both players agree to a draw."
      )

      P21GoldButton(
        text = "Back",
        onClick = onBack,
        modifier = Modifier.fillMaxWidth(),
        testTag = "rules_confirm_back_button"
      )
    }
  }
}

@Composable
private fun RuleItemCard(number: String, title: String, body: String) {
  P21Card {
    Row(
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalAlignment = Alignment.Top
    ) {
      Box(
        modifier = Modifier
          .size(32.dp)
          .clip(RoundedCornerShape(8.dp))
          .background(ArenaMint),
        contentAlignment = Alignment.Center
      ) {
        Text(
          text = number,
          color = ArenaObsidian,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.ExtraBold
        )
      }
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text = title, style = MaterialTheme.typography.titleMedium, color = ArenaMint)
        Text(text = body, style = MaterialTheme.typography.bodyMedium, color = ArenaTextPrimary)
      }
    }
  }
}
