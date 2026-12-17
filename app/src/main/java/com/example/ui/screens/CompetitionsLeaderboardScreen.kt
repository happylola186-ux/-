package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ACADEMY_SUBJECTS
import com.example.data.Competition
import com.example.data.Course
import com.example.data.Quiz
import com.example.data.QuizQuestionItem
import com.example.data.SubjectRankEntry
import com.example.data.UserProfile
import com.example.ui.theme.AmberGold
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.NavySecondary
import com.example.ui.viewmodel.UiState

@Composable
fun CompetitionsLeaderboardScreen(
    profile: UserProfile,
    isAdminOwner: Boolean,
    coursesState: UiState<List<Course>>,
    quizzesState: UiState<List<Quiz>>,
    competitionsState: UiState<List<Competition>>,
    studentsState: UiState<List<UserProfile>>,
    subjectLeaderboardMap: Map<String, List<SubjectRankEntry>>,
    aiQuizLoading: Boolean,
    aiQuizError: String?,
    generatedQuizDraft: List<QuizQuestionItem>,
    isBusy: Boolean,
    onGenerateAiQuiz: (subject: String, topic: String, gradeLevel: String) -> Unit,
    onClearAiQuizDraft: () -> Unit,
    onCreateQuiz: (
        course: Course,
        title: String,
        prizeTitle: String,
        durationMinutes: Long,
        questions: List<QuizQuestionItem>,
        onDone: () -> Unit
    ) -> Unit,
    onSubmitQuizAttempt: (quiz: Quiz, score: Int, maxScore: Int) -> Unit,
    onCreateCompetition: (
        title: String,
        subject: String,
        prizeDescription: String,
        deadlineText: String,
        minPoints: Long
    ) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedSubjectRank by remember { mutableStateOf("الرياضيات") }
    var activeQuizToTake by remember { mutableStateOf<Quiz?>(null) }
    var showCreateQuizDialog by remember { mutableStateOf(false) }
    var showCreateCompetitionDialog by remember { mutableStateOf(false) }

    val canManageQuizzes = profile.role == "teacher" || isAdminOwner
    val courses = (coursesState as? UiState.Success)?.data.orEmpty()
    val myCourses = if (isAdminOwner) courses else courses.filter { it.teacherId == profile.userId }

    Column(modifier = Modifier.fillMaxSize()) {
        // Trophy Banner Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .clip(RoundedCornerShape(20.dp))
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_competition_banner_1797495236293),
                contentDescription = "جوائز ومسابقات الأكاديمية",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp),
                contentScale = ContentScale.Crop
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xCC064E3B),
                                Color(0x66064E3B)
                            )
                        )
                    )
                    .padding(16.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Column {
                    Text(
                        text = "المنافسات، الجوائز والترتيب",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "اختبارات مستمرة ترفع ترتيبك العام وترتيبك في كل مادة",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFEF3C7)
                    )
                }
            }
        }

        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("الاختبارات والجوائز") },
                modifier = Modifier.testTag("tab_quizzes_contests")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("الترتيب العام") },
                modifier = Modifier.testTag("tab_global_leaderboard")
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text("ترتيب كل مادة") },
                modifier = Modifier.testTag("tab_subject_leaderboard")
            )
        }

        when (selectedTab) {
            0 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (canManageQuizzes) {
                        item {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Button(
                                    onClick = { showCreateQuizDialog = true },
                                    enabled = myCourses.isNotEmpty(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("open_create_quiz_button"),
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("اختبار جديد")
                                }
                                OutlinedButton(
                                    onClick = { showCreateCompetitionDialog = true },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("open_create_contest_button")
                                ) {
                                    Icon(Icons.Filled.EmojiEvents, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("مسابقة بجوائز")
                                }
                            }
                            if (myCourses.isEmpty()) {
                                Text(
                                    text = "ملاحظة: أنشئ مجموعة/حصة أولاً من الرئيسية لتتمكن من إضافة اختبارات لها.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 6.dp)
                                )
                            }
                        }
                    }

                    // Active Competitions
                    val competitions = (competitionsState as? UiState.Success)?.data.orEmpty()
                    if (competitions.isNotEmpty()) {
                        item {
                            Text("مسابقات وجوائز فعّالة", style = MaterialTheme.typography.titleMedium)
                        }
                        items(competitions, key = { it.id }) { comp ->
                            CompetitionCard(comp = comp, studentPoints = profile.points)
                        }
                    }

                    item {
                        Text("الاختبارات التنافسية المتاحة", style = MaterialTheme.typography.titleMedium)
                    }

                    when (quizzesState) {
                        is UiState.Loading -> {
                            item {
                                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator()
                                }
                            }
                        }
                        is UiState.Error -> {
                            item { Text(quizzesState.message, color = MaterialTheme.colorScheme.error) }
                        }
                        is UiState.Success -> {
                            if (quizzesState.data.isEmpty()) {
                                item {
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(20.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Icon(Icons.Filled.Quiz, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                            Spacer(Modifier.height(6.dp))
                                            Text("لا توجد اختبارات منشورة بعد", style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                text = "بمجرد نشر المعلمين للاختبارات ستظهر هنا ليتنافس الطلاب على الجوائز.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            } else {
                                items(quizzesState.data, key = { it.id }) { quiz ->
                                    QuizCard(
                                        quiz = quiz,
                                        onStartQuiz = { activeQuizToTake = quiz }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                // Global Leaderboard
                when (studentsState) {
                    is UiState.Loading -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                    is UiState.Error -> {
                        Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                            Text(studentsState.message, color = MaterialTheme.colorScheme.error)
                        }
                    }
                    is UiState.Success -> {
                        val students = studentsState.data
                        if (students.isEmpty()) {
                            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                                Text("لا يوجد طلاب مسجلون في الترتيب بعد.", style = MaterialTheme.typography.bodyMedium)
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                itemsIndexed(students, key = { _, u -> u.userId }) { index, student ->
                                    GlobalRankRow(
                                        rank = index + 1,
                                        student = student,
                                        isCurrentUser = student.userId == profile.userId
                                    )
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                // Per-Subject Leaderboard
                Column(modifier = Modifier.fillMaxSize()) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(ACADEMY_SUBJECTS.filter { it != "الكل" }) { subject ->
                            FilterChip(
                                selected = selectedSubjectRank == subject,
                                onClick = { selectedSubjectRank = subject },
                                label = { Text(subject) }
                            )
                        }
                    }

                    val entries = subjectLeaderboardMap[selectedSubjectRank].orEmpty()
                    if (entries.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    Icons.Filled.Leaderboard,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(40.dp)
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "لا توجد نتائج اختبارات في مادة $selectedSubjectRank حتى الآن",
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            itemsIndexed(entries, key = { _, e -> "${e.subject}_${e.studentId}" }) { index, entry ->
                                SubjectRankRow(
                                    rank = index + 1,
                                    entry = entry,
                                    isCurrentUser = entry.studentId == profile.userId
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    activeQuizToTake?.let { quiz ->
        QuizTakeDialog(
            quiz = quiz,
            isBusy = isBusy,
            onDismiss = { activeQuizToTake = null },
            onFinish = { score, max ->
                onSubmitQuizAttempt(quiz, score, max)
                activeQuizToTake = null
            }
        )
    }

    if (showCreateQuizDialog && myCourses.isNotEmpty()) {
        CreateQuizDialog(
            courses = myCourses,
            aiQuizLoading = aiQuizLoading,
            aiQuizError = aiQuizError,
            generatedQuestions = generatedQuizDraft,
            isBusy = isBusy,
            onGenerateAiQuiz = onGenerateAiQuiz,
            onDismiss = {
                onClearAiQuizDraft()
                showCreateQuizDialog = false
            },
            onPublishQuiz = { course, title, prize, duration, questions ->
                onCreateQuiz(course, title, prize, duration, questions) {
                    showCreateQuizDialog = false
                }
            }
        )
    }

    if (showCreateCompetitionDialog) {
        CreateCompetitionDialog(
            isBusy = isBusy,
            onDismiss = { showCreateCompetitionDialog = false },
            onCreate = { title, subject, prize, deadline, minPts ->
                onCreateCompetition(title, subject, prize, deadline, minPts)
                showCreateCompetitionDialog = false
            }
        )
    }
}

@Composable
private fun CompetitionCard(comp: Competition, studentPoints: Long) {
    val qualified = studentPoints >= comp.minPointsRequired
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFBEB))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = AmberGold)
                Spacer(Modifier.width(8.dp))
                Text(comp.title, style = MaterialTheme.typography.titleMedium, color = Color(0xFF78350F))
            }
            Text("الجائزة: ${comp.prizeDescription}", style = MaterialTheme.typography.bodyMedium, color = Color(0xFF92400E))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("المادة: ${comp.subject} • الموعد: ${comp.deadlineText}", style = MaterialTheme.typography.bodySmall, color = Color(0xFF78350F))
                Text(
                    text = if (qualified) "مؤهل ✓" else "تحتاج ${comp.minPointsRequired} نقطة",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (qualified) EmeraldPrimary else AmberGold
                )
            }
        }
    }
}

@Composable
private fun QuizCard(quiz: Quiz, onStartQuiz: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("quiz_card_${quiz.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = quiz.subject,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Timer, contentDescription = null, modifier = Modifier.size(16.dp), tint = AmberGold)
                    Spacer(Modifier.width(4.dp))
                    Text("${quiz.durationMinutes} دقائق • ${quiz.questionsCount} أسئلة", style = MaterialTheme.typography.bodySmall)
                }
            }
            Text(quiz.title, style = MaterialTheme.typography.titleMedium)
            Text("إعداد أ/ ${quiz.teacherName} • الجائزة: ${quiz.prizeTitle}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(
                onClick = onStartQuiz,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("ابدأ الاختبار الآن")
            }
        }
    }
}

@Composable
private fun GlobalRankRow(rank: Int, student: UserProfile, isCurrentUser: Boolean) {
    val badgeColor = when (rank) {
        1 -> Color(0xFFF59E0B)
        2 -> Color(0xFF94A3B8)
        3 -> Color(0xFFB45309)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isCurrentUser) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        else MaterialTheme.colorScheme.surface,
        tonalElevation = if (isCurrentUser) 4.dp else 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(badgeColor),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "#$rank",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (rank <= 3) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = student.displayName + if (isCurrentUser) " (أنت)" else "",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = "${student.gradeLevel.ifBlank { "طالب بالأكاديمية" }} • ${student.quizzesCompleted} اختبارات",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "${student.points} نقطة",
                style = MaterialTheme.typography.titleSmall,
                color = EmeraldPrimary,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun SubjectRankRow(rank: Int, entry: SubjectRankEntry, isCurrentUser: Boolean) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isCurrentUser) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        else MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = if (rank <= 3) AmberGold else MaterialTheme.colorScheme.surfaceVariant,
                shape = CircleShape,
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "$rank",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (rank <= 3) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(entry.studentName + if (isCurrentUser) " (أنت)" else "", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "${entry.quizzesCount} اختبارات • متوسط ${entry.averagePercentage}%",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "${entry.totalPoints} نقطة",
                style = MaterialTheme.typography.titleSmall,
                color = NavySecondary,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun QuizTakeDialog(
    quiz: Quiz,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onFinish: (score: Int, maxScore: Int) -> Unit
) {
    val questions = remember(quiz.id) { quiz.parsedQuestions() }
    val selectedAnswers = remember(quiz.id) { mutableStateListOf(*Array(questions.size) { -1 }) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(quiz.title) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                questions.forEachIndexed { qIdx, item ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "${qIdx + 1}. ${item.question}",
                            style = MaterialTheme.typography.titleSmall
                        )
                        item.options.forEachIndexed { oIdx, option ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                RadioButton(
                                    selected = selectedAnswers[qIdx] == oIdx,
                                    onClick = { selectedAnswers[qIdx] = oIdx }
                                )
                                Text(option, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val score = questions.indices.count { i ->
                        selectedAnswers[i] == questions[i].correctIndex
                    }
                    onFinish(score, questions.size.coerceAtLeast(1))
                },
                enabled = !isBusy && questions.isNotEmpty()
            ) {
                Text("إنهاء وتسليم الإجابات")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إغلاق")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateQuizDialog(
    courses: List<Course>,
    aiQuizLoading: Boolean,
    aiQuizError: String?,
    generatedQuestions: List<QuizQuestionItem>,
    isBusy: Boolean,
    onGenerateAiQuiz: (subject: String, topic: String, gradeLevel: String) -> Unit,
    onDismiss: () -> Unit,
    onPublishQuiz: (
        course: Course,
        title: String,
        prizeTitle: String,
        durationMinutes: Long,
        questions: List<QuizQuestionItem>
    ) -> Unit
) {
    var selectedCourse by remember { mutableStateOf(courses.first()) }
    var title by remember { mutableStateOf("") }
    var topicForAi by remember { mutableStateOf("") }
    var prizeTitle by remember { mutableStateOf("وسام المتفوق + 100 نقطة") }
    var manualQuestion by remember { mutableStateOf("") }
    var opt1 by remember { mutableStateOf("") }
    var opt2 by remember { mutableStateOf("") }
    var opt3 by remember { mutableStateOf("") }
    var opt4 by remember { mutableStateOf("") }
    var correctIdx by remember { mutableIntStateOf(0) }
    val manualList = remember { mutableStateListOf<QuizQuestionItem>() }

    val combinedQuestions = generatedQuestions + manualList

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إنشاء اختبار تنافسي") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("اختر المجموعة:", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    courses.forEach { c ->
                        FilterChip(
                            selected = selectedCourse.id == c.id,
                            onClick = { selectedCourse = c },
                            label = { Text(c.title) }
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("عنوان الاختبار") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = prizeTitle,
                    onValueChange = { prizeTitle = it },
                    label = { Text("جائزة المتصدرين") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Surface(
                    color = Color(0xFFF3E8FF),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = Color(0xFF7C3AED))
                            Spacer(Modifier.width(6.dp))
                            Text("توليد أسئلة بالذكاء الاصطناعي", style = MaterialTheme.typography.titleSmall, color = Color(0xFF5B21B6))
                        }
                        OutlinedTextField(
                            value = topicForAi,
                            onValueChange = { topicForAi = it },
                            label = { Text("موضوع الدرس (مثال: قانون أوم)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                onGenerateAiQuiz(
                                    selectedCourse.subject,
                                    topicForAi,
                                    selectedCourse.gradeLevel.ifBlank { "الثانوية" }
                                )
                            },
                            enabled = !aiQuizLoading && topicForAi.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C3AED)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (aiQuizLoading) {
                                CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("جارٍ التوليد...")
                            } else {
                                Text("توليد 4 أسئلة تلقائياً")
                            }
                        }
                        if (!aiQuizError.isNullOrBlank()) {
                            Text(aiQuizError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }

                Text("أو أضف سؤالاً يدوياً (إجمالي الأسئلة الجاهزة: ${combinedQuestions.size})", style = MaterialTheme.typography.labelLarge)
                OutlinedTextField(
                    value = manualQuestion,
                    onValueChange = { manualQuestion = it },
                    label = { Text("نص السؤال") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = opt1, onValueChange = { opt1 = it }, label = { Text("خيار 1") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = opt2, onValueChange = { opt2 = it }, label = { Text("خيار 2") }, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = opt3, onValueChange = { opt3 = it }, label = { Text("خيار 3") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = opt4, onValueChange = { opt4 = it }, label = { Text("خيار 4") }, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (0..3).forEach { idx ->
                        FilterChip(
                            selected = correctIdx == idx,
                            onClick = { correctIdx = idx },
                            label = { Text("صح: ${idx + 1}") }
                        )
                    }
                }
                OutlinedButton(
                    onClick = {
                        val opts = listOf(opt1, opt2, opt3, opt4).filter { it.isNotBlank() }
                        if (manualQuestion.isNotBlank() && opts.size >= 2) {
                            manualList.add(
                                QuizQuestionItem(
                                    question = manualQuestion,
                                    options = opts,
                                    correctIndex = correctIdx.coerceIn(0, opts.size - 1)
                                )
                            )
                            manualQuestion = ""; opt1 = ""; opt2 = ""; opt3 = ""; opt4 = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("+ إضافة هذا السؤال للقائمة")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onPublishQuiz(selectedCourse, title, prizeTitle, 10L, combinedQuestions)
                },
                enabled = !isBusy && title.trim().length >= 2 && combinedQuestions.isNotEmpty()
            ) {
                Text("نشر الاختبار (${combinedQuestions.size} أسئلة)")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateCompetitionDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onCreate: (title: String, subject: String, prize: String, deadline: String, minPts: Long) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("الرياضيات") }
    var prize by remember { mutableStateOf("اشتراك شهري مجاني + شهادة تقدير") }
    var deadline by remember { mutableStateOf("نهاية هذا الأسبوع") }
    var minPts by remember { mutableStateOf("100") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إطلاق مسابقة طلابية بجوائز") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("اسم المسابقة") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ACADEMY_SUBJECTS.filter { it != "الكل" }.forEach { s ->
                        FilterChip(selected = subject == s, onClick = { subject = s }, label = { Text(s) })
                    }
                }
                OutlinedTextField(
                    value = prize,
                    onValueChange = { prize = it },
                    label = { Text("الجائزة المخصصة للفائزين") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = deadline,
                    onValueChange = { deadline = it },
                    label = { Text("موعد إعلان الفائز") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = minPts,
                    onValueChange = { minPts = it },
                    label = { Text("الحد الأدنى من النقاط للتأهل") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(title, subject, prize, deadline, minPts.toLongOrNull() ?: 0L) },
                enabled = !isBusy && title.trim().length >= 2 && prize.trim().length >= 2
            ) {
                Text("إطلاق المسابقة")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}
