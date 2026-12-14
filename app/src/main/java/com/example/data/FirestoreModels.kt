package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.security.MessageDigest

@Keep
@IgnoreExtraProperties
data class UserProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val displayName: String = "",
  val email: String = "",
  val friendCode: String = "",
  val wins: Long = 0L,
  val losses: Long = 0L,
  val gamesPlayed: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FriendDirectoryEntry(
  @DocumentId val id: String = "",
  val ownerUid: String = "",
  val displayName: String = "",
  val friendCode: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Friendship(
  @DocumentId val id: String = "",
  val memberUids: List<String> = emptyList(),
  val requesterUid: String = "",
  val recipientUid: String = "",
  val requesterName: String = "",
  val recipientName: String = "",
  val requesterCode: String = "",
  val recipientCode: String = "",
  val status: String = "pending",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun otherUid(myUid: String): String =
    if (requesterUid == myUid) recipientUid else requesterUid

  fun otherName(myUid: String): String =
    if (requesterUid == myUid) recipientName else requesterName

  fun otherCode(myUid: String): String =
    if (requesterUid == myUid) recipientCode else requesterCode
}

@Keep
@IgnoreExtraProperties
data class RoomCode(
  @DocumentId val id: String = "",
  val matchId: String = "",
  val hostUid: String = "",
  val hostName: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Match(
  @DocumentId val id: String = "",
  val hostUid: String = "",
  val hostName: String = "",
  val guestUid: String = "",
  val guestName: String = "",
  val memberUids: List<String> = emptyList(),
  val roomCode: String = "",
  val status: String = "waiting",
  val hostReady: Boolean = false,
  val guestReady: Boolean = false,
  val currentTurnUid: String = "",
  val pendingShot: String = "",
  val pendingShotBy: String = "",
  val winnerUid: String = "",
  val shotsOnHost: List<String> = emptyList(),
  val shotsOnGuest: List<String> = emptyList(),
  val hostSunkShips: List<String> = emptyList(),
  val guestSunkShips: List<String> = emptyList(),
  val hostHitsTaken: Long = 0L,
  val guestHitsTaken: Long = 0L,
  val lastActionText: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Fleet(
  @DocumentId val id: String = "",
  val ownerUid: String = "",
  val ships: List<String> = emptyList(),
  val shipCells: List<String> = emptyList(),
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

object IdentityHashing {
  private const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

  fun sha256Hex(input: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }
  }

  fun friendCodeForUid(uid: String): String {
    val bytes = MessageDigest.getInstance("SHA-256").digest("battleship:$uid".toByteArray(Charsets.UTF_8))
    return (0 until 6).map { idx ->
      val unsigned = bytes[idx].toInt() and 0xFF
      CODE_ALPHABET[unsigned % CODE_ALPHABET.length]
    }.joinToString("")
  }

  fun randomRoomCode(): String =
    (0 until 6).map { CODE_ALPHABET.random() }.joinToString("")

  fun friendshipDocId(uidA: String, uidB: String): String =
    if (uidA <= uidB) "${uidA}_${uidB}" else "${uidB}_${uidA}"
}
