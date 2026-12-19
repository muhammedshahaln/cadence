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

test("Unauthenticated users cannot read or write any user collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("activities").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("targets").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("reminders").get());
});

test("User preferences: owner create and update succeed; invalid range and cross-user fail", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 10000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      dailyGoalHours: 8,
      dayStartHour: 6,
      dayEndHour: 22,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      dailyGoalHours: 6,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      dailyGoalHours: 30,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(alice.collection("users").get());
});

test("Activities: owner CRUD, list, partial toggle work; shadow fields, bad dates, and future timestamps fail", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("activities").get());

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("activities").doc("act_1").set({
      userId: ALICE_UID,
      title: "Morning Deep Work",
      notes: "Architecture review",
      dateKey: "2026-12-19",
      hour: 9,
      minute: 0,
      durationMinutes: 90,
      category: "FOCUS",
      completed: false,
      reminderEnabled: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial toggle completion
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("activities").doc("act_1").update({
      completed: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Filtered query matching repository
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("activities").where("dateKey", "==", "2026-12-19").get()
  );

  // Reject immutable createdAt modification
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("activities").doc("act_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject @DocumentId `id` field
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("activities").doc("act_2").set({
      id: "act_2",
      userId: ALICE_UID,
      title: "Invalid ID field",
      notes: "",
      dateKey: "2026-12-19",
      hour: 10,
      minute: 0,
      durationMinutes: 60,
      category: "FOCUS",
      completed: false,
      reminderEnabled: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("activities").doc("act_3").set({
      userId: ALICE_UID,
      title: "Future TS",
      notes: "",
      dateKey: "2026-12-19",
      hour: 11,
      minute: 0,
      durationMinutes: 60,
      category: "FOCUS",
      completed: false,
      reminderEnabled: false,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Cross-user denied
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("activities").doc("act_1").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("activities").doc("act_1").delete());

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("activities").doc("act_1").delete()
  );
});

test("Targets: owner weekly/monthly create & progress update succeed; cross-user and bad horizon fail", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("targets").doc("tgt_1").set({
      userId: ALICE_UID,
      title: "Complete Q4 Design Monograph",
      description: "Final polish and typography audit",
      horizon: "WEEKLY",
      periodKey: "2026-W51",
      category: "STRATEGY",
      progressCurrent: 2,
      progressGoal: 5,
      unit: "milestones",
      completed: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("targets").doc("tgt_1").update({
      progressCurrent: 5,
      completed: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("targets").doc("tgt_2").set({
      userId: ALICE_UID,
      title: "Bad Horizon",
      description: "",
      horizon: "YEARLY",
      periodKey: "2026",
      category: "FOCUS",
      progressCurrent: 0,
      progressGoal: 10,
      unit: "hrs",
      completed: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(bob.collection("users").doc(ALICE_UID).collection("targets").get());
});

test("Reminders: owner create & toggle succeed; oversized repeatDays and cross-user fail", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("reminders").doc("rem_1").set({
      userId: ALICE_UID,
      title: "Evening Reflection",
      note: "Review completed hours and set tomorrow's anchors",
      hour: 20,
      minute: 30,
      enabled: true,
      repeatDays: ["MON", "TUE", "WED", "THU", "FRI"],
      linkedDateKey: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("reminders").doc("rem_1").update({
      enabled: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("reminders").doc("rem_2").set({
      userId: ALICE_UID,
      title: "Too many days",
      note: "",
      hour: 8,
      minute: 0,
      enabled: true,
      repeatDays: ["MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN", "EXTRA"],
      linkedDateKey: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(bob.collection("users").doc(ALICE_UID).collection("reminders").doc("rem_1").get());
});
