package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.auth.authStateFlow
import com.example.auth.signOutWithCredentialClear
import com.example.data.P21Repository
import com.example.engine.BoardPreset
import com.example.ui.components.P21BrandBadge
import com.example.ui.navigation.P21Routes
import com.example.ui.screens.AdminConsoleScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CreateMatchScreen
import com.example.ui.screens.FriendsScreen
import com.example.ui.screens.GameBoardScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.JoinRoomScreen
import com.example.ui.screens.LeaderboardScreen
import com.example.ui.screens.LobbyScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ReplayScreen
import com.example.ui.screens.RulesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SummaryScreen
import com.example.ui.theme.ArenaAvatarBg
import com.example.ui.theme.ArenaBorder
import com.example.ui.theme.ArenaDivider
import com.example.ui.theme.ArenaMint
import com.example.ui.theme.ArenaNavActiveBg
import com.example.ui.theme.ArenaObsidian
import com.example.ui.theme.ArenaPanel
import com.example.ui.theme.ArenaSidebar
import com.example.ui.theme.ArenaSidebarBorder
import com.example.ui.theme.ArenaTextMuted
import com.example.ui.theme.ArenaTextPrimary
import com.example.ui.theme.ArenaTextSecondary
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.CoralText
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.GoldSoft
import com.example.ui.theme.IvoryMuted
import com.example.ui.theme.MutedGold
import com.example.ui.theme.SlateCard
import com.example.ui.theme.WarmIvory
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class GuestScreen(val title: String) {
  DASHBOARD("Dashboard"),
  GAME("Game"),
  SETUP("Setup 1v1"),
  HISTORY("History"),
  RULES("Rules"),
  SETTINGS("Settings"),
  SUMMARY("Match Summary"),
  REPLAY("Match Replay")
}

private data class ArenaNavItem(
  val screen: GuestScreen,
  val label: String,
  val icon: ImageVector,
  val tag: String
)

private val OFFLINE_SIDEBAR_ITEMS = listOf(
  ArenaNavItem(GuestScreen.DASHBOARD, "Dashboard", Icons.Default.Dashboard, "arena_nav_dashboard"),
  ArenaNavItem(GuestScreen.GAME, "Game", Icons.Default.SportsEsports, "arena_nav_game"),
  ArenaNavItem(GuestScreen.SETUP, "Setup 1v1", Icons.Default.Groups, "arena_nav_setup"),
  ArenaNavItem(GuestScreen.HISTORY, "History", Icons.Default.History, "arena_nav_history"),
  ArenaNavItem(GuestScreen.RULES, "Rules", Icons.AutoMirrored.Filled.MenuBook, "arena_nav_rules"),
  ArenaNavItem(GuestScreen.SETTINGS, "Settings", Icons.Default.Settings, "arena_nav_settings")
)

