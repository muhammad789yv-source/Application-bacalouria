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
const SECONDARY_ADMIN_UID = "admin_dev";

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

// Admin identity lives in the admins/{uid} registry now. Rules only let the owner
// manage it, so tests seed it with rules disabled.
async function seedAdminRegistry(entries) {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const adminDb = context.firestore();
    for (const [uid, role] of entries) {
      await adminDb.collection("admins").doc(uid).set({
        uid,
        role,
        addedAt: pastDate(10000),
      });
    }
  });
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
  await assertFails(unauthDb.collection("library_books").where("published", "==", true).get());
});

test("Registry owner manages admins and user accounts", async () => {
  await seedAdminRegistry([
    [OWNER_UID, "OWNER"],
    [SECONDARY_ADMIN_UID, "MODERATOR"],
  ]);
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  // A token carrying a familiar email address now grants nothing on its own.
  const spoofedOwnerDb = testEnv
    .authenticatedContext("spoof_owner", { email: "owner@example.com", email_verified: true })
    .firestore();
  const secondaryAdminDb = testEnv.authenticatedContext(SECONDARY_ADMIN_UID).firestore();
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
      streakDays: 1,
      totalStudyMinutes: 0,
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

  // A matching email claim alone is not an admin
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
      addedBy: OWNER_UID,
      addedAt: created,
    })
  );
  await assertSucceeds(ownerDb.collection("admins").get());
  await assertSucceeds(ownerDb.collection("admins").doc(BOB_UID).delete());
});

