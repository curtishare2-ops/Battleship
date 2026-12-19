package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.game.PlacedShip
import com.example.game.ShipType
import com.example.ui.theme.AbyssalNavy
import com.example.ui.theme.CrispFoam
import com.example.ui.theme.ElevatedBridge
import com.example.ui.theme.EmeraldConfirm
import com.example.ui.theme.GridLineBlue
import com.example.ui.theme.RadarCyan
import com.example.ui.theme.SonarSlate
import com.example.ui.theme.SteelMist
import com.example.ui.theme.TorpedoCoral

@Composable
fun TacticalCameraStrip(
  activeMode: String,
  showEnemyCamera: Boolean,
  onSelectMode: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(14.dp),
    color = SonarSlate.copy(alpha = 0.88f),
    border = BorderStroke(1.dp, GridLineBlue.copy(alpha = 0.7f)),
  ) {
    Row(
      modifier = Modifier
        .padding(horizontal = 6.dp, vertical = 2.dp)
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      CameraChipButton(
        label = if (showEnemyCamera) "Fleet" else "Setup",
        isActive = activeMode == "setup" || activeMode == "player",
        testTag = "cam_player_button",
        onClick = { onSelectMode(if (showEnemyCamera) "player" else "setup") },
      )
      if (showEnemyCamera) {
        CameraChipButton(
          label = "Enemy",
          isActive = activeMode == "enemy",
          testTag = "cam_enemy_button",
          onClick = { onSelectMode("enemy") },
        )
      }
      CameraChipButton(
        label = "Overview",
        isActive = activeMode == "overview",
        testTag = "cam_overview_button",
        onClick = { onSelectMode("overview") },
      )
    }
  }
}

@Composable
private fun CameraChipButton(
  label: String,
  isActive: Boolean,
  testTag: String,
  onClick: () -> Unit,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(10.dp),
    color = if (isActive) RadarCyan.copy(alpha = 0.22f) else Color.Transparent,
    border = if (isActive) BorderStroke(1.dp, RadarCyan.copy(alpha = 0.65f)) else null,
    modifier = Modifier
      .height(48.dp)
      .testTag(testTag),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Icon(
        imageVector = when (label) {
          "Enemy" -> Icons.Filled.GpsFixed
          "Overview" -> Icons.Filled.Visibility
          else -> Icons.Filled.Shield
        },
        contentDescription = null,
        tint = if (isActive) RadarCyan else SteelMist,
        modifier = Modifier.size(15.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
        color = if (isActive) CrispFoam else SteelMist,
        maxLines = 1,
        softWrap = false,
      )
    }
  }
}

