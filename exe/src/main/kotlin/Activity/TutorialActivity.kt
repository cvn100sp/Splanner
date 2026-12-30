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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
            .background(MaterialTheme.colorScheme.background)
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
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.weight(1f))
                OutlinedButton(onClick = onFinish) {
                    Text("Пропустить")
                }
            }

            Spacer(Modifier.height(36.dp))

            Box(
                modifier = Modifier
                    .size(116.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.material3.Icon(
                    imageVector = page.icon,
                    contentDescription = null,
                    modifier = Modifier.size(58.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            Spacer(Modifier.height(34.dp))

            Text(
                text = page.title,
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(14.dp))

            Text(
                text = page.description,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(22.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.62f)
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Text(
                    text = page.detail,
                    modifier = Modifier.padding(horizontal = 28.dp, vertical = 24.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    lineHeight = 26.sp
                )
            }

            Spacer(Modifier.height(36.dp))

            LinearProgressIndicator(
                progress = { (pageIndex + 1).toFloat() / tutorialPages.size },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))

            Text(
                text = "Шаг ${pageIndex + 1} из ${tutorialPages.size}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(28.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { pageIndex-- },
                    enabled = pageIndex > 0
                ) {
                    Text("Назад")
                }

                Button(
                    onClick = {
                        if (isLastPage) onFinish() else pageIndex++
                    }
                ) {
                    Text(if (isLastPage) "Завершить" else "Далее")
                }
            }
        }
    }
}
