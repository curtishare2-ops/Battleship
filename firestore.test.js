const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";
const CHARLIE_UID = "charlie_789";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
}

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("friend_directory").doc("code_ALICE1").get());
  await assertFails(unauth.collection("friendships").where("memberUids", "array-contains", ALICE_UID).get());
  await assertFails(unauth.collection("matches").where("memberUids", "array-contains", ALICE_UID).get());
});

test("User profile is strictly isolated to owner and rejects tampered timestamps or ghost fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Admiral Alice",
      email: "alice@example.com",
      friendCode: "ALICE1",
      wins: 0,
      losses: 0,
      gamesPlayed: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      wins: 1,
      gamesPlayed: 1,
      updatedAt: pastDate(1000),
    })
  );

  // Bob cannot read or modify Alice's profile
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ wins: 99, updatedAt: pastDate(500) }));

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      wins: 2,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Ghost field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );
});

test("Friend directory supports exact get lookup, blocks list scraping, and isolates writes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("friend_directory").doc("code_ALICE1").set({
      ownerUid: ALICE_UID,
      displayName: "Admiral Alice",
      friendCode: "ALICE1",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(bobDb.collection("friend_directory").doc("code_ALICE1").get());
  await assertFails(bobDb.collection("friend_directory").get());
  await assertFails(
    bobDb.collection("friend_directory").doc("code_ALICE1").update({
      displayName: "Hijacked",
      updatedAt: pastDate(1000),
    })
  );
});