private val OFFLINE_BOTTOM_ITEMS = listOf(
  ArenaNavItem(GuestScreen.DASHBOARD, "Dashboard", Icons.Default.Dashboard, "arena_nav_dashboard"),
  ArenaNavItem(GuestScreen.GAME, "Game", Icons.Default.SportsEsports, "arena_nav_game"),
  ArenaNavItem(GuestScreen.SETUP, "1v1 Setup", Icons.Default.Groups, "arena_nav_setup"),
  ArenaNavItem(GuestScreen.HISTORY, "History", Icons.Default.History, "arena_nav_history"),
  ArenaNavItem(GuestScreen.SETTINGS, "Settings", Icons.Default.Settings, "arena_nav_settings")
)
private fun safeFirebaseAuth(): FirebaseAuth? = try { Firebase.auth } catch (_: Exception) { null }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun P21Root(auth: FirebaseAuth? = remember { safeFirebaseAuth() }) {
  val authFlow = remember(auth) { auth?.authStateFlow() ?: kotlinx.coroutines.flow.flowOf(null) }
  val currentUser by authFlow.collectAsStateWithLifecycle(initialValue = auth?.currentUser)
  var guestScreen by remember { mutableStateOf(GuestScreen.DASHBOARD) }
  var replayReturnScreen by remember { mutableStateOf(GuestScreen.SUMMARY) }

  val user = currentUser
  if (user == null) {
    val offlineVm: OfflinePassAndPlayViewModel = viewModel()
    val snackbarHostState = remember { SnackbarHostState() }
    var lastToastIsError by remember { mutableStateOf(false) }

    val soundEnabled by offlineVm.soundEnabled.collectAsStateWithLifecycle()
    val offlineMatchState by offlineVm.activeMatch.collectAsStateWithLifecycle()
    val offlineMoves by offlineVm.activeMoves.collectAsStateWithLifecycle()
    val offlineHistory by offlineVm.offlineHistory.collectAsStateWithLifecycle()
    val offlineBoardState by offlineVm.boardState.collectAsStateWithLifecycle()
    val offlineGhostPreview by offlineVm.ghostPreviewResult.collectAsStateWithLifecycle()
    val offlineRemainingSeconds by offlineVm.remainingSeconds.collectAsStateWithLifecycle()
    val offlineReplayIndex by offlineVm.replayIndex.collectAsStateWithLifecycle()
    val offlineIsReplayPlaying by offlineVm.isReplayPlaying.collectAsStateWithLifecycle()
    val activeMatch = (offlineMatchState as? UiState.Success)?.data

    LaunchedEffect(offlineVm) {
      offlineVm.toastMessages.collect { msg ->
        lastToastIsError = msg.isError
        snackbarHostState.currentSnackbarData?.dismiss()
        snackbarHostState.showSnackbar(msg.text)
      }
    }

    val navigateOffline: (GuestScreen) -> Unit = { target ->
      offlineVm.soundFx.playClick()
      if (target != GuestScreen.REPLAY) {
        offlineVm.stopReplayAutoPlay()
      }
      if (target == GuestScreen.GAME && activeMatch == null) {
        offlineVm.startNewMatch(
          preset = BoardPreset.PRESET_10X10,
          player1Name = "You",
          player2Name = "LexiconBot",
          turnTimerSec = 90L,
          vsBot = true
        )
      }
      guestScreen = target
    }

    BackHandler(enabled = guestScreen != GuestScreen.DASHBOARD) {
      guestScreen = when (guestScreen) {
        GuestScreen.DASHBOARD -> GuestScreen.DASHBOARD
        GuestScreen.RULES, GuestScreen.SETUP, GuestScreen.HISTORY, GuestScreen.SETTINGS -> GuestScreen.DASHBOARD
        GuestScreen.GAME -> {
          offlineVm.stopReplayAutoPlay()
          GuestScreen.DASHBOARD
        }
        GuestScreen.SUMMARY -> GuestScreen.DASHBOARD
        GuestScreen.REPLAY -> {
          offlineVm.stopReplayAutoPlay()
          replayReturnScreen
        }
      }
    }

    BoxWithConstraints(
      modifier = Modifier
        .fillMaxSize()
        .background(ArenaObsidian)
    ) {
      val useSidebar = maxWidth >= 840.dp

      Scaffold(
        containerColor = ArenaObsidian,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = {
          SnackbarHost(snackbarHostState) { data ->
            Snackbar(
              containerColor = ArenaPanel,
              contentColor = if (lastToastIsError) CoralText else ArenaTextPrimary,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.padding(12.dp)
            ) {
              Text(data.visuals.message)
            }
          }
        },
        bottomBar = {
          if (!useSidebar) {
            NavigationBar(containerColor = ArenaSidebar) {
              OFFLINE_BOTTOM_ITEMS.forEach { item ->
                val isSelected = guestScreen == item.screen ||
                  (item.screen == GuestScreen.GAME && guestScreen == GuestScreen.SUMMARY) ||
                  (item.screen == GuestScreen.HISTORY && guestScreen == GuestScreen.REPLAY)
                NavigationBarItem(
                  selected = isSelected,
                  onClick = { navigateOffline(item.screen) },
                  icon = { Icon(item.icon, contentDescription = item.label) },
                  label = { Text(item.label, maxLines = 1) },
                  modifier = Modifier.testTag(item.tag),
                  colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = ArenaMint,
                    selectedTextColor = ArenaMint,
                    indicatorColor = ArenaNavActiveBg,
                    unselectedIconColor = ArenaTextSecondary,
                    unselectedTextColor = ArenaTextSecondary
                  )
                )
              }
            }
          }
        }
      ) { padding ->
        Row(
          modifier = Modifier
            .fillMaxSize()
            .padding(padding)
        ) {
          if (useSidebar) {
            ArenaSidebarRail(
              currentScreen = guestScreen,
              onSelect = navigateOffline
            )
            VerticalDivider(thickness = 1.dp, color = ArenaSidebarBorder)
          }

          Column(
            modifier = Modifier
              .weight(1f)
              .fillMaxHeight()
              .background(ArenaObsidian)
          ) {
            ArenaTopHeaderBar(
              pageTitle = guestScreen.title,
              soundEnabled = soundEnabled,
              activeMatchCount = offlineHistory.count { it.match.status == "active" },
              onToggleSound = { offlineVm.toggleSound() },
              onProfileClick = { navigateOffline(GuestScreen.DASHBOARD) }
            )
            HorizontalDivider(thickness = 1.dp, color = ArenaDivider)

            Box(
              modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
            ) {
              when (guestScreen) {
                GuestScreen.DASHBOARD -> AuthScreen(
                  onOpenOfflinePassAndPlay = { guestScreen = GuestScreen.SETUP },
                  onPlayOfflineBot = { preset ->
                    offlineVm.startNewMatch(
                      preset = preset,
                      player1Name = "You",
                      player2Name = "LexiconBot",
                      turnTimerSec = 90L,
                      vsBot = true
                    )
                    guestScreen = GuestScreen.GAME
                  },
                  onResumeActiveMatch = { guestScreen = GuestScreen.GAME },
                  activeMatch = activeMatch,
                  onOpenRules = { guestScreen = GuestScreen.RULES }
                )
                GuestScreen.RULES -> RulesScreen(onBack = { guestScreen = GuestScreen.DASHBOARD })
                GuestScreen.SETUP -> CreateMatchScreen(
                  isBusy = false,
                  offlineOnly = true,
                  onCreateMatch = { _, _, _, _, _ -> },
                  onCreateOfflineMatch = { preset, p1, p2, timer ->
                    offlineVm.startNewMatch(preset, p1, p2, timer)
                    guestScreen = GuestScreen.GAME
                  },
                  onCancel = { guestScreen = GuestScreen.DASHBOARD }
                )
                GuestScreen.GAME -> GameBoardScreen(
                  currentUserId = "local_p1",
                  matchState = offlineMatchState,
                  moves = offlineMoves,
                  movesError = null,
                  boardState = offlineBoardState,
                  ghostPreview = offlineGhostPreview,
                  remainingSeconds = offlineRemainingSeconds,
                  spectatorMode = false,
                  onCellTapped = offlineVm::onBoardCellTapped,
                  onCellDragged = offlineVm::onBoardCellDragged,
                  onToggleDirection = offlineVm::toggleDirection,
                  onWordChanged = offlineVm::updateWordInput,
                  onSubmitWord = offlineVm::submitWordMove,
                  onOfferOrAcceptDraw = offlineVm::offerOrAcceptDraw,
                  onDeclineDraw = offlineVm::declineDrawOffer,
                  onResign = offlineVm::resignActiveMatch,
                  onClaimTimeout = offlineVm::claimActiveTimeout,
                  onResetBoard = offlineVm::resetActiveBoard,
                  onCopyToast = { msg -> offlineVm.emitToast(msg) },
                  onMatchCompletedAutoNavigate = { guestScreen = GuestScreen.SUMMARY },
                  onOpenSummary = { guestScreen = GuestScreen.SUMMARY }
                )
                GuestScreen.HISTORY -> HistoryScreen(
                  myMatchesState = UiState.Success(offlineHistory.map { it.match }),
                  publicMatchesState = UiState.Success(emptyList()),
                  onOpenReplay = { id ->
                    if (offlineVm.openOfflineMatch(id)) {
                      offlineVm.resetReplay()
                      replayReturnScreen = GuestScreen.HISTORY
                      guestScreen = GuestScreen.REPLAY
                    }
                  },
                  onOpenMatch = { id ->
                    if (offlineVm.openOfflineMatch(id)) {
                      guestScreen = GuestScreen.GAME
                    }
                  }
                )
                GuestScreen.SETTINGS -> SettingsScreen(
                  userState = UiState.Success(null),
                  isAdmin = false,
                  offlineOnly = true,
                  offlineSoundEnabled = soundEnabled,
                  onToggleSound = offlineVm::toggleSound,
                  onOpenRules = { guestScreen = GuestScreen.RULES },
                  onOpenAdmin = {},
                  onSubmitReport = { _, _ -> }
                )
                GuestScreen.SUMMARY -> SummaryScreen(
                  currentUserId = "local_p1",
                  userState = UiState.Success(null),
                  matchState = offlineMatchState,
                  onWatchReplay = {
                    offlineVm.resetReplay()
                    replayReturnScreen = GuestScreen.SUMMARY
                    guestScreen = GuestScreen.REPLAY
                  },
                  onNewMatch = {
                    val wasBot = activeMatch?.vsBot == true
                    if (wasBot) {
                      val preset = activeMatch.let { m ->
                        BoardPreset.entries.firstOrNull {
                          it.rows.toLong() == m.rows && it.cols.toLong() == m.cols
                        }
                      } ?: BoardPreset.PRESET_10X10
                      offlineVm.startNewMatch(
                        preset = preset,
                        player1Name = "You",
                        player2Name = "LexiconBot",
                        turnTimerSec = 90L,
                        vsBot = true
                      )
                      guestScreen = GuestScreen.GAME
                    } else {
                      guestScreen = GuestScreen.SETUP
                    }
                  },
                  onGoHome = { guestScreen = GuestScreen.DASHBOARD }
                )
                GuestScreen.REPLAY -> ReplayScreen(
                  matchState = offlineMatchState,
                  moves = offlineMoves,
                  replayIndex = offlineReplayIndex,
                  isPlaying = offlineIsReplayPlaying,
                  onPrev = offlineVm::stepReplayPrev,
                  onTogglePlay = offlineVm::toggleReplayAutoPlay,
                  onNext = offlineVm::stepReplayNext,
                  backLabel = if (replayReturnScreen == GuestScreen.HISTORY) "History" else "Summary",
                  onBackHistory = {
                    offlineVm.stopReplayAutoPlay()
                    guestScreen = replayReturnScreen
                  }
                )
              }
            }
          }
        }
      }
    }
  } else {
    key(user.uid) {
      P21AuthenticatedApp(currentUserId = user.uid)
    }
  }
}

