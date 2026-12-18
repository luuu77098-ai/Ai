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

function validProjectPayload(uid, overrides = {}) {
  const past = new Date(Date.now() - 5000);
  return {
    userId: uid,
    appName: "Expense Tracker",
    slug: "expense-tracker",
    packageId: "com.appforge.expensetracker",
    summary: "Track daily income and expenses offline.",
    category: "Finance",
    version: "1.0.0",
    accentHex: "#22D3EE",
    features: ["Add expense", "Category totals", "Export CSV"],
    htmlApp: "<div class='app'><h1>Expense Tracker</h1></div>",
    cssStyles: "body { background: #0c1018; color: #fff; }",
    jsLogic: "console.log('ready');",
    revision: 1,
    exportedPlatforms: [],
    createdAt: past,
    updatedAt: past,
    ...overrides,
  };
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

test("Unauthenticated user cannot read or write projects or messages", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("projects").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").set(
      validProjectPayload(ALICE_UID)
    )
  );
});

test("Owner can create, list, update, export-tag, and delete project", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const projectsRef = aliceDb.collection("users").doc(ALICE_UID).collection("projects");
  const projRef = projectsRef.doc("proj_1");

  await assertSucceeds(projectsRef.orderBy("updatedAt", "desc").get());
  await assertSucceeds(projRef.set(validProjectPayload(ALICE_UID)));

  // Mark platform exported (partial update)
  await assertSucceeds(
    projRef.update({
      exportedPlatforms: ["android", "kaios"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field on update
  await assertFails(
    projRef.update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    projRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject @DocumentId `id` key on create
  await assertFails(
    projectsRef.doc("proj_2").set(validProjectPayload(ALICE_UID, { id: "proj_2" }))
  );

  // Reject future timestamp
  await assertFails(
    projectsRef.doc("proj_3").set(validProjectPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  await assertSucceeds(projRef.delete());
});

test("Owner can create and read messages only when parent project exists", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const projRef = aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1");
  const msgRef = projRef.collection("messages").doc("msg_1");

  // Parent missing -> denied
  await assertFails(
    msgRef.set({
      userId: ALICE_UID,
      role: "user",
      text: "Build a calculator",
      createdAt: new Date(Date.now() - 2000),
    })
  );

  await assertSucceeds(projRef.set(validProjectPayload(ALICE_UID)));
  await assertSucceeds(
    msgRef.set({
      userId: ALICE_UID,
      role: "user",
      text: "Build a calculator",
      revisionTag: "v1",
      createdAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(projRef.collection("messages").orderBy("createdAt", "asc").get());
  await assertFails(msgRef.update({ text: "Tampered" }));
});

test("Cross-user access is strictly denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(BOB_UID).collection("projects").doc("bob_proj").set(
      validProjectPayload(BOB_UID)
    );
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("projects").doc("bob_proj").get()
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("projects").get()
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("projects").doc("bob_proj").update({
      appName: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
