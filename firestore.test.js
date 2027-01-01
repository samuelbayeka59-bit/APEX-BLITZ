const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_racer_1";
const BOB_UID = "bob_racer_2";
const CHARLIE_UID = "charlie_racer_3";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function apexRoot(db) {
  return db.collection("games").doc("apex_blitz");
}

function sampleNexus(uid, ts) {
  return {
    userId: uid,
    nexusId: "NX-ALICE01",
    displayName: "VitessePro",
    email: "alice@example.com",
    createdFromGame: "apex_blitz",
    linkedGames: ["apex_blitz"],
    createdAt: ts,
    updatedAt: ts,
  };
}

function starterProfile(uid, ts) {
  return {
    userId: uid,
    nexusId: "NX-ALICE01",
    gamePlayerId: "AB-ALICE99",
    displayName: "VitessePro",
    credits: 250,
    fans: 0,
    xp: 0,
    level: 1,
    wins: 0,
    racesPlayed: 0,
    selectedCarId: "apex_gtr",
    createdAt: ts,
    updatedAt: ts,
  };
}

function sampleCar(uid, carId, ts) {
  return {
    userId: uid,
    carModelId: carId,
    paintHex: "#00E5FF",
    rimHex: "#FFFFFF",
    underglowHex: "#FF1E8A",
    liveryIndex: 1,
    engineLevel: 2,
    turboLevel: 1,
    armorLevel: 1,
    handlingLevel: 2,
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated users cannot read or write Nexus or Apex Blitz data", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 2000);
  await assertFails(db.collection("nexusAccounts").doc(ALICE_UID).get());
  await assertFails(apexRoot(db).collection("players").doc(ALICE_UID).get());
  await assertFails(apexRoot(db).collection("players").doc(ALICE_UID).set(starterProfile(ALICE_UID, ts)));
  await assertFails(apexRoot(db).collection("onlineRooms").where("status", "==", "waiting").get());
  await assertFails(apexRoot(db).collection("leaderboard").where("visibility", "==", "public").get());
});

test("Nexus accounts enforce strict owner isolation and immutable identity fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const later = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("nexusAccounts").doc(ALICE_UID).set(sampleNexus(ALICE_UID, created))
  );
  await assertSucceeds(
    aliceDb.collection("nexusAccounts").doc(ALICE_UID).update({
      linkedGames: ["atelier_merveilles", "apex_blitz"],
      updatedAt: later,
    })
  );
  await assertFails(
    aliceDb.collection("nexusAccounts").doc(ALICE_UID).update({
      nexusId: "NX-TAMPER",
      updatedAt: later,
    })
  );
  await assertFails(bobDb.collection("nexusAccounts").doc(ALICE_UID).get());
});