@Composable
private fun ArenaSidebarRail(
  currentScreen: GuestScreen,
  onSelect: (GuestScreen) -> Unit
) {
  Column(
    modifier = Modifier
      .width(235.dp)
      .fillMaxHeight()
      .background(ArenaSidebar)
      .padding(horizontal = 16.dp, vertical = 20.dp)
  ) {
    Text(
      text = buildAnnotatedString {
        withStyle(SpanStyle(color = ArenaTextPrimary, fontWeight = FontWeight.Black)) {
          append("P")
        }
        withStyle(SpanStyle(color = ArenaMint, fontWeight = FontWeight.Black)) {
          append("21")
        }
      },
      fontSize = 26.sp,
      letterSpacing = (-1).sp
    )
    Spacer(Modifier.height(4.dp))
    Text(
      text = "WORD STRATEGY ARENA",
      style = MaterialTheme.typography.labelSmall,
      color = ArenaTextMuted
    )
    Spacer(Modifier.height(22.dp))

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      OFFLINE_SIDEBAR_ITEMS.forEach { item ->
        val isSelected = currentScreen == item.screen ||
          (item.screen == GuestScreen.GAME && currentScreen == GuestScreen.SUMMARY) ||
          (item.screen == GuestScreen.HISTORY && currentScreen == GuestScreen.REPLAY)
        Surface(
          onClick = { onSelect(item.screen) },
          shape = RoundedCornerShape(10.dp),
          color = if (isSelected) ArenaNavActiveBg else ArenaSidebar,
          modifier = Modifier
            .fillMaxWidth()
            .testTag(item.tag)
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Icon(
              imageVector = item.icon,
              contentDescription = null,
              tint = if (isSelected) ArenaMint else ArenaTextSecondary,
              modifier = Modifier.size(18.dp)
            )
            Text(
              text = item.label,
              style = MaterialTheme.typography.titleMedium,
              color = if (isSelected) ArenaMint else ArenaTextSecondary,
              fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
            )
          }
        }
      }
    }

    Spacer(Modifier.weight(1f))

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.padding(horizontal = 4.dp)
    ) {
      Box(
        modifier = Modifier
          .size(8.dp)
          .clip(CircleShape)
          .background(ArenaMint)
      )
      Text(
        text = "OFFLINE ARENA READY",
        style = MaterialTheme.typography.labelSmall,
        color = ArenaTextMuted
      )
    }
  }
}

