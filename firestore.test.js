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
const OWNER_UID = "owner_harbawi";
const OWNER_EMAIL = "mhmdrmdanalhrbawy03@gmail.com";
const SECONDARY_ADMIN_UID = "admin_dev";
const SECONDARY_ADMIN_EMAIL = "muhammad789yv@gmail.com";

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
  await assertFails(unauthDb.collection("users").get());
  await assertFails(unauthDb.collection("app_config").doc("live").get());
  await assertFails(unauthDb.collection("public_resources").where("published", "==", true).get());
  await assertFails(unauthDb.collection("chat_messages").get());
  await assertFails(unauthDb.collection("forum_posts").get());
  await assertFails(unauthDb.collection("forum_reports").get());
});

test("Primary owner mhmdrmdanalhrbawy03@gmail.com manages admins and user accounts", async () => {
  const ownerDb = testEnv
    .authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true })
    .firestore();
  const spoofedOwnerDb = testEnv
    .authenticatedContext("spoof_owner", { email: OWNER_EMAIL, email_verified: false })
    .firestore();
  const secondaryAdminDb = testEnv
    .authenticatedContext(SECONDARY_ADMIN_UID, { email: SECONDARY_ADMIN_EMAIL, email_verified: true })
    .firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);

  // Alice creates her student profile
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "أحمد علي",
      email: "alice@example.com",
      studentTrack: "علمي علوم",
      dailyGoalMinutes: 180,
      examDateEpochDays: 20620,
      streakDays: 2,
      totalStudyMinutes: 60,
      accountStatus: "ACTIVE",
      role: "STUDENT",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Student cannot list all users or self-promote or self-mute
  await assertFails(aliceDb.collection("users").get());
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).update({ role: "OWNER", updatedAt: pastDate(1000) }));
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).update({ accountStatus: "BANNED", updatedAt: pastDate(1000) }));

  // Spoofed unverified owner denied
  await assertFails(spoofedOwnerDb.collection("users").get());
  await assertFails(
    spoofedOwnerDb.collection("admins").doc(BOB_UID).set({
      uid: BOB_UID,
      email: "bob@example.com",
      addedAt: created,
    })
  );

  // Primary owner can list all users, mute/ban, add admin note, and assign MODERATOR role
  await assertSucceeds(ownerDb.collection("users").get());
  await assertSucceeds(
    ownerDb.collection("users").doc(ALICE_UID).update({
      accountStatus: "MUTED",
      role: "MODERATOR",
      adminNote: "تنبيه تجريبي",
      updatedAt: pastDate(1000),
    })
  );

  // Alice cannot unmute herself
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      accountStatus: "ACTIVE",
      updatedAt: pastDate(500),
    })
  );

  // Only primary owner can create/list/delete /admins docs
  await assertFails(
    secondaryAdminDb.collection("admins").doc(BOB_UID).set({
      uid: BOB_UID,
      addedAt: created,
    })
  );
  await assertSucceeds(
    ownerDb.collection("admins").doc(BOB_UID).set({
      uid: BOB_UID,
      email: "bob@example.com",
      displayName: "باسم",
      addedBy: OWNER_EMAIL,
      addedAt: created,
    })
  );
  await assertSucceeds(ownerDb.collection("admins").get());
  await assertSucceeds(ownerDb.collection("admins").doc(BOB_UID).delete());
});

