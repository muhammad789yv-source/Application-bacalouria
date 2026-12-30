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
  await assertFails(unauthDb.collection("library_books").where("published", "==", true).get());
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
      updatedAt: pastDate(4000),
    })
  );
  await assertSucceeds(
    bobDb.collection("forum_posts").doc("post_1").update({
      upvotedBy: [BOB_UID],
      updatedAt: pastDate(3500),
    })
  );
  // Combining replyCount and upvotedBy in one update is intentionally blocked
  await assertFails(
    bobDb.collection("forum_posts").doc("post_1").update({
      replyCount: 2,
      upvotedBy: [],
      updatedAt: pastDate(3200),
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
  const ownerDb = testEnv
    .authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true })
    .firestore();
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
  const ownerDb = testEnv
    .authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true })
    .firestore();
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

test("Forum media attachments validation and case-insensitive owner email", async () => {
  const ownerUpperDb = testEnv
    .authenticatedContext(OWNER_UID, { email: "Mhmdrmdanalhrbawy03@Gmail.com", email_verified: true })
    .firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);

  // Case-insensitive owner check works
  await assertSucceeds(ownerUpperDb.collection("users").get());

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
  const ownerDb = testEnv
    .authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true })
    .firestore();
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

test("Paid course access codes and atomic student course enrollment rules", async () => {
  const ownerDb = testEnv
    .authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true })
    .firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  // Student cannot create or list course codes
  await assertFails(
    aliceDb.collection("course_codes").doc("BAC-FAKE-0001").set({
      code: "BAC-FAKE-0001",
      courseId: "course_math",
      maxUses: 1,
      usedCount: 0,
      usedBy: [],
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(aliceDb.collection("course_codes").get());

  // Owner creates a single-use code for course_math
  await assertSucceeds(
    ownerDb.collection("course_codes").doc("BAC-MATH-2027").set({
      code: "BAC-MATH-2027",
      courseId: "course_math",
      maxUses: 1,
      usedCount: 0,
      usedBy: [],
      active: true,
      note: "دفعة أكتوبر",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Alice can look up exact code she typed, cannot enroll without redeeming code atomically
  await assertSucceeds(aliceDb.collection("course_codes").doc("BAC-MATH-2027").get());
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("course_enrollments").doc("course_math").set({
      userId: ALICE_UID,
      courseId: "course_math",
      codeId: "BAC-MATH-2027",
      code: "BAC-MATH-2027",
      redeemedAt: pastDate(2000),
    })
  );

  // Atomic batch redemption succeeds for Alice
  const aliceBatch = aliceDb.batch();
  aliceBatch.update(aliceDb.collection("course_codes").doc("BAC-MATH-2027"), {
    usedCount: 1,
    usedBy: [ALICE_UID],
    updatedAt: pastDate(2000),
  });
  aliceBatch.set(
    aliceDb.collection("users").doc(ALICE_UID).collection("course_enrollments").doc("course_math"),
    {
      userId: ALICE_UID,
      courseId: "course_math",
      codeId: "BAC-MATH-2027",
      code: "BAC-MATH-2027",
      redeemedAt: pastDate(2000),
    }
  );
  await assertSucceeds(aliceBatch.commit());

  // Bob cannot reuse exhausted code or read Alice's enrollment
  const bobBatch = bobDb.batch();
  bobBatch.update(bobDb.collection("course_codes").doc("BAC-MATH-2027"), {
    usedCount: 2,
    usedBy: [ALICE_UID, BOB_UID],
    updatedAt: pastDate(1000),
  });
  bobBatch.set(
    bobDb.collection("users").doc(BOB_UID).collection("course_enrollments").doc("course_math"),
    {
      userId: BOB_UID,
      courseId: "course_math",
      codeId: "BAC-MATH-2027",
      code: "BAC-MATH-2027",
      redeemedAt: pastDate(1000),
    }
  );
  await assertFails(bobBatch.commit());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("course_enrollments").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("course_enrollments").get());
});

test("Support tickets and messages isolate students while allowing admin replies", async () => {
  const ownerDb = testEnv
    .authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true })
    .firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  // Alice creates a support ticket
  await assertSucceeds(
    aliceDb.collection("support_tickets").doc("tkt_1").set({
      userId: ALICE_UID,
      userName: "سارة",
      userEmail: "sara@example.com",
      subject: "مشكلة في كود كورس الفيزياء",
      category: "CODES",
      status: "OPEN",
      aiSummary: "الكود يظهر غير صالح رغم إدخاله صحيحاً.",
      lastMessagePreview: "أحتاج مساعدة في التفعيل",
      unreadByAdmin: true,
      unreadByUser: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Alice writes USER and AI context messages
  await assertSucceeds(
    aliceDb.collection("support_tickets").doc("tkt_1").collection("messages").doc("m_1").set({
      ticketId: "tkt_1",
      senderId: ALICE_UID,
      senderName: "سارة",
      senderRole: "USER",
      text: "الكود مش شغال",
      createdAt: created,
    })
  );
  // Alice cannot spoof ADMIN role
  await assertFails(
    aliceDb.collection("support_tickets").doc("tkt_1").collection("messages").doc("m_spoof").set({
      ticketId: "tkt_1",
      senderId: ALICE_UID,
      senderName: "الدعم",
      senderRole: "ADMIN",
      text: "تم الحل",
      createdAt: created,
    })
  );

  // Bob cannot read Alice's ticket or list all tickets
  await assertFails(bobDb.collection("support_tickets").doc("tkt_1").get());
  await assertFails(bobDb.collection("support_tickets").doc("tkt_1").collection("messages").get());
  await assertFails(bobDb.collection("support_tickets").get());

  // Admin can list tickets, reply as ADMIN, and resolve
  await assertSucceeds(ownerDb.collection("support_tickets").get());
  await assertSucceeds(
    ownerDb.collection("support_tickets").doc("tkt_1").collection("messages").doc("m_admin").set({
      ticketId: "tkt_1",
      senderId: OWNER_UID,
      senderName: "فريق الدعم الفني",
      senderRole: "ADMIN",
      text: "تم فحص الكود وتفعيله لك الآن.",
      createdAt: pastDate(2000),
    })
  );
  await assertSucceeds(
    ownerDb.collection("support_tickets").doc("tkt_1").update({
      status: "RESOLVED",
      lastMessagePreview: "تم فحص الكود وتفعيله لك الآن.",
      unreadByAdmin: false,
      unreadByUser: true,
      updatedAt: pastDate(2000),
    })
  );
  await assertSucceeds(aliceDb.collection("support_tickets").where("userId", "==", ALICE_UID).get());
  await assertSucceeds(ownerDb.collection("support_tickets").doc("tkt_1").delete());

  // Atomic batch create of ticket + initial USER/AI message (verifies getAfter rule)
  const batch = aliceDb.batch();
  const tktRef = aliceDb.collection("support_tickets").doc("tkt_batch");
  batch.set(tktRef, {
    userId: ALICE_UID,
    userName: "سارة",
    userEmail: "sara@example.com",
    subject: "تذكرة مجمّعة",
    category: "TECHNICAL",
    status: "OPEN",
    aiSummary: "ملخص تلقائي",
    lastMessagePreview: "أحتاج مساعدة",
    unreadByAdmin: true,
    unreadByUser: false,
    createdAt: created,
    updatedAt: created,
  });
  batch.set(tktRef.collection("messages").doc("m_first"), {
    ticketId: "tkt_batch",
    senderId: ALICE_UID,
    senderName: "سارة",
    senderRole: "USER",
    text: "أحتاج مساعدة",
    createdAt: created,
  });
  await assertSucceeds(batch.commit());
});

test("User lastWatched update succeeds on existing profile and is rejected on create", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);
  const lastWatched = {
    videoId: "vid_1",
    title: "الدرس الأول",
    unitId: "unit_1",
    courseId: "course_1",
    coverUrl: "https://example.com/cover.jpg",
    updatedAtMs: Date.now() - 1000,
  };

  // Race before profile exists fails create rules (no merge fallback)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({ lastWatched }, { merge: true })
  );

  // Create profile first, then update lastWatched
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "أحمد علي",
      studentTrack: "علمي علوم",
      dailyGoalMinutes: 180,
      examDateEpochDays: 20620,
      streakDays: 1,
      totalStudyMinutes: 30,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({ lastWatched })
  );
});

