package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.Course
import com.example.data.Enrollment
import com.example.data.TransactionRecord
import com.example.data.UserProfile
import com.example.ui.theme.AmberGold
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LiveRed
import com.example.ui.theme.NavySecondary
import com.example.ui.viewmodel.UiState
import kotlin.math.roundToInt

@Composable
fun AccountRoleHubScreen(
    profile: UserProfile,
    isAdminOwner: Boolean,
    enrollmentsState: UiState<List<Enrollment>>,
    teacherTransactionsState: UiState<List<TransactionRecord>>,
    linkedStudentState: UiState<UserProfile?>,
    coursesState: UiState<List<Course>>,
    adminUsersState: UiState<List<UserProfile>>,
    adminTransactionsState: UiState<List<TransactionRecord>>,
    isBusy: Boolean,
    onLinkParentCode: (String) -> Unit,
    onOpenCourseGroup: (Course) -> Unit,
    onAdminToggleSuspend: (UserProfile) -> Unit,
    onAdminDeleteUser: (UserProfile) -> Unit,
    onDeleteCourse: (Course) -> Unit,
    onSignOut: () -> Unit
) {
    var studentCodeInput by remember { mutableStateOf("") }
    var userPendingDelete by remember { mutableStateOf<UserProfile?>(null) }
    var coursePendingDelete by remember { mutableStateOf<Course?>(null) }

    val enrollments = (enrollmentsState as? UiState.Success)?.data.orEmpty()
    val teacherTxs = (teacherTransactionsState as? UiState.Success)?.data.orEmpty()
    val courses = (coursesState as? UiState.Success)?.data.orEmpty()
    val adminUsers = (adminUsersState as? UiState.Success)?.data.orEmpty()
    val adminTxs = (adminTransactionsState as? UiState.Success)?.data.orEmpty()
    val linkedStudent = (linkedStudentState as? UiState.Success)?.data

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Profile Summary Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(profile.displayName, style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = when {
                                    isAdminOwner -> "الإدارة العليا للمنصة (صلاحية كاملة)"
                                    profile.role == "teacher" -> "معلم ${profile.subject} • اشتراك مجاني"
                                    profile.role == "parent" -> "حساب ولي أمر"
                                    else -> "طالب • ${profile.gradeLevel.ifBlank { "الأكاديمية" }}"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        OutlinedButton(
                            onClick = onSignOut,
                            modifier = Modifier.testTag("account_sign_out_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("خروج")
                        }
                    }

                    if (profile.role == "student" && profile.studentCode.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("كود ربط ولي الأمر:", style = MaterialTheme.typography.labelLarge)
                                Text(
                                    text = profile.studentCode,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // STUDENT VIEW: My Enrolled Teachers & Subscriptions
        if (profile.role == "student" || isAdminOwner) {
            item {
                Text("اشتراكاتي وحصصي (${enrollments.size})", style = MaterialTheme.typography.titleMedium)
            }
            if (enrollments.isEmpty()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "لم تشترك مع مدرسين بعد. يمكنك الانضمام مجاناً للايفات التطوعية أو الاشتراك بالحصة والشهر مع أي مدرس من الرئيسية.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(enrollments, key = { it.id }) { enr ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(enr.courseTitle, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "أ/ ${enr.teacherName} • ${
                                        when (enr.planType) {
                                            "free" -> "اشتراك مجاني"
                                            "per_session" -> "اشتراك بالحصة (${enr.paidAmount} ج.م)"
                                            else -> "اشتراك شهري (${enr.paidAmount} ج.م)"
                                        }
                                    }",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            courses.find { it.id == enr.courseId }?.let { course ->
                                TextButton(onClick = { onOpenCourseGroup(course) }) {
                                    Text("فتح الجروب")
                                }
                            }
                        }
                    }
                }
            }
        }

        // TEACHER WALLET: 70% Net Earnings vs 30% Platform Cut
        if (profile.role == "teacher") {
            val grossTotal = teacherTxs.sumOf { it.grossAmount }
            val netTotal = teacherTxs.sumOf { it.teacherPayout }
            val platformTotal = teacherTxs.sumOf { it.platformCommission }

            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = NavySecondary),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, tint = Color(0xFF34D399))
                            Spacer(Modifier.width(8.dp))
                            Text("محفظة المعلم (صافي 70%)", style = MaterialTheme.typography.titleMedium, color = Color.White)
                        }
                        Text(
                            text = "${((netTotal * 100).roundToInt() / 100.0)} ج.م",
                            style = MaterialTheme.typography.displaySmall,
                            color = Color(0xFF34D399),
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "إجمالي المدفوعات: $grossTotal ج.م • عمولة المنصة (30%): $platformTotal ج.م",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }
            }

            if (teacherTxs.isNotEmpty()) {
                item { Text("سجل أرباح الحصص والاشتراكات", style = MaterialTheme.typography.titleMedium) }
                items(teacherTxs, key = { it.id }) { tx ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${tx.studentName} • ${tx.courseTitle}", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = if (tx.planType == "monthly") "اشتراك شهري" else "اشتراك بالحصة",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("+${tx.teacherPayout} ج.م", style = MaterialTheme.typography.titleSmall, color = EmeraldPrimary)
                                Text("عمولة 30%: ${tx.platformCommission}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        // PARENT MONITORING VIEW
        if (profile.role == "parent" || isAdminOwner) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.FamilyRestroom, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("متابعة ولي الأمر للطالب", style = MaterialTheme.typography.titleMedium)
                        }

                        if (linkedStudent != null) {
                            Surface(
                                color = EmeraldPrimary.copy(alpha = 0.1f),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text("الطالب المرتبط: ${linkedStudent.displayName}", style = MaterialTheme.typography.titleMedium, color = EmeraldPrimary)
                                    Text("المرحلة: ${linkedStudent.gradeLevel.ifBlank { "الأكاديمية" }}", style = MaterialTheme.typography.bodySmall)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("النقاط: ${linkedStudent.points}", style = MaterialTheme.typography.labelLarge)
                                        Text("الاختبارات: ${linkedStudent.quizzesCompleted}", style = MaterialTheme.typography.labelLarge)
                                        Text("حضور اللايف: ${linkedStudent.attendanceCount}", style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = studentCodeInput,
                                onValueChange = { studentCodeInput = it },
                                label = { Text("كود الطالب (مثال: STU-A1B2C)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    if (studentCodeInput.isNotBlank()) {
                                        onLinkParentCode(studentCodeInput)
                                    }
                                },
                                enabled = !isBusy && studentCodeInput.isNotBlank(),
                                modifier = Modifier.height(52.dp)
                            ) {
                                Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("ربط")
                            }
                        }
                    }
                }
            }
        }

        // FULL ADMIN CONSOLE (Exclusive to Platform Owner amm765459@gmail.com)
        if (isAdminOwner) {
            val platformCommissionTotal = adminTxs.sumOf { it.platformCommission }
            val grossVolume = adminTxs.sumOf { it.grossAmount }
            val teachersCount = adminUsers.count { it.role == "teacher" }
            val studentsCount = adminUsers.count { it.role == "student" }

            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1B4B)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_dashboard_card")
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = AmberGold)
                            Spacer(Modifier.width(8.dp))
                            Text("لوحة إدارة المنصة الكاملة (لك وحدك)", style = MaterialTheme.typography.titleMedium, color = Color.White)
                        }
                        Text(
                            text = "أرباح المنصة (عمولة 30%): ${((platformCommissionTotal * 100).roundToInt() / 100.0)} ج.م",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color(0xFFFDE68A),
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "إجمالي المدفوعات: $grossVolume ج.م • المعلمون: $teachersCount • الطلاب: $studentsCount • المجموعات: ${courses.size}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }
            }

            item {
                Text("إدارة المعلمين والطلاب (استبعاد أو حذف)", style = MaterialTheme.typography.titleMedium)
            }

            items(adminUsers.filter { it.userId != profile.userId }, key = { it.userId }) { user ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.School,
                            contentDescription = null,
                            tint = if (user.status == "suspended") LiveRed else EmeraldPrimary
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(user.displayName, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "${
                                    when (user.role) {
                                        "teacher" -> "معلم ${user.subject}"
                                        "parent" -> "ولي أمر"
                                        else -> "طالب"
                                    }
                                } • ${if (user.status == "suspended") "مستبعد ⛔" else "نشط ✓"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (user.status == "suspended") LiveRed else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { onAdminToggleSuspend(user) },
                            modifier = Modifier.testTag("admin_suspend_${user.userId}")
                        ) {
                            Icon(
                                imageVector = if (user.status == "suspended") Icons.Filled.CheckCircle else Icons.Filled.Block,
                                contentDescription = if (user.status == "suspended") "إعادة تفعيل" else "استبعاد",
                                tint = if (user.status == "suspended") EmeraldPrimary else AmberGold
                            )
                        }
                        IconButton(
                            onClick = { userPendingDelete = user },
                            modifier = Modifier.testTag("admin_delete_${user.userId}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteForever,
                                contentDescription = "حذف الحساب نهائياً",
                                tint = LiveRed
                            )
                        }
                    }
                }
            }

            if (courses.isNotEmpty()) {
                item {
                    Text("إدارة المجموعات والحصص", style = MaterialTheme.typography.titleMedium)
                }
                items(courses, key = { "admin_c_${it.id}" }) { course ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(course.title, style = MaterialTheme.typography.titleSmall)
                                Text("أ/ ${course.teacherName} • ${course.subject}", style = MaterialTheme.typography.bodySmall)
                            }
                            IconButton(onClick = { coursePendingDelete = course }) {
                                Icon(Icons.Filled.DeleteForever, contentDescription = "حذف المجموعة", tint = LiveRed)
                            }
                        }
                    }
                }
            }
        }
    }

    userPendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { userPendingDelete = null },
            title = { Text("تأكيد حذف الحساب") },
            text = { Text("هل أنت متأكد من حذف حساب «${target.displayName}» نهائياً من المنصة؟") },
            confirmButton = {
                Button(
                    onClick = {
                        onAdminDeleteUser(target)
                        userPendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = LiveRed)
                ) {
                    Text("حذف نهائي")
                }
            },
            dismissButton = {
                TextButton(onClick = { userPendingDelete = null }) { Text("إلغاء") }
            }
        )
    }

    coursePendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { coursePendingDelete = null },
            title = { Text("حذف المجموعة") },
            text = { Text("هل تريد حذف مجموعة «${target.title}» من المنصة؟") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteCourse(target)
                        coursePendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = LiveRed)
                ) {
                    Text("حذف")
                }
            },
            dismissButton = {
                TextButton(onClick = { coursePendingDelete = null }) { Text("إلغاء") }
            }
        )
    }
}
