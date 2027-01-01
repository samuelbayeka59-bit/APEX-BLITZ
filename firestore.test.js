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

function sampleProfile(uid, ts) {
  return {
    userId: uid,
    nexusId: "NX-ALICE01",
    gamePlayerId: "AB-ALICE99",
    displayName: "VitessePro",
    credits: 2500,
    fans: 1200,
    xp: 450,
    level: 2,
    wins: 3,
    racesPlayed: 5,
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
  await assertFails(apexRoot(db).collection("players").doc(ALICE_UID).set(sampleProfile(ALICE_UID, ts)));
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

test("Isolated Apex Blitz player profile, cars, and career results enforce owner isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const later = new Date(Date.now() - 1000);

  await assertSucceeds(
    apexRoot(aliceDb).collection("players").doc(ALICE_UID).set(sampleProfile(ALICE_UID, created))
  );
  await assertSucceeds(
    apexRoot(aliceDb).collection("players").doc(ALICE_UID).update({
      credits: 4000,
      fans: 2100,
      updatedAt: later,
    })
  );
  await assertFails(
    apexRoot(aliceDb).collection("players").doc(ALICE_UID).update({
      gamePlayerId: "AB-TAMPER",
      updatedAt: later,
    })
  );
  await assertFails(apexRoot(bobDb).collection("players").doc(ALICE_UID).get());

  await assertSucceeds(
    apexRoot(aliceDb).collection("players").doc(ALICE_UID).collection("cars").doc("apex_gtr").set(
      sampleCar(ALICE_UID, "apex_gtr", created)
    )
  );
  await assertFails(
    apexRoot(bobDb).collection("players").doc(ALICE_UID).collection("cars").get()
  );

  await assertSucceeds(
    apexRoot(aliceDb).collection("players").doc(ALICE_UID).collection("careerResults").doc("ev_neon_1").set({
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
    apexRoot(bobDb).collection("players").doc(ALICE_UID).collection("careerResults").get()
  );
});

test("Online multiplayer room lifecycle works inside /games/apex_blitz/onlineRooms", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const later = new Date(Date.now() - 1000);

  await assertSucceeds(
    apexRoot(aliceDb).collection("onlineRooms").doc("room_1").set({
      roomName: "Neon Sprint",
      hostUid: ALICE_UID,
      hostName: "Alice",
      trackId: "NEON_BAY",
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
    apexRoot(charlieDb).collection("onlineRooms").doc("room_1").collection("racers")
      .where("memberUids", "array-contains", CHARLIE_UID).get()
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
  await assertFails(
    apexRoot(aliceDb).collection("onlineRooms").doc("room_1").update({
      status: "racing",
      startedAt: later,
      updatedAt: later,
    })
  );
});

test("Public leaderboard enforces owner-only writes and public query filter", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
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
    apexRoot(bobDb).collection("leaderboard").where("visibility", "==", "public").get()
  );
  await assertFails(
    apexRoot(bobDb).collection("leaderboard").doc(ALICE_UID).update({
      fans: 999999,
      updatedAt: new Date(Date.now() - 1000),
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

test("anti-cheat rejects inflated credits and immutable raceClaims cannot be updated or deleted", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 30000);
  const later = new Date(Date.now() - 1000);

  await assertSucceeds(
    apexRoot(aliceDb).collection("players").doc(ALICE_UID).set(sampleProfile(ALICE_UID, created))
  );

  // Inflated credits delta (+99999 > +8000) must fail
  await assertFails(
    apexRoot(aliceDb).collection("players").doc(ALICE_UID).update({
      credits: 102499,
      updatedAt: later,
    })
  );

  // Legitimate power-up fields update succeeds
  await assertSucceeds(
    apexRoot(aliceDb).collection("players").doc(ALICE_UID).update({
      unlockedPowerUps: ["REPAIR_KIT", "ARC_VOLT", "MAGMA_TRAP", "AEGIS_SHIELD", "HYPER_SURGE", "CRYO_LOCK"],
      powerUpLevels: { REPAIR_KIT: 2 },
      updatedAt: later,
    })
  );

  const claimRef = apexRoot(aliceDb).collection("players").doc(ALICE_UID).collection("raceClaims").doc("claim_1");
  await assertSucceeds(
    claimRef.set({
      claimId: "claim_1",
      userId: ALICE_UID,
      creditsAwarded: 1200,
      fansAwarded: 800,
      xpAwarded: 400,
      position: 1,
      won: true,
      createdAt: later,
    })
  );
  await assertFails(claimRef.update({ creditsAwarded: 5000 }));
  await assertFails(claimRef.delete());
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


