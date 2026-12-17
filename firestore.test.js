const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const TEACHER_UID = "teacher_101";
const STUDENT_UID = "student_202";
const OTHER_STUDENT_UID = "student_303";
const ADMIN_UID = "admin_owner";
const ADMIN_EMAIL = "amm765459@gmail.com";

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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("courses").where("status", "==", "active").get());
  await assertFails(unauthDb.collection("users").where("status", "==", "active").get());
});

test("User profile creation prevents role escalation and isolates private PII", async () => {
  const teacherDb = testEnv.authenticatedContext(TEACHER_UID).firestore();
  const studentDb = testEnv.authenticatedContext(STUDENT_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Valid teacher profile create (mirrors AcademyRepository.createProfile)
  await assertSucceeds(
    teacherDb.collection("users").doc(TEACHER_UID).set({
      userId: TEACHER_UID,
      displayName: "أحمد محمود",
      role: "teacher",
      subject: "الرياضيات",
      gradeLevel: "الثالث الثانوي",
      bio: "مدرس رياضيات",
      studentCode: "",
      linkedStudentUid: "",
      points: 0,
      streakDays: 1,
      quizzesCompleted: 0,
      attendanceCount: 0,
      status: "active",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Private PII doc succeeds for owner, fails for other user
  await assertSucceeds(
    teacherDb.collection("users").doc(TEACHER_UID).collection("private").doc("info").set({
      userId: TEACHER_UID,
      email: "teacher@example.com",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    studentDb.collection("users").doc(TEACHER_UID).collection("private").doc("info").get()
  );

  // Reject self-assigned admin role
  await assertFails(
    studentDb.collection("users").doc(STUDENT_UID).set({
      userId: STUDENT_UID,
      displayName: "طالب",
      role: "admin",
      subject: "",
      gradeLevel: "الثالث الثانوي",
      bio: "",
      studentCode: "STU-12345",
      linkedStudentUid: "",
      points: 0,
      streakDays: 1,
      quizzesCompleted: 0,
      attendanceCount: 0,
      status: "active",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject self-updating role or status
  await assertFails(
    teacherDb.collection("users").doc(TEACHER_UID).update({
      role: "student",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Course creation, enrollment with 70/30 transaction, and group messaging enforce rules", async () => {
  const now = new Date(Date.now() - 3000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(TEACHER_UID).set({
      userId: TEACHER_UID,
      displayName: "أحمد محمود",
      role: "teacher",
      subject: "الفيزياء",
      gradeLevel: "الثالث الثانوي",
      bio: "",
      studentCode: "",
      linkedStudentUid: "",
      points: 0,
      streakDays: 1,
      quizzesCompleted: 0,
      attendanceCount: 0,
      status: "active",
      createdAt: now,
      updatedAt: now,
    });
  });

  const teacherDb = testEnv.authenticatedContext(TEACHER_UID).firestore();
  const studentDb = testEnv.authenticatedContext(STUDENT_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_STUDENT_UID).firestore();

  // Teacher creates paid course
  await assertSucceeds(
    teacherDb.collection("courses").doc("course_1").set({
      teacherId: TEACHER_UID,
      teacherName: "أحمد محمود",
      title: "الفيزياء الحديثة",
      subject: "الفيزياء",
      gradeLevel: "الثالث الثانوي",
      description: "شرح مباشر أسبوعي",
      freeVolunteer: false,
      sessionPrice: 50.0,
      monthlyPrice: 180.0,
      scheduleText: "الأحد 7 مساءً",
      nextLiveTitle: "الحصة الأولى",
      nextLiveAtText: "اليوم 7 م",
      liveActive: false,
      liveStreamUrl: "https://meet.google.com/abc",
      memberCount: 0,
      status: "active",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Filtered query succeeds, unfiltered query fails
  await assertSucceeds(studentDb.collection("courses").where("status", "==", "active").get());
  await assertFails(studentDb.collection("courses").get());

  // Student enrolls & records 70/30 transaction
  await assertSucceeds(
    studentDb.collection("enrollments").doc(`${STUDENT_UID}_course_1`).set({
      studentId: STUDENT_UID,
      studentName: "يوسف",
      teacherId: TEACHER_UID,
      teacherName: "أحمد محمود",
      courseId: "course_1",
      courseTitle: "الفيزياء الحديثة",
      subject: "الفيزياء",
      planType: "monthly",
      paidAmount: 180.0,
      platformFee: 54.0,
      teacherNet: 126.0,
      status: "active",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    studentDb.collection("transactions").doc("tx_1").set({
      studentId: STUDENT_UID,
      studentName: "يوسف",
      teacherId: TEACHER_UID,
      teacherName: "أحمد محمود",
      courseId: "course_1",
      courseTitle: "الفيزياء الحديثة",
      planType: "monthly",
      grossAmount: 180.0,
      platformCommission: 54.0,
      teacherPayout: 126.0,
      status: "completed",
      createdAt: now,
    })
  );

  // Teacher can view their transactions; unrelated student cannot
  await assertSucceeds(teacherDb.collection("transactions").where("teacherId", "==", TEACHER_UID).get());
  await assertFails(otherDb.collection("transactions").doc("tx_1").get());

  // Student cannot post video_recording message; teacher can
  await assertFails(
    studentDb.collection("courses").doc("course_1").collection("messages").doc("m1").set({
      courseId: "course_1",
      courseTeacherId: TEACHER_UID,
      senderId: STUDENT_UID,
      senderName: "يوسف",
      senderRole: "student",
      messageType: "video_recording",
      text: "تسجيل مزيف",
      status: "active",
      createdAt: now,
    })
  );
  await assertSucceeds(
    teacherDb.collection("courses").doc("course_1").collection("messages").doc("m2").set({
      courseId: "course_1",
      courseTeacherId: TEACHER_UID,
      senderId: TEACHER_UID,
      senderName: "أحمد محمود",
      senderRole: "teacher",
      messageType: "video_recording",
      text: "تسجيل الحصة الأولى",
      attachmentTitle: "فيديو الشرح",
      attachmentUrl: "https://youtube.com/watch?v=1",
      status: "active",
      createdAt: now,
    })
  );
});

test("Verified platform owner admin can suspend and delete users, non-admins cannot", async () => {
  const now = new Date(Date.now() - 2000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(STUDENT_UID).set({
      userId: STUDENT_UID,
      displayName: "طالب",
      role: "student",
      subject: "",
      gradeLevel: "الثالث الثانوي",
      bio: "",
      studentCode: "STU-12345",
      linkedStudentUid: "",
      points: 50,
      streakDays: 1,
      quizzesCompleted: 1,
      attendanceCount: 1,
      status: "active",
      createdAt: now,
      updatedAt: now,
    });
  });

  const nonAdminDb = testEnv.authenticatedContext(OTHER_STUDENT_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const spoofedAdminDb = testEnv.authenticatedContext("spoof", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();

  await assertFails(nonAdminDb.collection("users").doc(STUDENT_UID).delete());
  await assertFails(spoofedAdminDb.collection("users").doc(STUDENT_UID).delete());

  await assertSucceeds(
    adminDb.collection("users").doc(STUDENT_UID).update({
      status: "suspended",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(adminDb.collection("users").doc(STUDENT_UID).delete());
});
