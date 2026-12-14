package com.example.game

import kotlin.random.Random

/**
 * Tactical AI opponent supporting three difficulty tiers:
 * - RECRUIT: Mostly random shots with occasional follow-up on hits.
 * - COMMANDER: Checkerboard parity hunt + orthogonal target queue.
 * - ADMIRAL: Full probability-density heatmap over remaining unsunk ship sizes + active hit line targeting.
 */
object BattleshipBot {

  fun chooseNextShot(
    difficulty: BotDifficulty,
    shotsTaken: List<ShotRecord>,
    sunkShipTypes: Set<ShipType>,
    random: Random = Random.Default,
  ): Coordinate {
    val shotMap = shotsTaken.associateBy { it.coordinate }
    val available = buildList {
      for (r in 0 until Coordinate.GRID_SIZE) {
        for (c in 0 until Coordinate.GRID_SIZE) {
          val coord = Coordinate(r, c)
          if (coord !in shotMap) add(coord)
        }
      }
    }
    if (available.isEmpty()) return Coordinate(0, 0)

    // Unresolved hits belong to ships that are hit but not yet marked sunk
    val unresolvedHits = shotsTaken
      .filter { it.outcome == ShotOutcome.HIT }
      .map { it.coordinate }
      .filter { hitCoord ->
        // If we track sunk ships, check whether adjacent sunk marker already accounts for it;
        // in standard mode we exclude coordinates belonging to sunk shots when sunkShipTypes covers them,
        // and prioritize neighbors of HIT cells not adjacent to SUNK-only cells if needed.
        true
      }

    return when (difficulty) {
      BotDifficulty.RECRUIT -> chooseRecruitShot(available, shotMap, unresolvedHits, random)
      BotDifficulty.COMMANDER -> chooseCommanderShot(available, shotMap, unresolvedHits, random)
      BotDifficulty.ADMIRAL -> chooseAdmiralShot(available, shotMap, shotsTaken, sunkShipTypes, random)
    }
  }

  private fun chooseRecruitShot(
    available: List<Coordinate>,
    shotMap: Map<Coordinate, ShotRecord>,
    unresolvedHits: List<Coordinate>,
    random: Random,
  ): Coordinate {
    if (unresolvedHits.isNotEmpty() && random.nextFloat() < 0.45f) {
      val neighbors = unresolvedHits.flatMap { orthogonalNeighbors(it) }.filter { it !in shotMap }
      if (neighbors.isNotEmpty()) return neighbors.random(random)
    }
    return available.random(random)
  }

  private fun chooseCommanderShot(
    available: List<Coordinate>,
    shotMap: Map<Coordinate, ShotRecord>,
    unresolvedHits: List<Coordinate>,
    random: Random,
  ): Coordinate {
    // Target mode: look for aligned active hits first
    val targetCandidates = findTargetCandidates(shotMap, unresolvedHits)
    if (targetCandidates.isNotEmpty()) {
      return targetCandidates.random(random)
    }

    // Hunt mode: checkerboard parity
    val parityCells = available.filter { (it.row + it.col) % 2 == 0 }
    return if (parityCells.isNotEmpty()) parityCells.random(random) else available.random(random)
  }