test("Strict server-authoritative economy: client cannot mint credits, fans, xp, wins, races, or career results", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const later = new Date(Date.now() - 1000);

  // Reject inflated starter profile
  await assertFails(
    apexRoot(aliceDb).collection("players").doc(ALICE_UID).set({
      ...starterProfile(ALICE_UID, created),
      credits: 5000,
    })
  );
  await assertFails(
    apexRoot(aliceDb).collection("players").doc(ALICE_UID).set({
      ...starterProfile(ALICE_UID, created),
      wins: 10,
    })
  );

  // Valid starter profile succeeds
  await assertSucceeds(
    apexRoot(aliceDb).collection("players").doc(ALICE_UID).set(starterProfile(ALICE_UID, created))
  );
  await assertFails(bobDb.collection("games").doc("apex_blitz").collection("players").doc(ALICE_UID).get());

  // Spending credits in Garage (decreasing) succeeds
  await assertSucceeds(
    apexRoot(aliceDb).collection("players").doc(ALICE_UID).update({
      credits: 100,
      updatedAt: later,
    })
  );

  // ANY client-side increase to credits/fans/xp/wins/racesPlayed MUST FAIL
  await assertFails(
    apexRoot(aliceDb).collection("players").doc(ALICE_UID).update({
      credits: 999,
      updatedAt: later,
    })
  );
  await assertFails(
    apexRoot(aliceDb).collection("players").doc(ALICE_UID).update({
      fans: 50,
      updatedAt: later,
    })
  );
  await assertFails(
    apexRoot(aliceDb).collection("players").doc(ALICE_UID).update({
      xp: 100,
      updatedAt: later,
    })
  );
  await assertFails(
    apexRoot(aliceDb).collection("players").doc(ALICE_UID).update({
      wins: 1,
      updatedAt: later,
    })
  );
  await assertFails(
    apexRoot(aliceDb).collection("players").doc(ALICE_UID).update({
      racesPlayed: 1,
      updatedAt: later,
    })
  );

  // Power-up list / display name updates still succeed
  await assertSucceeds(
    apexRoot(aliceDb).collection("players").doc(ALICE_UID).update({
      unlockedPowerUps: ["REPAIR_KIT", "ARC_VOLT", "MAGMA_TRAP", "AEGIS_SHIELD", "HYPER_SURGE", "CRYO_LOCK"],
      powerUpLevels: { REPAIR_KIT: 2 },
      updatedAt: later,
    })
  );

  // Cars stay owner-isolated
  await assertSucceeds(
    apexRoot(aliceDb).collection("players").doc(ALICE_UID).collection("cars").doc("apex_gtr").set(
      sampleCar(ALICE_UID, "apex_gtr", created)
    )
  );
  await assertFails(
    apexRoot(bobDb).collection("players").doc(ALICE_UID).collection("cars").get()
  );

  // careerResults, raceClaims, creditLedger, verifiedPurchases, adRewards are STRICTLY server-only writes
  const playerRef = apexRoot(aliceDb).collection("players").doc(ALICE_UID);
  await assertFails(
    playerRef.collection("careerResults").doc("ev_neon_1").set({
      userId: ALICE_UID,
      eventId: "ev_neon_1",
      bestPosition: 1,
      bestTimeMs: 92450,
      stars: 3,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    playerRef.collection("raceClaims").doc("claim_1").set({
      claimId: "claim_1",
      userId: ALICE_UID,
      trackId: "CORAL_BEACH",
      creditsAwarded: 1200,
      fansAwarded: 800,
      xpAwarded: 400,
      position: 1,
      createdAt: later,
    })
  );
  await assertFails(
    playerRef.collection("verifiedPurchases").doc("tok_fake_123456").set({
      productId: "pack_f1x",
      creditsGranted: 1450000,
      createdAt: later,
    })
  );
  await assertFails(
    playerRef.collection("adRewards").doc("ad_fake_123456").set({
      adUnitType: "double_race_reward",
      creditsGranted: 1000,
      createdAt: later,
    })
  );
  await assertFails(
    playerRef.collection("creditLedger").doc("tx_fake").set({
      txId: "tx_fake",
      source: "google_play",
      delta: 50000,
      refId: "tok_fake",
      createdAt: later,
    })
  );
});

test("Google Play purchaseRequests, AdMob SSV adRewardRequests, and raceSubmissions accept immutable pending requests only", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 2000);
  const playerRef = apexRoot(aliceDb).collection("players").doc(ALICE_UID);

  // 1. Google Play Billing pending verification queue
  const purchaseRef = playerRef.collection("purchaseRequests").doc("req_play_001");
  await assertSucceeds(
    purchaseRef.set({
      userId: ALICE_UID,
      requestId: "req_play_001",
      platform: "google_play",
      packageName: "com.aistudio.apexblitz.rvkpqm",
      productId: "welcome_first_purchase",
      purchaseToken: "gp_tok_abcdef1234567890",
      status: "pending",
      createdAt: ts,
    })
  );
  // Cannot self-mark as verified or tamper package name
  await assertFails(purchaseRef.update({ status: "verified" }));
  await assertFails(purchaseRef.delete());
  await assertFails(
    playerRef.collection("purchaseRequests").doc("req_play_bad").set({
      userId: ALICE_UID,
      requestId: "req_play_bad",
      platform: "google_play",
      packageName: "com.evil.clone",
      productId: "pack_apex",
      purchaseToken: "gp_tok_abcdef1234567890",
      status: "verified",
      createdAt: ts,
    })
  );

  // 2. AdMob SSV pending verification queue
  const adRef = playerRef.collection("adRewardRequests").doc("req_ad_001");
  await assertSucceeds(
    adRef.set({
      userId: ALICE_UID,
      requestId: "req_ad_001",
      adUnitType: "double_race_reward",
      nonce: "nonce_abcdef123456",
      status: "pending",
      raceSubmissionId: "sub_coral_001",
      createdAt: ts,
    })
  );
  await assertFails(adRef.update({ status: "verified" }));
  await assertFails(adRef.delete());

  // 3. End-of-race telemetry submission (supports CORAL_BEACH!)
  const subRef = playerRef.collection("raceSubmissions").doc("sub_coral_001");
  await assertSucceeds(
    subRef.set({
      userId: ALICE_UID,
      submissionId: "sub_coral_001",
      trackId: "CORAL_BEACH",
      laps: 2,
      position: 1,
      raceTimeMs: 84250,
      takedowns: 3,
      driftScore: 4200,
      clientNonce: "race_nonce_123456",
      status: "pending",
      eventId: "CL-S01-E1",
      createdAt: ts,
    })
  );
  await assertFails(subRef.update({ position: 1, status: "verified" }));
  await assertFails(subRef.delete());
  // Bob cannot read Alice's submissions or requests
  await assertFails(
    apexRoot(bobDb).collection("players").doc(ALICE_UID).collection("raceSubmissions").doc("sub_coral_001").get()
  );
});

