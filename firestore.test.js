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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user cannot read or write user profiles or level progress", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      totalStars: 0,
      solvedCount: 0,
      hintsUsed: 0,
      hapticsEnabled: true,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("levelProgress")
      .get()
  );
});

test("Authenticated owner can create and partially update UserProfile", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Woodworker",
      totalStars: 0,
      solvedCount: 0,
      hintsUsed: 0,
      hapticsEnabled: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      totalStars: 3,
      solvedCount: 1,
      hapticsEnabled: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field & immutable createdAt overwrite & future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      totalStars: 6,
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Authenticated owner can create, list, and update LevelProgress", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const col = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("levelProgress");

  // Empty subcollection list must succeed
  await assertSucceeds(col.get());

  await assertSucceeds(
    col.doc("classic_1").set({
      levelId: "classic_1",
      stars: 3,
      bestMoves: 3,
      completed: true,
      hintsUsedOnBest: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    col.doc("classic_1").update({
      stars: 3,
      bestMoves: 2,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(col.get());

  // Reject mismatched levelId, out-of-range stars, or @DocumentId `id` leakage
  await assertFails(
    col.doc("classic_2").set({
      id: "classic_2",
      levelId: "classic_2",
      stars: 2,
      bestMoves: 4,
      completed: true,
      hintsUsedOnBest: 0,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    col.doc("classic_3").set({
      levelId: "classic_3",
      stars: 5,
      bestMoves: 4,
      completed: true,
      hintsUsedOnBest: 0,
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Cross-user isolation: Alice cannot read or write Bob's profile or progress", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const past = new Date(Date.now() - 10000);
    const db = context.firestore();
    await db.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      totalStars: 9,
      solvedCount: 3,
      hintsUsed: 1,
      hapticsEnabled: true,
      createdAt: past,
      updatedAt: past,
    });
    await db
      .collection("users")
      .doc(BOB_UID)
      .collection("levelProgress")
      .doc("classic_1")
      .set({
        levelId: "classic_1",
        stars: 3,
        bestMoves: 3,
        completed: true,
        hintsUsedOnBest: 0,
        createdAt: past,
        updatedAt: past,
      });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .update({ totalStars: 0, updatedAt: new Date(Date.now() - 1000) })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("levelProgress")
      .get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("levelProgress")
      .doc("classic_1")
      .get()
  );
});
