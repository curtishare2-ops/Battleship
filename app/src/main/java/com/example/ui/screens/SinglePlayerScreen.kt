package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.FleetSetupPanel
import com.example.ui.components.FleetStatusStrip
import com.example.ui.components.TacticalGridBoard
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

  var selectedBoardTab by remember { mutableIntStateOf(0) } // 0 = Enemy Waters, 1 = Friendly Fleet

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
            )
            Text(
              text = state.difficulty.subtitle,
              style = MaterialTheme.typography.bodySmall,
              color = SteelMist,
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
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = SonarSlate),
      )
    },
  ) { innerPadding ->
    BoxWithConstraints(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
    ) {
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
          // Turn / Result Banner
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
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
              ) {
                Icon(
                  imageVector = if (state.phase == SinglePlayerPhase.VICTORY) Icons.Filled.EmojiEvents else Icons.Filled.Shield,
                  contentDescription = null,
                  tint = bannerColor,
                )
                Column {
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

          // Enemy Ships Remaining Strip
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
                onClick = { selectedBoardTab = 0 },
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
                onClick = { selectedBoardTab = 1 },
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

          // Combat Log
          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .widthIn(max = 920.dp),
            shape = MaterialTheme.shapes.medium,
            color = SonarSlate,
            border = BorderStroke(1.dp, GridLineBlue),
          ) {
            Column(
              modifier = Modifier.padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Text(
                text = "COMBAT TELEMETRY",
                style = MaterialTheme.typography.labelSmall,
                color = SteelMist,
              )
              state.combatLog.take(4).forEachIndexed { idx, entry ->
                Surface(
                  color = if (idx == 0) ElevatedBridge else SonarSlate,
                  shape = RoundedCornerShape(6.dp),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Text(
                    text = entry,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (idx == 0) CrispFoam else SteelMist,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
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
