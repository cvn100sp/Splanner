package com.windows.splanner

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
    val icon: ImageVector,
    val showSwipeDemo: Boolean = false
)

private val tutorialPages = listOf(
    TutorialPage(
        title = "Добро пожаловать в Splanner",
        description = "Превращайте большие планы в понятные и выполнимые шаги.",
        detail = "Создавайте цели, разбивайте их на задачи, планируйте сроки и следите за результатом.",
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
        title = "Свайп карточки открывает действия",
        description = "Проведите карточку цели влево, чтобы показать кнопки.",
        detail = "На карточке появятся действия: скопировать, отправить в архив или переместить в корзину. В архиве можно восстановить цель.",
        icon = Icons.Default.ArrowBack,
        showSwipeDemo = true
    ),
    TutorialPage(
        title = "Защищённая папка",
        description = "Храните конфиденциальные цели отдельно.",
        detail = "Откройте защищённую папку и пройдите проверку Windows Hello. Данные защищённого хранилища доступны только после авторизации.",
        icon = Icons.Default.Security
    ),
    TutorialPage(
        title = "Центр уведомлений",
        description = "Не пропускайте важные сроки и события.",
        detail = "Откройте центр уведомлений по значку колокольчика. Здесь можно просматривать уведомления, отмечать их прочитанными и очищать историю.",
        icon = Icons.Default.Notifications
    ),
    TutorialPage(
        title = "Поиск Windows",
        description = "Находите цели и задачи прямо из поиска Windows.",
        detail = "После регистрации поискового провайдера Splanner его цели и задачи появляются в Windows Search. Нажатие на результат открывает соответствующий элемент в приложении.",
        icon = Icons.Default.Search
    ),
    TutorialPage(
        title = "Отчёты и статистика",
        description = "Оценивайте прогресс и динамику выполнения.",
        detail = "Отчёты показывают общий прогресс, динамику целей и статистику задач. Можно выбрать период, отфильтровать цели и экспортировать данные.",
        icon = Icons.Default.BarChart
    ),
    TutorialPage(
        title = "Папки задач",
        description = "Группируйте задачи внутри каждой цели.",
        detail = "Создавайте папки задач, перемещайте в них связанные задачи и открывайте папки отдельно. Так длинный список остаётся удобным.",
        icon = Icons.Default.Folder
    ),
    TutorialPage(
        title = "Папки для задач",
        description = "Разделяйте задачи по смыслу и назначению.",
        detail = "Для группировки задач используйте папки, которые находятся в верхней части экрана, а выполнение отмечайте флажком задачи.",
        icon = Icons.Default.Label
    ),
    TutorialPage(
        title = "Корзина",
        description = "Удалённые цели можно восстановить.",
        detail = "Перемещайте ненужные цели в корзину свайпом карточки. Из корзины их можно удалить навсегда; также доступна очистка корзины.",
        icon = Icons.Default.Delete
    )
)

@Composable
fun TutorialScreen(
    onFinish: () -> Unit
) {
    var pageIndex by remember { mutableIntStateOf(0) }
    val colors = MaterialTheme.colorScheme
    val page = tutorialPages[pageIndex]
    val isLastPage = pageIndex == tutorialPages.lastIndex

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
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
                    color = colors.primary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.4.sp
                )
                Spacer(Modifier.weight(1f))
                OutlinedButton(
                    onClick = onFinish,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = colors.onSurfaceVariant
                    ),
                    border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.65f))
                ) {
                    Text("Пропустить")
                }
            }

            AnimatedContent(
                targetState = pageIndex,
                transitionSpec = {
                    val enter = slideInHorizontally(
                        initialOffsetX = { it / 5 },
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    ) + fadeIn()
                    val exit = slideOutHorizontally(
                        targetOffsetX = { -it / 5 },
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium
                        )
                    ) + fadeOut()
                    enter togetherWith exit
                },
                label = "TutorialPageSpring"
            ) { animatedPageIndex ->
                val animatedPage = tutorialPages[animatedPageIndex]
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(116.dp)
                            .clip(CircleShape)
                            .background(colors.primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = animatedPage.icon,
                            contentDescription = null,
                            modifier = Modifier.size(58.dp),
                            tint = colors.primary
                        )
                    }

                    Spacer(Modifier.height(34.dp))

                    Text(
                        text = animatedPage.title,
                        color = colors.onBackground,
                        fontSize = 30.sp,
                        lineHeight = 38.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )

                    Spacer(Modifier.height(14.dp))

                    Text(
                        text = animatedPage.description,
                        color = colors.onSurfaceVariant,
                        fontSize = 20.sp,
                        lineHeight = 28.sp,
                        textAlign = TextAlign.Center
                    )

                    Spacer(Modifier.height(22.dp))

                    if (animatedPage.showSwipeDemo) {
                        SwipeGestureDemo()
                        Spacer(Modifier.height(18.dp))
                    }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = colors.surfaceVariant),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                    ) {
                        Text(
                            text = animatedPage.detail,
                            modifier = Modifier.padding(horizontal = 28.dp, vertical = 24.dp),
                            color = colors.onSurfaceVariant,
                            fontSize = 15.sp,
                            lineHeight = 24.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            Spacer(Modifier.height(36.dp))

            LinearProgressIndicator(
                progress = { (pageIndex + 1).toFloat() / tutorialPages.size },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape),
                color = colors.primary,
                trackColor = colors.surfaceVariant
            )

            Spacer(Modifier.height(12.dp))

            Text(
                text = "Шаг ${pageIndex + 1} из ${tutorialPages.size}",
                color = colors.onSurfaceVariant,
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
                        contentColor = colors.onSurfaceVariant,
                        disabledContentColor = colors.onSurfaceVariant.copy(alpha = 0.38f)
                    ),
                    border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.45f))
                ) {
                    Text("Назад")
                }

                Button(
                    onClick = {
                        if (isLastPage) onFinish() else pageIndex++
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary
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

@Composable
private fun SwipeGestureDemo() {
    val transition = rememberInfiniteTransition(label = "tutorialSwipe")
    val offset by transition.animateFloat(
        initialValue = 0f,
        targetValue = -76f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cardOffset"
    )
    val colors = MaterialTheme.colorScheme

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surfaceVariant)
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(76.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.surface)
        ) {
            Row(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = "Копировать", tint = colors.onSurfaceVariant)
                Icon(Icons.Default.Archive, contentDescription = "Архивировать", tint = colors.onSurfaceVariant)
                Icon(Icons.Default.Delete, contentDescription = "В корзину", tint = colors.error)
            }
            Row(
                modifier = Modifier
                    .offset(x = offset.dp)
                    .fillMaxSize()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.primaryContainer)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Моя цель", color = colors.onPrimaryContainer, fontWeight = FontWeight.SemiBold)
                    Text("Карточка цели", color = colors.onPrimaryContainer.copy(alpha = 0.75f), fontSize = 12.sp)
                }
                Icon(Icons.Default.ArrowBack, contentDescription = "Свайп влево", tint = colors.onPrimaryContainer)
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "← Проведите карточку влево",
            color = colors.onSurfaceVariant,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