test("Student group chat: active post, role spoof blocked, muted blocked, chat lock enforced, owner pins", async () => {
  await seedAdminRegistry([[OWNER_UID, "OWNER"]]);
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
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
  await seedAdminRegistry([[OWNER_UID, "OWNER"]]);
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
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

  // Bob replies and raises replyCount in the same atomic write
  const replyBatch = bobDb.batch();
  replyBatch.set(bobDb.collection("forum_posts").doc("post_1").collection("replies").doc("rep_1"), {
    postId: "post_1",
    authorId: BOB_UID,
    authorName: "نور",
    authorTrack: "علمي رياضة",
    authorRole: "STUDENT",
    text: "ابحث دائماً عن دالة ومشتقتها بجوارها.",
    createdAt: pastDate(5000),
  });
  replyBatch.update(bobDb.collection("forum_posts").doc("post_1"), {
    replyCount: 1,
    lastReplyId: "rep_1",
    updatedAt: pastDate(4000),
  });
  await assertSucceeds(replyBatch.commit());

  // Bob upvotes in a write of its own
  await assertSucceeds(
    bobDb.collection("forum_posts").doc("post_1").update({
      upvotedBy: [BOB_UID],
      updatedAt: pastDate(3500),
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
  await seedAdminRegistry([[OWNER_UID, "OWNER"]]);
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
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

test("AI conversations and messages are strictly owner-scoped", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("ai_conversations").doc("conv_1").set({
      userId: ALICE_UID,
      title: "شرح قانون كيرشوف",
      studyMode: "EXPLAIN",
      messageCount: 2,
      lastMessagePreview: "قانون كيرشوف الأول ينص على حفظ الشحنة",
      pinned: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("ai_conversations").doc("conv_1")
      .collection("messages").doc("m_1").set({
        userId: ALICE_UID,
        fromUser: true,
        text: "اشرح قانون كيرشوف",
        hasImage: false,
        createdAt: created,
      })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("ai_conversations").doc("conv_1")
      .update({ pinned: true, title: "كيرشوف - فيزياء", updatedAt: pastDate(2000) })
  );

  // Bob cannot read, write, or delete Alice's saved chats
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("ai_conversations").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("ai_conversations").doc("conv_1")
      .collection("messages").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("ai_conversations").doc("conv_1").delete()
  );

  // Messages are immutable once created
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("ai_conversations").doc("conv_1")
      .collection("messages").doc("m_1").update({ text: "تعديل" })
  );
});

test("Competitions, question bank, and single official entry leaderboard rules", async () => {
  await seedAdminRegistry([[OWNER_UID, "OWNER"]]);
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  // Student cannot create competitions or upload questions
  await assertFails(
    aliceDb.collection("competitions").doc("comp_1").set({
      title: "مسابقة مزيفة",
      subject: "فيزياء",
      description: "اختبار",
      track: "الكل",
      active: true,
      timeLimitMinutes: 10,
      questionCount: 0,
      createdBy: ALICE_UID,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Primary owner creates an active competition and uploads a question
  await assertSucceeds(
    ownerDb.collection("competitions").doc("comp_1").set({
      title: "تحدي الفيزياء - الأسبوع الأول",
      subject: "فيزياء",
      description: "أسئلة امتحانية سريعة على الفصل الأول",
      track: "علمي علوم",
      active: true,
      timeLimitMinutes: 10,
      questionCount: 1,
      createdBy: OWNER_UID,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    ownerDb.collection("competitions").doc("comp_1").collection("questions").doc("q_1").set({
      competitionId: "comp_1",
      question: "وحدة قياس شدة التيار الكهربي هي؟",
      options: ["الأمبير", "الفولت", "الأوم", "الكولوم"],
      correctIndex: 0,
      explanation: "شدة التيار تقاس بالأمبير (A).",
      points: 10,
      orderIndex: 0,
      createdAt: created,
    })
  );

  // Student cannot upload question
  await assertFails(
    aliceDb.collection("competitions").doc("comp_1").collection("questions").doc("q_bad").set({
      competitionId: "comp_1",
      question: "سؤال غير مصرح به",
      options: ["أ", "ب", "ج", "د"],
      correctIndex: 0,
      explanation: "",
      points: 10,
      orderIndex: 1,
      createdAt: created,
    })
  );

  // Students can query active competitions and read questions
  await assertSucceeds(aliceDb.collection("competitions").where("active", "==", true).get());
  await assertFails(aliceDb.collection("competitions").get());
  await assertSucceeds(aliceDb.collection("competitions").doc("comp_1").collection("questions").get());

  // Alice submits her official entry once
  await assertSucceeds(
    aliceDb.collection("competitions").doc("comp_1").collection("entries").doc(ALICE_UID).set({
      competitionId: "comp_1",
      userId: ALICE_UID,
      displayName: "سارة",
      studentTrack: "علمي علوم",
      score: 1,
      totalQuestions: 1,
      pointsEarned: 10,
      elapsedSeconds: 42,
      createdAt: pastDate(2000),
    })
  );

  // Cannot impersonate Bob or overwrite own entry
  await assertFails(
    aliceDb.collection("competitions").doc("comp_1").collection("entries").doc(BOB_UID).set({
      competitionId: "comp_1",
      userId: BOB_UID,
      displayName: "باسم",
      studentTrack: "علمي علوم",
      score: 1,
      totalQuestions: 1,
      pointsEarned: 10,
      elapsedSeconds: 10,
      createdAt: pastDate(1000),
    })
  );
  await assertFails(
    aliceDb.collection("competitions").doc("comp_1").collection("entries").doc(ALICE_UID).update({
      pointsEarned: 999,
    })
  );

  // Bob can read leaderboard; owner can reset entry
  await assertSucceeds(bobDb.collection("competitions").doc("comp_1").collection("entries").get());
  await assertSucceeds(ownerDb.collection("competitions").doc("comp_1").collection("entries").doc(ALICE_UID).delete());
});

test("PDF Library books and owner-scoped saved bookmarks rules", async () => {
  await seedAdminRegistry([[OWNER_UID, "OWNER"]]);
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  const bookData = {
    title: "ملخص الفيزياء الحديثة الشامل",
    subject: "فيزياء",
    academicYear: "2025/2026",
    grade: "الصف الثالث الثانوي",
    term: "الترم الثاني",
    track: "علمي علوم",
    category: "ملخص",
    description: "شرح مبسط مع أهم مسائل الامتحانات",
    pdfUrl: "https://drive.google.com/uc?export=download&id=abc123",
    coverUrl: "",
    coverTheme: "indigo",
    fileSizeLabel: "14 MB",
    pagesCount: 84,
    published: true,
    downloadCount: 0,
    createdBy: OWNER_UID,
    createdAt: created,
    updatedAt: created,
  };

  // Student cannot create a library book
  await assertFails(
    aliceDb.collection("library_books").doc("book_1").set({ ...bookData, createdBy: ALICE_UID })
  );

  // Owner creates published and unpublished books
  await assertSucceeds(ownerDb.collection("library_books").doc("book_1").set(bookData));
  await assertSucceeds(
    ownerDb.collection("library_books").doc("book_draft").set({
      ...bookData,
      title: "مسودة كتاب كيمياء",
      published: false,
    })
  );

  // Invalid non-https pdfUrl blocked even for admin
  await assertFails(
    ownerDb.collection("library_books").doc("book_bad_url").set({
      ...bookData,
      pdfUrl: "javascript:alert(1)",
    })
  );

  // Student can list published books, cannot list all or read draft
  await assertSucceeds(aliceDb.collection("library_books").where("published", "==", true).get());
  await assertFails(aliceDb.collection("library_books").get());
  await assertFails(aliceDb.collection("library_books").doc("book_draft").get());

  // Student can increment downloadCount by exactly +1
  await assertSucceeds(
    aliceDb.collection("library_books").doc("book_1").update({
      downloadCount: 1,
      updatedAt: pastDate(2000),
    })
  );

  // Student cannot jump downloadCount by +5 or edit title
  await assertFails(
    aliceDb.collection("library_books").doc("book_1").update({
      downloadCount: 6,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    aliceDb.collection("library_books").doc("book_1").update({
      title: "تغيير غير مصرح به",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(aliceDb.collection("library_books").doc("book_1").delete());

  // Saved bookmarks strictly owner-scoped
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("saved_books").doc("book_1").set({
      userId: ALICE_UID,
      bookId: "book_1",
      lastPage: 0,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("saved_books").doc("book_1").update({
      lastPage: 12,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("saved_books").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("saved_books").doc("book_1").delete());

  // Owner can edit and delete library book
  await assertSucceeds(
    ownerDb.collection("library_books").doc("book_1").update({
      term: "المراجعة النهائية",
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(ownerDb.collection("library_books").doc("book_1").delete());
});

test("Forum media attachments validation and email claims granting no admin power", async () => {
  await seedAdminRegistry([[OWNER_UID, "OWNER"]]);
  const ownerUpperDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);

  // The registry is what grants admin, not the email on the token
  await assertSucceeds(ownerUpperDb.collection("users").get());
  const emailClaimDb = testEnv
    .authenticatedContext("email_claim", { email: "Mhmdrmdanalhrbawy03@Gmail.com", email_verified: true })
    .firestore();
  await assertFails(emailClaimDb.collection("users").get());

  // Valid image attachment in group chat
  await assertSucceeds(
    aliceDb.collection("chat_messages").doc("msg_img").set({
      roomId: "general",
      authorId: ALICE_UID,
      authorName: "سلمى",
      authorTrack: "علمي علوم",
      authorRole: "STUDENT",
      text: "📷 صورة مرفقة",
      attachmentType: "IMAGE",
      attachmentName: "physics.jpg",
      attachmentMime: "image/jpeg",
      attachmentBase64: "AAAA",
      attachmentDurationSec: 0,
      pinned: false,
      likedBy: [],
      createdAt: created,
    })
  );

  // Valid voice note attachment in forum reply
  await assertSucceeds(
    aliceDb.collection("forum_posts").doc("post_media").set({
      authorId: ALICE_UID,
      authorName: "سلمى",
      authorTrack: "علمي علوم",
      authorRole: "STUDENT",
      subject: "فيزياء",
      title: "ملخص قانون فاراداي",
      body: "مرفق ملف PDF للشرح المبسط",
      attachmentType: "FILE",
      attachmentName: "faraday.pdf",
      attachmentMime: "application/pdf",
      attachmentUrl: "https://drive.google.com/file/d/abc/view",
      attachmentDurationSec: 0,
      pinned: false,
      solved: false,
      replyCount: 0,
      upvotedBy: [],
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("forum_posts").doc("post_media").collection("replies").doc("rep_audio").set({
      postId: "post_media",
      authorId: ALICE_UID,
      authorName: "سلمى",
      authorTrack: "علمي علوم",
      authorRole: "STUDENT",
      text: "🎙️ تسجيل صوتي",
      attachmentType: "AUDIO",
      attachmentName: "تسجيل صوتي (0:12)",
      attachmentMime: "audio/mp4",
      attachmentBase64: "BBBB",
      attachmentDurationSec: 12,
      createdAt: created,
    })
  );

  // Reject unsafe URL scheme, invalid attachmentType, or oversized base64
  await assertFails(
    aliceDb.collection("chat_messages").doc("msg_bad_url").set({
      roomId: "general",
      authorId: ALICE_UID,
      authorName: "سلمى",
      authorTrack: "علمي علوم",
      authorRole: "STUDENT",
      text: "ملف",
      attachmentType: "FILE",
      attachmentName: "x.pdf",
      attachmentMime: "application/pdf",
      attachmentUrl: "javascript:alert(1)",
      pinned: false,
      likedBy: [],
      createdAt: created,
    })
  );
  await assertFails(
    aliceDb.collection("chat_messages").doc("msg_bad_type").set({
      roomId: "general",
      authorId: ALICE_UID,
      authorName: "سلمى",
      authorTrack: "علمي علوم",
      authorRole: "STUDENT",
      text: "فيديو",
      attachmentType: "VIDEO",
      pinned: false,
      likedBy: [],
      createdAt: created,
    })
  );
  await assertFails(
    aliceDb.collection("chat_messages").doc("msg_too_big").set({
      roomId: "general",
      authorId: ALICE_UID,
      authorName: "سلمى",
      authorTrack: "علمي علوم",
      authorRole: "STUDENT",
      text: "كبير",
      attachmentType: "IMAGE",
      attachmentBase64: "A".repeat(520001),
      pinned: false,
      likedBy: [],
      createdAt: created,
    })
  );
});

test("Chunked file_blobs uploads and direct-uploaded library books/covers", async () => {
  await seedAdminRegistry([[OWNER_UID, "OWNER"]]);
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  // Student can upload a forum FILE blob and its ordered chunk
  await assertSucceeds(
    aliceDb.collection("file_blobs").doc("blob_alice_pdf").set({
      ownerId: ALICE_UID,
      kind: "FILE",
      name: "summary.pdf",
      mime: "application/pdf",
      chunkCount: 2,
      totalBytes: 600000,
      createdAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("file_blobs").doc("blob_alice_pdf").collection("chunks").doc("0").set({
      ownerId: ALICE_UID,
      index: 0,
      data: "AAAA",
      createdAt: created,
    })
  );

  // Bob can read Alice's blob and chunk, cannot write a chunk into Alice's blob, cannot delete
  await assertSucceeds(bobDb.collection("file_blobs").doc("blob_alice_pdf").get());
  await assertSucceeds(bobDb.collection("file_blobs").doc("blob_alice_pdf").collection("chunks").get());
  await assertFails(
    bobDb.collection("file_blobs").doc("blob_alice_pdf").collection("chunks").doc("1").set({
      ownerId: BOB_UID,
      index: 1,
      data: "BBBB",
      createdAt: created,
    })
  );
  await assertFails(bobDb.collection("file_blobs").doc("blob_alice_pdf").delete());
  await assertFails(aliceDb.collection("file_blobs").get());

  // Student cannot upload BOOK_PDF or BOOK_COVER blobs
  await assertFails(
    aliceDb.collection("file_blobs").doc("blob_illegal_book").set({
      ownerId: ALICE_UID,
      kind: "BOOK_PDF",
      name: "book.pdf",
      mime: "application/pdf",
      chunkCount: 1,
      totalBytes: 1000,
      createdAt: created,
    })
  );

  // Owner can upload BOOK_PDF + BOOK_COVER and publish a library_book with empty pdfUrl
  await assertSucceeds(
    ownerDb.collection("file_blobs").doc("blob_book_pdf").set({
      ownerId: OWNER_UID,
      kind: "BOOK_PDF",
      name: "physics.pdf",
      mime: "application/pdf",
      chunkCount: 4,
      totalBytes: 1400000,
      createdAt: created,
    })
  );
  await assertSucceeds(
    ownerDb.collection("library_books").doc("book_uploaded").set({
      title: "كتاب الفيزياء المرفوع مباشرة",
      subject: "فيزياء",
      academicYear: "2025/2026",
      grade: "الصف الثالث الثانوي",
      term: "الترم الأول",
      track: "علمي علوم",
      category: "كتاب",
      description: "مرفوع مباشرة من جهاز المالك",
      pdfUrl: "",
      pdfBlobId: "blob_book_pdf",
      coverUrl: "",
      coverBlobId: "blob_book_cover",
      coverTheme: "indigo",
      fileSizeLabel: "1.4 MB",
      pagesCount: 120,
      published: true,
      downloadCount: 0,
      createdBy: OWNER_UID,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Forum message referencing blobId + sizeBytes + longer audio duration
  await assertSucceeds(
    aliceDb.collection("chat_messages").doc("msg_blob_audio").set({
      roomId: "general",
      authorId: ALICE_UID,
      authorName: "سلمى",
      authorTrack: "علمي علوم",
      authorRole: "STUDENT",
      text: "🎙️ تسجيل صوتي",
      attachmentType: "AUDIO",
      attachmentName: "تسجيل صوتي (2:45)",
      attachmentMime: "audio/mp4",
      attachmentBlobId: "blob_alice_pdf",
      attachmentSizeBytes: 600000,
      attachmentDurationSec: 165,
      pinned: false,
      likedBy: [],
      createdAt: created,
    })
  );
});

test("Study statistics cannot be set by the student who owns the profile", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  const profile = {
    userId: ALICE_UID,
    displayName: "أحمد علي",
    email: "alice@example.com",
    studentTrack: "علمي علوم",
    dailyGoalMinutes: 180,
    examDateEpochDays: 20620,
    streakDays: 1,
    totalStudyMinutes: 0,
    accountStatus: "ACTIVE",
    role: "STUDENT",
    createdAt: created,
    updatedAt: created,
  };
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(profile));

  // A fresh profile cannot start with invented study figures
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      ...profile,
      userId: BOB_UID,
      displayName: "عمر",
      streakDays: 500,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      ...profile,
      userId: BOB_UID,
      displayName: "عمر",
      totalStudyMinutes: 90000,
    })
  );

  // Streak days are not writable by the student at all
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({ streakDays: 400, updatedAt: pastDate(1000) })
  );

  // Study minutes only move by one logged session (max 300) and only upwards
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({ totalStudyMinutes: 90000, updatedAt: pastDate(1000) })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({ totalStudyMinutes: 60, updatedAt: pastDate(1000) })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({ totalStudyMinutes: 5000, updatedAt: pastDate(1000) })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({ totalStudyMinutes: 0, updatedAt: pastDate(1000) })
  );
});

test("A forum reply counter only moves with the reply it counts", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("forum_posts").doc("post_1").set({
      authorId: ALICE_UID,
      authorName: "يوسف",
      authorTrack: "علمي رياضة",
      authorRole: "STUDENT",
      subject: "رياضيات",
      title: "سؤال في التكامل",
      body: "كيف أختار قيمة u؟",
      pinned: false,
      solved: false,
      replyCount: 0,
      upvotedBy: [],
      createdAt: created,
      updatedAt: created,
    })
  );

  // The old hole: bump the counter without replying
  await assertFails(
    bobDb.collection("forum_posts").doc("post_1").update({ replyCount: 5, updatedAt: pastDate(1000) })
  );
  await assertFails(
    bobDb.collection("forum_posts").doc("post_1").update({ replyCount: 1, updatedAt: pastDate(1000) })
  );

  // A real reply and its counter in one batch is accepted
  const replyRef = bobDb.collection("forum_posts").doc("post_1").collection("replies").doc("reply_1");
  const replyPayload = {
    postId: "post_1",
    authorId: BOB_UID,
    authorName: "عمر",
    authorTrack: "أدبي",
    authorRole: "STUDENT",
    text: "جرب التعويض بـ sin x",
    createdAt: pastDate(2000),
  };
  const batch = bobDb.batch();
  batch.set(replyRef, replyPayload);
  batch.update(bobDb.collection("forum_posts").doc("post_1"), {
    replyCount: 1,
    lastReplyId: "reply_1",
    updatedAt: pastDate(1000),
  });
  await assertSucceeds(batch.commit());

  // Replaying an existing reply id does not raise it again
  const replay = bobDb.batch();
  replay.update(bobDb.collection("forum_posts").doc("post_1"), {
    replyCount: 2,
    lastReplyId: "reply_1",
    updatedAt: pastDate(1000),
  });
  await assertFails(replay.commit());

  // Deleting the reply and lowering the counter together is accepted
  const removal = bobDb.batch();
  removal.delete(replyRef);
  removal.update(bobDb.collection("forum_posts").doc("post_1"), {
    replyCount: 0,
    lastReplyId: "reply_1",
    updatedAt: pastDate(1000),
  });
  await assertSucceeds(removal.commit());
});

// ---------------------------------------------------------------------------
// Student challenges: the creator opens a draft with the score, the opponent
// accepts once, friend-only documents stay out of other students' lists.
// ---------------------------------------------------------------------------

function challengeQuestions(count) {
  return Array.from({ length: count }, (_, i) => ({
    question: `سؤال ${i + 1}`,
    options: ["أ", "ب", "ج", "د"],
    correctIndex: 0,
    explanation: "شرح",
    points: 10,
  }));
}

function challengePayload(uid, overrides = {}) {
  const created = pastDate(10000);
  return {
    title: "تحدي التفاضل",
    subject: "رياضيات",
    topic: "التفاضل",
    questionCount: 3,
    timeLimitMinutes: 10,
    pointsPerQuestion: 10,
    createdBy: uid,
    createdByName: "أحمد علي",
    status: "DRAFT",
    visibility: "PUBLIC",
    challengerScore: 0,
    challengerPoints: 0,
    challengerSeconds: 0,
    opponentId: "",
    opponentName: "",
    opponentScore: 0,
    opponentPoints: 0,
    opponentSeconds: 0,
    winnerId: "",
    questions: challengeQuestions(3),
    createdAt: created,
    updatedAt: created,
    ...overrides,
  };
}

test("Student challenge: the creator opens a draft with their score, then an opponent accepts", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // The document is written as a draft as soon as the creator starts playing.
  await assertSucceeds(
    aliceDb.collection("challenges").doc("chal_1").set(challengePayload(ALICE_UID))
  );

  // A draft is not acceptable yet: the opponent's clause needs status OPEN.
  await assertFails(
    bobDb.collection("challenges").doc("chal_1").update({
      opponentId: BOB_UID,
      opponentName: "عمر",
      opponentScore: 1,
      opponentPoints: 10,
      opponentSeconds: 30,
      status: "FINISHED",
      winnerId: BOB_UID,
      updatedAt: pastDate(900),
    })
  );

  // The creator saves the score by turning the draft into an open challenge.
  await assertSucceeds(
    aliceDb.collection("challenges").doc("chal_1").update({
      challengerScore: 3,
      challengerPoints: 30,
      challengerSeconds: 84,
      status: "OPEN",
      updatedAt: pastDate(1000),
    })
  );

  // The same clause cannot rewrite anything else on the document.
  await assertFails(
    aliceDb.collection("challenges").doc("chal_1").update({
      challengerScore: 1,
      visibility: "FRIEND",
      status: "OPEN",
      updatedAt: pastDate(900),
    })
  );
  await assertFails(
    aliceDb.collection("challenges").doc("chal_1").update({
      challengerScore: 1,
      createdBy: BOB_UID,
      status: "OPEN",
      updatedAt: pastDate(900),
    })
  );
  await assertFails(
    aliceDb.collection("challenges").doc("chal_1").update({
      challengerScore: 1,
      questions: challengeQuestions(2),
      status: "OPEN",
      updatedAt: pastDate(900),
    })
  );
  // The creator cannot claim the opponent slot through the score clause.
  await assertFails(
    aliceDb.collection("challenges").doc("chal_1").update({
      opponentId: ALICE_UID,
      status: "OPEN",
      updatedAt: pastDate(900),
    })
  );
  // Once open, the score is fixed: the creator clause only runs from DRAFT.
  await assertFails(
    aliceDb.collection("challenges").doc("chal_1").update({
      challengerScore: 2,
      challengerPoints: 20,
      challengerSeconds: 90,
      status: "OPEN",
      updatedAt: pastDate(800),
    })
  );

  // Another student cannot write the creator's score.
  await assertFails(
    bobDb.collection("challenges").doc("chal_1").update({
      challengerScore: 0,
      challengerPoints: 0,
      challengerSeconds: 0,
      status: "OPEN",
      updatedAt: pastDate(800),
    })
  );

  // The opponent accepts once, and the challenge closes.
  await assertSucceeds(
    bobDb.collection("challenges").doc("chal_1").update({
      opponentId: BOB_UID,
      opponentName: "عمر",
      opponentScore: 2,
      opponentPoints: 20,
      opponentSeconds: 55,
      status: "FINISHED",
      winnerId: ALICE_UID,
      updatedAt: pastDate(500),
    })
  );

  // It cannot be accepted twice.
  await assertFails(
    bobDb.collection("challenges").doc("chal_1").update({
      opponentScore: 3,
      updatedAt: pastDate(400),
    })
  );
});

test("Student challenge: friend-only documents never reach another student's list", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb
      .collection("challenges")
      .doc("chal_public")
      .set(challengePayload(ALICE_UID, { status: "OPEN", challengerScore: 2 }))
  );
  await assertSucceeds(
    aliceDb
      .collection("challenges")
      .doc("chal_friend")
      .set(challengePayload(ALICE_UID, { status: "OPEN", visibility: "FRIEND", challengerScore: 2 }))
  );

  // The public list query other students run returns the public one only.
  const publicForBob = await assertSucceeds(
    bobDb.collection("challenges").where("visibility", "==", "PUBLIC").get()
  );
  const publicIds = publicForBob.docs.map((d) => d.id);
  if (!publicIds.includes("chal_public")) {
    throw new Error("the public challenge is missing from the public list query");
  }
  if (publicIds.includes("chal_friend")) {
    throw new Error("a friend-only challenge leaked into another student's list query");
  }

  // The creator still sees their own friend-only challenge in their list.
  const mine = await assertSucceeds(
    aliceDb.collection("challenges").where("createdBy", "==", ALICE_UID).get()
  );
  if (!mine.docs.map((d) => d.id).includes("chal_friend")) {
    throw new Error("the creator cannot list their own friend-only challenge");
  }

  // And the invite code still opens it.
  await assertSucceeds(bobDb.collection("challenges").doc("chal_friend").get());
});

test("Student challenge: a document written before visibility existed is backfilled, then accepted", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const legacy = challengePayload(ALICE_UID, { status: "OPEN", challengerScore: 2 });
  delete legacy.visibility;
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("challenges").doc("chal_legacy").set(legacy);
  });

  // The invite code still opens it.
  await assertSucceeds(bobDb.collection("challenges").doc("chal_legacy").get());

  // But the accept clause needs visibility on the resulting document, so it fails
  // until the owner backfills it (which is what the client's migration does).
  await assertFails(
    bobDb.collection("challenges").doc("chal_legacy").update({
      opponentId: BOB_UID,
      opponentName: "عمر",
      opponentScore: 1,
      opponentPoints: 10,
      opponentSeconds: 40,
      status: "FINISHED",
      winnerId: BOB_UID,
      updatedAt: pastDate(500),
    })
  );

  await assertSucceeds(
    aliceDb.collection("challenges").doc("chal_legacy").update({
      visibility: "PUBLIC",
      updatedAt: pastDate(400),
    })
  );

  await assertSucceeds(
    bobDb.collection("challenges").doc("chal_legacy").update({
      opponentId: BOB_UID,
      opponentName: "عمر",
      opponentScore: 1,
      opponentPoints: 10,
      opponentSeconds: 40,
      status: "FINISHED",
      winnerId: BOB_UID,
      updatedAt: pastDate(300),
    })
  );
});

test("Student challenge: the creator, the opponent and admins can delete, other students cannot", async () => {
  await seedAdminRegistry([[OWNER_UID, "OWNER"]]);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();

  await assertSucceeds(
    aliceDb
      .collection("challenges")
      .doc("chal_del")
      .set(challengePayload(ALICE_UID, { status: "OPEN", challengerScore: 1 }))
  );
  await assertFails(bobDb.collection("challenges").doc("chal_del").delete());
  await assertSucceeds(aliceDb.collection("challenges").doc("chal_del").delete());

  await assertSucceeds(
    aliceDb
      .collection("challenges")
      .doc("chal_admin")
      .set(challengePayload(ALICE_UID, { status: "OPEN", challengerScore: 1 }))
  );
  await assertSucceeds(ownerDb.collection("challenges").doc("chal_admin").delete());
});
