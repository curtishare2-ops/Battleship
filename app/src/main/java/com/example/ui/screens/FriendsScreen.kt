package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.FriendDirectoryEntry
import com.example.data.Friendship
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
import com.example.viewmodel.FriendSearchState
import com.example.viewmodel.UiState

@Composable
fun FriendsScreen(
  currentUserId: String,
  searchState: FriendSearchState,
  friendshipsState: UiState<List<Friendship>>,
  isBusy: Boolean,
  onQueryChange: (String) -> Unit,
  onSearch: () -> Unit,
  onSendFriendRequest: (FriendDirectoryEntry) -> Unit,
  onAcceptRequest: (String) -> Unit,
  onRemoveFriendship: (String) -> Unit,
  onChallengeFriend: (friendUid: String, friendName: String) -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 680.dp),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Search Card
      item {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.large,
          color = SonarSlate,
          border = BorderStroke(1.dp, GridLineBlue),
          tonalElevation = 3.dp,
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text(
              text = "Find Friends via Google Account",
              style = MaterialTheme.typography.titleLarge,
              color = CrispFoam,
            )
            Text(
              text = "Search by your friend's Google email address or their 6-character Friend Code.",
              style = MaterialTheme.typography.bodySmall,
              color = SteelMist,
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              OutlinedTextField(
                value = searchState.query,
                onValueChange = onQueryChange,
                placeholder = { Text("friend@gmail.com or CODE") },
                singleLine = true,
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = SteelMist) },
                colors = OutlinedTextFieldDefaults.colors(
                  focusedBorderColor = RadarCyan,
                  unfocusedBorderColor = GridLineBlue,
                  focusedTextColor = CrispFoam,
                  unfocusedTextColor = CrispFoam,
                ),
                modifier = Modifier
                  .weight(1f)
                  .testTag("friend_search_input"),
              )
              Button(
                onClick = onSearch,
                enabled = !searchState.isSearching && searchState.query.isNotBlank(),
                modifier = Modifier
                  .height(54.dp)
                  .testTag("friend_search_button"),
                colors = ButtonDefaults.buttonColors(
                  containerColor = RadarCyan,
                  contentColor = AbyssalNavy,
                ),
              ) {
                if (searchState.isSearching) {
                  CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = AbyssalNavy,
                    strokeWidth = 2.dp,
                  )
                } else {
                  Text("Find")
                }
              }
            }

            if (searchState.notFound) {
              Text(
                text = "No commander found for that email or code. Make sure they have signed in with Google in Battleship.",
                style = MaterialTheme.typography.bodySmall,
                color = SignalAmber,
              )
            }

            if (!searchState.message.isNullOrBlank()) {
              Text(
                text = searchState.message,
                style = MaterialTheme.typography.bodySmall,
                color = RadarCyan,
              )
            }

            searchState.result?.let { found ->
              val existingRelation = (friendshipsState as? UiState.Success)?.data
                ?.firstOrNull { found.ownerUid in it.memberUids }

              Surface(
                shape = RoundedCornerShape(12.dp),
                color = ElevatedBridge,
                border = BorderStroke(1.dp, RadarCyan.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.padding(12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = found.displayName,
                      style = MaterialTheme.typography.titleMedium,
                      color = CrispFoam,
                    )
                    Text(
                      text = "Code: ${found.friendCode}",
                      style = MaterialTheme.typography.labelMedium,
                      color = RadarCyan,
                    )
                  }
                  when {
                    existingRelation?.status == "accepted" -> {
                      Button(
                        onClick = { onChallengeFriend(found.ownerUid, found.displayName) },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(
                          containerColor = EmeraldConfirm,
                          contentColor = AbyssalNavy,
                        ),
                      ) {
                        Text("Challenge")
                      }
                    }
                    existingRelation?.status == "pending" -> {
                      Text(
                        text = "Pending",
                        style = MaterialTheme.typography.labelMedium,
                        color = SignalAmber,
                      )
                    }
                    else -> {
                      Button(
                        onClick = { onSendFriendRequest(found) },
                        enabled = !isBusy,
                        modifier = Modifier.testTag("send_friend_request_button"),
                        colors = ButtonDefaults.buttonColors(
                          containerColor = RadarCyan,
                          contentColor = AbyssalNavy,
                        ),
                      ) {
                        Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add")
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }

      when (friendshipsState) {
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
              text = friendshipsState.message,
              color = TorpedoCoral,
              style = MaterialTheme.typography.bodyMedium,
            )
          }
        }
        is UiState.Success -> {
          val all = friendshipsState.data
          val incoming = all.filter { it.status == "pending" && it.recipientUid == currentUserId }
          val outgoing = all.filter { it.status == "pending" && it.requesterUid == currentUserId }
          val accepted = all.filter { it.status == "accepted" }

          if (incoming.isNotEmpty()) {
            item {
              Text(
                text = "INCOMING REQUESTS (${incoming.size})",
                style = MaterialTheme.typography.labelMedium,
                color = SignalAmber,
              )
            }
            items(incoming, key = { it.id }) { req ->
              Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = SonarSlate,
                border = BorderStroke(1.dp, SignalAmber.copy(alpha = 0.5f)),
              ) {
                Row(
                  modifier = Modifier.padding(12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = req.requesterName,
                      style = MaterialTheme.typography.titleMedium,
                      color = CrispFoam,
                    )
                    Text(
                      text = "Code: ${req.requesterCode}",
                      style = MaterialTheme.typography.labelSmall,
                      color = SteelMist,
                    )
                  }
                  Row {
                    IconButton(
                      onClick = { onAcceptRequest(req.id) },
                      modifier = Modifier
                        .size(48.dp)
                        .testTag("accept_friend_${req.id}"),
                    ) {
                      Icon(Icons.Filled.Check, contentDescription = "Accept friend", tint = EmeraldConfirm)
                    }
                    IconButton(
                      onClick = { onRemoveFriendship(req.id) },
                      modifier = Modifier.size(48.dp),
                    ) {
                      Icon(Icons.Filled.Close, contentDescription = "Decline friend", tint = TorpedoCoral)
                    }
                  }
                }
              }
            }
          }

          if (outgoing.isNotEmpty()) {
            item {
              Text(
                text = "SENT REQUESTS (${outgoing.size})",
                style = MaterialTheme.typography.labelMedium,
                color = SteelMist,
              )
            }
            items(outgoing, key = { it.id }) { req ->
              Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = SonarSlate,
                border = BorderStroke(1.dp, GridLineBlue),
              ) {
                Row(
                  modifier = Modifier.padding(12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = req.recipientName,
                      style = MaterialTheme.typography.titleMedium,
                      color = CrispFoam,
                    )
                    Text(
                      text = "Awaiting response • ${req.recipientCode}",
                      style = MaterialTheme.typography.labelSmall,
                      color = SteelMist,
                    )
                  }
                  IconButton(
                    onClick = { onRemoveFriendship(req.id) },
                    modifier = Modifier.size(48.dp),
                  ) {
                    Icon(Icons.Filled.Close, contentDescription = "Cancel request", tint = SteelMist)
                  }
                }
              }
            }
          }

          item {
            Text(
              text = "FRIENDS ROSTER (${accepted.size})",
              style = MaterialTheme.typography.labelMedium,
              color = SteelMist,
            )
          }

          if (accepted.isEmpty()) {
            item {
              Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = SonarSlate.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, GridLineBlue.copy(alpha = 0.6f)),
              ) {
                Text(
                  text = "No friends added yet. Search by Google email or Friend Code above to connect and challenge!",
                  style = MaterialTheme.typography.bodyMedium,
                  color = SteelMist,
                  modifier = Modifier.padding(16.dp),
                )
              }
            }
          } else {
            items(accepted, key = { it.id }) { friendship ->
              val friendUid = friendship.otherUid(currentUserId)
              val friendName = friendship.otherName(currentUserId)
              val friendCode = friendship.otherCode(currentUserId)
              Surface(
                modifier = Modifier.fillMaxWidth(),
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
                    Text(
                      text = friendName,
                      style = MaterialTheme.typography.titleMedium,
                      fontWeight = FontWeight.SemiBold,
                      color = CrispFoam,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = "Code: $friendCode",
                      style = MaterialTheme.typography.labelSmall,
                      color = RadarCyan,
                    )
                  }

                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    Button(
                      onClick = { onChallengeFriend(friendUid, friendName) },
                      enabled = !isBusy,
                      modifier = Modifier
                        .height(48.dp)
                        .testTag("challenge_friend_$friendUid"),
                      colors = ButtonDefaults.buttonColors(
                        containerColor = RadarCyan,
                        contentColor = AbyssalNavy,
                      ),
                    ) {
                      Icon(Icons.Filled.SportsEsports, contentDescription = null, modifier = Modifier.size(18.dp))
                      Spacer(Modifier.width(6.dp))
                      Text("Challenge")
                    }
                    IconButton(
                      onClick = { onRemoveFriendship(friendship.id) },
                      modifier = Modifier.size(48.dp),
                    ) {
                      Icon(
                        imageVector = Icons.Filled.PersonRemove,
                        contentDescription = "Remove friend",
                        tint = SteelMist,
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
