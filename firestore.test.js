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

function buildSessionPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    name: "Core Binary Session",
    targetName: "libengine.so",
    targetFormat: "ELF64",
    targetSha256: "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
    targetSizeBytes: 65536,
    projectPhase: "IDLE",
    workspaceLabel: "workspace/libengine",
    activeTool: "deep.rs",
    summary: "Initial target loaded",
    reconstructedCode: "",
    buildCheckStatus: "PENDING",
    buildCheckReport: "",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Unauthenticated users cannot read or write sessions, evidence, or settings", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/sessions`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/evidence`).get());
  await assertFails(
    unauthDb
      .collection(`users/${ALICE_UID}/sessions`)
      .doc("sess_1")
      .set(buildSessionPayload(ALICE_UID))
  );
});

test("Owner can create, list, and partially update WorkflowSession", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const sessRef = aliceDb.collection(`users/${ALICE_UID}/sessions`).doc("sess_1");

  await assertSucceeds(sessRef.set(buildSessionPayload(ALICE_UID)));
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/sessions`).get());

  await assertSucceeds(
    sessRef.update({
      projectPhase: "VERIFIED",
      buildCheckStatus: "PASSED",
      buildCheckReport: "All 4 structural checks passed",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Rejects ghost fields, @DocumentId id field, immutable createdAt edits, and future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const sessRef = aliceDb.collection(`users/${ALICE_UID}/sessions`).doc("sess_1");

  // Extra 'id' field must fail
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/sessions`)
      .doc("sess_bad_id")
      .set(buildSessionPayload(ALICE_UID, { id: "sess_bad_id" }))
  );

  // Ghost field must fail
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/sessions`)
      .doc("sess_ghost")
      .set(buildSessionPayload(ALICE_UID, { isAdmin: true }))
  );

  // Future timestamp must fail
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/sessions`)
      .doc("sess_future")
      .set(buildSessionPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  await assertSucceeds(sessRef.set(buildSessionPayload(ALICE_UID)));

  // Immutable createdAt mutation must fail
  await assertFails(
    sessRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Evidence Ledger requires existing parent session and is immutable on update", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Orphaned evidence without parent session must fail
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/evidence`).doc("ev_orphan").set({
      userId: ALICE_UID,
      sessionId: "missing_session",
      toolModule: "deep.rs",
      category: "FORMAT_PARSE",
      title: "ELF Header Parsed",
      detail: "64-bit little endian ELF",
      digest: "abc123",
      severity: "PASS",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Create parent session first
  await assertSucceeds(
    aliceDb
      .collection(`users/${ALICE_UID}/sessions`)
      .doc("sess_1")
      .set(buildSessionPayload(ALICE_UID))
  );

  const evRef = aliceDb.collection(`users/${ALICE_UID}/evidence`).doc("ev_1");
  await assertSucceeds(
    evRef.set({
      userId: ALICE_UID,
      sessionId: "sess_1",
      toolModule: "deep.rs",
      category: "FORMAT_PARSE",
      title: "ELF Header Parsed",
      detail: "64-bit little endian ELF",
      digest: "abc123",
      severity: "PASS",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Ledger entries cannot be mutated after creation
  await assertFails(
    evRef.update({
      detail: "Tampered detail",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Cross-user isolation blocks Bob from reading or modifying Alice data", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb
      .collection(`users/${ALICE_UID}/sessions`)
      .doc("sess_1")
      .set(buildSessionPayload(ALICE_UID))
  );

  await assertFails(bobDb.collection(`users/${ALICE_UID}/sessions`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/sessions`).doc("sess_1").get());
  await assertFails(
    bobDb
      .collection(`users/${ALICE_UID}/sessions`)
      .doc("sess_1")
      .update({ name: "Hijacked", updatedAt: new Date(Date.now() - 1000) })
  );
  await assertFails(bobDb.collection(`users/${ALICE_UID}/sessions`).doc("sess_1").delete());
});

test("WorkbenchSettings validates model allowlist and owner updates", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);
  const settingsRef = aliceDb.collection(`users/${ALICE_UID}/settings`).doc("preferences");

  await assertSucceeds(
    settingsRef.set({
      userId: ALICE_UID,
      preferredModel: "gemini-4-hydrogen",
      thinkingDepth: "LOW",
      renderBackendUrl: "https://forgebench-backend.onrender.com",
      githubRepoSlug: "developer/forgebench",
      autoRecordEvidence: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    settingsRef.update({
      preferredModel: "gemini-3.5-flash-lite",
      thinkingDepth: "MINIMAL",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    settingsRef.update({
      preferredModel: "deprecated-model",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
