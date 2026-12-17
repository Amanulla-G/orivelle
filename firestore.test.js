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

test("Unauthenticated user: cannot read or write any ORIVELLE collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("documents").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("tasks").get());
  await assertFails(unauthDb.collection("circles").get());

  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("tasks").doc("t1").set({
      userId: ALICE_UID,
      title: "Hijack",
      description: "",
      category: "Personal",
      priority: "medium",
      status: "pending",
      recurrence: "none",
      checklist: [],
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("UserProfile: owner create/update succeeds, planTier escalation and future timestamps fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Aarav Sharma",
      email: "aarav@example.com",
      phoneNumber: "+91 98765 43210",
      language: "en-IN",
      timeZone: "Asia/Kolkata",
      themeMode: "system",
      planTier: "free",
      onboardingDone: false,
      notifyTaskReminders: true,
      notifyDeadlines: true,
      notifyProcessing: true,
      storageUsedBytes: 0,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Valid partial update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      onboardingDone: true,
      language: "hi",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject planTier self-escalation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      planTier: "premium",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      language: "en",
      timeZone: "Asia/Kolkata",
      themeMode: "light",
      planTier: "free",
      onboardingDone: false,
      notifyTaskReminders: true,
      notifyDeadlines: true,
      notifyProcessing: true,
      storageUsedBytes: 0,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("LifeVault Documents & ActionSuggestions: owner CRUD works, cross-user denied, terminal suggestion locked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("documents").doc("doc_1").set({
      userId: ALICE_UID,
      title: "Semester Exam Circular",
      category: "Education",
      sourceType: "pdf",
      mimeType: "application/pdf",
      fileSizeBytes: 24500,
      rawText: "Final submission on 25 Dec 2026.",
      aiSummary: "Exam schedule notice.",
      detectedLanguage: "en",
      aiConfidence: 0.94,
      processingStatus: "completed",
      tags: ["college", "exam"],
      favorite: false,
      archived: false,
      extractedDates: ["25 Dec 2026"],
      createdAt: past,
      updatedAt: past,
    })
  );

  // Cross-user read & write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("documents").doc("doc_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("documents").get());

  // Reject extra `id` field (when @DocumentId is used)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("documents").doc("doc_2").set({
      id: "doc_2",
      userId: ALICE_UID,
      title: "Bad ID Doc",
      category: "Personal",
      sourceType: "text",
      mimeType: "text/plain",
      fileSizeBytes: 100,
      rawText: "Hello",
      processingStatus: "completed",
      tags: [],
      favorite: false,
      archived: false,
      extractedDates: [],
      createdAt: past,
      updatedAt: past,
    })
  );

  // Suggestion approval workflow + terminal lock
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("suggestions").doc("sug_1").set({
      userId: ALICE_UID,
      documentId: "doc_1",
      documentTitle: "Semester Exam Circular",
      title: "Submit exam registration form",
      description: "Complete form before deadline",
      actionType: "task",
      proposedDateLabel: "25 Dec 2026",
      proposedDueAtMillis: 1798156800000,
      priority: "high",
      confidence: 0.92,
      status: "pending",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("suggestions").doc("sug_1").update({
      status: "approved",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state ('approved') cannot be mutated afterward
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("suggestions").doc("sug_1").update({
      status: "rejected",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Tasks, Reminders, Notes, Conversations & Notifications: owner scoped and validated", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").set({
      userId: ALICE_UID,
      title: "Renew passport",
      description: "Book PSK slot",
      category: "Travel",
      priority: "high",
      status: "pending",
      dueDateMillis: 1798000000000,
      dueDateLabel: "24 Dec 2026",
      recurrence: "none",
      checklist: ["0|Photocopy Aadhaar", "1|Verify address"],
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").update({
      status: "completed",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // CreatedAt immutability check
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("reminders").doc("rem_1").set({
      userId: ALICE_UID,
      title: "Pay electricity bill",
      message: "BESCOM due",
      triggerAtMillis: 1798000000000,
      triggerDateLabel: "24 Dec 2026, 09:00 IST",
      category: "Household",
      delivered: false,
      enabled: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Owner can edit reminder title, schedule, category, and reset delivered/enabled
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("reminders").doc("rem_1").update({
      title: "Pay BESCOM & Water Bill",
      message: "Updated amount",
      triggerAtMillis: 1798086400000,
      triggerDateLabel: "25 Dec 2026, 09:00 IST",
      category: "Finance",
      delivered: false,
      enabled: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user reminder update denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("reminders").doc("rem_1").update({
      title: "Tampered",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").set({
      userId: ALICE_UID,
      title: "Monthly budget",
      content: "Rent, groceries, SIP",
      category: "Finance",
      pinned: true,
      tags: ["budget"],
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1").set({
      userId: ALICE_UID,
      title: "December Deadlines",
      lastMessagePreview: "What deadlines do I have?",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1")
      .collection("messages").doc("msg_1").set({
        userId: ALICE_UID,
        role: "user",
        text: "What deadlines do I have this month?",
        sourceDocTitles: ["Semester Exam Circular"],
        createdAt: past,
      })
  );

  // Messages are immutable
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1")
      .collection("messages").doc("msg_1").update({ text: "Tampered" })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_1").set({
      userId: ALICE_UID,
      title: "Summary Ready",
      body: "Exam circular processed",
      kind: "processing",
      read: false,
      relatedId: "doc_1",
      createdAt: past,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("notes").get());
});

test("Life Circles: member-scoped queries succeed, unfiltered queries and non-members fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("circles").doc("fam_1").set({
      ownerId: ALICE_UID,
      name: "Family Home",
      description: "Bills and groceries",
      inviteCode: "ORV-4821",
      memberUids: [ALICE_UID, BOB_UID],
      memberLabels: ["Aarav (Owner)", "Bob"],
      createdAt: past,
      updatedAt: past,
    })
  );

  // Aligned filtered query succeeds for member
  await assertSucceeds(
    bobDb.collection("circles").where("memberUids", "array-contains", BOB_UID).get()
  );

  // Unfiltered list query denied
  await assertFails(aliceDb.collection("circles").get());

  // Non-member Charlie denied from Alice's circle & Alice-filtered query
  await assertFails(charlieDb.collection("circles").doc("fam_1").get());
  await assertFails(charlieDb.collection("circles").where("memberUids", "array-contains", ALICE_UID).get());

  // Circle item creation and completion toggle by member Bob
  await assertSucceeds(
    bobDb.collection("circles").doc("fam_1").collection("items").doc("item_1").set({
      circleId: "fam_1",
      ownerId: ALICE_UID,
      createdByUid: BOB_UID,
      memberUids: [ALICE_UID, BOB_UID],
      title: "Pay water bill",
      assignedToLabel: "Bob",
      completed: false,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Owner Alice can toggle completed
  await assertSucceeds(
    aliceDb.collection("circles").doc("fam_1").collection("items").doc("item_1").update({
      completed: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Non-member Charlie cannot read or write circle items
  await assertFails(charlieDb.collection("circles").doc("fam_1").collection("items").get());

  // Non-owner Bob cannot inject or remove another member when leaving, only himself
  await assertFails(
    bobDb.collection("circles").doc("fam_1").update({
      memberUids: [ALICE_UID, CHARLIE_UID],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Non-owner Bob CAN leave cleanly by removing only his own UID
  await assertSucceeds(
    bobDb.collection("circles").doc("fam_1").update({
      memberUids: [ALICE_UID],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Negative storageUsedBytes rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      language: "en-IN",
      timeZone: "Asia/Kolkata",
      themeMode: "system",
      planTier: "free",
      onboardingDone: false,
      notifyTaskReminders: true,
      notifyDeadlines: true,
      notifyProcessing: true,
      storageUsedBytes: -1,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Owner Alice can delete the circle
  await assertSucceeds(aliceDb.collection("circles").doc("fam_1").delete());
});
