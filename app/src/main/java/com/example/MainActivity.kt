package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.AcademyAiRepository
import com.example.auth.signOut
import com.example.data.AcademyRepository
import com.example.data.Course
import com.example.firebase.configureAppCheck
import com.example.ui.screens.AccountRoleHubScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CompetitionsLeaderboardScreen
import com.example.ui.screens.CourseGroupScreen
import com.example.ui.screens.HomeDiscoverScreen
import com.example.ui.screens.OnboardingRoleScreen
import com.example.ui.screens.SmartPlannerAiScreen
import com.example.ui.theme.EducationalAcademyTheme
import com.example.ui.theme.LiveRed
import com.example.ui.viewmodel.AcademyViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            EducationalAcademyTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppContent()
                }
            }
        }
    }
}

@Composable
fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        val uid = user.uid
        val email = user.email.orEmpty()
        val displayName = user.displayName.orEmpty()
        key(uid) {
            AuthenticatedAcademyRoot(
                currentUserId = uid,
                currentUserEmail = email,
                defaultDisplayName = displayName
            )
        }
    }
}

private data class NavTabItem(
    val title: String,
    val icon: ImageVector,
    val tag: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthenticatedAcademyRoot(
    currentUserId: String,
    currentUserEmail: String,
    defaultDisplayName: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val viewModel: AcademyViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                AcademyViewModel(
                    repository = AcademyRepository(db),
                    aiRepository = AcademyAiRepository(),
                    currentUserId = currentUserId,
                    currentUserEmail = currentUserEmail
                )
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val coursesState by viewModel.coursesState.collectAsStateWithLifecycle()
    val enrollmentsState by viewModel.myEnrollmentsState.collectAsStateWithLifecycle()
    val studentsState by viewModel.activeStudentsState.collectAsStateWithLifecycle()
    val quizzesState by viewModel.quizzesState.collectAsStateWithLifecycle()
    val competitionsState by viewModel.competitionsState.collectAsStateWithLifecycle()
    val subjectRankMap by viewModel.subjectLeaderboardMap.collectAsStateWithLifecycle()
    val teacherTxsState by viewModel.teacherTransactionsState.collectAsStateWithLifecycle()
    val linkedStudentState by viewModel.linkedStudentState.collectAsStateWithLifecycle()
    val adminUsersState by viewModel.adminUsersState.collectAsStateWithLifecycle()
    val adminTxsState by viewModel.adminTransactionsState.collectAsStateWithLifecycle()
    val selectedCourseId by viewModel.selectedCourseId.collectAsStateWithLifecycle()
    val groupMessagesState by viewModel.selectedCourseMessagesState.collectAsStateWithLifecycle()
    val aiStudyState by viewModel.aiStudyState.collectAsStateWithLifecycle()
    val aiQuizLoading by viewModel.aiQuizLoading.collectAsStateWithLifecycle()
    val aiQuizError by viewModel.aiQuizError.collectAsStateWithLifecycle()
    val generatedQuizDraft by viewModel.generatedQuizDraft.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(actionMessage) {
        val msg = actionMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearActionMessage()
        }
    }

    val handleSignOut: () -> Unit = {
        signOut(credentialManager = credentialManager, scope = scope)
    }

    when (val pState = profileState) {
        is UiState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }

        is UiState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(pState.message, color = MaterialTheme.colorScheme.error)
                    Button(onClick = handleSignOut) {
                        Text("إعادة تسجيل الدخول")
                    }
                }
            }
        }

        is UiState.Success -> {
            val profile = pState.data
            if (profile == null) {
                OnboardingRoleScreen(
                    defaultDisplayName = defaultDisplayName,
                    isAdminOwner = viewModel.isAdminOwner,
                    isBusy = isBusy,
                    onCreateProfile = { name, role, subject, grade, bio ->
                        viewModel.createUserProfile(name, role, subject, grade, bio)
                    },
                    onSignOut = handleSignOut
                )
            } else if (profile.status == "suspended" && !viewModel.isAdminOwner) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Block,
                            contentDescription = null,
                            tint = LiveRed,
                            modifier = Modifier.size(56.dp)
                        )
                        Text(
                            text = "تم استبعاد هذا الحساب من المنصة",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = "تواصل مع إدارة الأكاديمية التعليمية لمراجعة حالة حسابك.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = handleSignOut) {
                            Text("تسجيل الخروج")
                        }
                    }
                }
            } else {
                val activeCourses = (coursesState as? UiState.Success)?.data.orEmpty()
                val activeCourse: Course? = selectedCourseId?.let { cid ->
                    activeCourses.find { it.id == cid }
                }

                if (activeCourse != null) {
                    CourseGroupScreen(
                        course = activeCourse,
                        profile = profile,
                        isAdminOwner = viewModel.isAdminOwner,
                        messagesState = groupMessagesState,
                        onBack = { viewModel.selectCourseForGroup(null) },
                        onToggleLive = { liveActive, liveTitle, liveUrl ->
                            viewModel.toggleLiveBroadcast(activeCourse, liveActive, liveTitle, liveUrl)
                        },
                        onSendMessage = { msgType, text, attTitle, attUrl ->
                            viewModel.sendGroupMessage(
                                course = activeCourse,
                                senderName = profile.displayName,
                                senderRole = if (viewModel.isAdminOwner) "admin" else profile.role,
                                messageType = msgType,
                                text = text,
                                attachmentTitle = attTitle,
                                attachmentUrl = attUrl
                            )
                        },
                        onRecordAttendance = { viewModel.recordLiveAttendance() }
                    )
                } else {
                    var selectedTab by remember { mutableIntStateOf(0) }
                    val navItems = remember(profile.role, viewModel.isAdminOwner) {
                        listOf(
                            NavTabItem("البث والمجموعات", Icons.Filled.Home, "nav_home"),
                            NavTabItem("المنافسات والترتيب", Icons.Filled.EmojiEvents, "nav_competitions"),
                            NavTabItem("الخطة الذكية", Icons.Filled.Psychology, "nav_ai_planner"),
                            NavTabItem(
                                if (viewModel.isAdminOwner) "الإدارة والحساب"
                                else if (profile.role == "teacher") "المحفظة والحساب"
                                else "حسابي",
                                Icons.Filled.ManageAccounts,
                                "nav_account"
                            )
                        )
                    }

                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val useRail = maxWidth >= 600.dp

                        Scaffold(
                            snackbarHost = { SnackbarHost(snackbarHostState) },
                            contentWindowInsets = WindowInsets.safeDrawing,
                            topBar = {
                                TopAppBar(
                                    title = {
                                        Text(
                                            text = "الأكاديمية التعليمية",
                                            style = MaterialTheme.typography.titleLarge
                                        )
                                    },
                                    colors = TopAppBarDefaults.topAppBarColors(
                                        containerColor = MaterialTheme.colorScheme.background
                                    )
                                )
                            },
                            bottomBar = {
                                if (!useRail) {
                                    NavigationBar(
                                        windowInsets = WindowInsets.navigationBars
                                    ) {
                                        navItems.forEachIndexed { index, item ->
                                            NavigationBarItem(
                                                selected = selectedTab == index,
                                                onClick = { selectedTab = index },
                                                icon = { Icon(item.icon, contentDescription = item.title) },
                                                label = { Text(item.title, maxLines = 1) },
                                                modifier = Modifier.testTag(item.tag)
                                            )
                                        }
                                    }
                                }
                            }
                        ) { innerPadding ->
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                            ) {
                                if (useRail) {
                                    NavigationRail(
                                        modifier = Modifier.fillMaxHeight()
                                    ) {
                                        navItems.forEachIndexed { index, item ->
                                            NavigationRailItem(
                                                selected = selectedTab == index,
                                                onClick = { selectedTab = index },
                                                icon = { Icon(item.icon, contentDescription = item.title) },
                                                label = { Text(item.title) },
                                                modifier = Modifier.testTag(item.tag)
                                            )
                                        }
                                    }
                                }

                                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                    when (selectedTab) {
                                        0 -> HomeDiscoverScreen(
                                            profile = profile,
                                            isAdminOwner = viewModel.isAdminOwner,
                                            coursesState = coursesState,
                                            enrollmentsState = enrollmentsState,
                                            isBusy = isBusy,
                                            onCreateCourse = { title, subject, grade, desc, free, sPrice, mPrice, sched, nextTitle, nextAt, url, onDone ->
                                                viewModel.createCourse(
                                                    teacherName = profile.displayName,
                                                    title = title,
                                                    subject = subject,
                                                    gradeLevel = grade,
                                                    description = desc,
                                                    freeVolunteer = free,
                                                    sessionPrice = sPrice,
                                                    monthlyPrice = mPrice,
                                                    scheduleText = sched,
                                                    nextLiveTitle = nextTitle,
                                                    nextLiveAtText = nextAt,
                                                    liveStreamUrl = url,
                                                    onCreated = onDone
                                                )
                                            },
                                            onEnrollCourse = { course, planType ->
                                                viewModel.enrollStudent(course, profile.displayName, planType)
                                            },
                                            onOpenCourseGroup = { course ->
                                                viewModel.selectCourseForGroup(course.id)
                                            }
                                        )

                                        1 -> CompetitionsLeaderboardScreen(
                                            profile = profile,
                                            isAdminOwner = viewModel.isAdminOwner,
                                            coursesState = coursesState,
                                            quizzesState = quizzesState,
                                            competitionsState = competitionsState,
                                            studentsState = studentsState,
                                            subjectLeaderboardMap = subjectRankMap,
                                            aiQuizLoading = aiQuizLoading,
                                            aiQuizError = aiQuizError,
                                            generatedQuizDraft = generatedQuizDraft,
                                            isBusy = isBusy,
                                            onGenerateAiQuiz = { subject, topic, grade ->
                                                viewModel.generateAiQuizForTeacher(subject, topic, grade)
                                            },
                                            onClearAiQuizDraft = { viewModel.clearGeneratedQuizDraft() },
                                            onCreateQuiz = { course, title, prize, duration, questions, onDone ->
                                                viewModel.createQuiz(
                                                    course = course,
                                                    teacherName = profile.displayName,
                                                    title = title,
                                                    prizeTitle = prize,
                                                    durationMinutes = duration,
                                                    questions = questions,
                                                    onSuccess = onDone
                                                )
                                            },
                                            onSubmitQuizAttempt = { quiz, score, max ->
                                                viewModel.submitQuizAttempt(quiz, profile.displayName, score, max)
                                            },
                                            onCreateCompetition = { title, subject, prize, deadline, minPts ->
                                                viewModel.createCompetition(title, subject, prize, deadline, minPts)
                                            }
                                        )

                                        2 -> SmartPlannerAiScreen(
                                            profile = profile,
                                            enrollmentsState = enrollmentsState,
                                            aiStudyState = aiStudyState,
                                            onAskAi = { prompt -> viewModel.askAiStudyCoach(prompt) }
                                        )

                                        3 -> AccountRoleHubScreen(
                                            profile = profile,
                                            isAdminOwner = viewModel.isAdminOwner,
                                            enrollmentsState = enrollmentsState,
                                            teacherTransactionsState = teacherTxsState,
                                            linkedStudentState = linkedStudentState,
                                            coursesState = coursesState,
                                            adminUsersState = adminUsersState,
                                            adminTransactionsState = adminTxsState,
                                            isBusy = isBusy,
                                            onLinkParentCode = { code -> viewModel.linkParentStudent(code) },
                                            onOpenCourseGroup = { course ->
                                                viewModel.selectCourseForGroup(course.id)
                                            },
                                            onAdminToggleSuspend = { user -> viewModel.adminToggleSuspendUser(user) },
                                            onAdminDeleteUser = { user -> viewModel.adminDeleteUser(user) },
                                            onDeleteCourse = { course -> viewModel.deleteCourse(course) },
                                            onSignOut = handleSignOut
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
