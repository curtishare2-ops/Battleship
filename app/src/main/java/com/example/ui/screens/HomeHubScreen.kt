package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Match
import com.example.data.UserProfile
import com.example.game.BotDifficulty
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
import com.example.viewmodel.UiState

@Composable
fun HomeHubScreen(
  currentUserId: String,
  profileState: UiState<UserProfile>,
  matchesState: UiState<List<Match>>,
  selectedDifficulty: BotDifficulty,
  isBusy: Boolean,
  pendingFriendRequestsCount: Int,
  onSelectDifficulty: (BotDifficulty) -> Unit,
  onLaunchBotMatch: () -> Unit,
  onHostRoom: () -> Unit,
  onJoinRoomCode: (String) -> Unit,
  onOpenMatch: (String) -> Unit,
  onDeleteMatch: (String) -> Unit,
  onOpenFriendsTab: () -> Unit,
  onSignOut: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val clipboard = LocalClipboardManager.current
  var roomCodeInput by remember { mutableStateOf("") }
  var copiedToast by remember { mutableStateOf(false) }

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 680.dp),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // 1. Commander Banner & Stats
      item {
        when (profileState) {
          is UiState.Loading -> {
            Surface(
              modifier = Modifier
                .fillMaxWidth()
                .height(140.dp),
              shape = MaterialTheme.shapes.large,
              color = SonarSlate,
            ) {
              Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = RadarCyan)
              }
            }
          }
          is UiState.Error -> {
            Surface(
              modifier = Modifier.fillMaxWidth(),
              shape = MaterialTheme.shapes.large,
              color = TorpedoCoral.copy(alpha = 0.14f),
              border = BorderStroke(1.dp, TorpedoCoral.copy(alpha = 0.5f)),
            ) {
              Text(
                text = profileState.message,
                color = Color(0xFFFECDD3),
                modifier = Modifier.padding(16.dp),
              )
            }
          }
          is UiState.Success -> {
            val profile = profileState.data
            Surface(
              modifier = Modifier.fillMaxWidth(),
              shape = MaterialTheme.shapes.large,
              color = SonarSlate,
              border = BorderStroke(1.dp, GridLineBlue),
              tonalElevation = 4.dp,
            ) {
              Column {
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp),
                ) {
                  Image(
                    painter = painterResource(id = R.drawable.img_naval_hero),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                  )
                  Box(
                    modifier = Modifier
                      .fillMaxSize()
                      .background(
                        Brush.verticalGradient(
                          colors = listOf(
                            AbyssalNavy.copy(alpha = 0.35f),
                            SonarSlate,
                          )
                        )
                      ),
                  )
                  Row(
                    modifier = Modifier
                      .fillMaxSize()
                      .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(12.dp),
                      modifier = Modifier.weight(1f),
                    ) {
                      Box(
                        modifier = Modifier
                          .size(48.dp)
                          .clip(CircleShape)
                          .background(RadarCyan.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center,
                      ) {
                        Text(
                          text = profile.displayName.take(1).uppercase(),
                          style = MaterialTheme.typography.headlineSmall,
                          color = RadarCyan,
                        )
                      }
                      Column {
                        Text(
                          text = profile.displayName,
                          style = MaterialTheme.typography.titleLarge,
                          color = CrispFoam,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                          text = profile.email,
                          style = MaterialTheme.typography.bodySmall,
                          color = SteelMist,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                      }
                    }

                    IconButton(
                      onClick = onSignOut,
                      modifier = Modifier
                        .size(48.dp)
                        .testTag("sign_out_button"),
                    ) {
                      Icon(
                        imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                        contentDescription = "Sign out",
                        tint = SteelMist,
                      )
                    }
                  }
                }

                Column(
                  modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                  verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  // Copyable Friend Code Pill
                  Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ElevatedBridge,
                    border = BorderStroke(1.dp, RadarCyan.copy(alpha = 0.35f)),
                    modifier = Modifier
                      .fillMaxWidth()
                      .clickable {
                        clipboard.setText(AnnotatedString(profile.friendCode))
                        copiedToast = true
                      }
                      .testTag("copy_friend_code_button"),
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Column {
                        Text(
                          text = "YOUR FRIEND CODE",
                          style = MaterialTheme.typography.labelSmall,
                          color = SteelMist,
                        )
                        Text(
                          text = profile.friendCode,
                          style = MaterialTheme.typography.titleLarge,
                          fontFamily = MaterialTheme.typography.labelMedium.fontFamily,
                          color = RadarCyan,
                        )
                      }
                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                      ) {
                        Text(
                          text = if (copiedToast) "Copied!" else "Copy",
                          style = MaterialTheme.typography.labelMedium,
                          color = if (copiedToast) EmeraldConfirm else RadarCyan,
                        )
                        Icon(
                          imageVector = Icons.Filled.ContentCopy,
                          contentDescription = "Copy friend code",
                          tint = if (copiedToast) EmeraldConfirm else RadarCyan,
                          modifier = Modifier.size(18.dp),
                        )
                      }
                    }
                  }

                  // Career Stats Strip
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    StatBadge(
                      label = "WINS",
                      value = profile.wins.toString(),
                      accent = EmeraldConfirm,
                      modifier = Modifier.weight(1f),
                    )
                    StatBadge(
                      label = "LOSSES",
                      value = profile.losses.toString(),
                      accent = TorpedoCoral,
                      modifier = Modifier.weight(1f),
                    )
                    val winRate = if (profile.gamesPlayed == 0L) 0 else ((profile.wins * 100L) / profile.gamesPlayed).toInt()
                    StatBadge(
                      label = "WIN RATE",
                      value = "$winRate%",
                      accent = RadarCyan,
                      modifier = Modifier.weight(1f),
                    )
                  }
                }
              }
            }
          }
        }
      }

      // 2. Single Player vs AI Bot Card
      item {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.large,
          color = SonarSlate,
          border = BorderStroke(1.dp, GridLineBlue),
          tonalElevation = 2.dp,
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.SmartToy,
                contentDescription = null,
                tint = RadarCyan,
                modifier = Modifier.size(24.dp),
              )
              Column {
                Text(
                  text = "Single Player vs Tactical Bot",
                  style = MaterialTheme.typography.titleLarge,
                  color = CrispFoam,
                )
                Text(
                  text = selectedDifficulty.subtitle,
                  style = MaterialTheme.typography.bodySmall,
                  color = SteelMist,
                )
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              for (diff in BotDifficulty.entries) {
                FilterChip(
                  selected = selectedDifficulty == diff,
                  onClick = { onSelectDifficulty(diff) },
                  modifier = Modifier
                    .weight(1f)
                    .testTag("difficulty_${diff.name.lowercase()}"),
                  label = {
                    Text(
                      text = diff.label,
                      style = MaterialTheme.typography.labelMedium,
                      maxLines = 1,
                    )
                  },
                  colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = RadarCyan.copy(alpha = 0.2f),
                    selectedLabelColor = RadarCyan,
                    containerColor = ElevatedBridge,
                    labelColor = CrispFoam,
                  ),
                )
              }
            }

            Button(
              onClick = onLaunchBotMatch,
              modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("launch_bot_match_button"),
              colors = ButtonDefaults.buttonColors(
                containerColor = RadarCyan,
                contentColor = AbyssalNavy,
              ),
            ) {
              Icon(Icons.Filled.PlayArrow, contentDescription = null)
              Spacer(Modifier.width(6.dp))
              Text("Deploy vs ${selectedDifficulty.label} Bot", style = MaterialTheme.typography.titleMedium)
            }
          }
        }
      }

      // 3. Multiplayer Lobby: Friends + Room Code
      item {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.large,
          color = SonarSlate,
          border = BorderStroke(1.dp, GridLineBlue),
          tonalElevation = 2.dp,
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(Icons.Filled.Group, contentDescription = null, tint = SignalAmber)
                Column {
                  Text(
                    text = "Multiplayer with Friends",
                    style = MaterialTheme.typography.titleLarge,
                    color = CrispFoam,
                  )
                  Text(
                    text = "Challenge a friend or connect via Room Code",
                    style = MaterialTheme.typography.bodySmall,
                    color = SteelMist,
                  )
                }
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Button(
                onClick = onHostRoom,
                enabled = !isBusy,
                modifier = Modifier
                  .weight(1f)
                  .height(48.dp)
                  .testTag("host_room_button"),
                colors = ButtonDefaults.buttonColors(
                  containerColor = SignalAmber,
                  contentColor = AbyssalNavy,
                ),
              ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Host Room", maxLines = 1)
              }

              OutlinedButton(
                onClick = onOpenFriendsTab,
                modifier = Modifier
                  .weight(1f)
                  .height(48.dp)
                  .testTag("open_friends_shortcut"),
                border = BorderStroke(1.dp, RadarCyan.copy(alpha = 0.6f)),
              ) {
                Icon(Icons.Filled.Group, contentDescription = null, modifier = Modifier.size(18.dp), tint = RadarCyan)
                Spacer(Modifier.width(4.dp))
                val label = if (pendingFriendRequestsCount > 0) "Friends ($pendingFriendRequestsCount)" else "Find Friends"
                Text(label, color = CrispFoam, maxLines = 1)
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              OutlinedTextField(
                value = roomCodeInput,
                onValueChange = { roomCodeInput = it.uppercase().take(8) },
                placeholder = { Text("Enter 6-char Room Code") },
                singleLine = true,
                leadingIcon = { Icon(Icons.Filled.Key, contentDescription = null, tint = SteelMist) },
                colors = OutlinedTextFieldDefaults.colors(
                  focusedBorderColor = RadarCyan,
                  unfocusedBorderColor = GridLineBlue,
                  focusedTextColor = CrispFoam,
                  unfocusedTextColor = CrispFoam,
                ),
                modifier = Modifier
                  .weight(1f)
                  .testTag("room_code_input"),
              )
              Button(
                onClick = {
                  if (roomCodeInput.isNotBlank()) {
                    onJoinRoomCode(roomCodeInput)
                  }
                },
                enabled = roomCodeInput.trim().length >= 4 && !isBusy,
                modifier = Modifier
                  .height(54.dp)
                  .testTag("join_room_button"),
              ) {
                Text("Join")
              }
            }
          }
        }
      }

      // 4. Active Matches & Challenges List
      item {
        Text(
          text = "ACTIVE & RECENT MATCHES",
          style = MaterialTheme.typography.labelMedium,
          color = SteelMist,
          modifier = Modifier.padding(top = 4.dp),
        )
      }

      when (matchesState) {
        is UiState.Loading -> {
          item {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
              contentAlignment = Alignment.Center,
            ) {
              CircularProgressIndicator(color = RadarCyan)
            }
          }
        }
        is UiState.Error -> {
          item {
            Text(
              text = matchesState.message,
              color = TorpedoCoral,
              style = MaterialTheme.typography.bodyMedium,
            )
          }
        }
        is UiState.Success -> {
          val matches = matchesState.data
          if (matches.isEmpty()) {
            item {
              Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = SonarSlate.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, GridLineBlue.copy(alpha = 0.6f)),
              ) {
                Text(
                  text = "No multiplayer matches yet. Find a friend on the Friends tab or host a Room Code to battle!",
                  style = MaterialTheme.typography.bodyMedium,
                  color = SteelMist,
                  modifier = Modifier.padding(16.dp),
                )
              }
            }
          } else {
            items(matches, key = { it.id }) { match ->
              MatchSummaryCard(
                match = match,
                currentUserId = currentUserId,
                onClick = { onOpenMatch(match.id) },
                onDelete = { onDeleteMatch(match.id) },
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun StatBadge(
  label: String,
  value: String,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(12.dp),
    color = ElevatedBridge,
  ) {
    Column(
      modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = value,
        style = MaterialTheme.typography.headlineSmall,
        color = accent,
        fontWeight = FontWeight.Bold,
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = SteelMist,
      )
    }
  }
}

@Composable
private fun MatchSummaryCard(
  match: Match,
  currentUserId: String,
  onClick: () -> Unit,
  onDelete: () -> Unit,
) {
  val iAmHost = match.hostUid == currentUserId
  val opponentName = if (iAmHost) {
    match.guestName.ifBlank { "Awaiting opponent" }
  } else {
    match.hostName.ifBlank { "Host" }
  }

  val statusBadge = when (match.status) {
    "waiting" -> "ROOM ${match.roomCode}" to SignalAmber
    "placing" -> "FLEET SETUP" to RadarCyan
    "playing" -> if (match.currentTurnUid == currentUserId) "YOUR TURN" else "THEIR TURN"
    "finished" -> if (match.winnerUid == currentUserId) "VICTORY" else "DEFEAT"
    "abandoned" -> "ENDED" to SteelMist
    else -> match.status.uppercase() to SteelMist
  }
  val (badgeText, badgeColor) = if (statusBadge is Pair<*, *>) {
    statusBadge.first as String to (statusBadge.second as? Color ?: RadarCyan)
  } else {
    // Kotlin smart fallback when branch returns String
    val text = statusBadge.toString()
    text to if (text == "YOUR TURN") EmeraldConfirm else SignalAmber
  }

  Surface(
    modifier = Modifier
      .fillMaxWidth()
      .clickable(onClick = onClick)
      .testTag("match_card_${match.id}"),
    shape = MaterialTheme.shapes.medium,
    color = SonarSlate,
    border = BorderStroke(1.dp, GridLineBlue),
  ) {
    Row(
      modifier = Modifier.padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = "vs $opponentName",
            style = MaterialTheme.typography.titleMedium,
            color = CrispFoam,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Surface(
            shape = RoundedCornerShape(6.dp),
            color = badgeColor.copy(alpha = 0.16f),
          ) {
            Text(
              text = badgeText,
              style = MaterialTheme.typography.labelSmall,
              color = badgeColor,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
          }
        }
        Spacer(Modifier.height(4.dp))
        Text(
          text = match.lastActionText.ifBlank { "Tap to enter battle" },
          style = MaterialTheme.typography.bodySmall,
          color = SteelMist,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      if (match.status in listOf("waiting", "finished", "abandoned")) {
        IconButton(
          onClick = onDelete,
          modifier = Modifier.size(48.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.Delete,
            contentDescription = "Remove match",
            tint = SteelMist,
          )
        }
      }
    }
  }
}