  private fun chooseAdmiralShot(
    available: List<Coordinate>,
    shotMap: Map<Coordinate, ShotRecord>,
    shotsTaken: List<ShotRecord>,
    sunkShipTypes: Set<ShipType>,
    random: Random,
  ): Coordinate {
    val activeHits = computeActiveHits(shotsTaken, sunkShipTypes)
    val targetCandidates = findTargetCandidates(shotMap, activeHits)
    val remainingShips = ShipType.entries.filterNot { it in sunkShipTypes }
      .ifEmpty { listOf(ShipType.DESTROYER) }

    // Build 10x10 probability density map
    val scores = Array(Coordinate.GRID_SIZE) { IntArray(Coordinate.GRID_SIZE) }
    val blocked = shotMap.filterValues { it.outcome == ShotOutcome.MISS || it.outcome == ShotOutcome.SUNK }.keys

    for (ship in remainingShips) {
      // Horizontal placements
      for (r in 0 until Coordinate.GRID_SIZE) {
        for (c in 0..(Coordinate.GRID_SIZE - ship.size)) {
          val cells = (0 until ship.size).map { Coordinate(r, c + it) }
          if (cells.none { it in blocked }) {
            val hitsInside = cells.count { it in activeHits }
            val weight = if (hitsInside > 0) 20 * hitsInside * hitsInside else 1
            for (cell in cells) {
              if (cell !in shotMap) {
                scores[cell.row][cell.col] += weight
              }
            }
          }
        }
      }
      // Vertical placements
      for (r in 0..(Coordinate.GRID_SIZE - ship.size)) {
        for (c in 0 until Coordinate.GRID_SIZE) {
          val cells = (0 until ship.size).map { Coordinate(r + it, c) }
          if (cells.none { it in blocked }) {
            val hitsInside = cells.count { it in activeHits }
            val weight = if (hitsInside > 0) 20 * hitsInside * hitsInside else 1
            for (cell in cells) {
              if (cell !in shotMap) {
                scores[cell.row][cell.col] += weight
              }
            }
          }
        }
      }
    }

    // Boost direct orthogonal target candidates when hunting an active hit
    for (candidate in targetCandidates) {
      scores[candidate.row][candidate.col] += 150
    }

    var bestScore = -1
    val bestCells = mutableListOf<Coordinate>()
    for (cell in available) {
      val s = scores[cell.row][cell.col]
      if (s > bestScore) {
        bestScore = s
        bestCells.clear()
        bestCells.add(cell)
      } else if (s == bestScore) {
        bestCells.add(cell)
      }
    }
    return if (bestCells.isNotEmpty()) bestCells.random(random) else available.random(random)
  }

  private fun computeActiveHits(
    shotsTaken: List<ShotRecord>,
    sunkShipTypes: Set<ShipType>,
  ): List<Coordinate> {
    // Any HIT cell that wasn't already resolved by a SUNK event is active;
    // when a ship sinks in single-player we can also upgrade its cells or treat HIT cells near no SUNK as active.
    // Even simpler: if we have sunk ships, filter out HIT cells only if we track them, OR if caller upgrades sunk cells to SUNK.
    val hitCells = shotsTaken.filter { it.outcome == ShotOutcome.HIT }.map { it.coordinate }
    if (sunkShipTypes.size == ShipType.entries.size) return emptyList()
    return hitCells
  }

  private fun findTargetCandidates(
    shotMap: Map<Coordinate, ShotRecord>,
    activeHits: List<Coordinate>,
  ): List<Coordinate> {
    if (activeHits.isEmpty()) return emptyList()
    val activeSet = activeHits.toSet()

    // Prefer extending aligned pairs of hits (horizontal or vertical line)
    val alignedTargets = mutableSetOf<Coordinate>()
    for (hit in activeHits) {
      val horizNeighbor = Coordinate(hit.row, hit.col + 1)
      if (horizNeighbor in activeSet) {
        Coordinate(hit.row, hit.col - 1).takeIf { isValidOpen(it, shotMap) }?.let { alignedTargets.add(it) }
        Coordinate(hit.row, hit.col + 2).takeIf { isValidOpen(it, shotMap) }?.let { alignedTargets.add(it) }
      }
      val vertNeighbor = Coordinate(hit.row + 1, hit.col)
      if (vertNeighbor in activeSet) {
        Coordinate(hit.row - 1, hit.col).takeIf { isValidOpen(it, shotMap) }?.let { alignedTargets.add(it) }
        Coordinate(hit.row + 2, hit.col).takeIf { isValidOpen(it, shotMap) }?.let { alignedTargets.add(it) }
      }
    }
    if (alignedTargets.isNotEmpty()) return alignedTargets.toList()

    // Otherwise try any open orthogonal neighbor of an active hit
    return activeHits
      .flatMap { orthogonalNeighbors(it) }
      .filter { it !in shotMap }
      .distinct()
  }

  private fun orthogonalNeighbors(coord: Coordinate): List<Coordinate> =
    listOf(
      Coordinate(coord.row - 1, coord.col),
      Coordinate(coord.row + 1, coord.col),
      Coordinate(coord.row, coord.col - 1),
      Coordinate(coord.row, coord.col + 1),
    ).filter { it.row in 0 until Coordinate.GRID_SIZE && it.col in 0 until Coordinate.GRID_SIZE }

  private fun isValidOpen(coord: Coordinate, shotMap: Map<Coordinate, ShotRecord>): Boolean =
    coord.row in 0 until Coordinate.GRID_SIZE &&
      coord.col in 0 until Coordinate.GRID_SIZE &&
      coord !in shotMap
}