@Composable
fun TacticalBattleStatusPill(
  statusText: String,
  subtitleText: String,
  accentColor: Color,
  sunkEnemyTypes: Set<ShipType>,
  isVictory: Boolean = false,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier
      .fillMaxWidth()
      .widthIn(max = 760.dp),
    shape = RoundedCornerShape(16.dp),
    color = SonarSlate.copy(alpha = 0.90f),
    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.65f)),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(
          imageVector = if (isVictory) Icons.Filled.EmojiEvents else Icons.Filled.GpsFixed,
          contentDescription = null,
          tint = accentColor,
          modifier = Modifier.size(20.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = statusText,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = CrispFoam,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          if (subtitleText.isNotBlank()) {
            Text(
              text = subtitleText,
              style = MaterialTheme.typography.labelSmall,
              color = SteelMist,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "ENEMY:",
          style = MaterialTheme.typography.labelSmall,
          color = SteelMist,
        )
        ShipType.entries.forEach { type ->
          val isSunk = type in sunkEnemyTypes
          Surface(
            shape = RoundedCornerShape(6.dp),
            color = if (isSunk) TorpedoCoral.copy(alpha = 0.22f) else ElevatedBridge.copy(alpha = 0.9f),
            border = BorderStroke(
              1.dp,
              if (isSunk) TorpedoCoral.copy(alpha = 0.7f) else GridLineBlue,
            ),
          ) {
            Text(
              text = if (isSunk) "${type.shortCode} ✕" else "${type.shortCode} ${type.size}",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = if (isSunk) TorpedoCoral else CrispFoam,
              maxLines = 1,
              softWrap = false,
              modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
fun TacticalFleetSetupDock(
  placedShips: List<PlacedShip>,
  selectedShip: ShipType,
  errorMessage: String?,
  deployButtonText: String,
  isSubmitting: Boolean = false,
  onSelectShip: (ShipType) -> Unit,
  onRotate: () -> Unit,
  onAutoPlace: () -> Unit,
  onClear: () -> Unit,
  onDeploy: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val placedTypes = placedShips.map { it.type }.toSet()
  val isComplete = placedShips.size == ShipType.entries.size

  Column(
    modifier = modifier
      .fillMaxWidth()
      .widthIn(max = 760.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    AnimatedVisibility(visible = !errorMessage.isNullOrBlank(), enter = fadeIn(), exit = fadeOut()) {
      Surface(
        shape = RoundedCornerShape(10.dp),
        color = TorpedoCoral.copy(alpha = 0.92f),
      ) {
        Text(
          text = errorMessage.orEmpty(),
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.SemiBold,
          color = Color.White,
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
      }
    }

    Surface(
      shape = RoundedCornerShape(20.dp),
      color = SonarSlate.copy(alpha = 0.92f),
      border = BorderStroke(1.dp, GridLineBlue.copy(alpha = 0.85f)),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "FLEET ${placedShips.size}/${ShipType.entries.size} • Drag to move, tap to rotate",
            style = MaterialTheme.typography.labelSmall,
            color = SteelMist,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
        }

        // Ship selector dock row
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          ShipType.entries.forEach { shipType ->
            val isPlaced = shipType in placedTypes
            val isSelected = shipType == selectedShip
            val bg = when {
              isSelected -> RadarCyan.copy(alpha = 0.24f)
              isPlaced -> EmeraldConfirm.copy(alpha = 0.14f)
              else -> ElevatedBridge
            }
            val border = when {
              isSelected -> RadarCyan
              isPlaced -> EmeraldConfirm.copy(alpha = 0.65f)
              else -> GridLineBlue
            }
            Surface(
              onClick = { onSelectShip(shipType) },
              shape = RoundedCornerShape(12.dp),
              color = bg,
              border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, border),
              modifier = Modifier
                .height(48.dp)
                .testTag("dock_ship_${shipType.name.lowercase()}"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                if (isPlaced) {
                  Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = "Placed",
                    tint = EmeraldConfirm,
                    modifier = Modifier.size(14.dp),
                  )
                }
                Text(
                  text = shipType.shortCode,
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.Bold,
                  color = if (isSelected) RadarCyan else CrispFoam,
                  maxLines = 1,
                  softWrap = false,
                )
                Text(
                  text = "×${shipType.size}",
                  style = MaterialTheme.typography.labelSmall,
                  color = SteelMist,
                  maxLines = 1,
                  softWrap = false,
                )
              }
            }
          }
        }

        // Action buttons row: Rotate, Auto-Place, Clear
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          OutlinedButton(
            onClick = onRotate,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
            border = BorderStroke(1.dp, RadarCyan.copy(alpha = 0.55f)),
            modifier = Modifier
              .weight(1f)
              .height(48.dp)
              .testTag("setup_rotate_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.RotateRight,
              contentDescription = "Rotate ship",
              tint = RadarCyan,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
              text = "Rotate",
              color = CrispFoam,
              maxLines = 1,
              softWrap = false,
              overflow = TextOverflow.Ellipsis,
            )
          }
          OutlinedButton(
            onClick = onAutoPlace,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
            border = BorderStroke(1.dp, GridLineBlue),
            modifier = Modifier
              .weight(1.1f)
              .height(48.dp)
              .testTag("setup_auto_place_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.AutoFixHigh,
              contentDescription = "Auto-place fleet",
              tint = EmeraldConfirm,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
              text = "Auto-Place",
              color = CrispFoam,
              maxLines = 1,
              softWrap = false,
              overflow = TextOverflow.Ellipsis,
            )
          }
          OutlinedButton(
            onClick = onClear,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
            border = BorderStroke(1.dp, TorpedoCoral.copy(alpha = 0.5f)),
            modifier = Modifier
              .weight(0.9f)
              .height(48.dp)
              .testTag("setup_clear_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.DeleteSweep,
              contentDescription = "Clear fleet",
              tint = TorpedoCoral,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
              text = "Clear",
              color = CrispFoam,
              maxLines = 1,
              softWrap = false,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        // Primary deploy button
        Button(
          onClick = onDeploy,
          enabled = isComplete && !isSubmitting,
          modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("deploy_fleet_button"),
          shape = RoundedCornerShape(12.dp),
          colors = ButtonDefaults.buttonColors(
            containerColor = RadarCyan,
            contentColor = AbyssalNavy,
            disabledContainerColor = ElevatedBridge,
            disabledContentColor = SteelMist,
          ),
        ) {
          if (isSubmitting) {
            CircularProgressIndicator(
              color = AbyssalNavy,
              modifier = Modifier.size(20.dp),
              strokeWidth = 2.dp,
            )
            Spacer(Modifier.width(8.dp))
          }
          Text(
            text = deployButtonText,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
          )
        }
      }
    }
  }
}

@Composable
fun MatchResultOverlayCard(
  title: String,
  subtitle: String,
  won: Boolean,
  primaryButtonText: String,
  secondaryButtonText: String,
  primaryTag: String,
  onPrimary: () -> Unit,
  onSecondary: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val accent = if (won) EmeraldConfirm else TorpedoCoral
  Surface(
    modifier = modifier
      .fillMaxWidth()
      .widthIn(max = 520.dp),
    shape = RoundedCornerShape(20.dp),
    color = SonarSlate.copy(alpha = 0.94f),
    border = BorderStroke(1.5.dp, accent.copy(alpha = 0.85f)),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(
          imageVector = if (won) Icons.Filled.EmojiEvents else Icons.Filled.Shield,
          contentDescription = null,
          tint = accent,
          modifier = Modifier.size(28.dp),
        )
        Column {
          Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = CrispFoam,
          )
          Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = SteelMist,
          )
        }
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Button(
          onClick = onPrimary,
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .testTag(primaryTag),
          colors = ButtonDefaults.buttonColors(
            containerColor = RadarCyan,
            contentColor = AbyssalNavy,
          ),
        ) {
          Text(
            text = primaryButtonText,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
          )
        }
        OutlinedButton(
          onClick = onSecondary,
          modifier = Modifier
            .weight(1f)
            .height(48.dp),
        ) {
          Text(
            text = secondaryButtonText,
            color = CrispFoam,
            maxLines = 1,
          )
        }
      }
    }
  }
}
