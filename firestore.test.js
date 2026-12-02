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

test("Unauthenticated user: cannot read or write solves or lessonProgress", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("solves").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("solves").doc("solve_1").set({
      userId: ALICE_UID,
      timeMillis: 14520,
      penalty: "NONE",
      mode: "VIRTUAL_3D",
      scramble: "R U R' U'",
      moveCount: 42,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("lessonProgress").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("lessonProgress").doc("lbl_cross").set({
      userId: ALICE_UID,
      lessonId: "lbl_cross",
      methodId: "LBL",
      completed: true,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Owner solves: valid create, list, penalty update, delete succeed; invalid payloads fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Valid create matching SolveRecord Kotlin write payload (NO @DocumentId `id` field)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("solves").doc("solve_1").set({
      userId: ALICE_UID,
      timeMillis: 18430,
      penalty: "NONE",
      mode: "VIRTUAL_3D",
      scramble: "R U2 F' L D2 B'",
      moveCount: 54,
      createdAt: created,
      updatedAt: created,
    })
  );

  // List own solves succeeds even with no extra filter on user-scoped subcollection
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("solves").get()
  );

  // Partial update: penalty + updatedAt only
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("solves").doc("solve_1").update({
      penalty: "PLUS_TWO",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable field mutation (timeMillis / createdAt)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("solves").doc("solve_1").update({
      timeMillis: 500,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("solves").doc("solve_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject @DocumentId `id` field on create and ghost fields
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("solves").doc("solve_2").set({
      id: "solve_2",
      userId: ALICE_UID,
      timeMillis: 12000,
      penalty: "NONE",
      mode: "VIRTUAL_3D",
      scramble: "R U",
      moveCount: 20,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp or invalid penalty
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("solves").doc("solve_3").set({
      userId: ALICE_UID,
      timeMillis: 12000,
      penalty: "INVALID",
      mode: "VIRTUAL_3D",
      scramble: "R U",
      moveCount: 20,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("solves").doc("solve_4").set({
      userId: ALICE_UID,
      timeMillis: 12000,
      penalty: "NONE",
      mode: "VIRTUAL_3D",
      scramble: "R U",
      moveCount: 20,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: created,
    })
  );

  // Delete own solve succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("solves").doc("solve_1").delete()
  );
});

test("Owner lessonProgress: create, update completed, list succeed; mismatched lessonId/methodId fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("lessonProgress").doc("lbl_cross").set({
      userId: ALICE_UID,
      lessonId: "lbl_cross",
      methodId: "LBL",
      completed: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("lessonProgress").get()
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("lessonProgress").doc("lbl_cross").update({
      completed: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject lessonId mismatch or invalid methodId
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("lessonProgress").doc("lbl_f2l").set({
      userId: ALICE_UID,
      lessonId: "wrong_id",
      methodId: "LBL",
      completed: true,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("lessonProgress").doc("lbl_bad").set({
      userId: ALICE_UID,
      lessonId: "lbl_bad",
      methodId: "UNKNOWN",
      completed: true,
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Cross-user isolation: Alice cannot read, update, or delete Bob's data", async () => {
  const created = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("users").doc(BOB_UID).collection("solves").doc("bob_solve").set({
      userId: BOB_UID,
      timeMillis: 9980,
      penalty: "NONE",
      mode: "PHYSICAL_TIMER",
      scramble: "F R U2",
      moveCount: 0,
      createdAt: created,
      updatedAt: created,
    });
    await db.collection("users").doc(BOB_UID).collection("lessonProgress").doc("cfop_oll").set({
      userId: BOB_UID,
      lessonId: "cfop_oll",
      methodId: "CFOP",
      completed: true,
      createdAt: created,
      updatedAt: created,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("solves").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("solves").doc("bob_solve").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("solves").doc("bob_solve").update({
      penalty: "DNF",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("solves").doc("bob_solve").delete());

  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("lessonProgress").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("lessonProgress").doc("cfop_oll").update({
      completed: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
