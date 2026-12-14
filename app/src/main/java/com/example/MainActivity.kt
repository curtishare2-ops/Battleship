package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Anchor
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.outlined.Anchor
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.BattleshipRepository
import com.example.data.authStateFlow
import com.example.data.signOut
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.FriendsScreen
import com.example.ui.screens.HomeHubScreen
import com.example.ui.screens.MultiplayerMatchScreen
import com.example.ui.screens.SinglePlayerScreen
import com.example.ui.theme.AbyssalNavy
import com.example.ui.theme.CrispFoam
import com.example.ui.theme.ElevatedBridge
import com.example.ui.theme.RadarCyan
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SonarSlate
import com.example.ui.theme.SteelMist
import com.example.ui.theme.BattleshipTheme
import com.example.viewmodel.MultiplayerViewModel
import com.example.viewmodel.SinglePlayerViewModel
import com.example.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      BattleshipTheme {
        BattleshipRoot()
      }
    }
  }
}

private enum class HubTab {
  BRIDGE,
  FRIENDS,
}

private enum class AuthenticatedRoute {
  HUB,
  SINGLE_PLAYER,
  MULTIPLAYER_MATCH,
}

@Composable
fun BattleshipRoot() {
  val auth = Firebase.auth
  val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
  val user = currentUser

  var playOfflineBot by remember { mutableStateOf(false) }

  if (user == null) {
    if (playOfflineBot) {
      val offlineSpViewModel: SinglePlayerViewModel = viewModel(key = "offline_sp")
      val spState by offlineSpViewModel.uiState.collectAsStateWithLifecycle()
      SinglePlayerScreen(
        state = spState,
        viewModel = offlineSpViewModel,
        onMatchFinished = null,
        onBack = { playOfflineBot = false },
      )
    } else {
      AuthScreen(
        onAuthSuccess = { playOfflineBot = false },
        onPlayOfflineBot = { playOfflineBot = true },
      )
    }
  } else {
    key(user.uid) {
      AuthenticatedBattleshipApp(currentUserId = user.uid)
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthenticatedBattleshipApp(currentUserId: String) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }

  val mpViewModel: MultiplayerViewModel = viewModel(
    key = currentUserId,
    factory = viewModelFactory {
      initializer {
        val app = checkNotNull(this[APPLICATION_KEY]) {
          "APPLICATION_KEY missing from CreationExtras"
        }
        val databaseId = app.getString(R.string.firestore_database_id)
        val db = FirebaseFirestore.getInstance(databaseId)
        MultiplayerViewModel(BattleshipRepository(db), currentUserId)
      }
    },
  )

  val spViewModel: SinglePlayerViewModel = viewModel(key = "sp_$currentUserId")

  val profileState by mpViewModel.profileState.collectAsStateWithLifecycle()
  val friendshipsState by mpViewModel.friendshipsState.collectAsStateWithLifecycle()
  val matchesState by mpViewModel.matchesState.collectAsStateWithLifecycle()
  val activeMatchState by mpViewModel.activeMatchState.collectAsStateWithLifecycle()
  val friendSearch by mpViewModel.friendSearch.collectAsStateWithLifecycle()
  val placementState by mpViewModel.fleetPlacement.collectAsStateWithLifecycle()
  val myLoadedFleetMap by mpViewModel.myLoadedFleet.collectAsStateWithLifecycle()
  val revealedFleetMap by mpViewModel.revealedOpponentFleet.collectAsStateWithLifecycle()
  val actionStatus by mpViewModel.actionStatus.collectAsStateWithLifecycle()
  val isBusy by mpViewModel.isBusy.collectAsStateWithLifecycle()
  val spState by spViewModel.uiState.collectAsStateWithLifecycle()

  var currentTab by remember { mutableStateOf(HubTab.BRIDGE) }
  var currentRoute by remember { mutableStateOf(AuthenticatedRoute.HUB) }

  val snackbarHostState = remember { SnackbarHostState() }
  LaunchedEffect(actionStatus) {
    val msg = actionStatus
    if (!msg.isNullOrBlank()) {
      snackbarHostState.showSnackbar(msg)
      mpViewModel.clearActionStatus()
    }
  }

  val pendingFriendRequestsCount = (friendshipsState as? UiState.Success)?.data
    ?.count { it.status == "pending" && it.recipientUid == currentUserId } ?: 0

  when (currentRoute) {
    AuthenticatedRoute.SINGLE_PLAYER -> {
      SinglePlayerScreen(
        state = spState,
        viewModel = spViewModel,
        onMatchFinished = { won -> mpViewModel.recordBotGameResult(won) },
        onBack = { currentRoute = AuthenticatedRoute.HUB },
      )
    }

    AuthenticatedRoute.MULTIPLAYER_MATCH -> {
      val activeMatch = (activeMatchState as? UiState.Success)?.data
      val matchId = activeMatch?.id ?: ""
      MultiplayerMatchScreen(
        currentUserId = currentUserId,
        matchState = activeMatchState,
        placementState = placementState,
        myLoadedFleet = myLoadedFleetMap[matchId],
        revealedOpponentFleet = revealedFleetMap[matchId].orEmpty(),
        viewModel = mpViewModel,
        onBack = {
          mpViewModel.closeActiveMatch()
          currentRoute = AuthenticatedRoute.HUB
        },
      )
    }

    AuthenticatedRoute.HUB -> {
      BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 640.dp

        Scaffold(
          containerColor = AbyssalNavy,
          contentWindowInsets = WindowInsets.safeDrawing,
          snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
          topBar = {
            TopAppBar(
              title = {
                Text(
                  text = if (currentTab == HubTab.BRIDGE) "BATTLESHIP COMMAND" else "FLEET FRIENDS",
                  style = MaterialTheme.typography.titleLarge,
                  color = CrispFoam,
                )
              },
              colors = TopAppBarDefaults.topAppBarColors(containerColor = SonarSlate),
            )
          },
          bottomBar = {
            if (!useRail) {
              NavigationBar(containerColor = SonarSlate) {
                NavigationBarItem(
                  selected = currentTab == HubTab.BRIDGE,
                  onClick = { currentTab = HubTab.BRIDGE },
                  modifier = Modifier.testTag("nav_bridge"),
                  icon = {
                    Icon(
                      imageVector = if (currentTab == HubTab.BRIDGE) Icons.Filled.Anchor else Icons.Outlined.Anchor,
                      contentDescription = "Command Bridge",
                    )
                  },
                  label = { Text("Bridge") },
                  colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = RadarCyan,
                    selectedTextColor = RadarCyan,
                    indicatorColor = ElevatedBridge,
                    unselectedIconColor = SteelMist,
                    unselectedTextColor = SteelMist,
                  ),
                )
                NavigationBarItem(
                  selected = currentTab == HubTab.FRIENDS,
                  onClick = { currentTab = HubTab.FRIENDS },
                  modifier = Modifier.testTag("nav_friends"),
                  icon = {
                    BadgedBox(
                      badge = {
                        if (pendingFriendRequestsCount > 0) {
                          Badge(containerColor = SignalAmber, contentColor = AbyssalNavy) {
                            Text(pendingFriendRequestsCount.toString())
                          }
                        }
                      }
                    ) {
                      Icon(
                        imageVector = if (currentTab == HubTab.FRIENDS) Icons.Filled.Group else Icons.Outlined.Group,
                        contentDescription = "Friends",
                      )
                    }
                  },
                  label = { Text("Friends") },
                  colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = RadarCyan,
                    selectedTextColor = RadarCyan,
                    indicatorColor = ElevatedBridge,
                    unselectedIconColor = SteelMist,
                    unselectedTextColor = SteelMist,
                  ),
                )
              }
            }
          },
        ) { innerPadding ->
          Row(
            modifier = Modifier
              .fillMaxSize()
              .padding(innerPadding),
          ) {
            if (useRail) {
              NavigationRail(
                containerColor = SonarSlate,
                modifier = Modifier.fillMaxHeight(),
              ) {
                NavigationRailItem(
                  selected = currentTab == HubTab.BRIDGE,
                  onClick = { currentTab = HubTab.BRIDGE },
                  modifier = Modifier.testTag("rail_bridge"),
                  icon = {
                    Icon(
                      imageVector = if (currentTab == HubTab.BRIDGE) Icons.Filled.Anchor else Icons.Outlined.Anchor,
                      contentDescription = "Command Bridge",
                    )
                  },
                  label = { Text("Bridge") },
                  colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = RadarCyan,
                    selectedTextColor = RadarCyan,
                    indicatorColor = ElevatedBridge,
                    unselectedIconColor = SteelMist,
                    unselectedTextColor = SteelMist,
                  ),
                )
                NavigationRailItem(
                  selected = currentTab == HubTab.FRIENDS,
                  onClick = { currentTab = HubTab.FRIENDS },
                  modifier = Modifier.testTag("rail_friends"),
                  icon = {
                    BadgedBox(
                      badge = {
                        if (pendingFriendRequestsCount > 0) {
                          Badge(containerColor = SignalAmber, contentColor = AbyssalNavy) {
                            Text(pendingFriendRequestsCount.toString())
                          }
                        }
                      }
                    ) {
                      Icon(
                        imageVector = if (currentTab == HubTab.FRIENDS) Icons.Filled.Group else Icons.Outlined.Group,
                        contentDescription = "Friends",
                      )
                    }
                  },
                  label = { Text("Friends") },
                  colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = RadarCyan,
                    selectedTextColor = RadarCyan,
                    indicatorColor = ElevatedBridge,
                    unselectedIconColor = SteelMist,
                    unselectedTextColor = SteelMist,
                  ),
                )
              }
            }

            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
              when (currentTab) {
                HubTab.BRIDGE -> {
                  HomeHubScreen(
                    currentUserId = currentUserId,
                    profileState = profileState,
                    matchesState = matchesState,
                    selectedDifficulty = spState.difficulty,
                    isBusy = isBusy,
                    pendingFriendRequestsCount = pendingFriendRequestsCount,
                    onSelectDifficulty = spViewModel::setDifficulty,
                    onLaunchBotMatch = {
                      spViewModel.resetToSetup()
                      currentRoute = AuthenticatedRoute.SINGLE_PLAYER
                    },
                    onHostRoom = {
                      mpViewModel.createOpenMatch {
                        currentRoute = AuthenticatedRoute.MULTIPLAYER_MATCH
                      }
                    },
                    onJoinRoomCode = { code ->
                      mpViewModel.joinMatchByCode(code) {
                        currentRoute = AuthenticatedRoute.MULTIPLAYER_MATCH
                      }
                    },
                    onOpenMatch = { matchId ->
                      mpViewModel.openMatch(matchId)
                      currentRoute = AuthenticatedRoute.MULTIPLAYER_MATCH
                    },
                    onDeleteMatch = mpViewModel::deleteFinishedMatch,
                    onOpenFriendsTab = { currentTab = HubTab.FRIENDS },
                    onSignOut = {
                      signOut(credentialManager, scope)
                    },
                  )
                }

                HubTab.FRIENDS -> {
                  FriendsScreen(
                    currentUserId = currentUserId,
                    searchState = friendSearch,
                    friendshipsState = friendshipsState,
                    isBusy = isBusy,
                    onQueryChange = mpViewModel::updateFriendQuery,
                    onSearch = mpViewModel::searchFriend,
                    onSendFriendRequest = mpViewModel::sendFriendRequest,
                    onAcceptRequest = mpViewModel::acceptFriendRequest,
                    onRemoveFriendship = mpViewModel::removeFriendship,
                    onChallengeFriend = { friendUid, friendName ->
                      mpViewModel.challengeFriend(friendUid, friendName) {
                        currentRoute = AuthenticatedRoute.MULTIPLAYER_MATCH
                      }
                    },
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
