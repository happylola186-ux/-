package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AcademyAiRepository
import com.example.data.ADMIN_OWNER_EMAIL
import com.example.data.AcademyRepository
import com.example.data.Competition
import com.example.data.Course
import com.example.data.Enrollment
import com.example.data.GroupMessage
import com.example.data.Quiz
import com.example.data.QuizAttempt
import com.example.data.QuizQuestionItem
import com.example.data.SubjectRankEntry
import com.example.data.TransactionRecord
import com.example.data.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AiUiState {
    data object Idle : AiUiState
    data object Loading : AiUiState
    data class Streaming(val text: String) : AiUiState
    data class Success(val text: String) : AiUiState
    data class Error(val message: String) : AiUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class AcademyViewModel(
    private val repository: AcademyRepository,
    private val aiRepository: AcademyAiRepository,
    val currentUserId: String,
    val currentUserEmail: String
) : ViewModel() {

    val isAdminOwner: Boolean = currentUserEmail.equals(ADMIN_OWNER_EMAIL, ignoreCase = true)

    private fun <T> Flow<T>.toUiStateFlow(
        tag: String,
        fallbackMessage: String
    ): StateFlow<UiState<T>> = this
        .map<T, UiState<T>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "$tag stream error", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: fallbackMessage))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val profileState: StateFlow<UiState<UserProfile?>> =
        repository.observeMyProfile(currentUserId)
            .toUiStateFlow("Profile", "تعذر تحميل الملف الشخصي")

    val coursesState: StateFlow<UiState<List<Course>>> =
        repository.observeActiveCourses()
            .toUiStateFlow("Courses", "تعذر تحميل الحصص والمجموعات")

    val myEnrollmentsState: StateFlow<UiState<List<Enrollment>>> =
        repository.observeMyEnrollments(currentUserId)
            .toUiStateFlow("Enrollments", "تعذر تحميل الاشتراكات")

    val activeStudentsState: StateFlow<UiState<List<UserProfile>>> =
        repository.observeActiveStudents()
            .toUiStateFlow("StudentsLeaderboard", "تعذر تحميل ترتيب الطلاب")

    val activeTeachersState: StateFlow<UiState<List<UserProfile>>> =
        repository.observeActiveTeachers()
            .toUiStateFlow("Teachers", "تعذر تحميل قائمة المعلمين")

    val quizzesState: StateFlow<UiState<List<Quiz>>> =
        repository.observeActiveQuizzes()
            .toUiStateFlow("Quizzes", "تعذر تحميل الاختبارات")

    val quizAttemptsState: StateFlow<UiState<List<QuizAttempt>>> =
        repository.observeAllQuizAttempts()
            .toUiStateFlow("QuizAttempts", "تعذر تحميل نتائج الاختبارات")

    val competitionsState: StateFlow<UiState<List<Competition>>> =
        repository.observeActiveCompetitions()
            .toUiStateFlow("Competitions", "تعذر تحميل المسابقات")

    val teacherTransactionsState: StateFlow<UiState<List<TransactionRecord>>> =
        repository.observeTeacherTransactions(currentUserId)
            .toUiStateFlow("TeacherTransactions", "تعذر تحميل معاملات المعلم")

    val adminUsersState: StateFlow<UiState<List<UserProfile>>> =
        (if (isAdminOwner) repository.observeAllUsersForAdmin() else flowOf(emptyList()))
            .toUiStateFlow("AdminUsers", "تعذر تحميل حسابات المنصة")

    val adminTransactionsState: StateFlow<UiState<List<TransactionRecord>>> =
        (if (isAdminOwner) repository.observeAllTransactionsForAdmin() else flowOf(emptyList()))
            .toUiStateFlow("AdminTransactions", "تعذر تحميل أرباح المنصة")

    val linkedStudentState: StateFlow<UiState<UserProfile?>> =
        profileState.flatMapLatest { state ->
            val linkedUid = (state as? UiState.Success)?.data?.linkedStudentUid.orEmpty()
            if (linkedUid.isBlank()) flowOf(null) else repository.observeLinkedStudent(linkedUid)
        }.toUiStateFlow("LinkedStudent", "تعذر متابعة بيانات الطالب المرتبط")

    private val _selectedCourseId = MutableStateFlow<String?>(null)
    val selectedCourseId: StateFlow<String?> = _selectedCourseId.asStateFlow()

    val selectedCourseMessagesState: StateFlow<UiState<List<GroupMessage>>> =
        _selectedCourseId.flatMapLatest { courseId ->
            if (courseId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeGroupMessages(courseId)
        }.toUiStateFlow("GroupMessages", "تعذر تحميل رسائل المجموعة")

    val subjectLeaderboardMap: StateFlow<Map<String, List<SubjectRankEntry>>> =
        quizAttemptsState.map { state ->
            val attempts = (state as? UiState.Success)?.data.orEmpty()
            attempts.groupBy { it.subject }
                .mapValues { (subject, subjectAttempts) ->
                    subjectAttempts.groupBy { it.studentId }
                        .map { (studentId, studentAttempts) ->
                            val totalPts = studentAttempts.sumOf { it.pointsEarned }
                            val avgPct = if (studentAttempts.isNotEmpty()) {
                                val pctSum = studentAttempts.sumOf {
                                    val max = it.maxScore.coerceAtLeast(1L)
                                    ((it.score * 100.0) / max).toInt()
                                }
                                pctSum / studentAttempts.size
                            } else 0
                            SubjectRankEntry(
                                studentId = studentId,
                                studentName = studentAttempts.firstOrNull()?.studentName ?: "طالب",
                                subject = subject,
                                totalPoints = totalPts,
                                quizzesCount = studentAttempts.size,
                                averagePercentage = avgPct
                            )
                        }
                        .sortedByDescending { it.totalPoints }
                }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyMap()
        )

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _aiStudyState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val aiStudyState: StateFlow<AiUiState> = _aiStudyState.asStateFlow()

    private val _aiQuizLoading = MutableStateFlow(false)
    val aiQuizLoading: StateFlow<Boolean> = _aiQuizLoading.asStateFlow()

    private val _aiQuizError = MutableStateFlow<String?>(null)
    val aiQuizError: StateFlow<String?> = _aiQuizError.asStateFlow()

    private val _generatedQuizDraft = MutableStateFlow<List<QuizQuestionItem>>(emptyList())
    val generatedQuizDraft: StateFlow<List<QuizQuestionItem>> = _generatedQuizDraft.asStateFlow()

    fun clearActionMessage() {
        _actionMessage.value = null
    }

    fun selectCourseForGroup(courseId: String?) {
        _selectedCourseId.value = courseId
    }

    fun createUserProfile(
        displayName: String,
        role: String,
        subject: String,
        gradeLevel: String,
        bio: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.createProfile(displayName, role, subject, gradeLevel, bio)
            _isBusy.value = false
            result.onSuccess {
                _actionMessage.value = "تم تفعيل حسابك في الأكاديمية التعليمية بنجاح!"
            }.onFailure { e ->
                _actionMessage.value = e.localizedMessage ?: "تعذر إنشاء الملف الشخصي"
            }
        }
    }

    fun linkParentStudent(code: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.linkParentToStudentCode(code)
            _isBusy.value = false
            result.onSuccess { student ->
                _actionMessage.value = "تم ربط حسابك بالطالب: ${student.displayName}"
            }.onFailure { e ->
                _actionMessage.value = e.localizedMessage ?: "تعذر ربط كود الطالب"
            }
        }
    }

    fun createCourse(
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
        liveStreamUrl: String,
        onCreated: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.createCourse(
                teacherName = teacherName,
                title = title,
                subject = subject,
                gradeLevel = gradeLevel,
                description = description,
                freeVolunteer = freeVolunteer,
                sessionPrice = sessionPrice,
                monthlyPrice = monthlyPrice,
                scheduleText = scheduleText,
                nextLiveTitle = nextLiveTitle,
                nextLiveAtText = nextLiveAtText,
                liveStreamUrl = liveStreamUrl
            )
            _isBusy.value = false
            result.onSuccess {
                _actionMessage.value = if (freeVolunteer) {
                    "تم نشر مجموعة الشرح المجاني بنجاح!"
                } else {
                    "تم نشر المجموعة وتفعيل اشتراك الحصة والشهر (70% للمعلم / 30% للمنصة)"
                }
                onCreated()
            }.onFailure { e ->
                _actionMessage.value = e.localizedMessage ?: "تعذر إنشاء المجموعة"
            }
        }
    }

    fun toggleLiveBroadcast(course: Course, liveActive: Boolean, liveTitle: String, liveUrl: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.toggleCourseLive(course, liveActive, liveTitle, liveUrl)
            _isBusy.value = false
            result.onSuccess {
                _actionMessage.value = if (liveActive) "تم بدء البث المباشر الآن!" else "تم إنهاء البث المباشر"
            }.onFailure { e ->
                _actionMessage.value = e.localizedMessage ?: "تعذر تحديث حالة البث"
            }
        }
    }

    fun enrollStudent(course: Course, studentName: String, planType: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.enrollInCourse(course, studentName, planType)
            _isBusy.value = false
            result.onSuccess {
                _actionMessage.value = when (planType) {
                    "free" -> "تم انضمامك للحصة المجانية بنجاح!"
                    "per_session" -> "تم دفع سعر الحصة والدخول للبث المباشر وجروب الشات!"
                    "monthly" -> "تم الاشتراك الشهري بنجاح مع المعلم ${course.teacherName}!"
                    else -> "تم الاشتراك بنجاح!"
                }
            }.onFailure { e ->
                _actionMessage.value = e.localizedMessage ?: "تعذر إتمام الاشتراك"
            }
        }
    }

    fun sendGroupMessage(
        course: Course,
        senderName: String,
        senderRole: String,
        messageType: String,
        text: String,
        attachmentTitle: String? = null,
        attachmentUrl: String? = null
    ) {
        viewModelScope.launch {
            val result = repository.sendGroupMessage(
                course = course,
                senderName = senderName,
                senderRole = senderRole,
                messageType = messageType,
                text = text,
                attachmentTitle = attachmentTitle,
                attachmentUrl = attachmentUrl
            )
            result.onFailure { e ->
                _actionMessage.value = e.localizedMessage ?: "تعذر إرسال الرسالة"
            }
        }
    }

    fun recordLiveAttendance() {
        viewModelScope.launch {
            val result = repository.recordLiveAttendance(currentUserId)
            result.onSuccess {
                _actionMessage.value = "تم تسجيل حضورك للبث المباشر (+15 نقطة)"
            }.onFailure { e ->
                _actionMessage.value = e.localizedMessage ?: "تعذر تسجيل الحضور"
            }
        }
    }

    fun createQuiz(
        course: Course,
        teacherName: String,
        title: String,
        prizeTitle: String,
        durationMinutes: Long,
        questions: List<QuizQuestionItem>,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.createQuiz(
                course = course,
                teacherName = teacherName,
                title = title,
                prizeTitle = prizeTitle,
                durationMinutes = durationMinutes,
                questions = questions
            )
            _isBusy.value = false
            result.onSuccess {
                _generatedQuizDraft.value = emptyList()
                _actionMessage.value = "تم نشر الاختبار التنافسي وإضافته لترتيب مادة ${course.subject}!"
                onSuccess()
            }.onFailure { e ->
                _actionMessage.value = e.localizedMessage ?: "تعذر إنشاء الاختبار"
            }
        }
    }

    fun submitQuizAttempt(quiz: Quiz, studentName: String, score: Int, maxScore: Int) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.submitQuizAttempt(quiz, studentName, score, maxScore)
            _isBusy.value = false
            result.onSuccess { pts ->
                _actionMessage.value = "ممتاز! حصلت على $score من $maxScore وأضفت +$pts نقطة في ترتيب ${quiz.subject}"
            }.onFailure { e ->
                _actionMessage.value = e.localizedMessage ?: "تعذر حفظ نتيجة الاختبار"
            }
        }
    }

    fun createCompetition(
        title: String,
        subject: String,
        prizeDescription: String,
        deadlineText: String,
        minPointsRequired: Long
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.createCompetition(title, subject, prizeDescription, deadlineText, minPointsRequired)
            _isBusy.value = false
            result.onSuccess {
                _actionMessage.value = "تم إطلاق المسابقة بنجاح!"
            }.onFailure { e ->
                _actionMessage.value = e.localizedMessage ?: "تعذر إطلاق المسابقة"
            }
        }
    }

    fun adminToggleSuspendUser(user: UserProfile) {
        val nextStatus = if (user.status == "active") "suspended" else "active"
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.adminSetUserStatus(user.userId, nextStatus)
            _isBusy.value = false
            result.onSuccess {
                _actionMessage.value = if (nextStatus == "suspended") {
                    "تم استبعاد ${user.displayName} من المنصة"
                } else {
                    "تم إعادة تفعيل حساب ${user.displayName}"
                }
            }.onFailure { e ->
                _actionMessage.value = e.localizedMessage ?: "تعذر تحديث حالة الحساب"
            }
        }
    }

    fun adminDeleteUser(user: UserProfile) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.adminDeleteUser(user.userId)
            _isBusy.value = false
            result.onSuccess {
                _actionMessage.value = "تم حذف حساب ${user.displayName} نهائياً"
            }.onFailure { e ->
                _actionMessage.value = e.localizedMessage ?: "تعذر حذف الحساب"
            }
        }
    }

    fun deleteCourse(course: Course) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteCourse(course.id)
            _isBusy.value = false
            result.onSuccess {
                if (_selectedCourseId.value == course.id) {
                    _selectedCourseId.value = null
                }
                _actionMessage.value = "تم حذف المجموعة: ${course.title}"
            }.onFailure { e ->
                _actionMessage.value = e.localizedMessage ?: "تعذر حذف المجموعة"
            }
        }
    }

    // --- FIREBASE AI LOGIC FEATURES ---

    fun askAiStudyCoach(prompt: String) {
        if (prompt.isBlank()) return
        viewModelScope.launch {
            _aiStudyState.value = AiUiState.Loading
            try {
                var latestText = ""
                aiRepository.streamStudyResponse(prompt).collect { accumulated ->
                    latestText = accumulated
                    _aiStudyState.value = AiUiState.Streaming(accumulated)
                }
                if (latestText.isNotBlank()) {
                    _aiStudyState.value = AiUiState.Success(latestText)
                } else {
                    _aiStudyState.value = AiUiState.Error("لم يتم استلام رد من المساعد الذكي")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI Coach timed out", e)
                _aiStudyState.value = AiUiState.Error("انتهت مهلة الاستجابة. حاول بسؤال أقصر أو أعد المحاولة.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI Coach failed", e)
                _aiStudyState.value = AiUiState.Error(e.localizedMessage ?: "تعذر الاتصال بالمساعد الذكي")
            }
        }
    }

    fun generateAiQuizForTeacher(subject: String, topic: String, gradeLevel: String) {
        if (topic.isBlank()) {
            _aiQuizError.value = "اكتب عنوان الدرس أولاً ليقوم الذكاء الاصطناعي بإنشاء الأسئلة"
            return
        }
        viewModelScope.launch {
            _aiQuizLoading.value = true
            _aiQuizError.value = null
            try {
                val questions = aiRepository.generateQuizQuestions(subject, topic, gradeLevel)
                if (questions.isEmpty()) {
                    _aiQuizError.value = "لم يتم توليد أسئلة، حاول توضيح عنوان الدرس"
                } else {
                    _generatedQuizDraft.value = questions
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI quiz generation timed out", e)
                _aiQuizError.value = "انتهت مهلة توليد الأسئلة، حاول مرة أخرى"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI quiz generation failed", e)
                _aiQuizError.value = e.localizedMessage ?: "فشل توليد الأسئلة بالذكاء الاصطناعي"
            } finally {
                _aiQuizLoading.value = false
            }
        }
    }

    fun clearGeneratedQuizDraft() {
        _generatedQuizDraft.value = emptyList()
        _aiQuizError.value = null
    }

    private companion object {
        const val TAG = "AcademyVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
