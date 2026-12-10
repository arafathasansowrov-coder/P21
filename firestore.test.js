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
const EVE_UID = "eve_789";
const ADMIN_UID = "admin_001";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(offsetMs = 2000) {
  return new Date(Date.now() - offsetMs);
}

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

test("Unauthenticated user: denied across all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("publicProfiles").where("suspended", "==", false).get());
  await assertFails(unauth.collection("matches").where("visibility", "==", "public").get());
  await assertFails(unauth.collection("announcements").where("active", "==", true).get());
  await assertFails(
    unauth.collection("matches").doc("m1").set({
      roomCode: "ABC123",
      visibility: "public",
      createdBy: ALICE_UID,
    })
  );
});

test("User & PublicProfile creation, role escalation prevention, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate();

  // Valid create for Alice
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "Alice",
      avatar: "♟️",
      role: "player",
      rating: 1200,
      gamesPlayed: 0,
      wins: 0,
      losses: 0,
      draws: 0,
      bestWord: "",
      bestWordScore: 0,
      soundEnabled: true,
      suspended: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Role escalation on create must fail
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      username: "Bob",
      avatar: "👑",
      role: "admin",
      rating: 1200,
      gamesPlayed: 0,
      wins: 0,
      losses: 0,
      draws: 0,
      bestWord: "",
      bestWordScore: 0,
      soundEnabled: true,
      suspended: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Role escalation or suspended toggle on update must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "admin",
      updatedAt: pastDate(500),
    })
  );

  // Cross-user read/write must fail
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      rating: 999,
      updatedAt: pastDate(500),
    })
  );

  // Valid partial update by Alice (avatar + rating + updatedAt)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      avatar: "👑",
      rating: 1212,
      wins: 1,
      gamesPlayed: 1,
      bestWord: "PLAY",
      bestWordScore: 4,
      updatedAt: pastDate(500),
    })
  );

  // Valid publicProfile create and filtered query
  await assertSucceeds(
    aliceDb.collection("publicProfiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "Alice",
      lowercaseUsername: "alice",
      avatar: "♟️",
      rating: 1200,
      gamesPlayed: 0,
      wins: 0,
      losses: 0,
      draws: 0,
      bestWord: "",
      bestWordScore: 0,
      suspended: false,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("publicProfiles").doc(ALICE_UID).update({
      avatar: "👑",
      rating: 1212,
      wins: 1,
      gamesPlayed: 1,
      bestWord: "PLAY",
      bestWordScore: 4,
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(
    bobDb.collection("publicProfiles").where("suspended", "==", false).get()
  );
  // Unfiltered publicProfiles list must fail
  await assertFails(bobDb.collection("publicProfiles").get());
});

test("Private match isolation, roomCode join, spectator read-only enforcement, and move logging", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext(EVE_UID).firestore();
  const created = pastDate(5000);

  const emptyCells = Array(36).fill("");
  const matchPayload = {
    roomCode: "A7K9P2",
    visibility: "private",
    allowSpectators: true,
    rows: 6,
    cols: 6,
    boardCells: emptyCells,
    playerIds: [ALICE_UID],
    playerNames: { [ALICE_UID]: "Alice" },
    playerAvatars: { [ALICE_UID]: "♟️" },
    playerRatings: { [ALICE_UID]: 1200 },
    spectatorIds: [],
    scores: { [ALICE_UID]: 0 },
    currentTurnPlayerId: ALICE_UID,
    status: "waiting",
    drawResult: false,
    turnTimerSec: 90,
    turnStartedAtMs: Date.now() - 1000,
    vsBot: false,
    moveCount: 0,
    usedWords: [],
    processedMoveIds: [],
    ratingDeltas: {},
    createdBy: ALICE_UID,
    createdAt: created,
    updatedAt: created,
  };

  await assertSucceeds(aliceDb.collection("matches").doc("m_priv_1").set(matchPayload));
  await assertSucceeds(
    aliceDb.collection("roomCodes").doc("A7K9P2").set({
      matchId: "m_priv_1",
      creatorId: ALICE_UID,
      visibility: "private",
      allowSpectators: true,
      createdAt: created,
    })
  );

  // Outsider Eve cannot read private match or list private matches
  await assertFails(eveDb.collection("matches").doc("m_priv_1").get());
  await assertFails(eveDb.collection("matches").get());
  await assertFails(eveDb.collection("roomCodes").get());

  // Bob resolves roomCode via direct get and joins as player 2
  await assertSucceeds(bobDb.collection("roomCodes").doc("A7K9P2").get());
  await assertSucceeds(
    bobDb.collection("matches").doc("m_priv_1").update({
      playerIds: [ALICE_UID, BOB_UID],
      playerNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      playerAvatars: { [ALICE_UID]: "♟️", [BOB_UID]: "🦊" },
      playerRatings: { [ALICE_UID]: 1200, [BOB_UID]: 1200 },
      scores: { [ALICE_UID]: 0, [BOB_UID]: 0 },
      status: "active",
      turnStartedAtMs: Date.now(),
      updatedAt: pastDate(2000),
    })
  );

  // Eve joins as spectator (only updating spectatorIds)
  await assertSucceeds(
    eveDb.collection("matches").doc("m_priv_1").update({
      spectatorIds: [EVE_UID],
      updatedAt: pastDate(1500),
    })
  );
  // Now Eve can read the match
  await assertSucceeds(eveDb.collection("matches").doc("m_priv_1").get());

  // Spectator Eve CANNOT submit a move or mutate scores/board/status
  const nextCells = [...emptyCells];
  nextCells[0] = "S";
  nextCells[1] = "T";
  nextCells[2] = "A";
  nextCells[3] = "R";
  await assertFails(
    eveDb.collection("matches").doc("m_priv_1").update({
      boardCells: nextCells,
      scores: { [ALICE_UID]: 0, [BOB_UID]: 0, [EVE_UID]: 4 },
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    eveDb.collection("matches").doc("m_priv_1").collection("moves").doc("1").set({
      moveNumber: 1,
      playerId: EVE_UID,
      word: "STAR",
      startRow: 0,
      startCol: 0,
      direction: "H",
      pointsEarned: 4,
      basePoints: 4,
      intersectionBonus: 0,
      lengthBonus: 0,
      formationBonus: 0,
      formedWords: [],
      visibility: "private",
      playerIds: [ALICE_UID, BOB_UID],
      createdAt: pastDate(1000),
    })
  );

  // Alice submits valid move PLAY and move doc
  const playCells = [...emptyCells];
  playCells[0] = "P";
  playCells[1] = "L";
  playCells[2] = "A";
  playCells[3] = "Y";
  await assertSucceeds(
    aliceDb.collection("matches").doc("m_priv_1").update({
      boardCells: playCells,
      scores: { [ALICE_UID]: 4, [BOB_UID]: 0 },
      currentTurnPlayerId: BOB_UID,
      turnStartedAtMs: Date.now(),
      moveCount: 1,
      usedWords: ["PLAY"],
      processedMoveIds: ["m1"],
      updatedAt: pastDate(800),
    })
  );
  await assertSucceeds(
    aliceDb.collection("matches").doc("m_priv_1").collection("moves").doc("1").set({
      moveNumber: 1,
      playerId: ALICE_UID,
      word: "PLAY",
      startRow: 0,
      startCol: 0,
      direction: "H",
      pointsEarned: 4,
      basePoints: 4,
      intersectionBonus: 0,
      lengthBonus: 0,
      formationBonus: 0,
      formedWords: [],
      clientMoveId: "m1",
      visibility: "private",
      playerIds: [ALICE_UID, BOB_UID],
      createdAt: pastDate(800),
    })
  );

  // Spectator Eve CAN list private match moves after joining as spectator
  await assertSucceeds(
    eveDb.collection("matches").doc("m_priv_1").collection("moves").get()
  );

  // Uninvited outsider CANNOT list private match moves
  const outsiderDb = testEnv.authenticatedContext("outsider_999").firestore();
  await assertFails(
    outsiderDb.collection("matches").doc("m_priv_1").collection("moves").get()
  );

  // Bob resigns -> status becomes completed; terminal lock prevents further edits
  await assertSucceeds(
    bobDb.collection("matches").doc("m_priv_1").update({
      status: "completed",
      winnerId: ALICE_UID,
      drawResult: false,
      endReason: "resignation",
      ratingDeltas: { [ALICE_UID]: 12, [BOB_UID]: -12 },
      updatedAt: pastDate(400),
    })
  );
  await assertFails(
    aliceDb.collection("matches").doc("m_priv_1").update({
      endReason: "tampered",
      updatedAt: pastDate(100),
    })
  );
});

test("Friendships, Notifications, Reports, and Admin announcements", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: "arafathasansowrov@gmail.com",
      email_verified: true,
    })
    .firestore();
  const spoofedAdminDb = testEnv
    .authenticatedContext(EVE_UID, {
      email: "arafathasansowrov@gmail.com",
      email_verified: false,
    })
    .firestore();
  const now = pastDate(2000);

  // Friendship create & respond
  const fId = `${ALICE_UID}_${BOB_UID}`;
  await assertSucceeds(
    aliceDb.collection("friendships").doc(fId).set({
      requesterId: ALICE_UID,
      addresseeId: BOB_UID,
      participantIds: [ALICE_UID, BOB_UID],
      requesterName: "Alice",
      requesterAvatar: "♟️",
      addresseeName: "Bob",
      addresseeAvatar: "🦊",
      status: "pending",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("friendships").doc(fId).update({
      status: "accepted",
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(
    aliceDb.collection("friendships").where("participantIds", "array-contains", ALICE_UID).get()
  );

  // Notifications
  await assertSucceeds(
    aliceDb.collection("users").doc(BOB_UID).collection("notifications").doc("n1").set({
      type: "friend_request",
      title: "Friend Request",
      message: "Alice sent you a friend request.",
      refId: fId,
      read: false,
      senderId: ALICE_UID,
      createdAt: now,
    })
  );
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("notifications").doc("n1").update({
      read: true,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("notifications").get()
  );

  // Admin vs Spoofed Admin
  await assertSucceeds(
    adminDb.collection("announcements").doc("ann1").set({
      title: "Season 1 Live",
      message: "Welcome to ranked P-21!",
      authorId: ADMIN_UID,
      active: true,
      createdAt: now,
    })
  );
  await assertFails(
    spoofedAdminDb.collection("announcements").doc("ann2").set({
      title: "Spoof",
      message: "Unverified email",
      authorId: EVE_UID,
      active: true,
      createdAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("announcements").where("active", "==", true).get()
  );
});
