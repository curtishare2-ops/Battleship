package com.example.game

import kotlin.random.Random

enum class ShipType(
  val displayName: String,
  val shortCode: String,
  val size: Int,
) {
  CARRIER("Carrier", "CV", 5),
  BATTLESHIP("Battleship", "BB", 4),
  CRUISER("Cruiser", "CA", 3),
  SUBMARINE("Submarine", "SS", 3),
  DESTROYER("Destroyer", "DD", 2);

  companion object {
    val TOTAL_CELLS: Int = entries.sumOf { it.size } // 17
  }
}

enum class Orientation {
  HORIZONTAL,
  VERTICAL,
}

data class Coordinate(val row: Int, val col: Int) {
  fun key(): String = "${row}_${col}"

  fun label(): String {
    val colLetter = ('A' + col)
    val rowNumber = row + 1
    return "$colLetter$rowNumber"
  }

  companion object {
    const val GRID_SIZE = 10

    fun fromKey(key: String): Coordinate? {
      val parts = key.split("_")
      if (parts.size != 2) return null
      val r = parts[0].toIntOrNull() ?: return null
      val c = parts[1].toIntOrNull() ?: return null
      if (r !in 0 until GRID_SIZE || c !in 0 until GRID_SIZE) return null
      return Coordinate(r, c)
    }
  }
}

data class PlacedShip(
  val type: ShipType,
  val startRow: Int,
  val startCol: Int,
  val orientation: Orientation,
) {
  fun cells(): List<Coordinate> =
    (0 until type.size).map { offset ->
      if (orientation == Orientation.HORIZONTAL) {
        Coordinate(startRow, startCol + offset)
      } else {
        Coordinate(startRow + offset, startCol)
      }
    }

  fun serialize(): String {
    val dir = if (orientation == Orientation.HORIZONTAL) "H" else "V"
    return "${type.name}:$startRow,$startCol:$dir"
  }

  companion object {
    fun deserialize(raw: String): PlacedShip? {
      val parts = raw.split(":")
      if (parts.size != 3) return null
      val type = ShipType.entries.firstOrNull { it.name == parts[0] } ?: return null
      val coords = parts[1].split(",")
      if (coords.size != 2) return null
      val row = coords[0].toIntOrNull() ?: return null
      val col = coords[1].toIntOrNull() ?: return null
      val orientation = when (parts[2]) {
        "H" -> Orientation.HORIZONTAL
        "V" -> Orientation.VERTICAL
        else -> return null
      }
      return PlacedShip(type, row, col, orientation)
    }
  }
}

enum class ShotOutcome {
  MISS,
  HIT,
  SUNK,
}

data class ShotRecord(
  val coordinate: Coordinate,
  val outcome: ShotOutcome,
  val sunkShipType: ShipType? = null,
) {
  fun serialize(): String {
    val base = "${coordinate.key()}:${outcome.name.lowercase()}"
    return if (sunkShipType != null) "$base:${sunkShipType.name}" else base
  }

  companion object {
    fun deserialize(raw: String): ShotRecord? {
      val parts = raw.split(":")
      if (parts.size < 2) return null
      val coord = Coordinate.fromKey(parts[0]) ?: return null
      val outcome = when (parts[1].lowercase()) {
        "miss" -> ShotOutcome.MISS
        "hit" -> ShotOutcome.HIT
        "sunk" -> ShotOutcome.SUNK
        else -> return null
      }
      val shipType = if (parts.size >= 3) {
        ShipType.entries.firstOrNull { it.name == parts[2] }
      } else {
        null
      }
      return ShotRecord(coord, outcome, shipType)
    }
  }
}

enum class BotDifficulty(val label: String, val subtitle: String) {
  RECRUIT("Recruit", "Casual radar sweep"),
  COMMANDER("Commander", "Hunt & target lock"),
  ADMIRAL("Admiral", "Probability heatmap AI"),
}

object FleetRules {
  const val GRID_SIZE = Coordinate.GRID_SIZE

  fun canPlaceShip(
    existingShips: List<PlacedShip>,
    candidate: PlacedShip,
  ): Boolean {
    val cells = candidate.cells()
    if (cells.any { it.row !in 0 until GRID_SIZE || it.col !in 0 until GRID_SIZE }) {
      return false
    }
    val occupied = existingShips
      .filter { it.type != candidate.type }
      .flatMap { it.cells() }
      .toSet()
    return cells.none { it in occupied }
  }

  fun placeOrMoveShip(
    currentShips: List<PlacedShip>,
    candidate: PlacedShip,
  ): List<PlacedShip>? {
    if (!canPlaceShip(currentShips, candidate)) return null
    return currentShips.filterNot { it.type == candidate.type } + candidate
  }

  fun randomizeFleet(random: Random = Random.Default): List<PlacedShip> {
    val placed = mutableListOf<PlacedShip>()
    for (shipType in ShipType.entries) {
      var success = false
      var attempts = 0
      while (!success && attempts < 400) {
        attempts++
        val orientation = if (random.nextBoolean()) Orientation.HORIZONTAL else Orientation.VERTICAL
        val maxRow = if (orientation == Orientation.VERTICAL) GRID_SIZE - shipType.size else GRID_SIZE - 1
        val maxCol = if (orientation == Orientation.HORIZONTAL) GRID_SIZE - shipType.size else GRID_SIZE - 1
        val row = random.nextInt(0, maxRow + 1)
        val col = random.nextInt(0, maxCol + 1)
        val candidate = PlacedShip(shipType, row, col, orientation)
        if (canPlaceShip(placed, candidate)) {
          placed.add(candidate)
          success = true
        }
      }
    }
    return placed
  }

  data class ShotEvaluation(
    val record: ShotRecord,
    val newlySunkShip: PlacedShip?,
    val updatedHitsCount: Int,
    val allSunk: Boolean,
  )

  fun evaluateIncomingShot(
    targetShips: List<PlacedShip>,
    existingShotKeys: Set<String>,
    targetCoord: Coordinate,
  ): ShotEvaluation {
    val hitShip = targetShips.firstOrNull { ship ->
      ship.cells().any { it == targetCoord }
    }
    if (hitShip == null) {
      val currentHitCount = countHitsOnFleet(targetShips, existingShotKeys)
      return ShotEvaluation(
        record = ShotRecord(targetCoord, ShotOutcome.MISS),
        newlySunkShip = null,
        updatedHitsCount = currentHitCount,
        allSunk = false,
      )
    }

    val updatedShots = existingShotKeys + targetCoord.key()
    val shipSunk = hitShip.cells().all { it.key() in updatedShots }
    val updatedHitCount = countHitsOnFleet(targetShips, updatedShots)
    val allSunk = targetShips.all { ship -> ship.cells().all { it.key() in updatedShots } }

    return ShotEvaluation(
      record = ShotRecord(
        coordinate = targetCoord,
        outcome = if (shipSunk) ShotOutcome.SUNK else ShotOutcome.HIT,
        sunkShipType = if (shipSunk) hitShip.type else null,
      ),
      newlySunkShip = if (shipSunk) hitShip else null,
      updatedHitsCount = updatedHitCount,
      allSunk = allSunk,
    )
  }

  private fun countHitsOnFleet(ships: List<PlacedShip>, shotKeys: Set<String>): Int {
    val fleetKeys = ships.flatMap { it.cells() }.map { it.key() }.toSet()
    return shotKeys.count { it in fleetKeys }
  }
}
