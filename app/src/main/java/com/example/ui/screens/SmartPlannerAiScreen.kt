package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.Enrollment
import com.example.data.UserProfile
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.NavySecondary
import com.example.ui.viewmodel.AiUiState
import com.example.ui.viewmodel.UiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SmartPlannerAiScreen(
    profile: UserProfile,
    enrollmentsState: UiState<List<Enrollment>>,
    aiStudyState: AiUiState,
    onAskAi: (String) -> Unit
) {
    var promptInput by remember { mutableStateOf("") }
    val enrollments = (enrollmentsState as? UiState.Success)?.data.orEmpty()
    val subjectsSummary = remember(enrollments) {
        enrollments.map { it.subject }.distinct().joinToString("، ").ifBlank { "الرياضيات، الفيزياء، اللغة العربية" }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = NavySecondary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Psychology,
                            contentDescription = null,
                            tint = Color(0xFF34D399),
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "الخطة التعليمية الذكية",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White
                        )
                    }
                    Text(
                        text = "نجمع بين جدول نون المباشر وخطة المذاكرة الذكية. اطلب جدول مذاكرة مخصص، ملخص درس، أو خطة لتصدر ترتيب المادة.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.88f)
                    )
                    Surface(
                        color = Color.White.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.School, contentDescription = null, tint = Color(0xFFFEF3C7), modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "موادك الحالية: $subjectsSummary",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFFEF3C7)
                            )
                        }
                    }
                }
            }
        }

        item {
            Text("أفكار ذكية بضغطة واحدة", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AssistChip(
                    onClick = {
                        val prompt = "أنشئ لي خطة مذاكرة أسبوعية عملية للمرحلة ${profile.gradeLevel.ifBlank { "الثانوية" }} في المواد: $subjectsSummary، مع تخصيص وقت لحضور البث المباشر وحل الاختبارات التنافسية."
                        onAskAi(prompt)
                    },
                    label = { Text("خطة مذاكرة أسبوعية 📅") },
                    leadingIcon = { Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
                AssistChip(
                    onClick = {
                        val prompt = "أعطني استراتيجية سريعة وعملية لرفع نقاطي من ${profile.points} نقطة للوصول إلى المركز الأول في اختبارات مادة ${subjectsSummary.substringBefore("،")}."
                        onAskAi(prompt)
                    },
                    label = { Text("كيف أتصدر الترتيب؟ 🏆") }
                )
                AssistChip(
                    onClick = {
                        val prompt = "اقترح 5 نصائح ذكية للمراجعة قبل البث المباشر وبعده لتثبيت المعلومات بنسبة 90%."
                        onAskAi(prompt)
                    },
                    label = { Text("نصائح تثبيت الشرح 💡") }
                )
            }
        }

        item {
            OutlinedTextField(
                value = promptInput,
                onValueChange = { promptInput = it },
                label = { Text("اسأل المساعد التعليمي الذكي أو اطلب شرح نقطة صعبة...") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_study_prompt_input"),
                shape = RoundedCornerShape(16.dp),
                maxLines = 4
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    if (promptInput.isNotBlank()) {
                        onAskAi(promptInput)
                    }
                },
                enabled = promptInput.isNotBlank() && aiStudyState !is AiUiState.Loading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("ask_ai_study_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("توليد الخطة / الإجابة الذكية")
            }
        }

        item {
            when (aiStudyState) {
                is AiUiState.Idle -> {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "اختر أحد المقترحات الذكية بالأعلى أو اكتب سؤالك الدراسي ليبدأ التخطيط والشرح الفوري.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }

                is AiUiState.Loading -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(20.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.5.dp)
                            Spacer(Modifier.width(12.dp))
                            Text("جارٍ إعداد الخطة التعليمية الذكية...", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                is AiUiState.Streaming -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Text(
                            text = aiStudyState.text,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }

                is AiUiState.Success -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = EmeraldPrimary)
                                Spacer(Modifier.width(6.dp))
                                Text("إجابة المساعد التعليمي", style = MaterialTheme.typography.titleSmall, color = EmeraldPrimary)
                            }
                            Text(
                                text = aiStudyState.text,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }

                is AiUiState.Error -> {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = aiStudyState.message,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }
        }
    }
}
