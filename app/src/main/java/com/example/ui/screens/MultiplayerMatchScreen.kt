package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.Match
import com.example.game.Coordinate
import com.example.game.PlacedShip
import com.example.game.ShotRecord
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
import com.example.viewmodel.MultiplayerFleetPlacementState
import com.example.viewmodel.MultiplayerViewModel
import com.example.viewmodel.UiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MultiplayerMatchScreen(
  currentUserId: String,
  matchState: UiState<Match?>,
  placementState: MultiplayerFleetPlacementState,
  myLoadedFleet: List<PlacedShip>?,
  revealedOpponentFleet: List<PlacedShip>,
  viewModel: MultiplayerViewModel,
  onBack: () -> Unit,
) {
  BackHandler(onBack = onBack)

  val clipboard = LocalClipboardManager.current
  var copiedCode by remember { mutableStateOf(false) }
  var showForfeitDialog by remember { mutableStateOf(false) }
  var selectedBoardTab by remember { mutableIntStateOf(0) }

  val match = (matchState as? UiState.Success)?.data
  val iAmHost = match?.hostUid == currentUserId
  val opponentName = when {
    match == null -> "Opponent"
    iAmHost -> match.guestName.ifBlank { "Awaiting Player" }
    else -> match.hostName.ifBlank { "Host" }
  }

  Scaffold(
    containerColor = AbyssalNavy,
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text(
              text = if (match != null) "VS ${opponentName.uppercase()}" else "NAVAL MATCH",
              style = MaterialTheme.typography.titleMedium,
              color = CrispFoam,
            )
            if (match != null) {
              Text(
                text = "Room ${match.roomCode} • ${match.status.uppercase()}",
                style = MaterialTheme.typography.bodySmall,
                color = SteelMist,
              )
            }
          }
        },
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier = Modifier
              .size(48.dp)
              .testTag("multiplayer_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Back to Bridge",
              tint = CrispFoam,
            )
          }
        },
        actions = {
          if (match != null && match.status in listOf("waiting", "placing", "playing")) {
            IconButton(
              onClick = { showForfeitDialog = true },
              modifier = Modifier
                .size(48.dp)
                .testTag("forfeit_match_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.Flag,
                contentDescription = "Forfeit or cancel match",
                tint = TorpedoCoral,
              )
            }
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = SonarSlate),
      )
    },
  ) { innerPadding ->
    if (showForfeitDialog && match != null) {
      AlertDialog(
        onDismissRequest = { showForfeitDialog = false },
        title = { Text("Withdraw from Match?") },
        text = {
          Text(
            if (match.status == "waiting") "Close this waiting room?"
            else "Leaving an active match forfeits the engagement to $opponentName."
          )
        },
        confirmButton = {
          Button(
            onClick = {
              showForfeitDialog = false
              viewModel.abandonMatch(match, onDone = onBack)
            },
            colors = ButtonDefaults.buttonColors(containerColor = TorpedoCoral),
          ) {
            Text("Withdraw")
          }
        },
        dismissButton = {
          TextButton(onClick = { showForfeitDialog = false }) {
            Text("Stay")
          }
        },
      )
    }

    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      when (matchState) {
        is UiState.Loading -> {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = RadarCyan)
          }
        }
        is UiState.Error -> {
          Surface(
            modifier = Modifier
              .padding(16.dp)
              .fillMaxWidth()
              .widthIn(max = 520.dp),
            shape = MaterialTheme.shapes.large,
            color = TorpedoCoral.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, TorpedoCoral.copy(alpha = 0.5f)),
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Text(matchState.message, color = CrispFoam)
              Button(onClick = onBack) { Text("Return to Bridge") }
            }
          }
        }
        is UiState.Success -> {
          if (match == null) {
            Column(
              modifier = Modifier.padding(24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Text("Match not found.", color = SteelMist)
              Button(onClick = onBack) { Text("Return to Bridge") }
            }
          } else {
            when (match.status) {
              "waiting" -> {
                Column(
                  modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .padding(20.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                  Surface(
                    shape = MaterialTheme.shapes.large,
                    color = SonarSlate,
                    border = BorderStroke(1.dp, SignalAmber.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    Column(
                      modifier = Modifier.padding(24.dp),
                      horizontalAlignment = Alignment.CenterHorizontally,
                      verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                      Icon(
                        imageVector = Icons.Filled.Radar,
                        contentDescription = null,
                        tint = SignalAmber,
                        modifier = Modifier.size(44.dp),
                      )
                      Text(
                        text = "Share Room Code with Friend",
                        style = MaterialTheme.typography.headlineSmall,
                        color = CrispFoam,
                      )
                      Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ElevatedBridge,
                        border = BorderStroke(1.dp, RadarCyan.copy(alpha = 0.5f)),
                        modifier = Modifier
                          .clickable {
                            clipboard.setText(AnnotatedString(match.roomCode))
                            copiedCode = true
                          }
                          .testTag("copy_room_code_button"),
                      ) {
                        Row(
                          modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                          Text(
                            text = match.roomCode,
                            style = MaterialTheme.typography.displaySmall,
                            fontFamily = MaterialTheme.typography.labelMedium.fontFamily,
                            color = RadarCyan,
                          )
                          Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = "Copy room code",
                            tint = if (copiedCode) EmeraldConfirm else RadarCyan,
                          )
                        }
                      }
                      Text(
                        text = if (copiedCode) "Room code copied!" else "Waiting for your friend to enter this code...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (copiedCode) EmeraldConfirm else SteelMist,
                      )
                      CircularProgressIndicator(
                        color = SignalAmber,
                        modifier = Modifier.size(28.dp),
                        strokeWidth = 2.5.dp,
                      )
                    }
                  }
                }
              }

              "placing" -> {
                val myReady = if (iAmHost) match.hostReady else match.guestReady
                Column(
                  modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                  if (!myReady) {
                    Column(
                      modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp),
                      verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                      Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = ElevatedBridge,
                        border = BorderStroke(1.dp, RadarCyan.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth(),
                      ) {
                        Text(
                          text = "Deploy your secret fleet. $opponentName cannot see your ship positions.",
                          style = MaterialTheme.typography.bodyMedium,
                          color = CrispFoam,
                          modifier = Modifier.padding(12.dp),
                        )
                      }
                      FleetSetupPanel(
                        placedShips = placementState.ships,
                        selectedShip = placementState.selectedShip,
                        orientation = placementState.orientation,
                        errorMessage = placementState.error,
                        isSubmitting = placementState.isSubmitting,
                        deployButtonText = "Lock Fleet & Ready",
                        onSelectShip = viewModel::selectPlacementShip,
                        onToggleOrientation = viewModel::togglePlacementOrientation,
                        onCellClick = viewModel::placeShipAt,
                        onRandomize = viewModel::randomizePlacementFleet,
                        onClear = viewModel::clearPlacementFleet,
                        onDeploy = { viewModel.deployMultiplayerFleet(match.id) },
                      )
                    }
                  } else {
                    Surface(
                      shape = MaterialTheme.shapes.large,
                      color = SonarSlate,
                      border = BorderStroke(1.dp, EmeraldConfirm.copy(alpha = 0.55f)),
                      modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp),
                    ) {
                      Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                      ) {
                        Icon(
                          imageVector = Icons.Filled.HourglassTop,
                          contentDescription = null,
                          tint = EmeraldConfirm,
                          modifier = Modifier.size(36.dp),
                        )
                        Text(
                          text = "Fleet Deployed!",
                          style = MaterialTheme.typography.headlineSmall,
                          color = CrispFoam,
                        )
                        Text(
                          text = "Waiting for $opponentName to finish placing ships...",
                          style = MaterialTheme.typography.bodyMedium,
                          color = SteelMist,
                        )
                        CircularProgressIndicator(
                          color = RadarCyan,
                          modifier = Modifier.size(26.dp),
                          strokeWidth = 2.5.dp,
                        )
                      }
                    }

                    TacticalGridBoard(
                      title = "YOUR LOCKED FLEET",
                      ships = myLoadedFleet ?: placementState.ships,
                      showShips = true,
                      shots = emptyList(),
                      sunkShips = emptyList(),
                      isInteractive = false,
                      boardTag = "locked_fleet_board",
                      onCellClick = {},
                    )
                  }
                }
              }

              "playing", "finished", "abandoned" -> {
                val isFinished = match.status == "finished" || match.status == "abandoned"
                val myTurn = match.status == "playing" &&
                  match.currentTurnUid == currentUserId &&
                  match.pendingShot.isBlank()
                val waitingRadarConfirm = match.status == "playing" &&
                  match.pendingShotBy == currentUserId &&
                  match.pendingShot.isNotBlank()

                val shotsIFiredRaw = if (iAmHost) match.shotsOnGuest else match.shotsOnHost
                val shotsOnMeRaw = if (iAmHost) match.shotsOnHost else match.shotsOnGuest
                val shotsIFired = shotsIFiredRaw.mapNotNull { ShotRecord.deserialize(it) }
                val shotsOnMe = shotsOnMeRaw.mapNotNull { ShotRecord.deserialize(it) }

                val enemySunkRaw = if (iAmHost) match.guestSunkShips else match.hostSunkShips
                val mySunkRaw = if (iAmHost) match.hostSunkShips else match.guestSunkShips
                val enemySunkShips = enemySunkRaw.mapNotNull { PlacedShip.deserialize(it) }
                val mySunkShips = mySunkRaw.mapNotNull { PlacedShip.deserialize(it) }

                val pendingCoord = if (match.pendingShotBy == currentUserId && match.pendingShot.isNotBlank()) {
                  Coordinate.fromKey(match.pendingShot)
                } else {
                  null
                }

                val iWon = isFinished && match.winnerUid == currentUserId
                val bannerColor = when {
                  isFinished && iWon -> EmeraldConfirm
                  isFinished -> TorpedoCoral
                  waitingRadarConfirm -> SignalAmber
                  myTurn -> RadarCyan
                  else -> SteelMist
                }
                val bannerText = when {
                  match.status == "finished" && iWon -> "VICTORY! You sunk $opponentName's fleet!"
                  match.status == "finished" -> "DEFEAT — $opponentName sunk your fleet."
                  match.status == "abandoned" && iWon -> "VICTORY — $opponentName withdrew."
                  match.status == "abandoned" -> "MATCH ENDED — You withdrew."
                  waitingRadarConfirm -> "Salvo airborne — awaiting $opponentName's radar confirmation..."
                  myTurn -> "YOUR SALVO! Tap Enemy Waters to fire."
                  else -> "$opponentName's turn — bracing for incoming fire..."
                }

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                  val isWide = maxWidth >= 680.dp

                  Column(
                    modifier = Modifier
                      .fillMaxSize()
                      .verticalScroll(rememberScrollState())
                      .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                  ) {
                    Surface(
                      modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 920.dp),
                      shape = MaterialTheme.shapes.medium,
                      color = bannerColor.copy(alpha = 0.14f),
                      border = BorderStroke(1.dp, bannerColor.copy(alpha = 0.55f)),
                    ) {
                      Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                      ) {
                        Icon(
                          imageVector = if (isFinished && iWon) Icons.Filled.EmojiEvents else Icons.Filled.Radar,
                          contentDescription = null,
                          tint = bannerColor,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                          Text(
                            text = bannerText,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = CrispFoam,
                          )
                          if (match.lastActionText.isNotBlank()) {
                            Text(
                              text = match.lastActionText,
                              style = MaterialTheme.typography.bodySmall,
                              color = SteelMist,
                            )
                          }
                        }
                      }
                    }

                    if (isFinished) {
                      Row(
                        modifier = Modifier
                          .fillMaxWidth()
                          .widthIn(max = 520.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                      ) {
                        Button(
                          onClick = onBack,
                          modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("multiplayer_done_button"),
                          colors = ButtonDefaults.buttonColors(
                            containerColor = RadarCyan,
                            contentColor = AbyssalNavy,
                          ),
                        ) {
                          Text("Return to Bridge")
                        }
                        OutlinedButton(
                          onClick = {
                            viewModel.deleteFinishedMatch(match.id)
                            onBack()
                          },
                          modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        ) {
                          Text("Clear Match")
                        }
                      }
                    }

                    FleetStatusStrip(
                      label = "$opponentName's FLEET STATUS",
                      sunkTypes = enemySunkShips.map { it.type }.toSet(),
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
                          title = "ENEMY WATERS ($opponentName)",
                          ships = if (match.status == "finished") revealedOpponentFleet else emptyList(),
                          showShips = match.status == "finished" && revealedOpponentFleet.isNotEmpty(),
                          shots = shotsIFired,
                          sunkShips = enemySunkShips,
                          pendingCoordinate = pendingCoord,
                          isInteractive = myTurn,
                          boardTag = "mp_enemy_board",
                          onCellClick = { coord -> viewModel.fireMultiplayerShot(match, coord) },
                          modifier = Modifier.weight(1f),
                        )
                        TacticalGridBoard(
                          title = "YOUR FLEET",
                          ships = myLoadedFleet ?: emptyList(),
                          showShips = true,
                          shots = shotsOnMe,
                          sunkShips = mySunkShips,
                          isInteractive = false,
                          boardTag = "mp_friendly_board",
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
                          Text("Your Fleet (${5 - mySunkShips.size}/5)")
                        }
                      }

                      if (selectedBoardTab == 0) {
                        TacticalGridBoard(
                          title = "ENEMY WATERS ($opponentName)",
                          ships = if (match.status == "finished") revealedOpponentFleet else emptyList(),
                          showShips = match.status == "finished" && revealedOpponentFleet.isNotEmpty(),
                          shots = shotsIFired,
                          sunkShips = enemySunkShips,
                          pendingCoordinate = pendingCoord,
                          isInteractive = myTurn,
                          boardTag = "mp_enemy_board",
                          onCellClick = { coord -> viewModel.fireMultiplayerShot(match, coord) },
                        )
                      } else {
                        TacticalGridBoard(
                          title = "YOUR FLEET",
                          ships = myLoadedFleet ?: emptyList(),
                          showShips = true,
                          shots = shotsOnMe,
                          sunkShips = mySunkShips,
                          isInteractive = false,
                          boardTag = "mp_friendly_board",
                          onCellClick = {},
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
}