@Composable
private fun ArenaTopHeaderBar(
  pageTitle: String,
  soundEnabled: Boolean,
  activeMatchCount: Int,
  onToggleSound: () -> Unit,
  onProfileClick: () -> Unit
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .background(ArenaObsidian)
      .padding(horizontal = 16.dp, vertical = 10.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
      Text(
        text = "P-21 / ARENA",
        style = MaterialTheme.typography.labelSmall,
        color = ArenaTextMuted
      )
      Text(
        text = pageTitle,
        style = MaterialTheme.typography.titleLarge,
        color = ArenaTextPrimary,
        fontWeight = FontWeight.Bold
      )
    }

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      IconButton(
        onClick = onToggleSound,
        modifier = Modifier
          .size(48.dp)
          .testTag("offline_sound_button")
      ) {
        Icon(
          imageVector = if (soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
          contentDescription = "Toggle Sound",
          tint = if (soundEnabled) ArenaMint else ArenaTextMuted
        )
      }

      Surface(
        onClick = onProfileClick,
        shape = RoundedCornerShape(999.dp),
        color = ArenaPanel,
        border = BorderStroke(1.dp, ArenaBorder),
        modifier = Modifier.testTag("arena_profile_pill")
      ) {
        Row(
          modifier = Modifier.padding(start = 6.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Box(
            modifier = Modifier
              .size(32.dp)
              .clip(CircleShape)
              .background(ArenaAvatarBg),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = "P",
              color = ArenaMint,
              fontWeight = FontWeight.ExtraBold,
              fontSize = 14.sp
            )
          }
          Column {
            Text(
              text = "Player One",
              style = MaterialTheme.typography.labelLarge,
              color = ArenaTextPrimary
            )
            Text(
              text = if (activeMatchCount > 0) "$activeMatchCount Active" else "Strategist",
              style = MaterialTheme.typography.labelSmall,
              color = ArenaTextMuted
            )
          }
        }
      }
    }
  }
}

