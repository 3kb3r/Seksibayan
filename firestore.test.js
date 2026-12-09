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

test("Unauthenticated user cannot read or write user persona, projects, or sessions", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      aiName: "Koda",
      personaStyle: "Helper",
      preferredLanguages: ["Kotlin"],
      responseLanguage: "Azərbaycan dili",
      autoSpeakReplies: false,
      preferredModelTier: "BALANCED",
      memoryNotes: [],
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("projects").get()
  );
});

test("Owner can create and update UserPersona, while cross-user and shadow fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      aiName: "Koda",
      personaStyle: "Mənim şəxsi senior proqramçı köməkçim",
      preferredLanguages: ["Kotlin", "Python"],
      responseLanguage: "Azərbaycan dili",
      autoSpeakReplies: true,
      preferredModelTier: "BALANCED",
      memoryNotes: ["Clean Architecture istifadə et"],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      aiName: "Koda Pro",
      memoryNotes: ["Clean Architecture istifadə et", "Unit test yaz"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Shadow field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable createdAt mutation rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read/write rejected
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      aiName: "Hacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can manage projects, sessions, and messages; orphan messages fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  // Project create & list
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").set({
      userId: ALICE_UID,
      name: "KodaBackend",
      detectedStack: "Python / FastAPI",
      customRules: "Use Pydantic v2",
      pinnedPaths: ["main.py"],
      fileCount: 12,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").get()
  );

  // Orphan message without existing session fails
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("sessions")
      .doc("missing_sess")
      .collection("messages")
      .doc("msg_1")
      .set({
        userId: ALICE_UID,
        role: "user",
        text: "Salam",
        attachedFileNames: [],
        actions: [],
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Create session then message
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_1").set({
      userId: ALICE_UID,
      title: "FastAPI köməyi",
      projectId: "proj_1",
      lastPreview: "Salam",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("sessions")
      .doc("sess_1")
      .collection("messages")
      .doc("msg_1")
      .set({
        userId: ALICE_UID,
        role: "model",
        text: "Salam! Kömək etməyə hazıram.",
        attachedFileNames: ["main.py"],
        actions: [
          {
            actionId: "act_1",
            type: "FILE_PATCH",
            title: "main.py yenilə",
            description: "Endpoint əlavə et",
            targetPath: "main.py",
            content: "print('ok')",
            deviceIntentType: "",
            intentPayload: "",
            status: "PENDING",
          },
        ],
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Update action status in message
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("sessions")
      .doc("sess_1")
      .collection("messages")
      .doc("msg_1")
      .update({
        actions: [
          {
            actionId: "act_1",
            type: "FILE_PATCH",
            title: "main.py yenilə",
            description: "Endpoint əlavə et",
            targetPath: "main.py",
            content: "print('ok')",
            deviceIntentType: "",
            intentPayload: "",
            status: "APPLIED",
          },
        ],
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // Cross-user list fails
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("sessions").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("sessions")
      .doc("sess_1")
      .collection("messages")
      .get()
  );
});
