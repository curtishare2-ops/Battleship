package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BattleshipRepository
import com.example.data.FriendDirectoryEntry
import com.example.data.Friendship
import com.example.data.IdentityHashing
import com.example.data.Match
import com.example.data.UserProfile
import com.example.game.Coordinate
import com.example.game.FleetRules
import com.example.game.Orientation
import com.example.game.PlacedShip
import com.example.game.ShipType
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>
  data class Success<T>(val data: T) : UiState<T>
  data class Error(val message: String) : UiState<Nothing>
}

data class FriendSearchState(
  val query: String = "",
  val isSearching: Boolean = false,
  val result: FriendDirectoryEntry? = null,
  val notFound: Boolean = false,
  val message: String? = null,
)

data class MultiplayerFleetPlacementState(
  val ships: List<PlacedShip> = FleetRules.randomizeFleet(),
  val selectedShip: ShipType = ShipType.CARRIER,
  val orientation: Orientation = Orientation.HORIZONTAL,
  val error: String? = null,
  val isSubmitting: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
class MultiplayerViewModel(
  private val repository: BattleshipRepository,
  private val currentUserId: String,
) : ViewModel() {

  val profileState: StateFlow<UiState<UserProfile>> = repository.observeUserProfile(currentUserId)
    .map<UserProfile?, UiState<UserProfile>> { profile ->
      if (profile != null) {
        UiState.Success(profile)
      } else {
        UiState.Success(
          UserProfile(
            id = currentUserId,
            userId = currentUserId,
            displayName = Firebase.auth.currentUser?.displayName ?: "Commander",
            email = Firebase.auth.currentUser?.email ?: "",
            friendCode = IdentityHashing.friendCodeForUid(currentUserId),
          )
        )
      }
    }
    .catch { error -> emit(handleStreamError(error, "profile")) }
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
      initialValue = UiState.Loading,
    )

  val friendshipsState: StateFlow<UiState<List<Friendship>>> = repository.observeFriendships(currentUserId)
    .map<List<Friendship>, UiState<List<Friendship>>> { UiState.Success(it) }
    .catch { error -> emit(handleStreamError(error, "friendships")) }
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
      initialValue = UiState.Loading,
    )

  val matchesState: StateFlow<UiState<List<Match>>> = repository.observeMatches(currentUserId)
    .map<List<Match>, UiState<List<Match>>> { UiState.Success(it) }
    .catch { error -> emit(handleStreamError(error, "matches")) }
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
      initialValue = UiState.Loading,
    )

  private val _activeMatchId = MutableStateFlow<String?>(null)
  val activeMatchId: StateFlow<String?> = _activeMatchId.asStateFlow()

  val activeMatchState: StateFlow<UiState<Match?>> = _activeMatchId
    .flatMapLatest { matchId ->
      if (matchId.isNullOrBlank()) {
        flowOf<UiState<Match?>>(UiState.Success(null))
      } else {
        repository.observeMatch(matchId)
          .map<Match?, UiState<Match?>> { UiState.Success(it) }
          .catch { error -> emit(handleStreamError(error, "activeMatch")) }
      }
    }
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
      initialValue = UiState.Loading,
    )

  private val _friendSearch = MutableStateFlow(FriendSearchState())
  val friendSearch: StateFlow<FriendSearchState> = _friendSearch.asStateFlow()

  private val _fleetPlacement = MutableStateFlow(MultiplayerFleetPlacementState())
  val fleetPlacement: StateFlow<MultiplayerFleetPlacementState> = _fleetPlacement.asStateFlow()

  private val _myLoadedFleet = MutableStateFlow<Map<String, List<PlacedShip>>>(emptyMap())
  val myLoadedFleet: StateFlow<Map<String, List<PlacedShip>>> = _myLoadedFleet.asStateFlow()

  private val _revealedOpponentFleet = MutableStateFlow<Map<String, List<PlacedShip>>>(emptyMap())
  val revealedOpponentFleet: StateFlow<Map<String, List<PlacedShip>>> = _revealedOpponentFleet.asStateFlow()

  private val _actionStatus = MutableStateFlow<String?>(null)
  val actionStatus: StateFlow<String?> = _actionStatus.asStateFlow()

  private val _isBusy = MutableStateFlow(false)
  val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

  private val resolvingShots = mutableSetOf<String>()
  private val recordedMatchStats = mutableSetOf<String>()

  init {
    syncAuthenticatedUser()
    observeActiveMatchSideEffects()
  }

  private fun syncAuthenticatedUser() {
    val user = Firebase.auth.currentUser ?: return
    viewModelScope.launch {
      repository.ensureUserProfileAndDirectory(user)
    }
  }

  private fun observeActiveMatchSideEffects() {
    viewModelScope.launch {
      activeMatchState.collect { state ->
        val match = (state as? UiState.Success)?.data ?: return@collect
        if (match.id.isBlank()) return@collect

        // Ensure local user's fleet is loaded if they already deployed
        val iAmHost = match.hostUid == currentUserId
        val myReady = if (iAmHost) match.hostReady else match.guestReady
        if (myReady && match.id !in _myLoadedFleet.value) {
          val fleetRes = repository.getMyFleet(match.id)
          val ships = fleetRes.getOrNull()
          if (ships != null) {
            _myLoadedFleet.update { it + (match.id to ships) }
          }
        }

        // Auto-resolve pending incoming shot when opponent fires at us
        if (match.status == "playing" &&
          match.pendingShot.isNotBlank() &&
          match.pendingShotBy.isNotBlank() &&
          match.pendingShotBy != currentUserId
        ) {
          val shotToken = "${match.id}:${match.shotsOnHost.size}:${match.shotsOnGuest.size}:${match.pendingShot}"
          if (shotToken !in resolvingShots) {
            resolvingShots.add(shotToken)
            var myShips = _myLoadedFleet.value[match.id]
            if (myShips == null) {
              myShips = repository.getMyFleet(match.id).getOrNull()
              if (myShips != null) {
                _myLoadedFleet.update { it + (match.id to myShips) }
              }
            }
            if (myShips != null) {
              val myName = currentProfile().displayName
              repository.resolvePendingShot(match.id, myShips, myName)
            }
          }
        }

        // Reveal opponent fleet & record outcome once finished
        if (match.status == "finished") {
          val opponentUid = if (iAmHost) match.guestUid else match.hostUid
          if (opponentUid.isNotBlank() && match.id !in _revealedOpponentFleet.value) {
            val revealed = repository.getRevealedOpponentFleet(match.id, opponentUid).getOrNull()
            if (!revealed.isNullOrEmpty()) {
              _revealedOpponentFleet.update { it + (match.id to revealed) }
            }
          }
          if (match.id !in recordedMatchStats && match.winnerUid.isNotBlank()) {
            recordedMatchStats.add(match.id)
            repository.recordMatchOutcome(won = match.winnerUid == currentUserId)
          }
        }
      }
    }
  }

  fun clearActionStatus() {
    _actionStatus.value = null
  }

  fun updateFriendQuery(query: String) {
    _friendSearch.update { it.copy(query = query, notFound = false, message = null) }
  }

  fun searchFriend() {
    val query = _friendSearch.value.query.trim()
    if (query.isEmpty()) {
      _friendSearch.update { it.copy(message = "Enter a friend's Google email or 6-character Friend Code.") }
      return
    }
    viewModelScope.launch {
      _friendSearch.update { it.copy(isSearching = true, result = null, notFound = false, message = null) }
      val res = repository.findFriendByEmailOrCode(query)
      res.onSuccess { entry ->
        if (entry == null) {
          _friendSearch.update { it.copy(isSearching = false, result = null, notFound = true) }
        } else if (entry.ownerUid == currentUserId) {
          _friendSearch.update {
            it.copy(isSearching = false, result = null, message = "That's your own Battle ID.")
          }
        } else {
          _friendSearch.update { it.copy(isSearching = false, result = entry, notFound = false) }
        }
      }.onFailure { err ->
        _friendSearch.update {
          it.copy(isSearching = false, message = err.localizedMessage ?: "Search failed")
        }
      }
    }
  }

  fun sendFriendRequest(target: FriendDirectoryEntry) {
    viewModelScope.launch {
      _isBusy.value = true
      val res = repository.sendFriendRequest(currentProfile(), target)
      _isBusy.value = false
      res.onSuccess {
        _friendSearch.update {
          it.copy(result = null, query = "", message = "Friend request sent to ${target.displayName}!")
        }
        _actionStatus.value = "Friend request sent to ${target.displayName}."
      }.onFailure { err ->
        _actionStatus.value = err.localizedMessage ?: "Could not send friend request."
      }
    }
  }

  fun acceptFriendRequest(friendshipId: String) {
    viewModelScope.launch {
      val res = repository.acceptFriendRequest(friendshipId)
      res.onFailure { err ->
        _actionStatus.value = err.localizedMessage ?: "Failed to accept request."
      }
    }
  }

  fun removeFriendship(friendshipId: String) {
    viewModelScope.launch {
      val res = repository.removeFriendship(friendshipId)
      res.onFailure { err ->
        _actionStatus.value = err.localizedMessage ?: "Failed to remove friend."
      }
    }
  }

  fun createOpenMatch(onCreated: (String) -> Unit) {
    viewModelScope.launch {
      _isBusy.value = true
      val res = repository.createOpenMatch(currentProfile())
      _isBusy.value = false
      res.onSuccess { matchId ->
        openMatch(matchId)
        onCreated(matchId)
      }.onFailure { err ->
        _actionStatus.value = err.localizedMessage ?: "Failed to create room."
      }
    }
  }

  fun challengeFriend(friendUid: String, friendName: String, onCreated: (String) -> Unit) {
    viewModelScope.launch {
      _isBusy.value = true
      val res = repository.challengeFriend(currentProfile(), friendUid, friendName)
      _isBusy.value = false
      res.onSuccess { matchId ->
        openMatch(matchId)
        onCreated(matchId)
      }.onFailure { err ->
        _actionStatus.value = err.localizedMessage ?: "Failed to challenge friend."
      }
    }
  }

  fun joinMatchByCode(code: String, onJoined: (String) -> Unit) {
    viewModelScope.launch {
      _isBusy.value = true
      val res = repository.joinMatchByRoomCode(code, currentProfile())
      _isBusy.value = false
      res.onSuccess { matchId ->
        openMatch(matchId)
        onJoined(matchId)
      }.onFailure { err ->
        _actionStatus.value = err.localizedMessage ?: "Could not join room."
      }
    }
  }

  fun openMatch(matchId: String) {
    _activeMatchId.value = matchId
    _fleetPlacement.value = MultiplayerFleetPlacementState(ships = FleetRules.randomizeFleet())
  }

  fun closeActiveMatch() {
    _activeMatchId.value = null
  }

  // Fleet placement helpers for multiplayer
  fun selectPlacementShip(type: ShipType) {
    _fleetPlacement.update { it.copy(selectedShip = type, error = null) }
  }

  fun togglePlacementOrientation() {
    _fleetPlacement.update {
      val next = if (it.orientation == Orientation.HORIZONTAL) Orientation.VERTICAL else Orientation.HORIZONTAL
      it.copy(orientation = next, error = null)
    }
  }

  fun setPlacementOrientation(orientation: Orientation) {
    _fleetPlacement.update { it.copy(orientation = orientation, error = null) }
  }

  fun setPlacementError(message: String?) {
    _fleetPlacement.update { it.copy(error = message) }
  }

  fun replacePlacementShips(ships: List<PlacedShip>) {
    _fleetPlacement.update { state ->
      if (ships.size > ShipType.entries.size) return@update state
      if (ships.map { it.type }.toSet().size != ships.size) return@update state
      val checked = mutableListOf<PlacedShip>()
      for (ship in ships) {
        if (!FleetRules.canPlaceShip(checked, ship)) return@update state
        checked.add(ship)
      }
      val nextUnplaced = ShipType.entries.firstOrNull { t -> ships.none { it.type == t } }
        ?: state.selectedShip
      state.copy(ships = ships, selectedShip = nextUnplaced, error = null)
    }
  }

  fun placeShipAt(coord: Coordinate) {
    _fleetPlacement.update { state ->
      val candidate = PlacedShip(state.selectedShip, coord.row, coord.col, state.orientation)
      val updated = FleetRules.placeOrMoveShip(state.ships, candidate)
      if (updated == null) {
        state.copy(error = "${state.selectedShip.displayName} doesn't fit at ${coord.label()}.")
      } else {
        val nextUnplaced = ShipType.entries.firstOrNull { t -> updated.none { it.type == t } }
          ?: state.selectedShip
        state.copy(ships = updated, selectedShip = nextUnplaced, error = null)
      }
    }
  }

  fun randomizePlacementFleet() {
    _fleetPlacement.update { it.copy(ships = FleetRules.randomizeFleet(), error = null) }
  }

  fun clearPlacementFleet() {
    _fleetPlacement.update { it.copy(ships = emptyList(), selectedShip = ShipType.CARRIER, error = null) }
  }

  fun deployMultiplayerFleet(matchId: String) {
    val placement = _fleetPlacement.value
    if (placement.ships.size != ShipType.entries.size) {
      _fleetPlacement.update { it.copy(error = "Place all 5 vessels first.") }
      return
    }
    viewModelScope.launch {
      _fleetPlacement.update { it.copy(isSubmitting = true, error = null) }
      val res = repository.commitFleetAndReady(matchId, placement.ships, currentProfile().displayName)
      res.onSuccess {
        _myLoadedFleet.update { it + (matchId to placement.ships) }
        _fleetPlacement.update { it.copy(isSubmitting = false) }
      }.onFailure { err ->
        _fleetPlacement.update {
          it.copy(isSubmitting = false, error = err.localizedMessage ?: "Failed to deploy fleet")
        }
      }
    }
  }

  fun fireMultiplayerShot(match: Match, coord: Coordinate) {
    if (match.status != "playing") return
    if (match.currentTurnUid != currentUserId || match.pendingShot.isNotBlank()) return

    val iAmHost = match.hostUid == currentUserId
    val shotsAlready = if (iAmHost) match.shotsOnGuest else match.shotsOnHost
    if (shotsAlready.any { it.startsWith("${coord.key()}:") }) return

    viewModelScope.launch {
      val res = repository.fireShot(match.id, coord, currentProfile().displayName)
      res.onFailure { err ->
        _actionStatus.value = err.localizedMessage ?: "Failed to fire shot"
      }
    }
  }

  fun abandonMatch(match: Match, onDone: () -> Unit) {
    viewModelScope.launch {
      val res = repository.abandonMatch(match, currentProfile().displayName)
      res.onSuccess {
        _activeMatchId.value = null
        onDone()
      }.onFailure { err ->
        _actionStatus.value = err.localizedMessage ?: "Failed to leave match"
      }
    }
  }

  fun deleteFinishedMatch(matchId: String) {
    viewModelScope.launch {
      if (_activeMatchId.value == matchId) _activeMatchId.value = null
      repository.deleteMatch(matchId)
    }
  }

  fun recordBotGameResult(won: Boolean) {
    viewModelScope.launch {
      repository.recordMatchOutcome(won)
    }
  }

  private fun currentProfile(): UserProfile {
    return (profileState.value as? UiState.Success)?.data
      ?: UserProfile(
        id = currentUserId,
        userId = currentUserId,
        displayName = Firebase.auth.currentUser?.displayName ?: "Commander",
        email = Firebase.auth.currentUser?.email ?: "",
        friendCode = IdentityHashing.friendCodeForUid(currentUserId),
      )
  }

  private fun handleStreamError(error: Throwable, label: String): UiState.Error {
    val firestoreError = generateSequence(error) { it.cause }
      .filterIsInstance<FirebaseFirestoreException>()
      .firstOrNull()
    if (firestoreError == null && error is CancellationException) throw error
    val rootError = firestoreError ?: error
    Log.w(TAG, "Error observing $label", rootError)
    return UiState.Error(rootError.message ?: "Failed to observe $label")
  }

  private companion object {
    const val TAG = "MultiplayerVM"
    const val STOP_TIMEOUT_MILLIS = 5000L
  }
}