test("Student group chat: active post, role spoof blocked, muted blocked, chat lock enforced, owner pins", async () => {
  const ownerDb = testEnv
    .authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true })
    .firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  // Active Alice sends a message
  await assertSucceeds(
    aliceDb.collection("chat_messages").doc("msg_1").set({
      roomId: "general",
      authorId: ALICE_UID,
      authorName: "سارة",
      authorTrack: "علمي علوم",
      authorRole: "STUDENT",
      text: "حد عنده ملخص كيرشوف؟",
      pinned: false,
      likedBy: [],
      createdAt: created,
    })
  );

  // Student cannot spoof OWNER role or pin message on create
  await assertFails(
    aliceDb.collection("chat_messages").doc("msg_spoof").set({
      roomId: "general",
      authorId: ALICE_UID,
      authorName: "سارة",
      authorTrack: "علمي علوم",
      authorRole: "OWNER",
      text: "أنا المالك",
      pinned: false,
      likedBy: [],
      createdAt: created,
    })
  );

  await assertFails(
    aliceDb.collection("chat_messages").doc("msg_pin").set({
      roomId: "general",
      authorId: ALICE_UID,
      authorName: "سارة",
      authorTrack: "علمي علوم",
      authorRole: "STUDENT",
      text: "مثبت",
      pinned: true,
      likedBy: [],
      createdAt: created,
    })
  );

  // Bob can like msg_1 but cannot pin it or delete it
  await assertSucceeds(bobDb.collection("chat_messages").doc("msg_1").update({ likedBy: [BOB_UID] }));
  await assertFails(bobDb.collection("chat_messages").doc("msg_1").update({ pinned: true }));
  await assertFails(bobDb.collection("chat_messages").doc("msg_1").delete());

  // Primary owner can pin msg_1 and send OWNER message
  await assertSucceeds(ownerDb.collection("chat_messages").doc("msg_1").update({ pinned: true }));
  await assertSucceeds(
    ownerDb.collection("chat_messages").doc("msg_owner").set({
      roomId: "general",
      authorId: OWNER_UID,
      authorName: "محمد رمضان الحرباوي",
      authorTrack: "المالك",
      authorRole: "OWNER",
      text: "أهلاً بكم جميعاً في المنتدى!",
      pinned: true,
      likedBy: [],
      createdAt: pastDate(2000),
    })
  );

  // Lock chat via app_config/live -> student blocked, owner allowed
  await assertSucceeds(
    ownerDb.collection("app_config").doc("live").set({
      configVersion: 3,
      bannerTitle: "إشعار",
      bannerMessage: "المحادثة مغلقة مؤقتاً",
      dailyQuote: "ثابر دائماً",
      changelogNote: "تحديث المنتدى",
      aiTutorEnabled: true,
      pomodoroEnabled: true,
      forumEnabled: true,
      chatLocked: true,
      forumWelcomeMessage: "مرحباً بكم",
      maintenanceMode: false,
      forceUpdateEnabled: true,
      minRequiredVersionCode: 2,
      latestVersionName: "1.2",
      updateUrl: "https://example.com/latest.apk",
      updateMessage: "يرجى التحديث الآن للاستمرار.",
      updatedBy: "محمد رمضان الحرباوي",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(
    bobDb.collection("chat_messages").doc("msg_locked").set({
      roomId: "general",
      authorId: BOB_UID,
      authorName: "عمر",
      authorTrack: "أدبي",
      authorRole: "STUDENT",
      text: "محاولة إرسال",
      pinned: false,
      likedBy: [],
      createdAt: pastDate(500),
    })
  );

  await assertSucceeds(
    ownerDb.collection("chat_messages").doc("msg_owner_lock").set({
      roomId: "general",
      authorId: OWNER_UID,
      authorName: "محمد رمضان الحرباوي",
      authorTrack: "المالك",
      authorRole: "OWNER",
      text: "تنبيه أثناء القفل",
      pinned: false,
      likedBy: [],
      createdAt: pastDate(500),
    })
  );

  // Muted user blocked from posting even when chat unlocked
  await assertSucceeds(
    ownerDb.collection("app_config").doc("live").update({
      chatLocked: false,
      updatedAt: pastDate(400),
    })
  );
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "عمر",
      studentTrack: "أدبي",
      dailyGoalMinutes: 120,
      examDateEpochDays: 20620,
      streakDays: 0,
      totalStudyMinutes: 0,
      accountStatus: "ACTIVE",
      role: "STUDENT",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    ownerDb.collection("users").doc(BOB_UID).update({
      accountStatus: "MUTED",
      updatedAt: pastDate(300),
    })
  );
  await assertFails(
    bobDb.collection("chat_messages").doc("msg_muted").set({
      roomId: "general",
      authorId: BOB_UID,
      authorName: "عمر",
      authorTrack: "أدبي",
      authorRole: "STUDENT",
      text: "أنا مكتوم",
      pinned: false,
      likedBy: [],
      createdAt: pastDate(200),
    })
  );
});