test("Friendship lifecycle: request, recipient accept, non-member denied, filtered list required", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastDate(5000);
  const fid = `${ALICE_UID}_${BOB_UID}`;

  await assertSucceeds(
    aliceDb.collection("friendships").doc(fid).set({
      memberUids: [ALICE_UID, BOB_UID],
      requesterUid: ALICE_UID,
      recipientUid: BOB_UID,
      requesterName: "Alice",
      recipientName: "Bob",
      requesterCode: "ALICE1",
      recipientCode: "BOB456",
      status: "pending",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    aliceDb.collection("friendships").doc(fid).update({
      status: "accepted",
      updatedAt: pastDate(1000),
    })
  );

  await assertFails(charlieDb.collection("friendships").doc(fid).get());
  await assertFails(charlieDb.collection("friendships").where("memberUids", "array-contains", ALICE_UID).get());
  await assertFails(charlieDb.collection("friendships").get());

  await assertSucceeds(
    bobDb.collection("friendships").doc(fid).update({
      status: "accepted",
      updatedAt: pastDate(1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("friendships").where("memberUids", "array-contains", ALICE_UID).get()
  );
});

test("Match lifecycle, fleet secrecy until finished, and terminal state locking", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = pastDate(10000);
  const matchId = "match_001";

  // 1. Alice creates open waiting match
  await assertSucceeds(
    aliceDb.collection("matches").doc(matchId).set({
      hostUid: ALICE_UID,
      hostName: "Alice",
      guestUid: "",
      guestName: "",
      memberUids: [ALICE_UID],
      roomCode: "482910",
      status: "waiting",
      hostReady: false,
      guestReady: false,
      currentTurnUid: ALICE_UID,
      pendingShot: "",
      pendingShotBy: "",
      winnerUid: "",
      shotsOnHost: [],
      shotsOnGuest: [],
      hostSunkShips: [],
      guestSunkShips: [],
      hostHitsTaken: 0,
      guestHitsTaken: 0,
      lastActionText: "Room created",
      createdAt: now,
      updatedAt: now,
    })
  );

  // 2. Room code lookup created
  await assertSucceeds(
    aliceDb.collection("room_codes").doc("482910").set({
      matchId,
      hostUid: ALICE_UID,
      hostName: "Alice",
      createdAt: now,
    })
  );
  await assertFails(bobDb.collection("room_codes").get());
  await assertSucceeds(bobDb.collection("room_codes").doc("482910").get());

  // 3. Bob joins waiting match
  await assertSucceeds(
    bobDb.collection("matches").doc(matchId).update({
      guestUid: BOB_UID,
      guestName: "Bob",
      memberUids: [ALICE_UID, BOB_UID],
      status: "placing",
      lastActionText: "Bob joined",
      updatedAt: pastDate(8000),
    })
  );

  // Charlie cannot read match once Bob joined; unfiltered match list rejected
  await assertFails(charlieDb.collection("matches").doc(matchId).get());
  await assertFails(aliceDb.collection("matches").get());
  await assertSucceeds(aliceDb.collection("matches").where("memberUids", "array-contains", ALICE_UID).get());

  // 4. Both place private fleets
  const sampleShips = ["CARRIER:0,0:H", "BATTLESHIP:1,0:H", "CRUISER:2,0:H", "SUBMARINE:3,0:H", "DESTROYER:4,0:H"];
  const sampleCells = [
    "0_0", "0_1", "0_2", "0_3", "0_4",
    "1_0", "1_1", "1_2", "1_3",
    "2_0", "2_1", "2_2",
    "3_0", "3_1", "3_2",
    "4_0", "4_1",
  ];
  await assertSucceeds(
    aliceDb.collection("matches").doc(matchId).collection("fleets").doc(ALICE_UID).set({
      ownerUid: ALICE_UID,
      ships: sampleShips,
      shipCells: sampleCells,
      createdAt: pastDate(7000),
      updatedAt: pastDate(7000),
    })
  );
  await assertSucceeds(
    bobDb.collection("matches").doc(matchId).collection("fleets").doc(BOB_UID).set({
      ownerUid: BOB_UID,
      ships: sampleShips,
      shipCells: sampleCells,
      createdAt: pastDate(7000),
      updatedAt: pastDate(7000),
    })
  );

  // Bob CANNOT read Alice's fleet while placing or playing!
  await assertFails(bobDb.collection("matches").doc(matchId).collection("fleets").doc(ALICE_UID).get());

  // 5. Host & Guest ready -> playing
  await assertSucceeds(
    aliceDb.collection("matches").doc(matchId).update({
      hostReady: true,
      status: "placing",
      currentTurnUid: ALICE_UID,
      lastActionText: "Alice ready",
      updatedAt: pastDate(6000),
    })
  );
  await assertSucceeds(
    bobDb.collection("matches").doc(matchId).update({
      guestReady: true,
      status: "playing",
      currentTurnUid: ALICE_UID,
      lastActionText: "Battle started",
      updatedAt: pastDate(5000),
    })
  );

  await assertFails(bobDb.collection("matches").doc(matchId).collection("fleets").doc(ALICE_UID).get());

  // 6. Alice fires pending shot; Bob cannot fire out of turn
  await assertFails(
    bobDb.collection("matches").doc(matchId).update({
      pendingShot: "0_0",
      pendingShotBy: BOB_UID,
      lastActionText: "Out of turn",
      updatedAt: pastDate(4000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("matches").doc(matchId).update({
      pendingShot: "0_0",
      pendingShotBy: ALICE_UID,
      lastActionText: "Alice fired A1",
      updatedAt: pastDate(4000),
    })
  );

  // 7. Bob resolves shot and finishes game
  await assertSucceeds(
    bobDb.collection("matches").doc(matchId).update({
      shotsOnGuest: ["0_0:hit"],
      guestSunkShips: ["CARRIER:0,0:H", "BATTLESHIP:1,0:H", "CRUISER:2,0:H", "SUBMARINE:3,0:H", "DESTROYER:4,0:H"],
      guestHitsTaken: 17,
      currentTurnUid: ALICE_UID,
      pendingShot: "",
      pendingShotBy: "",
      status: "finished",
      winnerUid: ALICE_UID,
      lastActionText: "Alice won!",
      updatedAt: pastDate(2000),
    })
  );

  // Once finished, Bob can inspect Alice's revealed fleet, and Charlie still cannot
  await assertSucceeds(bobDb.collection("matches").doc(matchId).collection("fleets").doc(ALICE_UID).get());
  await assertFails(charlieDb.collection("matches").doc(matchId).collection("fleets").doc(ALICE_UID).get());

  // Terminal state locking: no further updates allowed after finished
  await assertFails(
    aliceDb.collection("matches").doc(matchId).update({
      pendingShot: "1_1",
      pendingShotBy: ALICE_UID,
      lastActionText: "Post-finish tamper",
      updatedAt: pastDate(1000),
    })
  );
});
