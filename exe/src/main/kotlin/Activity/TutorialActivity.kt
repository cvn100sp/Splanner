package com.windows.splanner

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class TutorialPage(
    val title: String,
    val description: String,
    val detail: String,
    val icon: ImageVector
)

private val tutorialPages = listOf(
    TutorialPage(
        title = "Добро пожаловать в Splanner",
        description = "Превращайте большие планы в понятные и выполнимые шаги.",
        detail = "Splanner помогает организовать цели, следить за прогрессом и не забывать о важных сроках.",
        icon = Icons.Default.HelpOutline
    ),
    TutorialPage(
        title = "Начните с цели",
        description = "Опишите результат, которого хотите достичь.",
        detail = "У цели могут быть описание, срок и статус. Создавайте отдельные цели для разных направлений жизни и работы.",
        icon = Icons.Default.Flag
    ),
    TutorialPage(
        title = "Разбейте цель на задачи",
        description = "Большая цель становится проще, когда у неё есть конкретные шаги.",
        detail = "Добавляйте задачи, назначайте сроки и отмечайте выполнение. Прогресс цели будет отражать выполненную работу.",
        icon = Icons.Default.ListAlt
    ),
    TutorialPage(
        title = "Планируйте по датам",
        description = "Используйте календарь, чтобы видеть предстоящие сроки.",
        detail = "Календарь помогает ориентироваться в задачах и целях по датам. Открывайте цель прямо из календаря.",
        icon = Icons.Default.CalendarMonth
    ),
    TutorialPage(
        title = "Следите за результатом",
        description = "Отчёты помогают оценить свой прогресс.",
        detail = "Просматривайте статистику выполнения, настраивайте приложение под себя и используйте защищённую папку для конфиденциальных целей.",
        icon = Icons.Default.BarChart
    )
)

// Tutorial intentionally uses a fixed palette and does not inherit wallpaper/app theme colors.
private val tutorialBackground = Color(0xFF141318)
private val tutorialSurface = Color(0xFF24212B)
private val tutorialSurfaceVariant = Color(0xFF302B38)
private val tutorialAccent = Color(0xFFB69CFF)
private val tutorialText = Color(0xFFF4F0FA)
private val tutorialSecondaryText = Color(0xFFC8C0D2)
private val tutorialMutedText = Color(0xFFA69DB3)

@Composable
fun TutorialScreen(
    onFinish: () -> Unit
) {
    var pageIndex by remember { mutableIntStateOf(0) }
    val page = tutorialPages[pageIndex]
    val isLastPage = pageIndex == tutorialPages.lastIndex

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tutorialBackground)
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 880.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "SPLANNER  /  ЗНАКОМСТВО",
                    color = tutorialAccent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.4.sp
                )
                Spacer(Modifier.weight(1f))
                OutlinedButton(
                    onClick = onFinish,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = tutorialSecondaryText
                    ),
                    border = OutlinedButtonDefaults.outlinedButtonBorder.copy(
                        brush = androidx.compose.ui.graphics.SolidColor(tutorialMutedText.copy(alpha = 0.55f))
                    )
                ) {
                    Text("Пропустить")
                }
            }

            Spacer(Modifier.height(36.dp))

            Box(
                modifier = Modifier
                    .size(116.dp)
                    .clip(CircleShape)
                    .background(tutorialAccent.copy(alpha = 0.24f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = page.icon,
                    contentDescription = null,
                    modifier = Modifier.size(58.dp),
                    tint = tutorialAccent
                )
            }

            Spacer(Modifier.height(34.dp))

            Text(
                text = page.title,
                color = tutorialText,
                fontSize = 30.sp,
                lineHeight = 38.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(14.dp))

            Text(
                text = page.description,
                color = tutorialSecondaryText,
                fontSize = 20.sp,
                lineHeight = 28.sp,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(22.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = tutorialSurface),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Text(
                    text = page.detail,
                    modifier = Modifier.padding(horizontal = 28.dp, vertical = 24.dp),
                    color = tutorialSecondaryText,
                    fontSize = 15.sp,
                    lineHeight = 24.sp,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(Modifier.height(36.dp))

            LinearProgressIndicator(
                progress = { (pageIndex + 1).toFloat() / tutorialPages.size },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape),
                color = tutorialAccent,
                trackColor = tutorialSurfaceVariant
            )

            Spacer(Modifier.height(12.dp))

            Text(
                text = "Шаг ${pageIndex + 1} из ${tutorialPages.size}",
                color = tutorialMutedText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )

            Spacer(Modifier.height(28.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { pageIndex-- },
                    enabled = pageIndex > 0,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = tutorialSecondaryText,
                        disabledContentColor = tutorialMutedText.copy(alpha = 0.4f)
                    ),
                    border = OutlinedButtonDefaults.outlinedButtonBorder.copy(
                        brush = androidx.compose.ui.graphics.SolidColor(tutorialMutedText.copy(alpha = 0.35f))
                    )
                ) {
                    Text("Назад")
                }

                Button(
                    onClick = {
                        if (isLastPage) onFinish() else pageIndex++
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tutorialAccent,
                        contentColor = Color(0xFF211A2B)
                    )
                ) {
                    Text(
                        text = if (isLastPage) "Завершить" else "Далее",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