test("Forum posts, replies, and UGC reports moderation", async () => {
  const ownerDb = testEnv
    .authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true })
    .firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  // Alice creates a forum post
  await assertSucceeds(
    aliceDb.collection("forum_posts").doc("post_1").set({
      authorId: ALICE_UID,
      authorName: "يوسف",
      authorTrack: "علمي رياضة",
      authorRole: "STUDENT",
      subject: "رياضيات",
      title: "سؤال في التكامل بالتعويض",
      body: "كيف أختار قيمة u في مسائل الدوال المثلثية؟",
      pinned: false,
      solved: false,
      replyCount: 0,
      upvotedBy: [],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Bob replies and increments replyCount
  await assertSucceeds(
    bobDb.collection("forum_posts").doc("post_1").collection("replies").doc("rep_1").set({
      postId: "post_1",
      authorId: BOB_UID,
      authorName: "نور",
      authorTrack: "علمي رياضة",
      authorRole: "STUDENT",
      text: "ابحث دائماً عن دالة ومشتقتها بجوارها.",
      createdAt: pastDate(5000),
    })
  );
  await assertSucceeds(
    bobDb.collection("forum_posts").doc("post_1").update({
      replyCount: 1,
      upvotedBy: [BOB_UID],
      updatedAt: pastDate(4000),
    })
  );

  // Author marks post solved
  await assertSucceeds(
    aliceDb.collection("forum_posts").doc("post_1").update({
      solved: true,
      updatedAt: pastDate(3000),
    })
  );

  // Bob cannot pin post; owner can pin & delete
  await assertFails(bobDb.collection("forum_posts").doc("post_1").update({ pinned: true, updatedAt: pastDate(2000) }));
  await assertSucceeds(ownerDb.collection("forum_posts").doc("post_1").update({ pinned: true, updatedAt: pastDate(2000) }));

  // Alice files a report -> cannot read reports, owner can read & resolve
  await assertSucceeds(
    aliceDb.collection("forum_reports").doc("rpt_1").set({
      reporterId: ALICE_UID,
      reporterName: "يوسف",
      targetType: "POST",
      targetId: "post_1",
      targetAuthorId: BOB_UID,
      targetAuthorName: "نور",
      targetSnippet: "محتوى تجريبي",
      reason: "رسالة غير مناسبة",
      status: "OPEN",
      createdAt: pastDate(2000),
      updatedAt: pastDate(2000),
    })
  );
  await assertFails(aliceDb.collection("forum_reports").get());
  await assertSucceeds(ownerDb.collection("forum_reports").get());
  await assertSucceeds(
    ownerDb.collection("forum_reports").doc("rpt_1").update({
      status: "RESOLVED",
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(ownerDb.collection("forum_posts").doc("post_1").delete());
});

test("Public resources and backlog lessons remain strictly scoped", async () => {
  const ownerDb = testEnv
    .authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true })
    .firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("lessons").doc("les_1").set({
      userId: ALICE_UID,
      subject: "فيزياء",
      title: "التيار الكهربي",
      unitName: "الأول",
      priority: "HIGH",
      status: "PENDING",
      estimatedMinutes: 60,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("lessons").get());

  await assertSucceeds(
    ownerDb.collection("public_resources").doc("res_1").set({
      subject: "فيزياء",
      title: "ملخص",
      summary: "شرح مبسط",
      published: true,
      createdBy: OWNER_UID,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(aliceDb.collection("public_resources").where("published", "==", true).get());
  await assertFails(aliceDb.collection("public_resources").get());
});
