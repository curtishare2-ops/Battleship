package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.components.Battleship3DCanvas
import com.example.ui.components.FleetSetupPanel
import com.example.ui.components.FleetStatusStrip
import com.example.ui.components.MatchResultOverlayCard
import com.example.ui.components.TacticalBattleStatusPill
import com.example.ui.components.TacticalCameraStrip
import com.example.ui.components.TacticalFleetSetupDock
import com.example.ui.components.TacticalGridBoard
import com.example.ui.components.buildBattleship3DStateJson
import com.example.ui.components.rememberBattleship3DController
import com.example.ui.theme.AbyssalNavy
import com.example.ui.theme.CrispFoam
import com.example.ui.theme.ElevatedBridge
import com.example.ui.theme.EmeraldConfirm
import com.example.ui.theme.GridLineBlue
import com.example.ui.theme.RadarCyan
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SonarSlate
import com.example.ui.theme.SteelMist
import com.example.ui.theme.TorpedoCoral
import com.example.viewmodel.SinglePlayerPhase
import com.example.viewmodel.SinglePlayerUiState
import com.example.viewmodel.SinglePlayerViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SinglePlayerScreen(
  state: SinglePlayerUiState,
  viewModel: SinglePlayerViewModel,
  onMatchFinished: ((won: Boolean) -> Unit)? = null,
  onBack: () -> Unit,
) {
  BackHandler(onBack = onBack)

  val controller = rememberBattleship3DController()
  var use2DFallback by remember { mutableStateOf(false) }
  var selectedBoardTab by remember { mutableIntStateOf(0) }
  var activeCameraMode by remember { mutableStateOf("setup") }
  var isMuted by remember { mutableStateOf(false) }

  LaunchedEffect(state.phase) {
    activeCameraMode = when (state.phase) {
      SinglePlayerPhase.SETUP -> "setup"
      SinglePlayerPhase.PLAYER_TURN -> "enemy"
      SinglePlayerPhase.BOT_THINKING,
      SinglePlayerPhase.VICTORY,
      SinglePlayerPhase.DEFEAT -> "overview"
    }
  }

  val isGameOver = state.phase == SinglePlayerPhase.VICTORY || state.phase == SinglePlayerPhase.DEFEAT
  val stateJson = remember(
    state.phase,
    state.selectedShipType,
    state.orientation,
    state.placedShips,
    state.botFleet,
    state.playerShots,
    state.botShots,
    state.playerSunkBotShips,
    state.botSunkPlayerShips,
  ) {
    buildBattleship3DStateJson(
      isSetup = state.phase == SinglePlayerPhase.SETUP,
      isInteractiveEnemy = state.phase == SinglePlayerPhase.PLAYER_TURN,
      phase = state.phase.name,
      selectedShipType = state.selectedShipType,
      orientation = state.orientation,
      playerShips = state.placedShips,
      enemyShips = if (isGameOver) state.botFleet else emptyList(),
      playerShots = state.playerShots,
      enemyShots = state.botShots,
      enemySunkShips = state.playerSunkBotShips,
      playerSunkShips = state.botSunkPlayerShips,
    )
  }

  Scaffold(
    containerColor = AbyssalNavy,
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text(
              text = "VS ${state.difficulty.label.uppercase()} BOT",
              style = MaterialTheme.typography.titleMedium,
              color = CrispFoam,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = state.difficulty.subtitle,
              style = MaterialTheme.typography.bodySmall,
              color = SteelMist,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        },
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier = Modifier
              .size(48.dp)
              .testTag("single_player_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Back",
              tint = CrispFoam,
            )
          }
        },
        actions = {
          if (use2DFallback) {
            IconButton(
              onClick = { use2DFallback = false },
              modifier = Modifier
                .size(48.dp)
                .testTag("switch_to_3d_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.ViewInAr,
                contentDescription = "Switch to 3D view",
                tint = RadarCyan,
              )
            }
          }
          if (state.phase != SinglePlayerPhase.SETUP) {
            IconButton(
              onClick = { viewModel.resetToSetup() },
              modifier = Modifier
                .size(48.dp)
                .testTag("single_player_reset_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.Refresh,
                contentDescription = "New game",
                tint = RadarCyan,
              )
            }
          }
          if (!use2DFallback) {
            IconButton(
              onClick = {
                val next = !isMuted
                isMuted = next
                controller.setMuted(next)
              },
              modifier = Modifier
                .size(48.dp)
                .testTag("sound_toggle_button"),
            ) {
              Icon(
                imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                contentDescription = if (isMuted) "Unmute sound" else "Mute sound",
                tint = if (isMuted) SteelMist else RadarCyan,
              )
            }
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = SonarSlate),
      )
    },
  ) { innerPadding ->
    if (use2DFallback) {
      SinglePlayer2DFallback(
        state = state,
        viewModel = viewModel,
        selectedBoardTab = selectedBoardTab,
        onSelectBoardTab = { selectedBoardTab = it },
        onMatchFinished = onMatchFinished,
        onBack = onBack,
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding),
      )
    } else {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding),
      ) {
        // Full-bleed Three.js 3D Tactical Battlefield
        Battleship3DCanvas(
          stateJson = stateJson,
          controller = controller,
          onFleetChanged = viewModel::replacePlacedShips,
          onCellFired = { coord -> viewModel.fireAt(coord, onMatchFinished) },
          onShipSelected = viewModel::selectShip,
          onPlacementBlocked = viewModel::setPlacementError,
          onOrientationChanged = viewModel::setOrientation,
          onSwitchTo2D = { use2DFallback = true },
          onMuteChanged = { isMuted = it },
          modifier = Modifier.fillMaxSize(),
        )

        // Top HUD Overlay
        Column(
          modifier = Modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          if (state.phase != SinglePlayerPhase.SETUP) {
            val bannerColor = when (state.phase) {
              SinglePlayerPhase.PLAYER_TURN -> RadarCyan
              SinglePlayerPhase.BOT_THINKING -> SignalAmber
              SinglePlayerPhase.VICTORY -> EmeraldConfirm
              SinglePlayerPhase.DEFEAT -> TorpedoCoral
              SinglePlayerPhase.SETUP -> RadarCyan
            }
            TacticalBattleStatusPill(
              statusText = state.statusBanner,
              subtitleText = "Shots: ${state.playerShotsFired} • Accuracy: ${state.playerAccuracyPct}% • Your Fleet: ${5 - state.botSunkPlayerShips.size}/5",
              accentColor = bannerColor,
              sunkEnemyTypes = state.playerSunkBotShips.map { it.type }.toSet(),
              isVictory = state.phase == SinglePlayerPhase.VICTORY,
            )
          }

          TacticalCameraStrip(
            activeMode = activeCameraMode,
            showEnemyCamera = state.phase != SinglePlayerPhase.SETUP,
            onSelectMode = { mode ->
              activeCameraMode = mode
              controller.setCameraMode(mode)
            },
          )
        }

        // Bottom HUD Overlay
        Column(
          modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 12.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          when (state.phase) {
            SinglePlayerPhase.SETUP -> {
              TacticalFleetSetupDock(
                placedShips = state.placedShips,
                selectedShip = state.selectedShipType,
                errorMessage = state.placementError,
                deployButtonText = "Battle Stations",
                onSelectShip = viewModel::selectShip,
                onRotate = { controller.rotateSelected() },
                onAutoPlace = viewModel::randomizeFleet,
                onClear = viewModel::clearFleet,
                onDeploy = viewModel::startBattle,
              )
            }

            SinglePlayerPhase.VICTORY, SinglePlayerPhase.DEFEAT -> {
              MatchResultOverlayCard(
                title = if (state.phase == SinglePlayerPhase.VICTORY) "Victory!" else "Fleet Destroyed",
                subtitle = "Shots fired: ${state.playerShotsFired} • Accuracy: ${state.playerAccuracyPct}%",
                won = state.phase == SinglePlayerPhase.VICTORY,
                primaryButtonText = "Play Again",
                secondaryButtonText = "Exit to Bridge",
                primaryTag = "single_player_rematch_button",
                onPrimary = { viewModel.resetToSetup() },
                onSecondary = onBack,
              )
            }

            SinglePlayerPhase.PLAYER_TURN, SinglePlayerPhase.BOT_THINKING -> {
              val latestLog = state.combatLog.firstOrNull()
              if (!latestLog.isNullOrBlank()) {
                Surface(
                  modifier = Modifier.widthIn(max = 620.dp),
                  shape = RoundedCornerShape(12.dp),
                  color = SonarSlate.copy(alpha = 0.88f),
                  border = BorderStroke(1.dp, GridLineBlue.copy(alpha = 0.75f)),
                ) {
                  Text(
                    text = latestLog,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = CrispFoam,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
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

@Composable
private fun SinglePlayer2DFallback(
  state: SinglePlayerUiState,
  viewModel: SinglePlayerViewModel,
  selectedBoardTab: Int,
  onSelectBoardTab: (Int) -> Unit,
  onMatchFinished: ((won: Boolean) -> Unit)?,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BoxWithConstraints(modifier = modifier) {
    val isWide = maxWidth >= 680.dp
    Column(
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(16.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      if (state.phase == SinglePlayerPhase.SETUP) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp),
        ) {
          FleetSetupPanel(
            placedShips = state.placedShips,
            selectedShip = state.selectedShipType,
            orientation = state.orientation,
            errorMessage = state.placementError,
            deployButtonText = "Battle Stations",
            onSelectShip = viewModel::selectShip,
            onToggleOrientation = viewModel::toggleOrientation,
            onCellClick = viewModel::placeSelectedShipAt,
            onRandomize = viewModel::randomizeFleet,
            onClear = viewModel::clearFleet,
            onDeploy = viewModel::startBattle,
          )
        }
      } else {
        val isGameOver = state.phase == SinglePlayerPhase.VICTORY || state.phase == SinglePlayerPhase.DEFEAT
        val bannerColor = when (state.phase) {
          SinglePlayerPhase.PLAYER_TURN -> RadarCyan
          SinglePlayerPhase.BOT_THINKING -> SignalAmber
          SinglePlayerPhase.VICTORY -> EmeraldConfirm
          SinglePlayerPhase.DEFEAT -> TorpedoCoral
          SinglePlayerPhase.SETUP -> RadarCyan
        }

        Surface(
          modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 920.dp),
          shape = MaterialTheme.shapes.medium,
          color = bannerColor.copy(alpha = 0.14f),
          border = BorderStroke(1.dp, bannerColor.copy(alpha = 0.55f)),
        ) {
          Column(modifier = Modifier.padding(14.dp)) {
            Text(
              text = state.statusBanner,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.SemiBold,
              color = CrispFoam,
            )
            Text(
              text = "Shots: ${state.playerShotsFired} • Accuracy: ${state.playerAccuracyPct}%",
              style = MaterialTheme.typography.labelMedium,
              color = SteelMist,
            )
          }
        }

        if (isGameOver) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .widthIn(max = 520.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Button(
              onClick = { viewModel.resetToSetup() },
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("single_player_rematch_button"),
              colors = ButtonDefaults.buttonColors(
                containerColor = RadarCyan,
                contentColor = AbyssalNavy,
              ),
            ) {
              Text("Play Again")
            }
            OutlinedButton(
              onClick = onBack,
              modifier = Modifier
                .weight(1f)
                .height(48.dp),
            ) {
              Text("Exit to Bridge")
            }
          }
        }

        FleetStatusStrip(
          label = "ENEMY FLEET STATUS",
          sunkTypes = state.playerSunkBotShips.map { it.type }.toSet(),
          modifier = Modifier.widthIn(max = 920.dp),
        )

        if (isWide) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .widthIn(max = 960.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.Top,
          ) {
            TacticalGridBoard(
              title = "ENEMY WATERS",
              ships = if (isGameOver) state.botFleet else emptyList(),
              showShips = isGameOver,
              shots = state.playerShots,
              sunkShips = state.playerSunkBotShips,
              isInteractive = state.phase == SinglePlayerPhase.PLAYER_TURN,
              boardTag = "enemy_board",
              onCellClick = { coord -> viewModel.fireAt(coord, onMatchFinished) },
              modifier = Modifier.weight(1f),
            )
            TacticalGridBoard(
              title = "YOUR FLEET",
              ships = state.placedShips,
              showShips = true,
              shots = state.botShots,
              sunkShips = state.botSunkPlayerShips,
              isInteractive = false,
              boardTag = "friendly_board",
              onCellClick = {},
              modifier = Modifier.weight(1f),
            )
          }
        } else {
          SingleChoiceSegmentedButtonRow(
            modifier = Modifier
              .fillMaxWidth()
              .widthIn(max = 460.dp),
          ) {
            SegmentedButton(
              selected = selectedBoardTab == 0,
              onClick = { onSelectBoardTab(0) },
              shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
              colors = SegmentedButtonDefaults.colors(
                activeContainerColor = RadarCyan.copy(alpha = 0.2f),
                activeContentColor = RadarCyan,
                inactiveContainerColor = SonarSlate,
                inactiveContentColor = SteelMist,
              ),
            ) {
              Text("Enemy Waters")
            }
            SegmentedButton(
              selected = selectedBoardTab == 1,
              onClick = { onSelectBoardTab(1) },
              shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
              colors = SegmentedButtonDefaults.colors(
                activeContainerColor = RadarCyan.copy(alpha = 0.2f),
                activeContentColor = RadarCyan,
                inactiveContainerColor = SonarSlate,
                inactiveContentColor = SteelMist,
              ),
            ) {
              Text("Your Fleet (${5 - state.botSunkPlayerShips.size}/5)")
            }
          }

          if (selectedBoardTab == 0) {
            TacticalGridBoard(
              title = "ENEMY WATERS",
              ships = if (isGameOver) state.botFleet else emptyList(),
              showShips = isGameOver,
              shots = state.playerShots,
              sunkShips = state.playerSunkBotShips,
              isInteractive = state.phase == SinglePlayerPhase.PLAYER_TURN,
              boardTag = "enemy_board",
              onCellClick = { coord -> viewModel.fireAt(coord, onMatchFinished) },
            )
          } else {
            TacticalGridBoard(
              title = "YOUR FLEET",
              ships = state.placedShips,
              showShips = true,
              shots = state.botShots,
              sunkShips = state.botSunkPlayerShips,
              isInteractive = false,
              boardTag = "friendly_board",
              onCellClick = {},
            )
          }
        }
      }
    }
  }
}
