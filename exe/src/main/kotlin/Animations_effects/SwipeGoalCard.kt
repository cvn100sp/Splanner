
package com.windows.splanner

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun SwipeGoalCard(
    goal: Goal,
    isRevealed: Boolean,
    onRevealChange: (Boolean) -> Unit,
    onClick: () -> Unit,
    onArchive: () -> Unit,
    onDelete: () -> Unit,
    onCopy: () -> Unit,
    isArchived: Boolean = false,
    onStateChange: (Int) -> Unit
) {
    val actionWidth = 264.dp

    val density = LocalDensity.current
    val actionWidthPx = with(density) {
        actionWidth.toPx()
    }

    val scope = rememberCoroutineScope()

    val offsetX = remember(goal.id) {
        Animatable(
            if (isRevealed) -actionWidthPx else 0f
        )
    }

    var dragOffset by remember(goal.id) {
        mutableStateOf(0f)
    }

    var isDragging by remember(goal.id) {
        mutableStateOf(false)
    }

    val latestRevealed by rememberUpdatedState(isRevealed)
    val latestRevealChange by rememberUpdatedState(onRevealChange)

    // Синхронизация положения карточки с внешним состоянием.
    LaunchedEffect(isRevealed, actionWidthPx) {
        offsetX.animateTo(
            targetValue = if (isRevealed) {
                -actionWidthPx
            } else {
                0f
            },
            animationSpec = tween(220)
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clipToBounds()
            .pointerInput(goal.id, actionWidthPx) {

                detectHorizontalDragGestures(
                    onDragStart = {
                        isDragging = true
                        dragOffset = offsetX.value

                        scope.launch {
                            offsetX.stop()
                        }
                    },

                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()

                        dragOffset = (
                                dragOffset + dragAmount
                                ).coerceIn(
                                -actionWidthPx,
                                0f
                            )

                        scope.launch {
                            offsetX.snapTo(dragOffset)
                        }
                    },

                    onDragEnd = {
                        isDragging = false

                        val shouldOpen =
                            dragOffset < -actionWidthPx / 3

                        latestRevealChange(shouldOpen)

                        scope.launch {
                            offsetX.animateTo(
                                targetValue = if (shouldOpen) {
                                    -actionWidthPx
                                } else {
                                    0f
                                },
                                animationSpec = tween(220)
                            )
                        }
                    },

                    onDragCancel = {
                        isDragging = false

                        scope.launch {
                            offsetX.animateTo(
                                targetValue = if (latestRevealed) {
                                    -actionWidthPx
                                } else {
                                    0f
                                },
                                animationSpec = tween(220)
                            )
                        }
                    }
                )
            }
    ) {

        // Кнопки действий
        Row(
            modifier = Modifier.matchParentSize(),
            horizontalArrangement = Arrangement.End
        ) {

            // Копирование
            Column(
                modifier = Modifier
                    .width(actionWidth / 3)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(21.dp))
                    .background(Color.Yellow)
                    .clickable {
                        showMessage("Задача скопирована")
                        onCopy()
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = "Копировать",
                    tint = Color.Black
                )

                Text(
                    text = "Копировать",
                    color = Color.Black
                )
            }

            // Архивирование / восстановление
            Column(
                modifier = Modifier
                    .width(actionWidth / 3)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(21.dp))
                    .background(Color.Green)
                    .clickable {
                        onArchive()
                        showMessage(if(!isArchived) "Задача архивирована" else "Задача восстановлена")
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = if (isArchived) {
                        Icons.Default.Restore
                    } else {
                        Icons.Default.Archive
                    },
                    contentDescription = if (isArchived) {
                        "Восстановить"
                    } else {
                        "Архивировать"
                    },
                    tint = Color.Black
                )

                Text(
                    text = if (isArchived) {
                        "Восстановить"
                    } else {
                        "Архивировать"
                    },
                    color = Color.Black
                )
            }

            // Удаление
            Column(
                modifier = Modifier
                    .width(actionWidth / 3)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(21.dp))
                    .background(Color(0xFFE53935))
                    .clickable {
                        showMessage(if(currentSelection!=3) "Перемещено в корзину" else "Удалено навсегда")
                        onDelete()
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Удалить",
                    tint = Color.Black
                )

                Text(
                    text = "Удалить",
                    color = Color.Black
                )
            }
        }

        // Основная карточка
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = offsetX.value.roundToInt(),
                        y = 0
                    )
                }
                .fillMaxWidth()
                .clickable(
                    enabled = !isDragging && offsetX.value == 0f
                ) {
                    onClick()
                }
        ) {
            UX.GoalCard(
                goal = goal,
                onClick = {
                    if (!isDragging && offsetX.value == 0f) {
                        onClick()
                    }
                },
                onStateChange = onStateChange
            )
        }
    }
}