test("Courses, video_units, study_videos, coupons, and admin grants", async () => {
  const ownerDb = testEnv
    .authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true })
    .firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertFails(
    aliceDb.collection("courses").doc("course_1").set({ title: "كورس غير مصرح" })
  );
  await assertSucceeds(
    ownerDb.collection("courses").doc("course_1").set({
      title: "كورس الفيزياء",
      subject: "فيزياء",
      description: "شرح كامل",
      coverData: "A".repeat(1000),
      order: 0,
      paid: true,
      priceLabel: "200 ج.م",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    ownerDb.collection("courses").doc("course_big").set({
      title: "غلاف ضخم",
      coverData: "A".repeat(550001),
    })
  );
  await assertSucceeds(
    ownerDb.collection("video_units").doc("unit_1").set({
      title: "الوحدة الأولى",
      subject: "فيزياء",
      courseId: "course_1",
      order: 0,
      updatedAt: created,
    })
  );
  await assertSucceeds(aliceDb.collection("courses").get());
  await assertSucceeds(aliceDb.collection("video_units").get());

  await assertSucceeds(
    ownerDb.collection("study_videos").doc("vid_1").set({
      title: "شرح قانون أوم",
      subject: "فيزياء",
      grade: "ثالثة ثانوي",
      term: "الترم الأول",
      description: "شرح مبسط",
      sourceType: "YOUTUBE",
      videoUrl: "https://youtube.com/watch?v=abc123",
      youtubeId: "abc123",
      durationLabel: "15:00",
      published: true,
      viewsCount: 0,
      likedBy: [],
      unitId: "unit_1",
      order: 0,
      createdBy: OWNER_UID,
      createdByName: "المالك",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("study_videos").where("published", "==", true).get()
  );
  await assertSucceeds(
    aliceDb.collection("study_videos").doc("vid_1").update({
      viewsCount: 1,
      updatedAt: pastDate(2000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("study_videos").doc("vid_1").update({
      likedBy: [ALICE_UID],
      updatedAt: pastDate(1500),
    })
  );
  await assertFails(
    aliceDb.collection("study_videos").doc("vid_student_pub").set({
      title: "فيديو طالب",
      subject: "فيزياء",
      grade: "ثالثة ثانوي",
      term: "الترم الأول",
      description: "",
      sourceType: "YOUTUBE",
      videoUrl: "https://youtube.com/watch?v=xyz789",
      durationLabel: "05:00",
      published: true,
      viewsCount: 0,
      likedBy: [],
      createdBy: ALICE_UID,
      createdByName: "أحمد",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    ownerDb.collection("course_coupons").doc("FREE100").set({
      code: "FREE100",
      courseId: "course_1",
      discountType: "PERCENT",
      discountValue: 100,
      maxUses: 1,
      usedCount: 0,
      usedBy: [],
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );
  const couponBatch = aliceDb.batch();
  couponBatch.update(aliceDb.collection("course_coupons").doc("FREE100"), {
    usedCount: 1,
    usedBy: [ALICE_UID],
    updatedAt: pastDate(1000),
  });
  couponBatch.set(
    aliceDb.collection("users").doc(ALICE_UID).collection("course_enrollments").doc("course_1"),
    {
      userId: ALICE_UID,
      courseId: "course_1",
      codeId: "FREE100",
      code: "FREE100",
      grantType: "COUPON_100",
      redeemedAt: pastDate(1000),
    }
  );
  await assertSucceeds(couponBatch.commit());

  await assertFails(bobDb.collection("course_grants").get());
  await assertSucceeds(
    ownerDb.collection("course_grants").doc("grant_1").set({
      courseId: "course_1",
      userId: BOB_UID,
      userName: "عمر",
      note: "منحة",
      grantedAt: created,
    })
  );
  await assertSucceeds(ownerDb.collection("course_grants").get());
});

test("Saved notes, daily plans, and PRIVATE_NOTE blob + chunk owner isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ownerDb = testEnv
    .authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true })
    .firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("daily_plans").doc("20600").set({
      epochDay: 20600,
      headline: "خطة اليوم",
      tip: "ابدأ بالفيزياء",
      tasks: ["مراجعة الفصل الأول"],
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("daily_plans").get());

  await assertSucceeds(
    aliceDb.collection("file_blobs").doc("priv_blob_1").set({
      ownerId: ALICE_UID,
      kind: "PRIVATE_NOTE_IMAGE",
      name: "secret.jpg",
      mime: "image/jpeg",
      chunkCount: 1,
      totalBytes: 2048,
      createdAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("file_blobs").doc("priv_blob_1").collection("chunks").doc("0").set({
      ownerId: ALICE_UID,
      index: 0,
      data: "AAAA",
      createdAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection("file_blobs").doc("priv_blob_1").get());
  await assertSucceeds(aliceDb.collection("file_blobs").doc("priv_blob_1").collection("chunks").doc("0").get());
  await assertSucceeds(ownerDb.collection("file_blobs").doc("priv_blob_1").collection("chunks").get());
  await assertFails(bobDb.collection("file_blobs").doc("priv_blob_1").get());
  await assertFails(bobDb.collection("file_blobs").doc("priv_blob_1").collection("chunks").doc("0").get());
  await assertFails(bobDb.collection("file_blobs").doc("priv_blob_1").collection("chunks").get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("saved_notes").doc("note_1").set({
      userId: ALICE_UID,
      type: "IMAGE",
      title: "ملاحظة خاصة",
      body: "قانون فاراداي",
      subject: "فيزياء",
      mediaBlobId: "priv_blob_1",
      pinned: false,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("saved_notes").get());
});

test("Announcements channel: admin posts, student reacts/comments, negative count blocked", async () => {
  const ownerDb = testEnv
    .authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true })
    .firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);

  await assertFails(
    aliceDb.collection("announcements").doc("ann_bad").set({
      authorId: ALICE_UID,
      authorName: "أحمد",
      authorRole: "OWNER",
      category: "GENERAL",
      text: "غير مصرح",
      pinned: false,
      commentCount: 0,
      reactHeart: [],
      reactFire: [],
      reactLike: [],
      reactClap: [],
      reactParty: [],
      reactWow: [],
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    ownerDb.collection("announcements").doc("ann_1").set({
      authorId: OWNER_UID,
      authorName: "محمد رمضان الحرباوي",
      authorRole: "OWNER",
      category: "IMPORTANT",
      text: "تحديث جديد متاح الآن!",
      pinned: true,
      commentCount: 0,
      reactHeart: [],
      reactFire: [],
      reactLike: [],
      reactClap: [],
      reactParty: [],
      reactWow: [],
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("announcements").doc("ann_1").update({ reactHeart: [ALICE_UID] })
  );
  await assertFails(
    aliceDb.collection("announcements").doc("ann_1").update({
      commentCount: -1,
      updatedAt: pastDate(2000),
    })
  );

  const addBatch = aliceDb.batch();
  addBatch.set(
    aliceDb.collection("announcements").doc("ann_1").collection("comments").doc("c_1"),
    {
      postId: "ann_1",
      authorId: ALICE_UID,
      authorName: "أحمد",
      authorTrack: "علمي علوم",
      authorRole: "STUDENT",
      text: "شكراً جزيلاً!",
      createdAt: pastDate(1500),
    }
  );
  addBatch.update(aliceDb.collection("announcements").doc("ann_1"), {
    commentCount: 1,
    updatedAt: pastDate(1500),
  });
  await assertSucceeds(addBatch.commit());

  const delBatch = aliceDb.batch();
  delBatch.delete(aliceDb.collection("announcements").doc("ann_1").collection("comments").doc("c_1"));
  delBatch.update(aliceDb.collection("announcements").doc("ann_1"), {
    commentCount: 0,
    updatedAt: pastDate(1000),
  });
  await assertSucceeds(delBatch.commit());
});

test("Challenges lifecycle: DRAFT -> OPEN -> FINISHED and scoped list queries", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("challenges").doc("ch_1").set({
      title: "تحدي الفيزياء",
      subject: "فيزياء",
      topic: "الفصل الأول",
      questionCount: 2,
      timeLimitMinutes: 5,
      pointsPerQuestion: 10,
      createdBy: ALICE_UID,
      createdByName: "أحمد",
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
      questions: [{ q: "س1" }, { q: "س2" }],
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("challenges").doc("ch_1").update({
      challengerScore: 2,
      challengerPoints: 20,
      challengerSeconds: 45,
      status: "OPEN",
      visibility: "PUBLIC",
      updatedAt: pastDate(3000),
    })
  );

  await assertSucceeds(bobDb.collection("challenges").where("visibility", "==", "PUBLIC").get());
  await assertSucceeds(aliceDb.collection("challenges").where("createdBy", "==", ALICE_UID).get());

  await assertSucceeds(
    bobDb.collection("challenges").doc("ch_1").update({
      opponentId: BOB_UID,
      opponentName: "عمر",
      opponentScore: 1,
      opponentPoints: 10,
      opponentSeconds: 50,
      status: "FINISHED",
      winnerId: ALICE_UID,
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(bobDb.collection("challenges").where("opponentId", "==", BOB_UID).get());
});

test("Live matches arena: 4 teams, codes, questions with image, audience, buzzer, answer, voice, and speaker", async () => {
  const ownerDb = testEnv
    .authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true })
    .firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const carolDb = testEnv.authenticatedContext("carol_789").firestore();
  const created = pastDate(10000);

  const matchRef = ownerDb.collection("live_matches").doc("match_1");
  await assertSucceeds(
    matchRef.set({
      title: "مسابقة العباقرة الكبرى",
      joinCode: "ABC123",
      mode: "TEAM",
      visibility: "PUBLIC",
      status: "LOBBY",
      phase: "WAITING",
      hostId: OWNER_UID,
      hostName: "المالك",
      hostPresent: true,
      roundName: "جولة المعلومات العامة",
      teamAName: "النسور",
      teamBName: "الصقور",
      teamACaptainId: "",
      teamACaptainName: "",
      teamBCaptainId: "",
      teamBCaptainName: "",
      teamAMemberUids: [],
      teamBMemberUids: [],
      teamAMemberNames: [],
      teamBMemberNames: [],
      teamAScore: 0,
      teamBScore: 0,
      teamACorrect: 0,
      teamBCorrect: 0,
      teamAAnswered: 0,
      teamBAnswered: 0,
      teamAStreak: 0,
      teamBStreak: 0,
      teamAAvgMs: 0,
      teamBAvgMs: 0,
      currentQuestionIndex: -1,
      questionCount: 0,
      timerSecondsPerQuestion: 30,
      timerEndsAtMs: 0,
      timerPausedRemainingSec: 0,
      timerRunning: false,
      buzzerOpen: false,
      buzzedTeam: "NONE",
      buzzedByUid: "",
      buzzedByName: "",
      buzzedAtMs: 0,
      teamASelectedOption: -1,
      teamBSelectedOption: -1,
      teamAAnswerTimeMs: 0,
      teamBAnswerTimeMs: 0,
      stealAllowed: true,
      allowLateJoin: true,
      winnerTeam: "NONE",
      voiceEnabled: true,
      voiceMode: "OPEN_STAGE",
      mutedUids: [],
      activeSpeakerUid: "",
      activeSpeakerName: "",
      activeSpeakerRole: "NONE",
      activeSpeakerLevel: 0,
      activeSpeakerUpdatedAtMs: Date.now() - 5000,
      questionOpenedAtMs: 0,
      teamCount: 3,
      maxPlayersPerTeam: 4,
      maxSpectators: 100,
      audienceEnabled: true,
      audienceChatEnabled: true,
      audiencePollActive: false,
      audiencePollQuestionIndex: -1,
      eliminatedOptions: [],
      doublePointsActive: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    ownerDb.collection("live_match_codes").doc("ABC123").set({
      matchId: "match_1",
      visibility: "PUBLIC",
      createdAt: created,
    })
  );
  await assertSucceeds(aliceDb.collection("live_match_codes").doc("ABC123").get());

  await assertSucceeds(
    matchRef.collection("extra_teams").doc("C").set({
      teamKey: "C",
      teamName: "الأسود",
      captainId: "",
      captainName: "",
      memberUids: [],
      memberNames: [],
      score: 0,
      correct: 0,
      answered: 0,
      streak: 0,
      avgMs: 0,
      selectedOption: -1,
      answerTimeMs: 0,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    matchRef.collection("questions").doc("q_1").set({
      matchId: "match_1",
      category: "فيزياء",
      questionType: "MCQ",
      difficulty: "MEDIUM",
      questionText: "ما قيمة المقاومة المكافئة في الدائرة؟",
      options: ["2 أوم", "4 أوم", "6 أوم", "8 أوم"],
      correctIndex: 1,
      oralAnswer: "",
      explanation: "توصيل على التوازي",
      hint: "1/R",
      points: 10,
      timeSeconds: 30,
      orderIndex: 0,
      imageBase64: "AAAA",
      createdAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("live_matches").doc("match_1").update({
      teamAMemberUids: [ALICE_UID],
      teamAMemberNames: ["أحمد"],
      teamACaptainId: ALICE_UID,
      teamACaptainName: "أحمد",
      updatedAt: pastDate(4000),
    })
  );
  await assertSucceeds(
    bobDb.collection("live_matches").doc("match_1").update({
      teamBMemberUids: [BOB_UID],
      teamBMemberNames: ["عمر"],
      teamBCaptainId: BOB_UID,
      teamBCaptainName: "عمر",
      updatedAt: pastDate(3800),
    })
  );
  await assertSucceeds(
    carolDb.collection("live_matches").doc("match_1").collection("extra_teams").doc("C").update({
      memberUids: ["carol_789"],
      memberNames: ["سلمى"],
      captainId: "carol_789",
      captainName: "سلمى",
      updatedAt: pastDate(3600),
    })
  );

  await assertSucceeds(
    matchRef.update({
      status: "LIVE",
      phase: "QUESTION_OPEN",
      buzzerOpen: true,
      currentQuestionIndex: 0,
      questionCount: 1,
      questionOpenedAtMs: Date.now() - 2000,
      timerRunning: true,
      timerEndsAtMs: Date.now() + 28000,
      updatedAt: pastDate(2000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("live_matches").doc("match_1").update({
      phase: "BUZZED",
      buzzedTeam: "A",
      buzzedByUid: ALICE_UID,
      buzzedByName: "أحمد",
      buzzedAtMs: Date.now() - 1500,
      updatedAt: pastDate(1500),
    })
  );
  await assertSucceeds(
    bobDb.collection("live_matches").doc("match_1").update({
      teamBSelectedOption: 1,
      teamBAnswerTimeMs: 1200,
      updatedAt: pastDate(1200),
    })
  );
  await assertSucceeds(
    carolDb.collection("live_matches").doc("match_1").collection("extra_teams").doc("C").update({
      selectedOption: 2,
      answerTimeMs: 1400,
      updatedAt: pastDate(1100),
    })
  );
  await assertSucceeds(
    aliceDb.collection("live_matches").doc("match_1").update({
      activeSpeakerUid: ALICE_UID,
      activeSpeakerName: "أحمد",
      activeSpeakerRole: "TEAM_A",
      activeSpeakerLevel: 65,
      activeSpeakerUpdatedAtMs: Date.now() - 800,
      updatedAt: pastDate(800),
    })
  );
  await assertSucceeds(
    aliceDb.collection("live_matches").doc("match_1").collection("voice_packets").doc("pkt_1").set({
      matchId: "match_1",
      senderId: ALICE_UID,
      senderName: "أحمد",
      senderRole: "TEAM_A",
      seq: 1,
      audioBase64: "AAAA",
      sampleRate: 8000,
      level: 65,
      createdAtMs: Date.now() - 700,
      createdAt: pastDate(700),
    })
  );

  await assertSucceeds(
    carolDb.collection("live_matches").doc("match_1").collection("audience").doc("carol_789").set({
      uid: "carol_789",
      displayName: "سلمى",
      cheeringTeam: "C",
      reaction: "FIRE",
      reactionAtMs: Date.now() - 500,
      pollQuestionIndex: 0,
      pollOption: 1,
      joinedAtMs: Date.now() - 1000,
      lastSeenAtMs: Date.now() - 500,
    })
  );
  await assertSucceeds(
    bobDb.collection("live_matches").doc("match_1").collection("messages").doc("msg_1").set({
      matchId: "match_1",
      senderId: BOB_UID,
      senderName: "عمر",
      senderRole: "SPECTATOR",
      text: "بالتوفيق للجميع!",
      createdAt: pastDate(400),
    })
  );
  await assertFails(
    bobDb.collection("live_matches").doc("match_1").collection("messages").doc("msg_spoof").set({
      matchId: "match_1",
      senderId: BOB_UID,
      senderName: "المالك",
      senderRole: "HOST",
      text: "مزيف",
      createdAt: pastDate(300),
    })
  );
  await assertSucceeds(
    matchRef.collection("events").doc("ev_1").set({
      matchId: "match_1",
      questionId: "q_1",
      questionIndex: 0,
      category: "فيزياء",
      difficulty: "MEDIUM",
      team: "A",
      userId: ALICE_UID,
      userName: "أحمد",
      correct: true,
      pointsDelta: 10,
      responseMs: 1200,
      selectedOption: 1,
      isSteal: false,
      createdAt: pastDate(200),
    })
  );

  await assertSucceeds(
    aliceDb.collection("live_matches").where("visibility", "==", "PUBLIC").get()
  );
  await assertSucceeds(
    carolDb.collection("live_matches").doc("match_1").update({
      activeSpeakerUid: "carol_789",
      activeSpeakerName: "سلمى",
      activeSpeakerRole: "TEAM_C",
      activeSpeakerLevel: 50,
      activeSpeakerUpdatedAtMs: Date.now() - 100,
      updatedAt: pastDate(100),
    })
  );
});

test("Sequential course lock, exams, submissions, and personal exam_results rules", async () => {
  const ownerDb = testEnv
    .authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true })
    .firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(5000);

  // Course supports sequentialLock boolean and rejects invalid types
  await assertSucceeds(
    ownerDb.collection("courses").doc("course_seq_1").set({
      title: "فيزياء متسلسلة",
      subject: "فيزياء",
      order: 0,
      sequentialLock: true,
      createdBy: OWNER_UID,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    ownerDb.collection("courses").doc("course_seq_bad").set({
      title: "خطأ",
      subject: "فيزياء",
      order: 1,
      sequentialLock: "yes",
      createdBy: OWNER_UID,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Only admin can create exams
  const examData = {
    title: "امتحان الفصل الأول",
    subject: "فيزياء",
    description: "اختياري ومقالي",
    courseId: "course_seq_1",
    courseTitle: "فيزياء متسلسلة",
    unitId: "",
    timeLimitMinutes: 30,
    passingPercent: 50,
    allowRetake: true,
    published: true,
    kind: "MIXED",
    questions: [
      {
        id: "q_1",
        type: "MCQ",
        question: "وحدة قياس المقاومة؟",
        options: ["الأوم", "الأمبير", "الفولت", "الوات"],
        correctIndex: 0,
        explanation: "الأوم",
        modelAnswer: "",
        keyPoints: [],
        points: 2,
      },
      {
        id: "q_2",
        type: "ESSAY",
        question: "علل: تزداد المقاومة بزيادة الطول؟",
        options: [],
        correctIndex: 0,
        explanation: "",
        modelAnswer: "لأن العلاقة طردية",
        keyPoints: ["علاقة طردية"],
        points: 5,
      },
    ],
    totalPoints: 7,
    createdBy: OWNER_UID,
    createdByName: "المالك",
    createdAt: created,
    updatedAt: created,
  };

  await assertFails(aliceDb.collection("exams").doc("exam_1").set({ ...examData, createdBy: ALICE_UID }));
  await assertSucceeds(ownerDb.collection("exams").doc("exam_1").set(examData));
  await assertSucceeds(ownerDb.collection("exams").doc("exam_draft").set({ ...examData, published: false }));

  // Students can read/list only published exams
  await assertSucceeds(aliceDb.collection("exams").where("published", "==", true).get());
  await assertFails(aliceDb.collection("exams").get());
  await assertFails(aliceDb.collection("exams").doc("exam_draft").get());
  await assertSucceeds(ownerDb.collection("exams").get());

  // Student submits exam and mirrors summary to users/{uid}/exam_results
  await assertSucceeds(
    aliceDb.collection("exams").doc("exam_1").collection("submissions").doc("sub_1").set({
      examId: "exam_1",
      examTitle: "امتحان الفصل الأول",
      subject: "فيزياء",
      courseId: "course_seq_1",
      courseTitle: "فيزياء متسلسلة",
      userId: ALICE_UID,
      userName: "سارة",
      studentTrack: "علمي علوم",
      answers: [],
      mcqScore: 2,
      mcqMax: 2,
      essayScore: 0,
      essayMax: 5,
      totalScore: 2,
      maxScore: 7,
      percentage: 29,
      gradingStatus: "PENDING_REVIEW",
      overallFeedback: "",
      elapsedSeconds: 180,
      submittedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("exam_results").doc("sub_1").set({
      examId: "exam_1",
      examTitle: "امتحان الفصل الأول",
      subject: "فيزياء",
      courseId: "course_seq_1",
      courseTitle: "فيزياء متسلسلة",
      userId: ALICE_UID,
      mcqScore: 2,
      mcqMax: 2,
      essayScore: 0,
      essayMax: 5,
      totalScore: 2,
      maxScore: 7,
      percentage: 29,
      gradingStatus: "PENDING_REVIEW",
      overallFeedback: "",
      elapsedSeconds: 180,
      submittedAt: pastDate(1000),
    })
  );

  // Other student (Bob) cannot read Alice's submission or exam_results
  await assertFails(bobDb.collection("exams").doc("exam_1").collection("submissions").doc("sub_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("exam_results").get());

  // Student cannot mark own submission as MANUAL_GRADED
  await assertFails(
    aliceDb.collection("exams").doc("exam_1").collection("submissions").doc("sub_1").update({
      gradingStatus: "MANUAL_GRADED",
      essayScore: 5,
      totalScore: 7,
      percentage: 100,
    })
  );

  // Admin can grade submission (MANUAL_GRADED) and sync exam_results summary
  await assertSucceeds(
    ownerDb.collection("exams").doc("exam_1").collection("submissions").doc("sub_1").update({
      gradingStatus: "MANUAL_GRADED",
      essayScore: 4,
      totalScore: 6,
      percentage: 86,
      overallFeedback: "إجابة ممتازة",
      gradedAt: pastDate(500),
    })
  );
  await assertSucceeds(
    ownerDb.collection("users").doc(ALICE_UID).collection("exam_results").doc("sub_1").update({
      gradingStatus: "MANUAL_GRADED",
      essayScore: 4,
      totalScore: 6,
      percentage: 86,
      overallFeedback: "إجابة ممتازة",
      gradedAt: pastDate(500),
    })
  );

  // Forged score exceeding maxScore or mismatched totalPoints is rejected
  await assertFails(
    aliceDb.collection("exams").doc("exam_1").collection("submissions").doc("sub_forged_1").set({
      examId: "exam_1",
      examTitle: "امتحان الفصل الأول",
      userId: ALICE_UID,
      answers: [],
      mcqScore: 2,
      mcqMax: 2,
      essayScore: 100,
      essayMax: 5,
      totalScore: 102,
      maxScore: 7,
      percentage: 100,
      gradingStatus: "AI_GRADED",
      elapsedSeconds: 10,
      submittedAt: pastDate(500),
    })
  );
  await assertFails(
    aliceDb.collection("exams").doc("exam_1").collection("submissions").doc("sub_forged_2").set({
      examId: "exam_1",
      examTitle: "امتحان الفصل الأول",
      userId: ALICE_UID,
      answers: [],
      mcqScore: 1,
      mcqMax: 1,
      essayScore: 0,
      essayMax: 0,
      totalScore: 1,
      maxScore: 1,
      percentage: 100,
      gradingStatus: "AUTO_GRADED",
      elapsedSeconds: 10,
      submittedAt: pastDate(500),
    })
  );

  // Submitting to an unpublished draft exam is rejected
  await assertFails(
    aliceDb.collection("exams").doc("exam_draft").collection("submissions").doc("sub_draft").set({
      examId: "exam_draft",
      examTitle: "مسودة",
      userId: ALICE_UID,
      answers: [],
      mcqScore: 2,
      mcqMax: 2,
      essayScore: 0,
      essayMax: 5,
      totalScore: 2,
      maxScore: 7,
      percentage: 29,
      gradingStatus: "PENDING_REVIEW",
      elapsedSeconds: 10,
      submittedAt: pastDate(500),
    })
  );

  // Forged exam_results entry with broken score arithmetic is rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("exam_results").doc("res_forged").set({
      examId: "exam_1",
      examTitle: "امتحان الفصل الأول",
      userId: ALICE_UID,
      mcqScore: 7,
      mcqMax: 2,
      essayScore: 0,
      essayMax: 5,
      totalScore: 7,
      maxScore: 7,
      percentage: 100,
      gradingStatus: "AUTO_GRADED",
      elapsedSeconds: 5,
      submittedAt: pastDate(500),
    })
  );

  // Admin cannot update exam with empty questions or zero duration
  await assertFails(
    ownerDb.collection("exams").doc("exam_1").update({
      questions: [],
      updatedAt: pastDate(200),
    })
  );
  await assertFails(
    ownerDb.collection("exams").doc("exam_1").update({
      timeLimitMinutes: 0,
      updatedAt: pastDate(200),
    })
  );

  // Course missing required title/subject is rejected even for admin
  await assertFails(
    ownerDb.collection("courses").doc("course_empty").set({
      paid: true,
      updatedAt: pastDate(200),
    })
  );

  // Private course file blob cannot be created by students or read by other students
  await assertFails(
    aliceDb.collection("file_blobs").doc("blob_priv_1").set({
      ownerId: ALICE_UID,
      kind: "PRIVATE_COURSE_FILE",
      name: "secret.pdf",
      mime: "application/pdf",
      chunkCount: 1,
      totalBytes: 1000,
      createdAt: pastDate(200),
    })
  );
  await assertSucceeds(
    ownerDb.collection("file_blobs").doc("blob_priv_owner").set({
      ownerId: OWNER_UID,
      kind: "PRIVATE_COURSE_FILE",
      name: "secret.pdf",
      mime: "application/pdf",
      chunkCount: 1,
      totalBytes: 1000,
      createdAt: pastDate(200),
    })
  );
  await assertSucceeds(
    ownerDb.collection("file_blobs").doc("blob_priv_owner").collection("chunks").doc("0").set({
      ownerId: OWNER_UID,
      index: 0,
      data: "AAAA",
      createdAt: pastDate(200),
    })
  );
  await assertFails(aliceDb.collection("file_blobs").doc("blob_priv_owner").get());
  await assertFails(aliceDb.collection("file_blobs").doc("blob_priv_owner").collection("chunks").doc("0").get());
  await assertSucceeds(ownerDb.collection("file_blobs").doc("blob_priv_owner").collection("chunks").doc("0").get());
});



