package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.game.BattleshipBot
import com.example.game.BotDifficulty
import com.example.game.Coordinate
import com.example.game.FleetRules
import com.example.game.Orientation
import com.example.game.PlacedShip
import com.example.game.ShipType
import com.example.game.ShotOutcome
import com.example.game.ShotRecord
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SinglePlayerPhase {
  SETUP,
  PLAYER_TURN,
  BOT_THINKING,
  VICTORY,
  DEFEAT,
}

data class SinglePlayerUiState(
  val difficulty: BotDifficulty = BotDifficulty.COMMANDER,
  val phase: SinglePlayerPhase = SinglePlayerPhase.SETUP,
  val placedShips: List<PlacedShip> = FleetRules.randomizeFleet(),
  val selectedShipType: ShipType = ShipType.CARRIER,
  val orientation: Orientation = Orientation.HORIZONTAL,
  val botFleet: List<PlacedShip> = emptyList(),
  val playerShots: List<ShotRecord> = emptyList(),
  val botShots: List<ShotRecord> = emptyList(),
  val playerSunkBotShips: List<PlacedShip> = emptyList(),
  val botSunkPlayerShips: List<PlacedShip> = emptyList(),
  val statusBanner: String = "Position your fleet and tap Battle Stations.",
  val combatLog: List<String> = emptyList(),
  val placementError: String? = null,
) {
  val isFleetComplete: Boolean get() = placedShips.size == ShipType.entries.size
  val playerShotsFired: Int get() = playerShots.size
  val playerHits: Int get() = playerShots.count { it.outcome == ShotOutcome.HIT || it.outcome == ShotOutcome.SUNK }
  val playerAccuracyPct: Int
    get() = if (playerShotsFired == 0) 0 else ((playerHits * 100f) / playerShotsFired).toInt()
}

class SinglePlayerViewModel : ViewModel() {

  private val _uiState = MutableStateFlow(SinglePlayerUiState())
  val uiState: StateFlow<SinglePlayerUiState> = _uiState.asStateFlow()

  fun setDifficulty(difficulty: BotDifficulty) {
    _uiState.update { it.copy(difficulty = difficulty) }
  }

  fun selectShip(type: ShipType) {
    _uiState.update { it.copy(selectedShipType = type, placementError = null) }
  }

  fun toggleOrientation() {
    _uiState.update {
      val next = if (it.orientation == Orientation.HORIZONTAL) Orientation.VERTICAL else Orientation.HORIZONTAL
      it.copy(orientation = next, placementError = null)
    }
  }

  fun setOrientation(orientation: Orientation) {
    _uiState.update { it.copy(orientation = orientation, placementError = null) }
  }

  fun setPlacementError(message: String?) {
    _uiState.update { it.copy(placementError = message) }
  }

  fun replacePlacedShips(ships: List<PlacedShip>) {
    _uiState.update { state ->
      if (state.phase != SinglePlayerPhase.SETUP) return@update state
      if (!isValidFleetSubset(ships)) return@update state
      val nextUnplaced = ShipType.entries.firstOrNull { t -> ships.none { it.type == t } }
        ?: state.selectedShipType
      state.copy(
        placedShips = ships,
        selectedShipType = nextUnplaced,
        placementError = null,
      )
    }
  }

  private fun isValidFleetSubset(ships: List<PlacedShip>): Boolean {
    if (ships.size > ShipType.entries.size) return false
    if (ships.map { it.type }.toSet().size != ships.size) return false
    val checked = mutableListOf<PlacedShip>()
    for (ship in ships) {
      if (!FleetRules.canPlaceShip(checked, ship)) return false
      checked.add(ship)
    }
    return true
  }

  fun placeSelectedShipAt(coord: Coordinate) {
    _uiState.update { state ->
      if (state.phase != SinglePlayerPhase.SETUP) return@update state
      val candidate = PlacedShip(
        type = state.selectedShipType,
        startRow = coord.row,
        startCol = coord.col,
        orientation = state.orientation,
      )
      val updated = FleetRules.placeOrMoveShip(state.placedShips, candidate)
      if (updated == null) {
        state.copy(placementError = "${state.selectedShipType.displayName} doesn't fit at ${coord.label()}.")
      } else {
        val nextUnplaced = ShipType.entries.firstOrNull { t -> updated.none { it.type == t } }
          ?: state.selectedShipType
        state.copy(
          placedShips = updated,
          selectedShipType = nextUnplaced,
          placementError = null,
        )
      }
    }
  }

  fun randomizeFleet() {
    _uiState.update {
      if (it.phase != SinglePlayerPhase.SETUP) return@update it
      it.copy(
        placedShips = FleetRules.randomizeFleet(),
        placementError = null,
      )
    }
  }

  fun clearFleet() {
    _uiState.update {
      if (it.phase != SinglePlayerPhase.SETUP) return@update it
      it.copy(
        placedShips = emptyList(),
        selectedShipType = ShipType.CARRIER,
        placementError = null,
      )
    }
  }

