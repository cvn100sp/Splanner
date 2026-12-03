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
    onCopy: ()-> Unit,
    isArchived: Boolean = false,
    onStateChange: (Int) -> Unit
) {
    val actionWidth = 264.dp

    val density = LocalDensity.current
    val actionWidthPx = with(density) {
        actionWidth.toPx()
    }

    val offsetX = remember(goal.id, actionWidthPx) {
        Animatable(
            if (isRevealed) -actionWidthPx else 0f
        )
    }

    val scope = rememberCoroutineScope()

    var dragOffset by remember(goal.id) {
        mutableStateOf(0f)
    }

    val latestRevealed by rememberUpdatedState(isRevealed)
    val latestRevealChange by rememberUpdatedState(onRevealChange)

    // Синхронизация с состоянием остальных карточек
    LaunchedEffect(isRevealed) {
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
                        dragOffset = offsetX.value

                        scope.launch {
                            offsetX.stop()
                        }
                    },

                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()

                        dragOffset = (
                                dragOffset + dragAmount
                                ).coerceIn(-actionWidthPx, 0f)

                        scope.launch {
                            offsetX.snapTo(dragOffset)
                        }
                    },

                    onDragEnd = {
                        val shouldOpen =
                            dragOffset < -actionWidthPx / 3

                        val target = if (shouldOpen) {
                            -actionWidthPx
                        } else {
                            0f
                        }

                        if (shouldOpen != latestRevealed) {
                            // Состояние изменится, LaunchedEffect
                            // выполнит анимацию от текущей позиции.
                            latestRevealChange(shouldOpen)
                        } else {
                            // Состояние не изменилось:
                            // самостоятельно доводим до края.
                            scope.launch {
                                offsetX.animateTo(
                                    targetValue = target,
                                    animationSpec = tween(220)
                                )
                            }
                        }
                    },

                    onDragCancel = {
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
            Column(
                modifier = Modifier
                    .width(actionWidth / 3)
                    .fillMaxHeight()
                    .clip(
                        RoundedCornerShape(
                            21.dp
                        )
                    )
                    .background(Color.Yellow)
                    .clickable {
                        onCopy()
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = null,
                    tint = Color.Black
                )

                Text(
                    "Копировать",
                    color = Color.Black
                )
            }

            Column(
                modifier = Modifier
                    .width(actionWidth / 3)
                    .fillMaxHeight()
                    .clip(
                        RoundedCornerShape(
                            21.dp
                        )
                    )
                    .background(Color.Green)
                    .clickable {
                        onArchive()
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector =  when(isArchived){
                        false -> Icons.Default.Archive
                        else -> Icons.Default.Restore
                    },
                    contentDescription = null,
                    tint = Color.Black
                )

                Text(
                    when(isArchived){
                        false -> "Архивировать"
                        else -> "Восстановить"
                    },
                    color = Color.Black
                )
            }

            Column(
                modifier = Modifier
                    .width(actionWidth / 3)
                    .fillMaxHeight()
                    .clip(
                        RoundedCornerShape(
                            21.dp
                        )
                    )
                    .background(Color(0xFFE53935))
                    .clickable {
                        onDelete()
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "Удалить",
                    tint = Color.Black
                )

                Text(
                    "Удалить",
                    color = Color.Black
                )
            }
        }

        // Карточка
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        offsetX.value.roundToInt(),
                        0
                    )
                }
                .fillMaxWidth()
        ) {
            UX.GoalCard(
                goal = goal,
                onClick = onClick,
                onStateChange=onStateChange
            )
        }
    }
}