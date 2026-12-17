package com.example.data

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale
import kotlin.math.roundToInt

class AcademyRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("يجب تسجيل الدخول بحساب Google أولاً.")
    }

    private fun isOwnerAdminEmail(): Boolean {
        val user = auth.currentUser
        return user?.email.equals(ADMIN_OWNER_EMAIL, ignoreCase = true) && user?.isEmailVerified == true
    }

    private fun <T> safeSnapshotsFlow(
        flow: Flow<T>,
        path: String,
        op: OperationType,
        expectedUid: String
    ): Flow<T> = flow.catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
        throw error
    }

    // --- USER PROFILE & PRIVATE PII ---

    fun observeMyProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Unauthorized profile access" }
        val path = "users/$uid"
        emitAll(
            safeSnapshotsFlow(
                db.collection("users").document(uid).snapshots()
                    .map { snap ->
                        if (snap.exists()) {
                            snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        } else null
                    },
                path,
                OperationType.GET,
                uid
            )
        )
    }

    fun observeActiveStudents(): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        val path = "users"
        emitAll(
            safeSnapshotsFlow(
                db.collection("users")
                    .whereEqualTo("status", "active")
                    .whereEqualTo("role", "student")
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.points }
                    },
                path,
                OperationType.LIST,
                uid
            )
        )
    }

    fun observeActiveTeachers(): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        val path = "users"
        emitAll(
            safeSnapshotsFlow(
                db.collection("users")
                    .whereEqualTo("status", "active")
                    .whereEqualTo("role", "teacher")
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedBy { it.displayName }
                    },
                path,
                OperationType.LIST,
                uid
            )
        )
    }

    fun observeAllUsersForAdmin(): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        val path = "users"
        emitAll(
            safeSnapshotsFlow(
                db.collection("users")
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    },
                path,
                OperationType.LIST,
                uid
            )
        )
    }

    suspend fun createProfile(
        displayName: String,
        role: String,
        subject: String,
        gradeLevel: String,
        bio: String
    ): Result<Unit> {
        var docPath = "users"
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim().take(80)
            require(cleanName.isNotEmpty()) { "الاسم مطلوب" }
            require(role in listOf("student", "teacher", "parent")) { "نوع الحساب غير صالح" }

            val code = if (role == "student") {
                "STU-" + uid.takeLast(5).uppercase(Locale.US)
            } else ""

            val userRef = db.collection("users").document(uid)
            docPath = userRef.path
            val privateRef = userRef.collection("private").document("info")

            val userPayload = mapOf(
                "userId" to uid,
                "displayName" to cleanName,
                "role" to role,
                "subject" to subject.trim().take(60),
                "gradeLevel" to gradeLevel.trim().take(60),
                "bio" to bio.trim().take(300),
                "studentCode" to code,
                "linkedStudentUid" to "",
                "points" to 0L,
                "streakDays" to 1L,
                "quizzesCompleted" to 0L,
                "attendanceCount" to 0L,
                "status" to "active",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val privatePayload = mutableMapOf<String, Any>(
                "userId" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            auth.currentUser?.email?.takeIf { it.isNotBlank() }?.let {
                privatePayload["email"] = it.take(200)
            }

            val batch = db.batch()
            batch.set(userRef, userPayload)
            batch.set(privateRef, privatePayload)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun linkParentToStudentCode(studentCodeInput: String): Result<UserProfile> {
        var docPath = "users"
        return try {
            val uid = requireUserId()
            val cleanCode = studentCodeInput.trim().uppercase(Locale.US)
            require(cleanCode.isNotEmpty()) { "أدخل كود الطالب" }

            val query = db.collection("users")
                .whereEqualTo("status", "active")
                .whereEqualTo("studentCode", cleanCode)
                .get()
                .await()

            val student = query.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .firstOrNull()
                ?: return Result.failure(IllegalArgumentException("لم يتم العثور على طالب بهذا الكود"))

            val parentRef = db.collection("users").document(uid)
            docPath = parentRef.path
            parentRef.update(
                mapOf(
                    "linkedStudentUid" to student.userId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(student)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observeLinkedStudent(studentUid: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        if (studentUid.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "users/$studentUid"
        emitAll(
            safeSnapshotsFlow(
                db.collection("users").document(studentUid).snapshots()
                    .map { snap ->
                        if (snap.exists()) {
                            snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        } else null
                    },
                path,
                OperationType.GET,
                uid
            )
        )
    }

    // --- COURSES & LIVE GROUPS ---

    fun observeActiveCourses(): Flow<List<Course>> = flow {
        val uid = requireUserId()
        val path = "courses"
        emitAll(
            safeSnapshotsFlow(
                db.collection("courses")
                    .whereEqualTo("status", "active")
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(Course::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedWith(
                                compareByDescending<Course> { it.liveActive }
                                    .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                            )
                    },
                path,
                OperationType.LIST,
                uid
            )
        )
    }

    suspend fun createCourse(
        teacherName: String,
        title: String,
        subject: String,
        gradeLevel: String,
        description: String,
        freeVolunteer: Boolean,
        sessionPrice: Double,
        monthlyPrice: Double,
        scheduleText: String,
        nextLiveTitle: String,
        nextLiveAtText: String,
        liveStreamUrl: String
    ): Result<String> {
        var docPath = "courses"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(120)
            require(cleanTitle.length >= 2) { "عنوان المجموعة قصير جداً" }

            val docRef = db.collection("courses").document()
            docPath = docRef.path

            val effectiveSessionPrice = if (freeVolunteer) 0.0 else sessionPrice.coerceIn(0.0, 50000.0)
            val effectiveMonthlyPrice = if (freeVolunteer) 0.0 else monthlyPrice.coerceIn(0.0, 100000.0)

            val payload = mapOf(
                "teacherId" to uid,
                "teacherName" to teacherName.trim().ifBlank { "معلم الأكاديمية" }.take(80),
                "title" to cleanTitle,
                "subject" to subject.trim().ifBlank { "الرياضيات" }.take(60),
                "gradeLevel" to gradeLevel.trim().take(60),
                "description" to description.trim().take(500),
                "freeVolunteer" to freeVolunteer,
                "sessionPrice" to effectiveSessionPrice,
                "monthlyPrice" to effectiveMonthlyPrice,
                "scheduleText" to scheduleText.trim().ifBlank { "السبت والثلاثاء 7:00 مساءً" }.take(160),
                "nextLiveTitle" to nextLiveTitle.trim().ifBlank { "حصة التأسيس والمراجعة المباشرة" }.take(160),
                "nextLiveAtText" to nextLiveAtText.trim().ifBlank { "اليوم الساعة 8:00 م" }.take(120),
                "liveActive" to false,
                "liveStreamUrl" to liveStreamUrl.trim().take(500),
                "memberCount" to 0L,
                "status" to "active",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleCourseLive(
        course: Course,
        liveActive: Boolean,
        liveTitle: String,
        liveUrl: String
    ): Result<Unit> {
        var docPath = "courses/${course.id}"
        return try {
            requireUserId()
            require(course.id.isNotBlank())
            val docRef = db.collection("courses").document(course.id)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "liveActive" to liveActive,
                    "nextLiveTitle" to liveTitle.trim().ifBlank { course.nextLiveTitle }.take(160),
                    "liveStreamUrl" to liveUrl.trim().take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- WHATSAPP-LIKE GROUP CHAT MESSAGES ---

    fun observeGroupMessages(courseId: String): Flow<List<GroupMessage>> = flow {
        val uid = requireUserId()
        if (courseId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "courses/$courseId/messages"
        emitAll(
            safeSnapshotsFlow(
                db.collection("courses").document(courseId).collection("messages")
                    .whereEqualTo("status", "active")
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(GroupMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                    },
                path,
                OperationType.LIST,
                uid
            )
        )
    }

    suspend fun sendGroupMessage(
        course: Course,
        senderName: String,
        senderRole: String,
        messageType: String,
        text: String,
        attachmentTitle: String? = null,
        attachmentUrl: String? = null
    ): Result<Unit> {
        var docPath = "courses/${course.id}/messages"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(1000)
            require(cleanText.isNotEmpty()) { "الرسالة فارغة" }
            require(messageType in listOf("text", "video_recording", "study_link", "live_alert"))

            val msgRef = db.collection("courses").document(course.id)
                .collection("messages").document()
            docPath = msgRef.path

            val mappedRole = when (senderRole) {
                "teacher", "student", "admin" -> senderRole
                else -> "student"
            }

            val payload = mutableMapOf<String, Any?>(
                "courseId" to course.id,
                "courseTeacherId" to course.teacherId,
                "senderId" to uid,
                "senderName" to senderName.trim().ifBlank { "عضو" }.take(80),
                "senderRole" to mappedRole,
                "messageType" to messageType,
                "text" to cleanText,
                "attachmentTitle" to attachmentTitle?.trim()?.takeIf { it.isNotEmpty() }?.take(160),
                "attachmentUrl" to attachmentUrl?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
                "status" to "active",
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            msgRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // --- ENROLLMENTS & 30% PLATFORM / 70% TEACHER PAYMENT SPLIT ---

    fun observeMyEnrollments(studentId: String): Flow<List<Enrollment>> = flow {
        val uid = requireUserId()
        check(uid == studentId) { "Unauthorized enrollment query" }
        val path = "enrollments"
        emitAll(
            safeSnapshotsFlow(
                db.collection("enrollments")
                    .whereEqualTo("studentId", uid)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(Enrollment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    },
                path,
                OperationType.LIST,
                uid
            )
        )
    }

    fun observeTeacherTransactions(teacherId: String): Flow<List<TransactionRecord>> = flow {
        val uid = requireUserId()
        check(uid == teacherId) { "Unauthorized teacher transactions query" }
        val path = "transactions"
        emitAll(
            safeSnapshotsFlow(
                db.collection("transactions")
                    .whereEqualTo("teacherId", uid)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(TransactionRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    },
                path,
                OperationType.LIST,
                uid
            )
        )
    }

    fun observeAllTransactionsForAdmin(): Flow<List<TransactionRecord>> = flow {
        val uid = requireUserId()
        val path = "transactions"
        emitAll(
            safeSnapshotsFlow(
                db.collection("transactions")
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(TransactionRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    },
                path,
                OperationType.LIST,
                uid
            )
        )
    }

    suspend fun enrollInCourse(
        course: Course,
        studentName: String,
        planType: String
    ): Result<Unit> {
        var docPath = "enrollments"
        return try {
            val uid = requireUserId()
            require(planType in listOf("free", "per_session", "monthly"))

            val grossAmount = when (planType) {
                "free" -> 0.0
                "per_session" -> course.sessionPrice
                "monthly" -> course.monthlyPrice
                else -> 0.0
            }
            val platformFee = ((grossAmount * PLATFORM_COMMISSION_RATE) * 100.0).roundToInt() / 100.0
            val teacherNet = ((grossAmount - platformFee) * 100.0).roundToInt() / 100.0

            val enrollmentId = "${uid}_${course.id}"
            val enrollmentRef = db.collection("enrollments").document(enrollmentId)
            docPath = enrollmentRef.path

            val existingSnap = enrollmentRef.get().await()
            val batch = db.batch()

            if (!existingSnap.exists()) {
                val enrollPayload = mapOf(
                    "studentId" to uid,
                    "studentName" to studentName.trim().ifBlank { "طالب" }.take(80),
                    "teacherId" to course.teacherId,
                    "teacherName" to course.teacherName,
                    "courseId" to course.id,
                    "courseTitle" to course.title,
                    "subject" to course.subject,
                    "planType" to planType,
                    "paidAmount" to grossAmount,
                    "platformFee" to platformFee,
                    "teacherNet" to teacherNet,
                    "status" to "active",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(enrollmentRef, enrollPayload)

                val courseRef = db.collection("courses").document(course.id)
                batch.update(
                    courseRef,
                    mapOf(
                        "memberCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.update(
                    enrollmentRef,
                    mapOf(
                        "planType" to planType,
                        "paidAmount" to grossAmount,
                        "platformFee" to platformFee,
                        "teacherNet" to teacherNet,
                        "status" to "active",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            if (grossAmount > 0.0 && planType in listOf("per_session", "monthly")) {
                val txRef = db.collection("transactions").document()
                val txPayload = mapOf(
                    "studentId" to uid,
                    "studentName" to studentName.trim().ifBlank { "طالب" }.take(80),
                    "teacherId" to course.teacherId,
                    "teacherName" to course.teacherName,
                    "courseId" to course.id,
                    "courseTitle" to course.title,
                    "planType" to planType,
                    "grossAmount" to grossAmount,
                    "platformCommission" to platformFee,
                    "teacherPayout" to teacherNet,
                    "status" to "completed",
                    "createdAt" to FieldValue.serverTimestamp()
                )
                batch.set(txRef, txPayload)
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordLiveAttendance(userId: String): Result<Unit> {
        var docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            ref.update(
                mapOf(
                    "points" to FieldValue.increment(15L),
                    "attendanceCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- QUIZZES, ATTEMPTS & COMPETITIONS ---

    fun observeActiveQuizzes(): Flow<List<Quiz>> = flow {
        val uid = requireUserId()
        val path = "quizzes"
        emitAll(
            safeSnapshotsFlow(
                db.collection("quizzes")
                    .whereEqualTo("status", "active")
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(Quiz::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    },
                path,
                OperationType.LIST,
                uid
            )
        )
    }

    fun observeAllQuizAttempts(): Flow<List<QuizAttempt>> = flow {
        val uid = requireUserId()
        val path = "quiz_attempts"
        emitAll(
            safeSnapshotsFlow(
                db.collection("quiz_attempts")
                    .whereEqualTo("status", "completed")
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(QuizAttempt::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    },
                path,
                OperationType.LIST,
                uid
            )
        )
    }

    fun observeActiveCompetitions(): Flow<List<Competition>> = flow {
        val uid = requireUserId()
        val path = "competitions"
        emitAll(
            safeSnapshotsFlow(
                db.collection("competitions")
                    .whereEqualTo("status", "active")
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(Competition::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    },
                path,
                OperationType.LIST,
                uid
            )
        )
    }

    suspend fun createQuiz(
        course: Course,
        teacherName: String,
        title: String,
        prizeTitle: String,
        durationMinutes: Long,
        questions: List<QuizQuestionItem>
    ): Result<Unit> {
        var docPath = "quizzes"
        return try {
            val uid = requireUserId()
            require(questions.isNotEmpty() && questions.size <= 20) { "يجب إضافة سؤال واحد على الأقل (حد أقصى 20)" }
            val docRef = db.collection("quizzes").document()
            docPath = docRef.path

            val questionMaps = questions.map { q ->
                mapOf(
                    "question" to q.question.trim(),
                    "options" to q.options.map { it.trim() },
                    "correctIndex" to q.correctIndex.toLong()
                )
            }

            val payload = mapOf(
                "courseId" to course.id,
                "teacherId" to uid,
                "teacherName" to teacherName.trim().ifBlank { course.teacherName }.take(80),
                "subject" to course.subject,
                "title" to title.trim().take(140),
                "prizeTitle" to prizeTitle.trim().ifBlank { "شهادة تفوق + نقاط تصدر" }.take(160),
                "durationMinutes" to durationMinutes.coerceIn(1L, 180L),
                "questionsCount" to questions.size.toLong(),
                "questions" to questionMaps,
                "status" to "active",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitQuizAttempt(
        quiz: Quiz,
        studentName: String,
        score: Int,
        maxScore: Int
    ): Result<Long> {
        var docPath = "quiz_attempts"
        return try {
            val uid = requireUserId()
            val attemptId = "${uid}_${quiz.id}"
            val attemptRef = db.collection("quiz_attempts").document(attemptId)
            docPath = attemptRef.path

            val existing = attemptRef.get().await()
            if (existing.exists()) {
                return Result.failure(IllegalStateException("لقد أتممت هذا الاختبار مسبقاً وتم احتساب نقاطك!"))
            }

            val pointsEarned = (score * 25L + 10L).coerceIn(10L, 1000L)
            val attemptPayload = mapOf(
                "quizId" to quiz.id,
                "quizTitle" to quiz.title,
                "courseId" to quiz.courseId,
                "teacherId" to quiz.teacherId,
                "studentId" to uid,
                "studentName" to studentName.trim().ifBlank { "طالب" }.take(80),
                "subject" to quiz.subject,
                "score" to score.toLong(),
                "maxScore" to maxScore.toLong().coerceAtLeast(1L),
                "pointsEarned" to pointsEarned,
                "status" to "completed",
                "createdAt" to FieldValue.serverTimestamp()
            )

            val userRef = db.collection("users").document(uid)
            val batch = db.batch()
            batch.set(attemptRef, attemptPayload)
            batch.update(
                userRef,
                mapOf(
                    "points" to FieldValue.increment(pointsEarned),
                    "quizzesCompleted" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(pointsEarned)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createCompetition(
        title: String,
        subject: String,
        prizeDescription: String,
        deadlineText: String,
        minPointsRequired: Long
    ): Result<Unit> {
        var docPath = "competitions"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("competitions").document()
            docPath = docRef.path
            val payload = mapOf(
                "title" to title.trim().take(140),
                "subject" to subject.trim().take(60),
                "prizeDescription" to prizeDescription.trim().take(240),
                "deadlineText" to deadlineText.trim().take(100),
                "minPointsRequired" to minPointsRequired.coerceIn(0L, 1000000L),
                "createdBy" to uid,
                "status" to "active",
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // --- ADMIN MODERATION (EXCLUDE / SUSPEND / DELETE TEACHERS, STUDENTS & COURSES) ---

    suspend fun adminSetUserStatus(targetUserId: String, newStatus: String): Result<Unit> {
        var docPath = "users/$targetUserId"
        return try {
            requireUserId()
            check(isOwnerAdminEmail()) { "هذه الصلاحية مخصصة لمدير المنصة فقط" }
            require(newStatus in listOf("active", "suspended"))
            val ref = db.collection("users").document(targetUserId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun adminDeleteUser(targetUserId: String): Result<Unit> {
        var docPath = "users/$targetUserId"
        return try {
            requireUserId()
            check(isOwnerAdminEmail()) { "هذه الصلاحية مخصصة لمدير المنصة فقط" }
            val ref = db.collection("users").document(targetUserId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCourse(courseId: String): Result<Unit> {
        var docPath = "courses/$courseId"
        return try {
            requireUserId()
            val ref = db.collection("courses").document(courseId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