  fun startBattle() {
    _uiState.update { state ->
      if (!state.isFleetComplete) {
        return@update state.copy(placementError = "Deploy all 5 vessels before starting battle.")
      }
      val botFleet = FleetRules.randomizeFleet()
      state.copy(
        phase = SinglePlayerPhase.PLAYER_TURN,
        botFleet = botFleet,
        playerShots = emptyList(),
        botShots = emptyList(),
        playerSunkBotShips = emptyList(),
        botSunkPlayerShips = emptyList(),
        statusBanner = "Your salvo! Tap Enemy Waters to fire.",
        combatLog = listOf("Battle commenced vs ${state.difficulty.label} Bot."),
        placementError = null,
      )
    }
  }

  fun fireAt(coord: Coordinate, onMatchFinished: ((won: Boolean) -> Unit)? = null) {
    val current = _uiState.value
    if (current.phase != SinglePlayerPhase.PLAYER_TURN) return
    if (current.playerShots.any { it.coordinate == coord }) return

    val priorKeys = current.playerShots.map { it.coordinate.key() }.toSet()
    val eval = FleetRules.evaluateIncomingShot(current.botFleet, priorKeys, coord)

    val updatedShots = upgradeSunkCells(
      existing = current.playerShots + eval.record,
      newlySunkShip = eval.newlySunkShip,
    )
    val updatedSunk = if (eval.newlySunkShip != null) {
      current.playerSunkBotShips + eval.newlySunkShip
    } else {
      current.playerSunkBotShips
    }

    val logEntry = when (eval.record.outcome) {
      ShotOutcome.MISS -> "You fired at ${coord.label()} — Splash"
      ShotOutcome.HIT -> "You fired at ${coord.label()} — DIRECT HIT!"
      ShotOutcome.SUNK -> "You SUNK enemy ${eval.newlySunkShip?.type?.displayName} at ${coord.label()}!"
    }

    if (eval.allSunk) {
      _uiState.update {
        it.copy(
          phase = SinglePlayerPhase.VICTORY,
          playerShots = updatedShots,
          playerSunkBotShips = updatedSunk,
          statusBanner = "Victory! All enemy vessels neutralized.",
          combatLog = listOf(logEntry) + it.combatLog.take(19),
        )
      }
      onMatchFinished?.invoke(true)
      return
    }

    _uiState.update {
      it.copy(
        phase = SinglePlayerPhase.BOT_THINKING,
        playerShots = updatedShots,
        playerSunkBotShips = updatedSunk,
        statusBanner = "Enemy radar locking coordinates...",
        combatLog = listOf(logEntry) + it.combatLog.take(19),
      )
    }

    viewModelScope.launch {
      delay(450L)
      executeBotTurn(onMatchFinished)
    }
  }

  private fun executeBotTurn(onMatchFinished: ((won: Boolean) -> Unit)?) {
    val state = _uiState.value
    if (state.phase != SinglePlayerPhase.BOT_THINKING) return

    val sunkTypes = state.botSunkPlayerShips.map { it.type }.toSet()
    val botTarget = BattleshipBot.chooseNextShot(
      difficulty = state.difficulty,
      shotsTaken = state.botShots,
      sunkShipTypes = sunkTypes,
    )
    val priorBotKeys = state.botShots.map { it.coordinate.key() }.toSet()
    val eval = FleetRules.evaluateIncomingShot(state.placedShips, priorBotKeys, botTarget)

    val updatedBotShots = upgradeSunkCells(
      existing = state.botShots + eval.record,
      newlySunkShip = eval.newlySunkShip,
    )
    val updatedSunkPlayer = if (eval.newlySunkShip != null) {
      state.botSunkPlayerShips + eval.newlySunkShip
    } else {
      state.botSunkPlayerShips
    }

    val logEntry = when (eval.record.outcome) {
      ShotOutcome.MISS -> "Bot fired at ${botTarget.label()} — Splash"
      ShotOutcome.HIT -> "Bot hit your fleet at ${botTarget.label()}!"
      ShotOutcome.SUNK -> "Bot SUNK your ${eval.newlySunkShip?.type?.displayName}!"
    }

    if (eval.allSunk) {
      _uiState.update {
        it.copy(
          phase = SinglePlayerPhase.DEFEAT,
          botShots = updatedBotShots,
          botSunkPlayerShips = updatedSunkPlayer,
          statusBanner = "Defeat — your fleet was destroyed.",
          combatLog = listOf(logEntry) + it.combatLog.take(19),
        )
      }
      onMatchFinished?.invoke(false)
    } else {
      _uiState.update {
        it.copy(
          phase = SinglePlayerPhase.PLAYER_TURN,
          botShots = updatedBotShots,
          botSunkPlayerShips = updatedSunkPlayer,
          statusBanner = "Your salvo! Tap Enemy Waters to fire.",
          combatLog = listOf(logEntry) + it.combatLog.take(19),
        )
      }
    }
  }

  fun resetToSetup() {
    _uiState.update {
      SinglePlayerUiState(
        difficulty = it.difficulty,
        phase = SinglePlayerPhase.SETUP,
        placedShips = FleetRules.randomizeFleet(),
      )
    }
  }

  private fun upgradeSunkCells(
    existing: List<ShotRecord>,
    newlySunkShip: PlacedShip?,
  ): List<ShotRecord> {
    if (newlySunkShip == null) return existing
    val sunkCoords = newlySunkShip.cells().toSet()
    return existing.map { shot ->
      if (shot.coordinate in sunkCoords) {
        shot.copy(outcome = ShotOutcome.SUNK, sunkShipType = newlySunkShip.type)
      } else {
        shot
      }
    }
  }
}