test("Online multiplayer room lifecycle works with CORAL_BEACH inside /games/apex_blitz/onlineRooms", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const later = new Date(Date.now() - 1000);

  await assertSucceeds(
    apexRoot(aliceDb).collection("onlineRooms").doc("room_1").set({
      roomName: "Coral Beach Sprint",
      hostUid: ALICE_UID,
      hostName: "Alice",
      trackId: "CORAL_BEACH",
      laps: 2,
      maxPlayers: 4,
      status: "waiting",
      memberUids: [ALICE_UID],
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    apexRoot(bobDb).collection("onlineRooms").doc("room_1").update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: later,
    })
  );

  await assertSucceeds(
    apexRoot(aliceDb).collection("onlineRooms").doc("room_1").collection("racers").doc(ALICE_UID).set({
      userId: ALICE_UID,
      roomId: "room_1",
      displayName: "Alice",
      carModelId: "apex_gtr",
      paintHex: "#00E5FF",
      rimHex: "#FFFFFF",
      underglowHex: "#FF1E8A",
      progress: 0.0,
      lap: 1,
      lateralOffset: 0.0,
      speedKmh: 0.0,
      heading: 0.0,
      shieldActive: false,
      finished: false,
      finishTimeMs: 0,
      memberUids: [ALICE_UID, BOB_UID],
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    apexRoot(charlieDb).collection("onlineRooms").doc("room_1").collection("racers").doc(ALICE_UID).get()
  );
  await assertFails(
    apexRoot(charlieDb).collection("onlineRooms").doc("room_1").collection("racers").get()
  );

  await assertSucceeds(
    apexRoot(aliceDb).collection("onlineRooms").doc("room_1").update({
      status: "racing",
      startedAt: later,
      updatedAt: later,
    })
  );
  await assertSucceeds(
    apexRoot(bobDb).collection("onlineRooms").doc("room_1").update({
      status: "finished",
      winnerUid: BOB_UID,
      winnerName: "Bob",
      updatedAt: later,
    })
  );
});

test("Public leaderboard enforces zero initial stats and denies client spoofing of fans/wins/level", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const later = new Date(Date.now() - 1000);

  await assertFails(
    apexRoot(aliceDb).collection("leaderboard").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      fans: 5000,
      wins: 8,
      level: 5,
      carName: "APEX GT-R",
      visibility: "public",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    apexRoot(aliceDb).collection("leaderboard").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      fans: 0,
      wins: 0,
      level: 1,
      carName: "APEX GT-R",
      visibility: "public",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    apexRoot(bobDb).collection("leaderboard").where("visibility", "==", "public").get()
  );
  await assertFails(
    apexRoot(aliceDb).collection("leaderboard").doc(ALICE_UID).update({
      fans: 999999,
      updatedAt: later,
    })
  );
  await assertSucceeds(
    apexRoot(aliceDb).collection("leaderboard").doc(ALICE_UID).update({
      carName: "APEX GT-RS",
      updatedAt: later,
    })
  );
});

test("friendCodes accept expiresAtMs and reject negative expiresAtMs", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 2000);
  const validExp = Date.now() + 300000;

  await assertSucceeds(
    apexRoot(aliceDb).collection("friendCodes").doc("K7M2P9").set({
      code: "K7M2P9",
      ownerUid: ALICE_UID,
      ownerName: "Alice",
      gamePlayerId: "AB-ALICE99",
      carName: "APEX GT-R",
      expiresAtMs: validExp,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(
    apexRoot(aliceDb).collection("friendCodes").doc("BAD001").set({
      code: "BAD001",
      ownerUid: ALICE_UID,
      ownerName: "Alice",
      gamePlayerId: "AB-ALICE99",
      carName: "APEX GT-R",
      expiresAtMs: -100,
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("ad_slots are read-only for signed-in players", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  await assertSucceeds(
    apexRoot(aliceDb).collection("ad_slots").doc("NEON_BAY_OVERHEAD_0").get()
  );
  await assertFails(
    apexRoot(unauthDb).collection("ad_slots").doc("NEON_BAY_OVERHEAD_0").get()
  );
  await assertFails(
    apexRoot(aliceDb).collection("ad_slots").doc("NEON_BAY_OVERHEAD_0").set({
      slotId: "NEON_BAY_OVERHEAD_0",
      active: true,
      brandLabel: "HACKED",
    })
  );
});

test("app_config/version allows public single-doc get and denies list/write", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  await assertSucceeds(unauthDb.collection("app_config").doc("version").get());
  await assertSucceeds(aliceDb.collection("app_config").doc("version").get());
  await assertFails(unauthDb.collection("app_config").get());
  await assertFails(
    aliceDb.collection("app_config").doc("version").set({
      latest_version: "9.9.9.9",
      force_update: true,
    })
  );
});
