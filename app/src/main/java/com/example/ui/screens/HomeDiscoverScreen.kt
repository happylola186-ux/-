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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ACADEMY_SUBJECTS
import com.example.data.Course
import com.example.data.Enrollment
import com.example.data.GRADE_LEVELS
import com.example.data.PLATFORM_COMMISSION_RATE
import com.example.data.TEACHER_PAYOUT_RATE
import com.example.data.UserProfile
import com.example.ui.theme.AmberGold
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LiveRed
import com.example.ui.theme.NavySecondary
import com.example.ui.viewmodel.UiState
import kotlin.math.roundToInt

private enum class CourseFilterMode(val label: String) {
    ALL("الكل"),
    LIVE_NOW("مباشر الآن"),
    FREE("لايفات مجانية"),
    PAID("مدفوعة")
}

@Composable
fun HomeDiscoverScreen(
    profile: UserProfile,
    isAdminOwner: Boolean,
    coursesState: UiState<List<Course>>,
    enrollmentsState: UiState<List<Enrollment>>,
    isBusy: Boolean,
    onCreateCourse: (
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
        onDone: () -> Unit
    ) -> Unit,
    onEnrollCourse: (Course, planType: String) -> Unit,
    onOpenCourseGroup: (Course) -> Unit
) {
    var selectedSubject by remember { mutableStateOf("الكل") }
    var filterMode by remember { mutableStateOf(CourseFilterMode.ALL) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var courseToEnroll by remember { mutableStateOf<Course?>(null) }

    val enrollments = (enrollmentsState as? UiState.Success)?.data.orEmpty()
    val enrolledCourseIds = remember(enrollments) { enrollments.map { it.courseId }.toSet() }
    val canCreateCourse = profile.role == "teacher" || isAdminOwner

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                HeroAcademyHeader(profile = profile, isAdminOwner = isAdminOwner)
            }

            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(CourseFilterMode.entries) { mode ->
                        FilterChip(
                            selected = filterMode == mode,
                            onClick = { filterMode = mode },
                            label = { Text(mode.label) },
                            modifier = Modifier.testTag("filter_mode_${mode.name}")
                        )
                    }
                }
            }

            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(ACADEMY_SUBJECTS) { subject ->
                        FilterChip(
                            selected = selectedSubject == subject,
                            onClick = { selectedSubject = subject },
                            label = { Text(subject) }
                        )
                    }
                }
            }

            when (coursesState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(36.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }

                is UiState.Error -> {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = coursesState.message,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }

                is UiState.Success -> {
                    val filtered = coursesState.data.filter { course ->
                        val matchesSubject = selectedSubject == "الكل" || course.subject == selectedSubject
                        val matchesMode = when (filterMode) {
                            CourseFilterMode.ALL -> true
                            CourseFilterMode.LIVE_NOW -> course.liveActive
                            CourseFilterMode.FREE -> course.freeVolunteer
                            CourseFilterMode.PAID -> !course.freeVolunteer
                        }
                        matchesSubject && matchesMode
                    }

                    if (filtered.isEmpty()) {
                        item {
                            EmptyCoursesCard(
                                canCreate = canCreateCourse,
                                onCreateClick = { showCreateDialog = true }
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { course ->
                            val hasAccess = isAdminOwner ||
                                course.teacherId == profile.userId ||
                                course.id in enrolledCourseIds

                            CourseDiscoveryCard(
                                course = course,
                                hasAccess = hasAccess,
                                isTeacherOwner = course.teacherId == profile.userId,
                                onEnterGroup = { onOpenCourseGroup(course) },
                                onEnrollClick = {
                                    if (course.freeVolunteer) {
                                        onEnrollCourse(course, "free")
                                    } else {
                                        courseToEnroll = course
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        if (canCreateCourse) {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = EmeraldPrimary,
                contentColor = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(18.dp)
                    .testTag("create_course_fab")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "إنشاء مجموعة بث مباشر")
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("حصة / جروب جديد", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateCourseDialog(
            defaultSubject = profile.subject.ifBlank { "الرياضيات" },
            defaultGrade = profile.gradeLevel.ifBlank { GRADE_LEVELS[4] },
            isBusy = isBusy,
            onDismiss = { showCreateDialog = false },
            onSubmit = { title, subject, grade, desc, free, sPrice, mPrice, sched, nextTitle, nextAt, url ->
                onCreateCourse(
                    title, subject, grade, desc, free, sPrice, mPrice, sched, nextTitle, nextAt, url
                ) {
                    showCreateDialog = false
                }
            }
        )
    }

    courseToEnroll?.let { targetCourse ->
        PaidEnrollmentDialog(
            course = targetCourse,
            isBusy = isBusy,
            onDismiss = { courseToEnroll = null },
            onConfirmPlan = { planType ->
                onEnrollCourse(targetCourse, planType)
                courseToEnroll = null
            }
        )
    }
}

@Composable
private fun HeroAcademyHeader(profile: UserProfile, isAdminOwner: Boolean) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = NavySecondary),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box {
            Image(
                painter = painterResource(id = R.drawable.img_academy_hero_1797495236710),
                contentDescription = null,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(145.dp),
                contentScale = ContentScale.Crop,
                alpha = 0.28f
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                NavySecondary.copy(alpha = 0.92f),
                                NavySecondary.copy(alpha = 0.70f)
                            )
                        )
                    )
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "مرحباً ${profile.displayName}",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White
                        )
                        Text(
                            text = when {
                                isAdminOwner -> "مدير المنصة الكامل • إشراف مباشر"
                                profile.role == "teacher" -> "حساب معلم مجاني • حصتك 70% من الاشتراكات"
                                profile.role == "parent" -> "حساب ولي أمر • متابعة مباشرة للأبناء"
                                else -> "حساب طالب مجاني • ${profile.points} نقطة تصدر"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFA7F3D0)
                        )
                    }
                    Surface(
                        color = EmeraldPrimary,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "${profile.streakDays} يوم التزام 🔥",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
                Text(
                    text = "بث مباشر تفاعلي، جروبات شات كالواتساب، لايفات مجانية ومدفوعة، وترتيب مستمر لكل مادة.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.88f)
                )
            }
        }
    }
}

@Composable
private fun CourseDiscoveryCard(
    course: Course,
    hasAccess: Boolean,
    isTeacherOwner: Boolean,
    onEnterGroup: () -> Unit,
    onEnrollClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("course_card_${course.id}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = course.subject,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    if (course.gradeLevel.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = course.gradeLevel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                if (course.liveActive) {
                    Surface(
                        color = LiveRed,
                        shape = RoundedCornerShape(50)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "مباشر الآن",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }
                } else if (course.freeVolunteer) {
                    Surface(
                        color = EmeraldPrimary.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VolunteerActivism,
                                contentDescription = null,
                                tint = EmeraldPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "لايف مجاني",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldPrimary
                            )
                        }
                    }
                }
            }

            Text(
                text = course.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = "أ/ ${course.teacherName}" + if (course.description.isNotBlank()) " • ${course.description}" else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "المواعيد: ${course.scheduleText}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Schedule,
                            contentDescription = null,
                            tint = AmberGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "البث القادم: ${course.nextLiveTitle} (${course.nextLiveAtText})",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Group,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${course.memberCount} طالب",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (!course.freeVolunteer) {
                    Text(
                        text = "الحصة ${course.sessionPrice.toInt()} ج.م • الشهر ${course.monthlyPrice.toInt()} ج.م",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                } else {
                    Text(
                        text = "تبرع مجاني 100%",
                        style = MaterialTheme.typography.labelLarge,
                        color = EmeraldPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (hasAccess) {
                Button(
                    onClick = onEnterGroup,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("enter_group_button_${course.id}"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (course.liveActive) LiveRed else MaterialTheme.colorScheme.primary
                    )
                ) {
                    Icon(
                        imageVector = if (course.liveActive) Icons.Filled.LiveTv else Icons.AutoMirrored.Filled.Chat,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when {
                            isTeacherOwner -> "إدارة البث وجروب الشات"
                            course.liveActive -> "دخول البث المباشر الآن"
                            else -> "دخول جروب الشات والمذاكرة"
                        }
                    )
                }
            } else {
                Button(
                    onClick = onEnrollClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("enroll_course_button_${course.id}"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (course.freeVolunteer) EmeraldPrimary else NavySecondary
                    )
                ) {
                    Icon(
                        imageVector = if (course.freeVolunteer) Icons.Filled.CheckCircle else Icons.Filled.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (course.freeVolunteer) {
                            "انضمام مجاني للايف والجروب"
                        } else {
                            "اشترك لدخول اللايف والجروب (حصة / شهر)"
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyCoursesCard(
    canCreate: Boolean,
    onCreateClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.LiveTv,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(44.dp)
            )
            Text(
                text = "لا توجد حصص مطابقة حالياً",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = if (canCreate) {
                    "ابدأ الآن بإنشاء أول مجموعة شرح مباشر (مجانية أو مدفوعة بالحصة والشهر) ليظهر للطلاب."
                } else {
                    "سيظهر هنا المعلمون بمجرد نشر جداول البث المباشر أو اللايفات المجانية."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (canCreate) {
                Button(onClick = onCreateClick) {
                    Text("إنشاء أول حصة مباشرة")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateCourseDialog(
    defaultSubject: String,
    defaultGrade: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (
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
    ) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf(defaultSubject) }
    var gradeLevel by remember { mutableStateOf(defaultGrade) }
    var description by remember { mutableStateOf("") }
    var freeVolunteer by remember { mutableStateOf(false) }
    var sessionPriceText by remember { mutableStateOf("50") }
    var monthlyPriceText by remember { mutableStateOf("180") }
    var scheduleText by remember { mutableStateOf("الأحد والأربعاء 7:00 مساءً") }
    var nextLiveTitle by remember { mutableStateOf("الحصة التأسيسية الأولى") }
    var nextLiveAtText by remember { mutableStateOf("اليوم الساعة 7:00 م") }
    var liveStreamUrl by remember { mutableStateOf("https://meet.google.com/") }

    val parsedSession = sessionPriceText.toDoubleOrNull() ?: 0.0
    val parsedMonthly = monthlyPriceText.toDoubleOrNull() ?: 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إنشاء مجموعة وبث مباشر") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("اسم المجموعة / الكورس") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("المادة:", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ACADEMY_SUBJECTS.filter { it != "الكل" }.forEach { item ->
                        FilterChip(
                            selected = subject == item,
                            onClick = { subject = item },
                            label = { Text(item) }
                        )
                    }
                }

                Text("المرحلة:", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GRADE_LEVELS.forEach { g ->
                        FilterChip(
                            selected = gradeLevel == g,
                            onClick = { gradeLevel = g },
                            label = { Text(g) }
                        )
                    }
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("وصف المنهج") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 2
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("تبرع بشرح مجاني بالكامل", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "يدخل الطالب البث والجروب مجاناً",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = freeVolunteer,
                        onCheckedChange = { freeVolunteer = it }
                    )
                }

                if (!freeVolunteer) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = sessionPriceText,
                            onValueChange = { sessionPriceText = it },
                            label = { Text("سعر الحصة") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = monthlyPriceText,
                            onValueChange = { monthlyPriceText = it },
                            label = { Text("سعر الشهر") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Surface(
                        color = EmeraldPrimary.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        val teacherSession = (parsedSession * TEACHER_PAYOUT_RATE).roundToInt()
                        val platformSession = (parsedSession * PLATFORM_COMMISSION_RATE).roundToInt()
                        Text(
                            text = "نسبة الأرباح التلقائية: المعلم 70% ($teacherSession ج.م للحصة) • المنصة 30% ($platformSession ج.م)",
                            style = MaterialTheme.typography.bodySmall,
                            color = EmeraldPrimary,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = scheduleText,
                    onValueChange = { scheduleText = it },
                    label = { Text("مواعيد الشرح المباشر الأسبوعية") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = nextLiveTitle,
                    onValueChange = { nextLiveTitle = it },
                    label = { Text("عنوان البث القادم") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = nextLiveAtText,
                    onValueChange = { nextLiveAtText = it },
                    label = { Text("موعد فتح البث القادم") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = liveStreamUrl,
                    onValueChange = { liveStreamUrl = it },
                    label = { Text("رابط البث المباشر (اختياري)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSubmit(
                        title,
                        subject,
                        gradeLevel,
                        description,
                        freeVolunteer,
                        parsedSession,
                        parsedMonthly,
                        scheduleText,
                        nextLiveTitle,
                        nextLiveAtText,
                        liveStreamUrl
                    )
                },
                enabled = !isBusy && title.trim().length >= 2
            ) {
                Text("نشر المجموعة")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        }
    )
}

@Composable
private fun PaidEnrollmentDialog(
    course: Course,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirmPlan: (String) -> Unit
) {
    var selectedPlan by remember { mutableStateOf("per_session") }
    val selectedAmount = if (selectedPlan == "monthly") course.monthlyPrice else course.sessionPrice
    val platformCut = ((selectedAmount * PLATFORM_COMMISSION_RATE) * 100.0).roundToInt() / 100.0
    val teacherNet = ((selectedAmount - platformCut) * 100.0).roundToInt() / 100.0

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Payments, contentDescription = null, tint = EmeraldPrimary) },
        title = { Text("الاشتراك ودخول البث المباشر") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "للدخول إلى البث المباشر وجروب الشات للمعلم أ/ ${course.teacherName}، اختر باقة الاشتراك:",
                    style = MaterialTheme.typography.bodySmall
                )

                Surface(
                    onClick = { selectedPlan = "per_session" },
                    shape = RoundedCornerShape(12.dp),
                    color = if (selectedPlan == "per_session") MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                    else MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selectedPlan == "per_session",
                            onClick = { selectedPlan = "per_session" }
                        )
                        Column {
                            Text("اشتراك بالحصة الواحدة", style = MaterialTheme.typography.titleSmall)
                            Text("${course.sessionPrice.toInt()} ج.م", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                Surface(
                    onClick = { selectedPlan = "monthly" },
                    shape = RoundedCornerShape(12.dp),
                    color = if (selectedPlan == "monthly") MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                    else MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selectedPlan == "monthly",
                            onClick = { selectedPlan = "monthly" }
                        )
                        Column {
                            Text("اشتراك شهري كامل (أوفر)", style = MaterialTheme.typography.titleSmall)
                            Text("${course.monthlyPrice.toInt()} ج.م / شهر", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("تفاصيل التوزيع التلقائي:", style = MaterialTheme.typography.labelMedium)
                        Text("• إجمالي الدفع: $selectedAmount ج.م", style = MaterialTheme.typography.bodySmall)
                        Text("• صافي للمعلم (70%): $teacherNet ج.م", style = MaterialTheme.typography.bodySmall, color = EmeraldPrimary)
                        Text("• عمولة الأكاديمية (30%): $platformCut ج.م", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmPlan(selectedPlan) },
                enabled = !isBusy,
                modifier = Modifier.testTag("confirm_payment_button")
            ) {
                Text("دفع ودخول اللايف الآن")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("إلغاء")
            }
        }
    )
}
