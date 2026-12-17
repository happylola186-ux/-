package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val ADMIN_OWNER_EMAIL = "amm765459@gmail.com"
const val PLATFORM_COMMISSION_RATE = 0.30
const val TEACHER_PAYOUT_RATE = 0.70

val ACADEMY_SUBJECTS = listOf(
    "الكل",
    "الرياضيات",
    "الفيزياء",
    "الكيمياء",
    "الأحياء",
    "اللغة العربية",
    "اللغة الإنجليزية",
    "البرمجة والذكاء الاصطناعي"
)

val GRADE_LEVELS = listOf(
    "المرحلة الابتدائية",
    "المرحلة الإعدادية",
    "الأول الثانوي",
    "الثاني الثانوي",
    "الثالث الثانوي",
    "الجامعة والمهارات"
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val role: String = "student",
    val subject: String = "",
    val gradeLevel: String = "",
    val bio: String = "",
    val studentCode: String = "",
    val linkedStudentUid: String = "",
    val points: Long = 0L,
    val streakDays: Long = 1L,
    val quizzesCompleted: Long = 0L,
    val attendanceCount: Long = 0L,
    val status: String = "active",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Course(
    @DocumentId val id: String = "",
    val teacherId: String = "",
    val teacherName: String = "",
    val title: String = "",
    val subject: String = "",
    val gradeLevel: String = "",
    val description: String = "",
    val freeVolunteer: Boolean = false,
    val sessionPrice: Double = 0.0,
    val monthlyPrice: Double = 0.0,
    val scheduleText: String = "",
    val nextLiveTitle: String = "",
    val nextLiveAtText: String = "",
    val liveActive: Boolean = false,
    val liveStreamUrl: String = "",
    val memberCount: Long = 0L,
    val status: String = "active",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GroupMessage(
    @DocumentId val id: String = "",
    val courseId: String = "",
    val courseTeacherId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderRole: String = "student",
    val messageType: String = "text",
    val text: String = "",
    val attachmentTitle: String = "",
    val attachmentUrl: String = "",
    val status: String = "active",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Enrollment(
    @DocumentId val id: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val teacherId: String = "",
    val teacherName: String = "",
    val courseId: String = "",
    val courseTitle: String = "",
    val subject: String = "",
    val planType: String = "free",
    val paidAmount: Double = 0.0,
    val platformFee: Double = 0.0,
    val teacherNet: Double = 0.0,
    val status: String = "active",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TransactionRecord(
    @DocumentId val id: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val teacherId: String = "",
    val teacherName: String = "",
    val courseId: String = "",
    val courseTitle: String = "",
    val planType: String = "per_session",
    val grossAmount: Double = 0.0,
    val platformCommission: Double = 0.0,
    val teacherPayout: Double = 0.0,
    val status: String = "completed",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class QuizQuestionItem(
    val question: String = "",
    val options: List<String> = emptyList(),
    val correctIndex: Int = 0
)

@Keep
@IgnoreExtraProperties
data class Quiz(
    @DocumentId val id: String = "",
    val courseId: String = "",
    val teacherId: String = "",
    val teacherName: String = "",
    val subject: String = "",
    val title: String = "",
    val prizeTitle: String = "",
    val durationMinutes: Long = 10L,
    val questionsCount: Long = 0L,
    val questions: List<Map<String, Any>> = emptyList(),
    val status: String = "active",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedQuestions(): List<QuizQuestionItem> = questions.map { raw ->
        val qText = raw["question"] as? String ?: ""
        val opts = (raw["options"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        val correct = (raw["correctIndex"] as? Number)?.toInt() ?: 0
        QuizQuestionItem(question = qText, options = opts, correctIndex = correct)
    }
}

@Keep
@IgnoreExtraProperties
data class QuizAttempt(
    @DocumentId val id: String = "",
    val quizId: String = "",
    val quizTitle: String = "",
    val courseId: String = "",
    val teacherId: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val subject: String = "",
    val score: Long = 0L,
    val maxScore: Long = 1L,
    val pointsEarned: Long = 0L,
    val status: String = "completed",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Competition(
    @DocumentId val id: String = "",
    val title: String = "",
    val subject: String = "",
    val prizeDescription: String = "",
    val deadlineText: String = "",
    val minPointsRequired: Long = 0L,
    val createdBy: String = "",
    val status: String = "active",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class SubjectRankEntry(
    val studentId: String,
    val studentName: String,
    val subject: String,
    val totalPoints: Long,
    val quizzesCount: Int,
    val averagePercentage: Int
)
