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
const ADMIN_UID = "admin_harbawi";
const ADMIN_EMAIL = "muhammad789yv@gmail.com";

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

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("lessons").get());
  await assertFails(unauthDb.collection("app_config").doc("live").get());
  await assertFails(unauthDb.collection("public_resources").where("published", "==", true).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("lessons").doc("lesson_1").set({
      userId: ALICE_UID,
      subject: "فيزياء",
      title: "التيار الكهربي",
      unitName: "الفصل الأول",
      priority: "HIGH",
      status: "PENDING",
      estimatedMinutes: 60,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("User profile: owner create, partial update, reject ghost field and cross-user access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "أحمد محمد",
      studentTrack: "علمي علوم",
      dailyGoalMinutes: 180,
      examDateEpochDays: 20620,
      streakDays: 3,
      totalStudyMinutes: 120,
      preferredDarkMode: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update preserving immutable fields
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      dailyGoalMinutes: 240,
      updatedAt: pastDate(1000),
    })
  );

  // Reject cross-user read and write
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ dailyGoalMinutes: 60 }));

  // Reject createdAt tamper
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject ghost field on create
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "سالم",
      studentTrack: "أدبي",
      dailyGoalMinutes: 120,
      examDateEpochDays: 20620,
      streakDays: 0,
      totalStudyMinutes: 0,
      isAdmin: true,
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Backlog lessons: owner CRUD, reject @DocumentId id field, reject cross-user", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("lessons").doc("les_1").set({
      userId: ALICE_UID,
      subject: "رياضيات",
      title: "التفاضل والتكامل",
      unitName: "الوحدة الأولى",
      priority: "HIGH",
      status: "PENDING",
      estimatedMinutes: 90,
      notes: "مراجعة القوانين وحل 15 مسألة",
      createdAt: created,
      updatedAt: created,
    })
  );

  // List own subcollection (including empty for bob)
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("lessons").get());
  await assertSucceeds(bobDb.collection("users").doc(BOB_UID).collection("lessons").get());

  // Cross-user denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("lessons").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("lessons").doc("les_1").get());

  // Partial status update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("lessons").doc("les_1").update({
      status: "COMPLETED",
      updatedAt: pastDate(1000),
    })
  );

  // Reject storing DocumentId 'id' inside body
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("lessons").doc("les_2").set({
      id: "les_2",
      userId: ALICE_UID,
      subject: "كيمياء",
      title: "العناصر الانتقالية",
      unitName: "الباب الأول",
      priority: "MEDIUM",
      status: "PENDING",
      estimatedMinutes: 60,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject invalid priority enum
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("lessons").doc("les_3").set({
      userId: ALICE_UID,
      subject: "كيمياء",
      title: "درس خاطئ",
      unitName: "الباب الأول",
      priority: "URGENT",
      status: "PENDING",
      estimatedMinutes: 60,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("lessons").doc("les_1").delete()
  );
});

test("Schedules and study_sessions: owner CRUD and immutability of sessions", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("schedules").doc("sch_1").set({
      userId: ALICE_UID,
      dayOfWeek: 1,
      startTime: "16:00",
      durationMinutes: 60,
      subject: "أحياء",
      title: "الدعامة في الإنسان",
      status: "PLANNED",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("schedules").doc("sch_1").update({
      status: "DONE",
      updatedAt: pastDate(1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("schedules").get()
  );

  // Study session create succeeds, update denied
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("study_sessions").doc("ses_1").set({
      userId: ALICE_UID,
      subject: "أحياء",
      durationMinutes: 25,
      lessonTitle: "الدعامة في الإنسان",
      createdAt: created,
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("study_sessions").doc("ses_1").update({
      durationMinutes: 200,
    })
  );
});

test("Live app_config: verified admin can write, spoofed/unverified email rejected, students can get only", async () => {
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  const spoofedDb = testEnv
    .authenticatedContext("spoof_999", { email: ADMIN_EMAIL, email_verified: false })
    .firestore();
  const studentDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);

  const configPayload = {
    configVersion: 2,
    bannerTitle: "تحديث مباشر للمناهج",
    bannerMessage: "تم إضافة خطة مراجعة ليلة الامتحان دون الحاجة لتحديث التطبيق.",
    dailyQuote: "النجاح مجموع خطوات صغيرة تتكرر كل يوم.",
    changelogNote: "إصدار سحابي 2.0",
    aiTutorEnabled: true,
    pomodoroEnabled: true,
    maintenanceMode: false,
    updatedBy: "محمد رمضان الحرباوي",
    createdAt: created,
    updatedAt: created,
  };

  // Unverified spoofed admin denied
  await assertFails(spoofedDb.collection("app_config").doc("live").set(configPayload));

  // Regular student denied write
  await assertFails(studentDb.collection("app_config").doc("live").set(configPayload));

  // Verified admin allowed
  await assertSucceeds(adminDb.collection("app_config").doc("live").set(configPayload));

  // Student can read live config doc
  await assertSucceeds(studentDb.collection("app_config").doc("live").get());

  // List on app_config denied
  await assertFails(studentDb.collection("app_config").get());

  // Student cannot update live config
  await assertFails(
    studentDb.collection("app_config").doc("live").update({
      bannerTitle: "Hacked",
      updatedAt: pastDate(500),
    })
  );
});

test("Public resources: admin manages, students query published only", async () => {
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  const studentDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    adminDb.collection("public_resources").doc("res_1").set({
      subject: "فيزياء",
      title: "ملخص قوانين كيرشوف",
      summary: "مراجعة سريعة لقواعد الإشارات والمسارات المغلقة.",
      published: true,
      createdBy: ADMIN_UID,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    adminDb.collection("public_resources").doc("res_draft").set({
      subject: "كيمياء",
      title: "مسودة خاصة",
      summary: "غير منشورة بعد للطلاب.",
      published: false,
      createdBy: ADMIN_UID,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Student filtered query matching rules succeeds
  await assertSucceeds(
    studentDb.collection("public_resources").where("published", "==", true).get()
  );

  // Student unfiltered query fails (rules are not filters!)
  await assertFails(studentDb.collection("public_resources").get());

  // Student cannot get unpublished draft
  await assertFails(studentDb.collection("public_resources").doc("res_draft").get());

  // Admin can list all
  await assertSucceeds(adminDb.collection("public_resources").get());
});
