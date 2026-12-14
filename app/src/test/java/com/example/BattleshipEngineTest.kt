package com.example

import com.example.game.BattleshipBot
import com.example.game.BotDifficulty
import com.example.game.Coordinate
import com.example.game.FleetRules
import com.example.game.Orientation
import com.example.game.PlacedShip
import com.example.game.ShipType
import com.example.game.ShotOutcome
import com.example.game.ShotRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class BattleshipEngineTest {

  @Test
  fun randomizeFleet_placesAllFiveShipsWithoutOverlap() {
    repeat(25) { seed ->
      val fleet = FleetRules.randomizeFleet(Random(seed))
      assertEquals(5, fleet.size)
      val allCells = fleet.flatMap { it.cells() }
      assertEquals(ShipType.TOTAL_CELLS, allCells.size)
      assertEquals(ShipType.TOTAL_CELLS, allCells.toSet().size)
      assertTrue(allCells.all { it.row in 0..9 && it.col in 0..9 })
    }
  }

  @Test
  fun evaluateIncomingShot_tracksMissHitSunkAndAllSunk() {
    val destroyer = PlacedShip(ShipType.DESTROYER, 0, 0, Orientation.HORIZONTAL)
    val fleet = listOf(destroyer)

    val missEval = FleetRules.evaluateIncomingShot(fleet, emptySet(), Coordinate(5, 5))
    assertEquals(ShotOutcome.MISS, missEval.record.outcome)
    assertFalse(missEval.allSunk)

    val hit1 = FleetRules.evaluateIncomingShot(fleet, setOf("5_5"), Coordinate(0, 0))
    assertEquals(ShotOutcome.HIT, hit1.record.outcome)
    assertFalse(hit1.allSunk)

    val hit2 = FleetRules.evaluateIncomingShot(fleet, setOf("5_5", "0_0"), Coordinate(0, 1))
    assertEquals(ShotOutcome.SUNK, hit2.record.outcome)
    assertNotNull(hit2.newlySunkShip)
    assertTrue(hit2.allSunk)
  }

  @Test
  fun admiralBot_targetsAdjacentCellAfterHitAndNeverRepeatsShots() {
    val priorShots = listOf(
      ShotRecord(Coordinate(4, 4), ShotOutcome.HIT)
    )
    val next = BattleshipBot.chooseNextShot(
      difficulty = BotDifficulty.ADMIRAL,
      shotsTaken = priorShots,
      sunkShipTypes = emptySet(),
      random = Random(42),
    )
    val distance = kotlin.math.abs(next.row - 4) + kotlin.math.abs(next.col - 4)
    assertEquals(1, distance)
  }
}
