package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.Course
import com.example.data.GroupMessage
import com.example.data.UserProfile
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ChatAlertBubbleDark
import com.example.ui.theme.ChatAlertBubbleLight
import com.example.ui.theme.ChatStudentBubbleDark
import com.example.ui.theme.ChatStudentBubbleLight
import com.example.ui.theme.ChatTeacherBubbleDark
import com.example.ui.theme.ChatTeacherBubbleLight
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.LiveRed
import com.example.ui.theme.NavySecondary
import com.example.ui.viewmodel.UiState
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CourseGroupScreen(
    course: Course,
    profile: UserProfile,
    isAdminOwner: Boolean,
    messagesState: UiState<List<GroupMessage>>,
    onBack: () -> Unit,
    onToggleLive: (liveActive: Boolean, liveTitle: String, liveUrl: String) -> Unit,
    onSendMessage: (
        messageType: String,
        text: String,
        attachmentTitle: String?,
        attachmentUrl: String?
    ) -> Unit,
    onRecordAttendance: () -> Unit
) {
    BackHandler { onBack() }

    val uriHandler = LocalUriHandler.current
    val isTeacherOrAdmin = isAdminOwner || course.teacherId == profile.userId

    var messageText by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf("text") }
    var attachmentTitle by remember { mutableStateOf("") }
    var attachmentUrl by remember { mutableStateOf("") }
    var showLiveConfigDialog by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val messages = (messagesState as? UiState.Success)?.data.orEmpty()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        // WhatsApp-style Group Top Header
        Surface(
            color = NavySecondary,
            shadowElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("group_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "العودة",
                        tint = Color.White
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = course.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                    Text(
                        text = "أ/ ${course.teacherName} • ${course.memberCount} عضو",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFA7F3D0)
                    )
                }
                if (course.liveActive) {
                    Surface(
                        color = LiveRed,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "LIVE الآن",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        // Live Classroom Card
        LiveClassroomBanner(
            course = course,
            isTeacherOrAdmin = isTeacherOrAdmin,
            onOpenLiveUrl = { url ->
                if (url.isNotBlank()) {
                    runCatching { uriHandler.openUri(url) }
                }
            },
            onRecordAttendance = onRecordAttendance,
            onOpenLiveControl = { showLiveConfigDialog = true },
            onStopLive = {
                onToggleLive(false, course.nextLiveTitle, course.liveStreamUrl)
            }
        )

        // Messages Feed
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (messagesState) {
                is UiState.Loading -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }

                is UiState.Error -> {
                    Text(
                        text = messagesState.message,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(16.dp)
                    )
                }

                is UiState.Success -> {
                    if (messages.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Campaign,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "مرحباً بكم في جروب ${course.title}",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "هنا ينشر المعلم تسجيلات الفيديو والروابط ومواعيد البث المباشر ويتفاعل معكم.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(messages, key = { it.id }) { msg ->
                                ChatMessageBubble(
                                    message = msg,
                                    isMine = msg.senderId == profile.userId,
                                    onOpenLink = { url ->
                                        if (url.isNotBlank()) {
                                            runCatching { uriHandler.openUri(url) }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom WhatsApp-style Composer
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isTeacherOrAdmin) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = selectedType == "text",
                            onClick = { selectedType = "text" },
                            label = { Text("رسالة") }
                        )
                        FilterChip(
                            selected = selectedType == "video_recording",
                            onClick = { selectedType = "video_recording" },
                            label = { Text("تسجيل فيديو 🎥") }
                        )
                        FilterChip(
                            selected = selectedType == "study_link",
                            onClick = { selectedType = "study_link" },
                            label = { Text("رابط مذكرة 🔗") }
                        )
                        FilterChip(
                            selected = selectedType == "live_alert",
                            onClick = { selectedType = "live_alert" },
                            label = { Text("موعد بث مباشر 🔴") }
                        )
                    }

                    if (selectedType == "video_recording" || selectedType == "study_link") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = attachmentTitle,
                                onValueChange = { attachmentTitle = it },
                                label = { Text("عنوان الفيديو / الملف") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = attachmentUrl,
                                onValueChange = { attachmentUrl = it },
                                label = { Text("الرابط https://") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = messageText,
                        onValueChange = { messageText = it },
                        placeholder = {
                            Text(
                                when (selectedType) {
                                    "video_recording" -> "اكتب شرحاً لتسجيل الحصة..."
                                    "study_link" -> "اكتب تفاصيل الملف أو الرابط..."
                                    "live_alert" -> "اكتب موعد وتفاصيل البث المباشر..."
                                    else -> "اكتب رسالتك أو سؤالك هنا..."
                                }
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("group_message_input"),
                        shape = RoundedCornerShape(24.dp),
                        maxLines = 3
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        onClick = {
                            if (messageText.isNotBlank()) {
                                onSendMessage(
                                    selectedType,
                                    messageText,
                                    attachmentTitle.takeIf { it.isNotBlank() },
                                    attachmentUrl.takeIf { it.isNotBlank() }
                                )
                                messageText = ""
                                attachmentTitle = ""
                                attachmentUrl = ""
                                selectedType = "text"
                            }
                        },
                        color = EmeraldPrimary,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("send_group_message_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "إرسال الرسالة",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showLiveConfigDialog) {
        var liveTitleInput by remember { mutableStateOf(course.nextLiveTitle) }
        var liveUrlInput by remember { mutableStateOf(course.liveStreamUrl.ifBlank { "https://meet.google.com/" }) }
        AlertDialog(
            onDismissRequest = { showLiveConfigDialog = false },
            title = { Text("تشغيل البث المباشر للطلاب") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = liveTitleInput,
                        onValueChange = { liveTitleInput = it },
                        label = { Text("عنوان حصة البث") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = liveUrlInput,
                        onValueChange = { liveUrlInput = it },
                        label = { Text("رابط غرفة البث المباشر") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onToggleLive(true, liveTitleInput, liveUrlInput)
                        onSendMessage(
                            "live_alert",
                            "بدأ البث المباشر الآن: $liveTitleInput — انضموا فوراً!",
                            "فتح البث المباشر",
                            liveUrlInput
                        )
                        showLiveConfigDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = LiveRed)
                ) {
                    Text("بدء البث المباشر الآن")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLiveConfigDialog = false }) {
                    Text("إلغاء")
                }
            }
        )
    }
}

@Composable
private fun LiveClassroomBanner(
    course: Course,
    isTeacherOrAdmin: Boolean,
    onOpenLiveUrl: (String) -> Unit,
    onRecordAttendance: () -> Unit,
    onOpenLiveControl: () -> Unit,
    onStopLive: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (course.liveActive) LiveRed.copy(alpha = 0.10f)
            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
        )
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.LiveTv,
                        contentDescription = null,
                        tint = if (course.liveActive) LiveRed else MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = if (course.liveActive) "البث المباشر شغال: ${course.nextLiveTitle}"
                            else "البث القادم: ${course.nextLiveTitle}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "الموعد: ${course.nextLiveAtText} • الجدول: ${course.scheduleText}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (course.liveActive && course.liveStreamUrl.isNotBlank()) {
                    Button(
                        onClick = { onOpenLiveUrl(course.liveStreamUrl) },
                        colors = ButtonDefaults.buttonColors(containerColor = LiveRed),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("فتح البث")
                    }
                }

                if (course.liveActive && !isTeacherOrAdmin) {
                    OutlinedButton(
                        onClick = onRecordAttendance,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("تسجيل حضور +15")
                    }
                }

                if (isTeacherOrAdmin) {
                    if (course.liveActive) {
                        OutlinedButton(
                            onClick = onStopLive,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.StopCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("إنهاء البث")
                        }
                    } else {
                        Button(
                            onClick = onOpenLiveControl,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.RadioButtonChecked, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("تشغيل البث المباشر الآن")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatMessageBubble(
    message: GroupMessage,
    isMine: Boolean,
    onOpenLink: (String) -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val bubbleColor = when {
        message.messageType == "live_alert" -> if (isDark) ChatAlertBubbleDark else ChatAlertBubbleLight
        message.senderRole == "teacher" || isMine -> if (isDark) ChatTeacherBubbleDark else ChatTeacherBubbleLight
        else -> if (isDark) ChatStudentBubbleDark else ChatStudentBubbleLight
    }

    val timeLabel = remember(message.createdAt) {
        message.createdAt?.toDate()?.let {
            SimpleDateFormat("hh:mm a", Locale.forLanguageTag("ar")).format(it)
        } ?: "الآن"
    }

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = if (isMine) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Surface(
            color = bubbleColor,
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isMine) 16.dp else 4.dp,
                bottomEnd = if (isMine) 4.dp else 16.dp
            ),
            tonalElevation = 1.dp,
            modifier = Modifier.widthIn(max = 310.dp)
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (message.senderRole == "teacher") "أ/ ${message.senderName} • المعلم"
                        else message.senderName,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (message.senderRole == "teacher") EmeraldPrimary
                        else MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = timeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (message.messageType == "live_alert") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Campaign, contentDescription = null, tint = AmberGold, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("إعلان بث مباشر", style = MaterialTheme.typography.labelMedium, color = AmberGold)
                    }
                }

                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (message.attachmentUrl.isNotBlank()) {
                    OutlinedButton(
                        onClick = { onOpenLink(message.attachmentUrl) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = if (message.messageType == "video_recording") Icons.Filled.PlayCircle else Icons.Filled.Link,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = message.attachmentTitle.ifBlank {
                                if (message.messageType == "video_recording") "مشاهدة تسجيل الحصة" else "فتح الرابط المرفق"
                            }
                        )
                    }
                }
            }
        }
    }
}
