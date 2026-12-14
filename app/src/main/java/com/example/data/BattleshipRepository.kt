package com.example.data

import android.content.Context
import com.example.R
import com.example.game.Coordinate
import com.example.game.FleetRules
import com.example.game.PlacedShip
import com.example.game.ShotOutcome
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class BattleshipRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(context: Context) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private fun requireUserId(): String =
    auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

  fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Refusing cross-user profile observation" }
    val path = "users/$uid"
    emitAll(
      db.collection("users").document(uid)
        .snapshots()
        .map { snapshot ->
          if (snapshot.exists()) {
            snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          } else {
            null
          }
        }
        .catch { error ->
          logStreamErrorIfActive(error, OperationType.GET, path, uid)
          throw error
        }
    )
  }

  fun observeFriendships(userId: String): Flow<List<Friendship>> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Refusing cross-user friendship observation" }
    val path = "friendships"
    emitAll(
      db.collection(path)
        .whereArrayContains("memberUids", uid)
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(Friendship::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        .catch { error ->
          logStreamErrorIfActive(error, OperationType.LIST, path, uid)
          throw error
        }
    )
  }

  fun observeMatches(userId: String): Flow<List<Match>> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Refusing cross-user match observation" }
    val path = "matches"
    emitAll(
      db.collection(path)
        .whereArrayContains("memberUids", uid)
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(Match::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.updatedAt?.seconds ?: 0L }
        }
        .catch { error ->
          logStreamErrorIfActive(error, OperationType.LIST, path, uid)
          throw error
        }
    )
  }

  fun observeMatch(matchId: String): Flow<Match?> = flow {
    val uid = requireUserId()
    require(matchId.isNotBlank()) { "matchId cannot be blank" }
    val path = "matches/$matchId"
    emitAll(
      db.collection("matches").document(matchId)
        .snapshots()
        .map { snapshot ->
          if (snapshot.exists()) {
            snapshot.toObject(Match::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          } else {
            null
          }
        }
        .catch { error ->
          logStreamErrorIfActive(error, OperationType.GET, path, uid)
          throw error
        }
    )
  }

  suspend fun ensureUserProfileAndDirectory(user: FirebaseUser): Result<UserProfile> {
    val path = "users/${user.uid}"
    return try {
      val uid = requireUserId()
      check(uid == user.uid) { "Authenticated UID mismatch" }

      val displayName = (user.displayName?.trim()?.takeIf { it.isNotEmpty() }
        ?: user.email?.substringBefore("@")?.trim()?.takeIf { it.isNotEmpty() }
        ?: "Commander").take(50)
      val email = (user.email?.trim()?.takeIf { it.length >= 3 }
        ?: "${uid.take(8)}@player.local").take(120)
      val friendCode = IdentityHashing.friendCodeForUid(uid)

      val userRef = db.collection("users").document(uid)
      val existingDoc = userRef.get().await()
      if (!existingDoc.exists()) {
        val createPayload = mapOf(
          "userId" to uid,
          "displayName" to displayName,
          "email" to email,
          "friendCode" to friendCode,
          "wins" to 0L,
          "losses" to 0L,
          "gamesPlayed" to 0L,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
        userRef.set(createPayload).await()
      } else {
        val existingName = existingDoc.getString("displayName") ?: ""
        val existingEmail = existingDoc.getString("email") ?: ""
        if (existingName != displayName || existingEmail != email) {
          userRef.update(
            mapOf(
              "displayName" to displayName,
              "email" to email,
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          ).await()
        }
      }

      // Sync exact-key friend directory entries (by friend code and hashed email)
      syncDirectoryEntry("code_$friendCode", uid, displayName, friendCode)
      if (user.email?.isNotBlank() == true) {
        val emailHash = IdentityHashing.sha256Hex(user.email!!.trim().lowercase())
        syncDirectoryEntry("email_$emailHash", uid, displayName, friendCode)
      }

      val loaded = userRef.get().await()
        .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        ?: UserProfile(
          id = uid,
          userId = uid,
          displayName = displayName,
          email = email,
          friendCode = friendCode,
        )
      Result.success(loaded)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  private suspend fun syncDirectoryEntry(
    lookupId: String,
    uid: String,
    displayName: String,
    friendCode: String,
  ) {
    val ref = db.collection("friend_directory").document(lookupId)
    val snap = ref.get().await()
    if (!snap.exists()) {
      ref.set(
        mapOf(
          "ownerUid" to uid,
          "displayName" to displayName,
          "friendCode" to friendCode,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
    } else if (snap.getString("ownerUid") == uid) {
      val currentName = snap.getString("displayName") ?: ""
      if (currentName != displayName) {
        ref.update(
          mapOf(
            "displayName" to displayName,
            "friendCode" to friendCode,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }
    }
  }

  suspend fun findFriendByEmailOrCode(rawQuery: String): Result<FriendDirectoryEntry?> {
    val trimmed = rawQuery.trim()
    if (trimmed.isEmpty()) return Result.success(null)
    val lookupId = if (trimmed.contains("@")) {
      "email_${IdentityHashing.sha256Hex(trimmed.lowercase())}"
    } else {
      val normalizedCode = trimmed.uppercase().replace(Regex("[^A-Z0-9]"), "")
      if (normalizedCode.length < 4) return Result.success(null)
      "code_$normalizedCode"
    }
    val path = "friend_directory/$lookupId"
    return try {
      requireUserId()
      val snap = db.collection("friend_directory").document(lookupId).get().await()
      if (!snap.exists()) {
        Result.success(null)
      } else {
        Result.success(
          snap.toObject(FriendDirectoryEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.GET, path)
      Result.failure(e)
    }
  }

  suspend fun sendFriendRequest(
    myProfile: UserProfile,
    target: FriendDirectoryEntry,
  ): Result<Unit> {
    val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
    if (target.ownerUid == uid) {
      return Result.failure(IllegalArgumentException("You cannot add yourself as a friend."))
    }
    val docId = IdentityHashing.friendshipDocId(uid, target.ownerUid)
    val path = "friendships/$docId"
    return try {
      val currentUid = requireUserId()
      val payload = mapOf(
        "memberUids" to listOf(currentUid, target.ownerUid).sorted(),
        "requesterUid" to currentUid,
        "recipientUid" to target.ownerUid,
        "requesterName" to myProfile.displayName.ifBlank { "Commander" }.take(50),
        "recipientName" to target.displayName.ifBlank { "Commander" }.take(50),
        "requesterCode" to myProfile.friendCode.ifBlank { IdentityHashing.friendCodeForUid(currentUid) },
        "recipientCode" to target.friendCode.ifBlank { IdentityHashing.friendCodeForUid(target.ownerUid) },
        "status" to "pending",
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      db.collection("friendships").document(docId).set(payload).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun acceptFriendRequest(friendshipId: String): Result<Unit> {
    val path = "friendships/$friendshipId"
    return try {
      requireUserId()
      db.collection("friendships").document(friendshipId)
        .update(
          mapOf(
            "status" to "accepted",
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun removeFriendship(friendshipId: String): Result<Unit> {
    val path = "friendships/$friendshipId"
    return try {
      requireUserId()
      db.collection("friendships").document(friendshipId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun createOpenMatch(myProfile: UserProfile): Result<String> {
    val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
    val matchRef = db.collection("matches").document()
    val roomCode = IdentityHashing.randomRoomCode()
    val hostName = myProfile.displayName.ifBlank { "Commander" }.take(50)
    return try {
      requireUserId()
      val matchPayload = mapOf(
        "hostUid" to uid,
        "hostName" to hostName,
        "guestUid" to "",
        "guestName" to "",
        "memberUids" to listOf(uid),
        "roomCode" to roomCode,
        "status" to "waiting",
        "hostReady" to false,
        "guestReady" to false,
        "currentTurnUid" to uid,
        "pendingShot" to "",
        "pendingShotBy" to "",
        "winnerUid" to "",
        "shotsOnHost" to emptyList<String>(),
        "shotsOnGuest" to emptyList<String>(),
        "hostSunkShips" to emptyList<String>(),
        "guestSunkShips" to emptyList<String>(),
        "hostHitsTaken" to 0L,
        "guestHitsTaken" to 0L,
        "lastActionText" to "$hostName opened tactical room $roomCode".take(140),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      matchRef.set(matchPayload).await()

      val roomPayload = mapOf(
        "matchId" to matchRef.id,
        "hostUid" to uid,
        "hostName" to hostName,
        "createdAt" to FieldValue.serverTimestamp(),
      )
      db.collection("room_codes").document(roomCode).set(roomPayload).await()
      Result.success(matchRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, matchRef.path)
      Result.failure(e)
    }
  }

  suspend fun challengeFriend(
    myProfile: UserProfile,
    friendUid: String,
    friendName: String,
  ): Result<String> {
    val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
    val matchRef = db.collection("matches").document()
    val hostName = myProfile.displayName.ifBlank { "Commander" }.take(50)
    val guestName = friendName.ifBlank { "Friend" }.take(50)
    val roomCode = IdentityHashing.randomRoomCode()
    return try {
      requireUserId()
      val payload = mapOf(
        "hostUid" to uid,
        "hostName" to hostName,
        "guestUid" to friendUid,
        "guestName" to guestName,
        "memberUids" to listOf(uid, friendUid),
        "roomCode" to roomCode,
        "status" to "placing",
        "hostReady" to false,
        "guestReady" to false,
        "currentTurnUid" to uid,
        "pendingShot" to "",
        "pendingShotBy" to "",
        "winnerUid" to "",
        "shotsOnHost" to emptyList<String>(),
        "shotsOnGuest" to emptyList<String>(),
        "hostSunkShips" to emptyList<String>(),
        "guestSunkShips" to emptyList<String>(),
        "hostHitsTaken" to 0L,
        "guestHitsTaken" to 0L,
        "lastActionText" to "$hostName challenged $guestName to naval combat".take(140),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      matchRef.set(payload).await()
      Result.success(matchRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, matchRef.path)
      Result.failure(e)
    }
  }

  suspend fun joinMatchByRoomCode(
    rawRoomCode: String,
    myProfile: UserProfile,
  ): Result<String> {
    val normalized = rawRoomCode.trim().uppercase().replace(Regex("[^A-Z0-9]"), "")
    if (normalized.length < 4) {
      return Result.failure(IllegalArgumentException("Enter a valid 6-character room code."))
    }
    val roomPath = "room_codes/$normalized"
    return try {
      val uid = requireUserId()
      val roomSnap = db.collection("room_codes").document(normalized).get().await()
      if (!roomSnap.exists()) {
        return Result.failure(IllegalStateException("Room code $normalized was not found."))
      }
      val matchId = roomSnap.getString("matchId")
        ?: return Result.failure(IllegalStateException("Invalid room code record."))

      val matchRef = db.collection("matches").document(matchId)
      val myName = myProfile.displayName.ifBlank { "Commander" }.take(50)

      db.runTransaction { tx ->
        val snap = tx.get(matchRef)
        if (!snap.exists()) error("Match no longer exists.")
        val status = snap.getString("status") ?: ""
        val hostUid = snap.getString("hostUid") ?: ""
        val guestUid = snap.getString("guestUid") ?: ""
        if (hostUid == uid) return@runTransaction matchId
        if (guestUid == uid) return@runTransaction matchId
        if (status != "waiting" || guestUid.isNotEmpty()) {
          error("This room already has two players.")
        }
        tx.update(
          matchRef,
          mapOf(
            "guestUid" to uid,
            "guestName" to myName,
            "memberUids" to listOf(hostUid, uid),
            "status" to "placing",
            "lastActionText" to "$myName joined the fleet room".take(140),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        matchId
      }.await()

      Result.success(matchId)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, roomPath)
      Result.failure(e)
    }
  }

  suspend fun commitFleetAndReady(
    matchId: String,
    ships: List<PlacedShip>,
    myName: String,
  ): Result<Unit> {
    val path = "matches/$matchId"
    return try {
      val uid = requireUserId()
      require(ships.size == 5) { "All 5 vessels must be placed." }
      val serializedShips = ships.map { it.serialize() }
      val shipCells = ships.flatMap { it.cells() }.map { it.key() }
      require(shipCells.size == 17) { "Fleet must occupy 17 cells." }

      val fleetRef = db.collection("matches").document(matchId)
        .collection("fleets").document(uid)
      val existingFleet = fleetRef.get().await()
      if (!existingFleet.exists()) {
        fleetRef.set(
          mapOf(
            "ownerUid" to uid,
            "ships" to serializedShips,
            "shipCells" to shipCells,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }

      val matchRef = db.collection("matches").document(matchId)
      db.runTransaction { tx ->
        val snap = tx.get(matchRef)
        if (!snap.exists()) error("Match not found.")
        val hostUid = snap.getString("hostUid") ?: ""
        val guestUid = snap.getString("guestUid") ?: ""
        val status = snap.getString("status") ?: ""
        if (status != "placing") return@runTransaction

        val isHost = hostUid == uid
        val isGuest = guestUid == uid
        if (!isHost && !isGuest) error("You are not a participant in this match.")

        val hostReady = snap.getBoolean("hostReady") ?: false
        val guestReady = snap.getBoolean("guestReady") ?: false
        val cleanName = myName.ifBlank { "Commander" }.take(50)

        if (isHost) {
          val bothReady = guestReady
          tx.update(
            matchRef,
            mapOf(
              "hostReady" to true,
              "status" to if (bothReady) "playing" else "placing",
              "currentTurnUid" to hostUid,
              "lastActionText" to if (bothReady) "Both fleets deployed — Battle Stations!" else "$cleanName deployed their fleet".take(140),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
        } else {
          val bothReady = hostReady
          tx.update(
            matchRef,
            mapOf(
              "guestReady" to true,
              "status" to if (bothReady) "playing" else "placing",
              "currentTurnUid" to hostUid,
              "lastActionText" to if (bothReady) "Both fleets deployed — Battle Stations!" else "$cleanName deployed their fleet".take(140),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
        }
      }.await()

      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun getMyFleet(matchId: String): Result<List<PlacedShip>?> {
    val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
    val path = "matches/$matchId/fleets/$uid"
    return try {
      requireUserId()
      val snap = db.collection("matches").document(matchId)
        .collection("fleets").document(uid).get().await()
      if (!snap.exists()) {
        Result.success(null)
      } else {
        val fleet = snap.toObject(Fleet::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        val parsed = fleet?.ships?.mapNotNull { PlacedShip.deserialize(it) } ?: emptyList()
        Result.success(parsed.takeIf { it.size == 5 })
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.GET, path)
      Result.failure(e)
    }
  }

  suspend fun getRevealedOpponentFleet(matchId: String, opponentUid: String): Result<List<PlacedShip>> {
    val path = "matches/$matchId/fleets/$opponentUid"
    return try {
      requireUserId()
      val snap = db.collection("matches").document(matchId)
        .collection("fleets").document(opponentUid).get().await()
      if (!snap.exists()) return Result.success(emptyList())
      val fleet = snap.toObject(Fleet::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      val parsed = fleet?.ships?.mapNotNull { PlacedShip.deserialize(it) } ?: emptyList()
      Result.success(parsed)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.GET, path)
      Result.failure(e)
    }
  }

  suspend fun fireShot(
    matchId: String,
    coord: Coordinate,
    myName: String,
  ): Result<Unit> {
    val path = "matches/$matchId"
    return try {
      val uid = requireUserId()
      val cleanName = myName.ifBlank { "Commander" }.take(50)
      db.collection("matches").document(matchId)
        .update(
          mapOf(
            "pendingShot" to coord.key(),
            "pendingShotBy" to uid,
            "lastActionText" to "$cleanName fired salvo at ${coord.label()}...".take(140),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun resolvePendingShot(
    matchId: String,
    myShips: List<PlacedShip>,
    myName: String,
  ): Result<Unit> {
    val path = "matches/$matchId"
    return try {
      val uid = requireUserId()
      require(myShips.size == 5) { "Defender fleet must be loaded before resolving shot" }
      val matchRef = db.collection("matches").document(matchId)
      val cleanDefender = myName.ifBlank { "Commander" }.take(50)

      db.runTransaction { tx ->
        val snap = tx.get(matchRef)
        if (!snap.exists()) return@runTransaction
        val match = snap.toObject(Match::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          ?: return@runTransaction
        if (match.status != "playing") return@runTransaction
        if (match.pendingShot.isBlank() || match.pendingShotBy.isBlank()) return@runTransaction
        if (match.pendingShotBy == uid) return@runTransaction

        val coord = Coordinate.fromKey(match.pendingShot) ?: return@runTransaction
        val defenderIsHost = match.hostUid == uid
        val attackerName = if (defenderIsHost) match.guestName else match.hostName

        val priorShotsRaw = if (defenderIsHost) match.shotsOnHost else match.shotsOnGuest
        val priorShotKeys = priorShotsRaw.mapNotNull { it.substringBefore(":").takeIf { k -> k.contains("_") } }.toSet()

        if (coord.key() in priorShotKeys) {
          // Duplicate shot guard: clear pending shot and return turn to attacker
          tx.update(
            matchRef,
            mapOf(
              "pendingShot" to "",
              "pendingShotBy" to "",
              "currentTurnUid" to match.pendingShotBy,
              "lastActionText" to "Duplicate coordinates ${coord.label()} ignored".take(140),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
          return@runTransaction
        }

        val eval = FleetRules.evaluateIncomingShot(myShips, priorShotKeys, coord)
        val updatedShots = priorShotsRaw + eval.record.serialize()
        val priorSunk = if (defenderIsHost) match.hostSunkShips else match.guestSunkShips
        val updatedSunk = if (eval.newlySunkShip != null) {
          priorSunk + eval.newlySunkShip.serialize()
        } else {
          priorSunk
        }

        val outcomeMsg = when (eval.record.outcome) {
          ShotOutcome.MISS -> "${attackerName.ifBlank { "Opponent" }} fired at ${coord.label()} — Splash!"
          ShotOutcome.HIT -> "${attackerName.ifBlank { "Opponent" }} scored a HIT at ${coord.label()}!"
          ShotOutcome.SUNK -> "${attackerName.ifBlank { "Opponent" }} SUNK $cleanDefender's ${eval.newlySunkShip?.type?.displayName ?: "ship"}!"
        }.take(140)

        val updates = mutableMapOf<String, Any>(
          "pendingShot" to "",
          "pendingShotBy" to "",
          "currentTurnUid" to if (eval.allSunk) match.pendingShotBy else uid,
          "status" to if (eval.allSunk) "finished" else "playing",
          "winnerUid" to if (eval.allSunk) match.pendingShotBy else "",
          "lastActionText" to outcomeMsg,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (defenderIsHost) {
          updates["shotsOnHost"] = updatedShots
          updates["hostSunkShips"] = updatedSunk
          updates["hostHitsTaken"] = eval.updatedHitsCount.toLong()
        } else {
          updates["shotsOnGuest"] = updatedShots
          updates["guestSunkShips"] = updatedSunk
          updates["guestHitsTaken"] = eval.updatedHitsCount.toLong()
        }

        tx.update(matchRef, updates)
      }.await()

      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun abandonMatch(match: Match, myName: String): Result<Unit> {
    val path = "matches/${match.id}"
    return try {
      val uid = requireUserId()
      val opponentUid = if (match.hostUid == uid) match.guestUid else match.hostUid
      val cleanName = myName.ifBlank { "Commander" }.take(50)
      db.collection("matches").document(match.id)
        .update(
          mapOf(
            "status" to "abandoned",
            "winnerUid" to opponentUid,
            "lastActionText" to "$cleanName withdrew from battle".take(140),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteMatch(matchId: String): Result<Unit> {
    val path = "matches/$matchId"
    return try {
      requireUserId()
      db.collection("matches").document(matchId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun recordMatchOutcome(won: Boolean): Result<Unit> {
    val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
    val path = "users/$uid"
    return try {
      requireUserId()
      db.collection("users").document(uid)
        .update(
          mapOf(
            (if (won) "wins" else "losses") to FieldValue.increment(1L),
            "gamesPlayed" to FieldValue.increment(1L),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  private fun logStreamErrorIfActive(
    error: Throwable,
    operationType: OperationType,
    path: String,
    expectedUid: String,
  ) {
    val firestoreError = generateSequence(error) { it.cause }
      .filterIsInstance<FirebaseFirestoreException>()
      .firstOrNull()
    if (firestoreError == null && error is CancellationException) return
    val toLog = firestoreError ?: (error as? Exception)
    if (toLog != null && auth.currentUser?.uid == expectedUid) {
      handleFirestoreError(toLog, operationType, path)
    }
  }
}
