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
});



