package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.game.Coordinate
import com.example.game.Orientation
import com.example.game.PlacedShip
import com.example.game.ShipType
import com.example.game.ShotOutcome
import com.example.game.ShotRecord
import com.example.ui.theme.AbyssalNavy
import com.example.ui.theme.CrispFoam
import com.example.ui.theme.DeepOceanCell
import com.example.ui.theme.ElevatedBridge
import com.example.ui.theme.EmeraldConfirm
import com.example.ui.theme.GridLineBlue
import com.example.ui.theme.HullHighlight
import com.example.ui.theme.HullSteel
import com.example.ui.theme.RadarCyan
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SonarSlate
import com.example.ui.theme.SteelMist
import com.example.ui.theme.TorpedoCoral

@Composable
fun TacticalGridBoard(
  title: String,
  ships: List<PlacedShip>,
  showShips: Boolean,
  shots: List<ShotRecord>,
  sunkShips: List<PlacedShip>,
  pendingCoordinate: Coordinate? = null,
  isInteractive: Boolean,
  boardTag: String,
  onCellClick: (Coordinate) -> Unit,
  modifier: Modifier = Modifier,
) {
  val shotMap = shots.associateBy { it.coordinate }
  val sunkCellSet = sunkShips.flatMap { it.cells() }.toSet()

  val infiniteTransition = rememberInfiniteTransition(label = "pendingPulse")
  val pulseAlpha by infiniteTransition.animateFloat(
    initialValue = 0.35f,
    targetValue = 0.95f,
    animationSpec = infiniteRepeatable(
      animation = tween(650),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "pulseAlpha",
  )

  Surface(
    modifier = modifier
      .fillMaxWidth()
      .widthIn(max = 460.dp)
      .testTag(boardTag),
    shape = MaterialTheme.shapes.large,
    color = SonarSlate,
    border = BorderStroke(
      1.dp,
      if (isInteractive) RadarCyan.copy(alpha = 0.55f) else GridLineBlue,
    ),
    tonalElevation = 4.dp,
  ) {
    Column(
      modifier = Modifier.padding(10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium,
          color = if (isInteractive) RadarCyan else CrispFoam,
        )
        val hits = shots.count { it.outcome == ShotOutcome.HIT || it.outcome == ShotOutcome.SUNK }
        Text(
          text = "$hits / ${ShipType.TOTAL_CELLS} HITS",
          style = MaterialTheme.typography.labelMedium,
          color = if (hits > 0) TorpedoCoral else SteelMist,
        )
      }

      Spacer(modifier = Modifier.height(6.dp))

      BoxWithConstraints(
        modifier = Modifier
          .fillMaxWidth()
          .aspectRatio(1.02f),
      ) {
        val axisLabelSize = (maxWidth / 13f).coerceAtLeast(18.dp)

        Column(modifier = Modifier.fillMaxSize()) {
          // Top A..J header row
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Spacer(modifier = Modifier.width(axisLabelSize))
            for (c in 0 until Coordinate.GRID_SIZE) {
              Text(
                text = ('A' + c).toString(),
                style = MaterialTheme.typography.labelSmall,
                color = SteelMist,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
              )
            }
          }

          // Grid container with row labels + 10x10 cells + overlay Canvas
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .weight(1f),
          ) {
            // Left 1..10 labels
            Column(
              modifier = Modifier
                .width(axisLabelSize)
                .fillMaxSize(),
              verticalArrangement = Arrangement.SpaceEvenly,
            ) {
              for (r in 0 until Coordinate.GRID_SIZE) {
                Box(
                  modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = (r + 1).toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = SteelMist,
                    textAlign = TextAlign.Center,
                  )
                }
              }
            }

            // 10x10 Tactical Sea Grid
            Box(
              modifier = Modifier
                .weight(1f)
                .aspectRatio(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(DeepOceanCell)
                .border(1.dp, GridLineBlue, RoundedCornerShape(10.dp)),
            ) {
              // Layer 1: Clickable ocean cells & grid lines
              Column(modifier = Modifier.fillMaxSize()) {
                for (r in 0 until Coordinate.GRID_SIZE) {
                  Row(
                    modifier = Modifier
                      .weight(1f)
                      .fillMaxWidth(),
                  ) {
                    for (c in 0 until Coordinate.GRID_SIZE) {
                      val coord = Coordinate(r, c)
                      val shot = shotMap[coord]
                      val isAlreadyShot = shot != null
                      val cellEnabled = isInteractive && (!showShips || !isAlreadyShot) && (showShips || !isAlreadyShot)
                      val cellDesc = buildString {
                        append("Grid ${coord.label()}")
                        if (shot != null) append(", ${shot.outcome.name.lowercase()}")
                      }

                      Box(
                        modifier = Modifier
                          .weight(1f)
                          .fillMaxSize()
                          .border(0.5.dp, GridLineBlue.copy(alpha = 0.55f))
                          .semantics { contentDescription = cellDesc }
                          .testTag("${boardTag}_cell_${r}_${c}")
                          .then(
                            if (cellEnabled) {
                              Modifier.clickable { onCellClick(coord) }
                            } else {
                              Modifier
                            }
                          ),
                      )
                    }
                  }
                }
              }

              // Layer 2: Ships, Sunk outlines, Shot markers, and Pending crosshair via Canvas
              Canvas(modifier = Modifier.fillMaxSize()) {
                val cellW = size.width / Coordinate.GRID_SIZE
                val cellH = size.height / Coordinate.GRID_SIZE

                // Subtle concentric sonar rings in background
                val center = Offset(size.width / 2f, size.height / 2f)
                drawCircle(
                  color = RadarCyan.copy(alpha = 0.06f),
                  radius = size.minDimension * 0.22f,
                  center = center,
                  style = Stroke(width = 1.5f),
                )
                drawCircle(
                  color = RadarCyan.copy(alpha = 0.05f),
                  radius = size.minDimension * 0.42f,
                  center = center,
                  style = Stroke(width = 1.5f),
                )

                // Draw Friendly (or Revealed) Ships
                if (showShips) {
                  for (ship in ships) {
                    val pad = cellW * 0.14f
                    val left = ship.startCol * cellW + pad
                    val top = ship.startRow * cellH + pad
                    val width = if (ship.orientation == Orientation.HORIZONTAL) {
                      ship.type.size * cellW - pad * 2
                    } else {
                      cellW - pad * 2
                    }
                    val height = if (ship.orientation == Orientation.VERTICAL) {
                      ship.type.size * cellH - pad * 2
                    } else {
                      cellH - pad * 2
                    }
                    val isShipSunk = ship.cells().all { it in sunkCellSet }
                    val hullColor = if (isShipSunk) TorpedoCoral.copy(alpha = 0.35f) else HullSteel.copy(alpha = 0.85f)
                    val borderColor = if (isShipSunk) TorpedoCoral else HullHighlight

                    drawRoundRect(
                      color = hullColor,
                      topLeft = Offset(left, top),
                      size = Size(width, height),
                      cornerRadius = CornerRadius(cellW * 0.35f, cellW * 0.35f),
                    )
                    drawRoundRect(
                      color = borderColor,
                      topLeft = Offset(left, top),
                      size = Size(width, height),
                      cornerRadius = CornerRadius(cellW * 0.35f, cellW * 0.35f),
                      style = Stroke(width = 2.2f),
                    )

                    // Draw bridge/turret dots along ship deck
                    for (cell in ship.cells()) {
                      val cx = (cell.col + 0.5f) * cellW
                      val cy = (cell.row + 0.5f) * cellH
                      drawCircle(
                        color = borderColor.copy(alpha = 0.45f),
                        radius = cellW * 0.12f,
                        center = Offset(cx, cy),
                      )
                    }
                  }
                } else {
                  // On Enemy Waters, reveal sunk ship silhouettes in glowing coral
                  for (ship in sunkShips) {
                    val pad = cellW * 0.14f
                    val left = ship.startCol * cellW + pad
                    val top = ship.startRow * cellH + pad
                    val width = if (ship.orientation == Orientation.HORIZONTAL) {
                      ship.type.size * cellW - pad * 2
                    } else {
                      cellW - pad * 2
                    }
                    val height = if (ship.orientation == Orientation.VERTICAL) {
                      ship.type.size * cellH - pad * 2
                    } else {
                      cellH - pad * 2
                    }
                    drawRoundRect(
                      color = TorpedoCoral.copy(alpha = 0.25f),
                      topLeft = Offset(left, top),
                      size = Size(width, height),
                      cornerRadius = CornerRadius(cellW * 0.32f, cellW * 0.32f),
                    )
                    drawRoundRect(
                      color = TorpedoCoral,
                      topLeft = Offset(left, top),
                      size = Size(width, height),
                      cornerRadius = CornerRadius(cellW * 0.32f, cellW * 0.32f),
                      style = Stroke(
                        width = 2.5f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f),
                      ),
                    )
                  }
                }

                // Draw Shots (Miss / Hit / Sunk)
                for ((coord, shot) in shotMap) {
                  val cx = (coord.col + 0.5f) * cellW
                  val cy = (coord.row + 0.5f) * cellH
                  when (shot.outcome) {
                    ShotOutcome.MISS -> {
                      drawCircle(
                        color = SteelMist.copy(alpha = 0.5f),
                        radius = cellW * 0.22f,
                        center = Offset(cx, cy),
                        style = Stroke(width = 2f),
                      )
                      drawCircle(
                        color = CrispFoam.copy(alpha = 0.65f),
                        radius = cellW * 0.09f,
                        center = Offset(cx, cy),
                      )
                    }
                    ShotOutcome.HIT -> {
                      drawCircle(
                        color = SignalAmber.copy(alpha = 0.28f),
                        radius = cellW * 0.38f,
                        center = Offset(cx, cy),
                      )
                      drawCircle(
                        color = TorpedoCoral,
                        radius = cellW * 0.22f,
                        center = Offset(cx, cy),
                      )
                      val r = cellW * 0.22f
                      drawLine(CrispFoam, Offset(cx - r * 0.6f, cy - r * 0.6f), Offset(cx + r * 0.6f, cy + r * 0.6f), strokeWidth = 2.5f)
                      drawLine(CrispFoam, Offset(cx + r * 0.6f, cy - r * 0.6f), Offset(cx - r * 0.6f, cy + r * 0.6f), strokeWidth = 2.5f)
                    }
                    ShotOutcome.SUNK -> {
                      drawCircle(
                        color = TorpedoCoral.copy(alpha = 0.4f),
                        radius = cellW * 0.36f,
                        center = Offset(cx, cy),
                      )
                      drawCircle(
                        color = TorpedoCoral,
                        radius = cellW * 0.24f,
                        center = Offset(cx, cy),
                      )
                      val r = cellW * 0.24f
                      drawLine(AbyssalNavy, Offset(cx - r * 0.6f, cy - r * 0.6f), Offset(cx + r * 0.6f, cy + r * 0.6f), strokeWidth = 3f)
                      drawLine(AbyssalNavy, Offset(cx + r * 0.6f, cy - r * 0.6f), Offset(cx - r * 0.6f, cy + r * 0.6f), strokeWidth = 3f)
                    }
                  }
                }

                // Draw Pending Shot Target Reticle
                if (pendingCoordinate != null) {
                  val cx = (pendingCoordinate.col + 0.5f) * cellW
                  val cy = (pendingCoordinate.row + 0.5f) * cellH
                  drawCircle(
                    color = SignalAmber.copy(alpha = pulseAlpha),
                    radius = cellW * 0.36f,
                    center = Offset(cx, cy),
                    style = Stroke(width = 3f),
                  )
                  drawCircle(
                    color = SignalAmber.copy(alpha = pulseAlpha),
                    radius = cellW * 0.1f,
                    center = Offset(cx, cy),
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
fun FleetStatusStrip(
  label: String,
  sunkTypes: Set<ShipType>,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier.fillMaxWidth()) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color = SteelMist,
      modifier = Modifier.padding(bottom = 4.dp),
    )
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      for (ship in ShipType.entries) {
        val isSunk = ship in sunkTypes
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = if (isSunk) TorpedoCoral.copy(alpha = 0.16f) else ElevatedBridge,
          border = BorderStroke(
            1.dp,
            if (isSunk) TorpedoCoral.copy(alpha = 0.65f) else GridLineBlue,
          ),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Text(
              text = ship.shortCode,
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = if (isSunk) TorpedoCoral else RadarCyan,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
              repeat(ship.size) {
                Box(
                  modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (isSunk) TorpedoCoral else CrispFoam.copy(alpha = 0.8f)),
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun FleetSetupPanel(
  placedShips: List<PlacedShip>,
  selectedShip: ShipType,
  orientation: Orientation,
  errorMessage: String?,
  isSubmitting: Boolean = false,
  deployButtonText: String = "Battle Stations",
  onSelectShip: (ShipType) -> Unit,
  onToggleOrientation: () -> Unit,
  onCellClick: (Coordinate) -> Unit,
  onRandomize: () -> Unit,
  onClear: () -> Unit,
  onDeploy: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val placedMap = placedShips.associateBy { it.type }
  val isComplete = placedShips.size == ShipType.entries.size

  Column(
    modifier = modifier.fillMaxWidth(),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    TacticalGridBoard(
      title = "DEPLOY YOUR FLEET (${placedShips.size}/5)",
      ships = placedShips,
      showShips = true,
      shots = emptyList(),
      sunkShips = emptyList(),
      isInteractive = !isSubmitting,
      boardTag = "setup_board",
      onCellClick = onCellClick,
    )

    // Vessel selector chips
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      for (ship in ShipType.entries) {
        val isPlaced = ship in placedMap
        val isSelected = ship == selectedShip
        FilterChip(
          selected = isSelected,
          onClick = { onSelectShip(ship) },
          modifier = Modifier.testTag("ship_chip_${ship.name.lowercase()}"),
          label = {
            Text(
              text = "${ship.displayName} (${ship.size})",
              style = MaterialTheme.typography.labelMedium,
            )
          },
          leadingIcon = if (isPlaced) {
            {
              Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = "Placed",
                modifier = Modifier.size(16.dp),
                tint = EmeraldConfirm,
              )
            }
          } else {
            null
          },
          colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = RadarCyan.copy(alpha = 0.2f),
            selectedLabelColor = RadarCyan,
            containerColor = SonarSlate,
            labelColor = CrispFoam,
          ),
        )
      }
    }

    if (!errorMessage.isNullOrBlank()) {
      Surface(
        color = TorpedoCoral.copy(alpha = 0.16f),
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, TorpedoCoral.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = errorMessage,
          color = Color(0xFFFECDD3),
          style = MaterialTheme.typography.bodySmall,
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        )
      }
    }

    // Placement action bar
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      OutlinedButton(
        onClick = onToggleOrientation,
        enabled = !isSubmitting,
        modifier = Modifier
          .weight(1f)
          .height(48.dp)
          .testTag("rotate_ship_button"),
        border = BorderStroke(1.dp, RadarCyan.copy(alpha = 0.6f)),
      ) {
        Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = "Rotate orientation", modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(4.dp))
        Text(if (orientation == Orientation.HORIZONTAL) "Horiz" else "Vert")
      }

      OutlinedButton(
        onClick = onRandomize,
        enabled = !isSubmitting,
        modifier = Modifier
          .weight(1f)
          .height(48.dp)
          .testTag("randomize_fleet_button"),
      ) {
        Icon(Icons.Filled.Casino, contentDescription = "Randomize fleet", modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(4.dp))
        Text("Auto")
      }

      OutlinedButton(
        onClick = onClear,
        enabled = !isSubmitting,
        modifier = Modifier
          .height(48.dp)
          .testTag("clear_fleet_button"),
      ) {
        Icon(Icons.Filled.Clear, contentDescription = "Clear board", modifier = Modifier.size(18.dp))
      }
    }

    Button(
      onClick = onDeploy,
      enabled = isComplete && !isSubmitting,
      modifier = Modifier
        .fillMaxWidth()
        .height(52.dp)
        .testTag("deploy_fleet_button"),
      colors = ButtonDefaults.buttonColors(
        containerColor = RadarCyan,
        contentColor = AbyssalNavy,
      ),
    ) {
      if (isSubmitting) {
        CircularProgressIndicator(
          modifier = Modifier.size(22.dp),
          color = AbyssalNavy,
          strokeWidth = 2.5.dp,
        )
      } else {
        Icon(Icons.Filled.RocketLaunch, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(deployButtonText, style = MaterialTheme.typography.titleMedium)
      }
    }
  }
}