private data class NavTab(
  val route: String,
  val label: String,
  val icon: ImageVector,
  val tag: String
)

private val MAIN_TABS = listOf(
  NavTab(P21Routes.ROUTE_HOME, "Home", Icons.Default.Home, "nav_home"),
  NavTab(P21Routes.ROUTE_LOBBY, "Play", Icons.Default.SportsEsports, "nav_lobby"),
  NavTab(P21Routes.ROUTE_LEADERBOARD, "Ranks", Icons.Default.EmojiEvents, "nav_ranks"),
  NavTab(P21Routes.ROUTE_FRIENDS, "Friends", Icons.Default.Groups, "nav_friends"),
  NavTab(P21Routes.ROUTE_SETTINGS, "More", Icons.Default.MoreHoriz, "nav_more")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun P21AuthenticatedApp(currentUserId: String) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }

  val vm: MainViewModel = viewModel(
    key = currentUserId,
    factory = viewModelFactory {
      initializer {
        val app = checkNotNull(this[APPLICATION_KEY]) {
          "APPLICATION_KEY missing from CreationExtras"
        }
        val dbId = app.getString(R.string.firestore_database_id)
        val db = FirebaseFirestore.getInstance(dbId)
        MainViewModel(P21Repository(db), currentUserId)
      }
    }
  )

  val navController = rememberNavController()
  val snackbarHostState = remember { SnackbarHostState() }
  var lastToastIsError by remember { mutableStateOf(false) }

  val userState by vm.currentUser.collectAsStateWithLifecycle()
  val announcementsState by vm.announcements.collectAsStateWithLifecycle()
  val myMatchesState by vm.myMatches.collectAsStateWithLifecycle()
  val publicMatchesState by vm.publicMatches.collectAsStateWithLifecycle()
  val friendshipsState by vm.friendships.collectAsStateWithLifecycle()
  val notificationsState by vm.notifications.collectAsStateWithLifecycle()
  val isAdmin by vm.isAdmin.collectAsStateWithLifecycle()
  val adminReportsState by vm.adminReports.collectAsStateWithLifecycle()
  val adminUsersState by vm.adminUsers.collectAsStateWithLifecycle()
  val activeMatchState by vm.activeMatch.collectAsStateWithLifecycle()
  val activeMoves by vm.activeMoves.collectAsStateWithLifecycle()
  val activeMovesError by vm.activeMovesError.collectAsStateWithLifecycle()
  val boardState by vm.boardState.collectAsStateWithLifecycle()
  val ghostPreview by vm.ghostPreviewResult.collectAsStateWithLifecycle()
  val remainingSeconds by vm.remainingSeconds.collectAsStateWithLifecycle()
  val leaderboardPeriod by vm.leaderboardPeriod.collectAsStateWithLifecycle()
  val leaderboardState by vm.leaderboard.collectAsStateWithLifecycle()
  val replayIndex by vm.replayIndex.collectAsStateWithLifecycle()
  val isReplayPlaying by vm.isReplayPlaying.collectAsStateWithLifecycle()
  val isBusy by vm.isBusyAction.collectAsStateWithLifecycle()

  val user = (userState as? UiState.Success)?.data
  val unreadCount = (notificationsState as? UiState.Success)?.data?.count { !it.read } ?: 0

  LaunchedEffect(vm) {
    vm.toastMessages.collect { msg ->
      lastToastIsError = msg.isError
      snackbarHostState.currentSnackbarData?.dismiss()
      snackbarHostState.showSnackbar(msg.text)
    }
  }

  LaunchedEffect(vm) {
    vm.matchNavEvents.collect { evt ->
      val dest = if (evt.asSpectator) P21Routes.spectate(evt.matchId) else P21Routes.game(evt.matchId)
      navController.navigate(dest)
    }
  }

  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = navBackStackEntry?.destination?.route

  BoxWithConstraints(modifier = Modifier.fillMaxSize().background(ArenaObsidian)) {
    val useRail = maxWidth >= 840.dp

    Scaffold(
      containerColor = ArenaObsidian,
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = {
        SnackbarHost(snackbarHostState) { data ->
          Snackbar(
            containerColor = SlateCard,
            contentColor = if (lastToastIsError) CoralText else WarmIvory,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.padding(12.dp)
          ) {
            Text(data.visuals.message)
          }
        }
      },
      topBar = {
        TopAppBar(
          colors = TopAppBarDefaults.topAppBarColors(
            containerColor = ArenaSidebar.copy(alpha = 0.96f),
            titleContentColor = WarmIvory
          ),
          title = {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier
                .clickable { navController.navigate(P21Routes.ROUTE_HOME) { launchSingleTop = true } }
                .testTag("top_bar_brand")
            ) {
              P21BrandBadge()
              Text("Word Strategy", style = MaterialTheme.typography.titleMedium, color = IvoryMuted)
            }
          },
          actions = {
            IconButton(
              onClick = { vm.toggleSound() },
              modifier = Modifier
                .size(48.dp)
                .testTag("top_bar_sound_button")
            ) {
              Icon(
                imageVector = if (user?.soundEnabled != false) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                contentDescription = "Toggle Sound",
                tint = MutedGold
              )
            }
            IconButton(
              onClick = { navController.navigate(P21Routes.ROUTE_NOTIFICATIONS) { launchSingleTop = true } },
              modifier = Modifier
                .size(48.dp)
                .testTag("top_bar_notifications_button")
            ) {
              BadgedBox(
                badge = {
                  if (unreadCount > 0) {
                    Badge(containerColor = CoralDanger, contentColor = WarmIvory) {
                      Text(unreadCount.toString())
                    }
                  }
                }
              ) {
                Icon(
                  imageVector = Icons.Default.Notifications,
                  contentDescription = "Notifications",
                  tint = WarmIvory
                )
              }
            }
            Surface(
              onClick = { navController.navigate(P21Routes.ROUTE_PROFILE) { launchSingleTop = true } },
              shape = RoundedCornerShape(999.dp),
              color = SlateCard,
              modifier = Modifier
                .padding(end = 8.dp)
                .testTag("top_bar_profile_pill")
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                Text(text = user?.avatar ?: "♟️")
                Surface(shape = RoundedCornerShape(999.dp), color = GoldSoft) {
                  Text(
                    text = (user?.rating ?: 1200L).toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedGold,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                  )
                }
              }
            }
          }
        )
      },
      bottomBar = {
        if (!useRail) {
          NavigationBar(containerColor = ArenaSidebar) {
            MAIN_TABS.forEach { tab ->
              NavigationBarItem(
                selected = currentRoute == tab.route,
                onClick = {
                  vm.soundFx.playClick()
                  navController.navigate(tab.route) { launchSingleTop = true }
                },
                icon = { Icon(tab.icon, contentDescription = tab.label) },
                label = { Text(tab.label) },
                modifier = Modifier.testTag(tab.tag),
                colors = NavigationBarItemDefaults.colors(
                  selectedIconColor = ArenaMint,
                  selectedTextColor = ArenaMint,
                  indicatorColor = ArenaNavActiveBg,
                  unselectedIconColor = ArenaTextSecondary,
                  unselectedTextColor = ArenaTextSecondary
                )
              )
            }
          }
        }
      }
    ) { innerPadding ->
      Row(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding)
      ) {
        if (useRail) {
          NavigationRail(
            containerColor = ArenaSidebar,
            modifier = Modifier.fillMaxHeight()
          ) {
            MAIN_TABS.forEach { tab ->
              NavigationRailItem(
                selected = currentRoute == tab.route,
                onClick = {
                  vm.soundFx.playClick()
                  navController.navigate(tab.route) { launchSingleTop = true }
                },
                icon = { Icon(tab.icon, contentDescription = tab.label) },
                label = { Text(tab.label) },
                modifier = Modifier.testTag(tab.tag),
                colors = NavigationRailItemDefaults.colors(
                  selectedIconColor = ArenaMint,
                  selectedTextColor = ArenaMint,
                  indicatorColor = ArenaNavActiveBg,
                  unselectedIconColor = ArenaTextSecondary,
                  unselectedTextColor = ArenaTextSecondary
                )
              )
            }
          }
        }

        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
          NavHost(
            navController = navController,
            startDestination = P21Routes.ROUTE_HOME
          ) {
            composable(P21Routes.ROUTE_HOME) {
              HomeScreen(
                userState = userState,
                announcementsState = announcementsState,
                myMatchesState = myMatchesState,
                isAdmin = isAdmin,
                isBusy = isBusy,
                onPlayBot = {
                  vm.createMatch(
                    preset = com.example.engine.BoardPreset.PRESET_6X6,
                    vsBot = true,
                    visibility = "private",
                    allowSpectators = true,
                    turnTimerSec = 90L
                  )
                },
                onPlayPassAndPlay = {
                  vm.createOfflinePassAndPlayMatch()
                },
                onQuickMatch = { vm.quickMatchmake() },
                onNavigateCreate = { navController.navigate(P21Routes.ROUTE_CREATE) },
                onNavigateJoin = { navController.navigate(P21Routes.ROUTE_JOIN) },
                onNavigateLobby = { navController.navigate(P21Routes.ROUTE_LOBBY) },
                onNavigateLeaderboard = { navController.navigate(P21Routes.ROUTE_LEADERBOARD) },
                onNavigateHistory = { navController.navigate(P21Routes.ROUTE_HISTORY) },
                onNavigateFriends = { navController.navigate(P21Routes.ROUTE_FRIENDS) },
                onNavigateRules = { navController.navigate(P21Routes.ROUTE_RULES) },
                onNavigateAdmin = { navController.navigate(P21Routes.ROUTE_ADMIN) },
                onResumeMatch = { matchId ->
                  vm.openMatch(matchId, asSpectator = false)
                  navController.navigate(P21Routes.game(matchId))
                }
              )
            }

            composable(P21Routes.ROUTE_LOBBY) {
              LobbyScreen(
                currentUserId = currentUserId,
                publicMatchesState = publicMatchesState,
                isBusy = isBusy,
                onSkillMatchmake = { vm.quickMatchmake() },
                onNavigateCreate = { navController.navigate(P21Routes.ROUTE_CREATE) },
                onJoinPlayer = { matchId -> vm.joinMatchById(matchId, asSpectator = false) },
                onJoinSpectator = { matchId -> vm.joinMatchById(matchId, asSpectator = true) }
              )
            }

            composable(P21Routes.ROUTE_CREATE) {
              CreateMatchScreen(
                isBusy = isBusy,
                defaultPlayer1Name = user?.username ?: "Player 1",
                onCreateMatch = { preset, vsBot, visibility, allowSpectators, timer ->
                  vm.createMatch(preset, vsBot, visibility, allowSpectators, timer)
                },
                onCreateOfflineMatch = { preset, p1, p2, timer ->
                  vm.createOfflinePassAndPlayMatch(preset, p1, p2, timer)
                },
                onCancel = { navController.popBackStack() }
              )
            }

            composable(P21Routes.ROUTE_JOIN) {
              JoinRoomScreen(
                isBusy = isBusy,
                onJoinByCode = { code, asSpectator -> vm.joinMatchByRoomCode(code, asSpectator) }
              )
            }

            composable(
              route = P21Routes.ROUTE_GAME,
              arguments = listOf(navArgument("matchId") { type = NavType.StringType })
            ) { backStack ->
              val matchId = backStack.arguments?.getString("matchId").orEmpty()
              LaunchedEffect(matchId) {
                if (vm.activeMatchId.value != matchId || vm.boardState.value.isSpectator) {
                  vm.openMatch(matchId, asSpectator = false)
                }
              }
              GameBoardScreen(
                currentUserId = currentUserId,
                matchState = activeMatchState,
                moves = activeMoves,
                movesError = activeMovesError,
                boardState = boardState,
                ghostPreview = ghostPreview,
                remainingSeconds = remainingSeconds,
                spectatorMode = false,
                onCellTapped = vm::onBoardCellTapped,
                onCellDragged = vm::onBoardCellDragged,
                onToggleDirection = vm::toggleDirection,
                onWordChanged = vm::updateWordInput,
                onSubmitWord = vm::submitWordMove,
                onOfferOrAcceptDraw = vm::offerOrAcceptDraw,
                onDeclineDraw = vm::declineDrawOffer,
                onResign = vm::resignActiveMatch,
                onClaimTimeout = vm::claimActiveTimeout,
                onCopyToast = { msg -> vm.emitToast(msg) },
                onMatchCompletedAutoNavigate = { id ->
                  navController.navigate(P21Routes.summary(id)) {
                    popUpTo(P21Routes.game(id)) { inclusive = true }
                  }
                },
                onOpenSummary = { id -> navController.navigate(P21Routes.summary(id)) }
              )
            }

            composable(
              route = P21Routes.ROUTE_SPECTATE,
              arguments = listOf(navArgument("matchId") { type = NavType.StringType })
            ) { backStack ->
              val matchId = backStack.arguments?.getString("matchId").orEmpty()
              LaunchedEffect(matchId) {
                if (vm.activeMatchId.value != matchId || !vm.boardState.value.isSpectator) {
                  vm.openMatch(matchId, asSpectator = true)
                }
              }
              GameBoardScreen(
                currentUserId = currentUserId,
                matchState = activeMatchState,
                moves = activeMoves,
                movesError = activeMovesError,
                boardState = boardState,
                ghostPreview = ghostPreview,
                remainingSeconds = remainingSeconds,
                spectatorMode = true,
                onCellTapped = { _, _ -> },
                onCellDragged = { _, _ -> },
                onToggleDirection = {},
                onWordChanged = {},
                onSubmitWord = {},
                onOfferOrAcceptDraw = {},
                onResign = {},
                onClaimTimeout = {},
                onCopyToast = { msg -> vm.emitToast(msg) },
                onMatchCompletedAutoNavigate = {},
                onOpenSummary = { id -> navController.navigate(P21Routes.summary(id)) }
              )
            }

            composable(
              route = P21Routes.ROUTE_SUMMARY,
              arguments = listOf(navArgument("matchId") { type = NavType.StringType })
            ) { backStack ->
              val matchId = backStack.arguments?.getString("matchId").orEmpty()
              LaunchedEffect(matchId) {
                if (vm.activeMatchId.value != matchId) {
                  vm.openMatch(matchId, asSpectator = false)
                }
              }
              SummaryScreen(
                currentUserId = currentUserId,
                userState = userState,
                matchState = activeMatchState,
                onWatchReplay = { id ->
                  vm.resetReplay()
                  navController.navigate(P21Routes.replay(id))
                },
                onNewMatch = { navController.navigate(P21Routes.ROUTE_CREATE) },
                onGoHome = {
                  navController.navigate(P21Routes.ROUTE_HOME) {
                    popUpTo(P21Routes.ROUTE_HOME) { inclusive = true }
                  }
                }
              )
            }

            composable(
              route = P21Routes.ROUTE_REPLAY,
              arguments = listOf(navArgument("matchId") { type = NavType.StringType })
            ) { backStack ->
              val matchId = backStack.arguments?.getString("matchId").orEmpty()
              LaunchedEffect(matchId) {
                if (vm.activeMatchId.value != matchId) {
                  vm.openMatch(matchId, asSpectator = true)
                }
              }
              ReplayScreen(
                matchState = activeMatchState,
                moves = activeMoves,
                replayIndex = replayIndex,
                isPlaying = isReplayPlaying,
                onPrev = vm::stepReplayPrev,
                onTogglePlay = vm::toggleReplayAutoPlay,
                onNext = vm::stepReplayNext,
                onBackHistory = { navController.navigate(P21Routes.ROUTE_HISTORY) }
              )
            }

            composable(P21Routes.ROUTE_HISTORY) {
              HistoryScreen(
                myMatchesState = myMatchesState,
                publicMatchesState = publicMatchesState,
                onOpenReplay = { id ->
                  vm.openMatch(id, asSpectator = true)
                  vm.resetReplay()
                  navController.navigate(P21Routes.replay(id))
                },
                onOpenMatch = { id ->
                  vm.openMatch(id, asSpectator = false)
                  navController.navigate(P21Routes.game(id))
                }
              )
            }

            composable(P21Routes.ROUTE_LEADERBOARD) {
              LeaderboardScreen(
                selectedPeriod = leaderboardPeriod,
                leaderboardState = leaderboardState,
                onSelectPeriod = vm::setLeaderboardPeriod,
                onRefresh = vm::refreshLeaderboard
              )
            }

            composable(P21Routes.ROUTE_PROFILE) {
              ProfileScreen(
                userState = userState,
                onSelectAvatar = vm::updateAvatar,
                onSaveUsername = vm::updateUsername,
                onOpenSettings = { navController.navigate(P21Routes.ROUTE_SETTINGS) },
                onSignOut = {
                  signOutWithCredentialClear(credentialManager, scope)
                }
              )
            }

            composable(P21Routes.ROUTE_FRIENDS) {
              FriendsScreen(
                currentUserId = currentUserId,
                friendshipsState = friendshipsState,
                onSendRequest = vm::sendFriendRequest,
                onRespondRequest = vm::respondToFriendRequest
              )
            }

            composable(P21Routes.ROUTE_NOTIFICATIONS) {
              NotificationsScreen(
                notificationsState = notificationsState,
                onMarkRead = vm::markNotificationRead
              )
            }

            composable(P21Routes.ROUTE_RULES) {
              RulesScreen(onBack = { navController.popBackStack() })
            }

            composable(P21Routes.ROUTE_SETTINGS) {
              SettingsScreen(
                userState = userState,
                isAdmin = isAdmin,
                onToggleSound = vm::toggleSound,
                onOpenRules = { navController.navigate(P21Routes.ROUTE_RULES) },
                onOpenAdmin = { navController.navigate(P21Routes.ROUTE_ADMIN) },
                onSubmitReport = vm::submitReport
              )
            }

            composable(P21Routes.ROUTE_ADMIN) {
              AdminConsoleScreen(
                isAdmin = isAdmin,
                usersState = adminUsersState,
                matchesState = publicMatchesState,
                reportsState = adminReportsState,
                onPublishAnnouncement = vm::publishAnnouncement,
                onToggleSuspend = vm::toggleUserSuspension,
                onResolveReport = vm::resolveReport
              )
            }
          }
        }
      }
    }
  }
}
