
package com.windows.splanner

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.TooltipPlacement
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.TooltipPlacement
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class)
@OptIn(ExperimentalFoundationApi::class)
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

        // Кнопки действий: только иконки, подписи отображаются в tooltip.
        Row(
            modifier = Modifier.matchParentSize(),
            horizontalArrangement = Arrangement.End
        ) {
            SwipeActionButton(
                modifier = Modifier
                    .width(actionWidth / 3)
                    .fillMaxHeight(),
                tooltip = "Копировать",
                imageVector = Icons.Default.ContentCopy,
                contentDescription = "Копировать",
                backgroundColor = Color(0xFFE8E8E8),
                iconTint = Color(0xFF333333)
            ) {
                showMessage("Задача скопирована")
                onCopy()
            }

            SwipeActionButton(
                modifier = Modifier
                    .width(actionWidth / 3)
                    .fillMaxHeight(),
                tooltip = if (isArchived) "Восстановить" else "Архивировать",
                imageVector = if (isArchived) Icons.Default.Restore else Icons.Default.Archive,
                contentDescription = if (isArchived) "Восстановить" else "Архивировать",
                backgroundColor = Color(0xFFE8E8E8),
                iconTint = Color(0xFF333333)
            ) {
                onArchive()
                showMessage(
                    if (!isArchived) "Задача архивирована"
                    else "Задача восстановлена"
                )
            }

            SwipeActionButton(
                modifier = Modifier
                    .width(actionWidth / 3)
                    .fillMaxHeight(),
                tooltip = if (currentSelection != 3) "В корзину" else "Удалить навсегда",
                imageVector = Icons.Default.Delete,
                contentDescription = "Удалить",
                backgroundColor = Color(0xFFFBE3E3),
                iconTint = Color(0xFFB3261E)
            ) {
                showMessage(
                    if (currentSelection != 3) "Перемещено в корзину"
                    else "Удалено навсегда"
                )
                onDelete()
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


@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SwipeActionButton(
    modifier: Modifier,
    tooltip: String,
    imageVector: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    backgroundColor: Color,
    iconTint: Color,
    onClick: () -> Unit
) {
    TooltipArea(
        tooltip = {
            Surface(
                color = MaterialTheme.colorScheme.inverseSurface,
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                shape = RoundedCornerShape(8.dp),
                shadowElevation = 4.dp
            ) {
                Text(
                    text = tooltip,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.labelMedium
                )
            }
        },
        modifier = modifier,
        delayMillis = 500,
        tooltipPlacement = TooltipPlacement.CursorPoint(
            alignment = Alignment.TopStart,
            offset = DpOffset(16.dp, 16.dp)
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(backgroundColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = imageVector,
                    contentDescription = contentDescription,
                    tint = iconTint
                )
            }
        }
    }
}


@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SwipeActionButton(
    modifier: Modifier,
    tooltip: String,
    imageVector: ImageVector,
    contentDescription: String,
    backgroundColor: Color,
    iconTint: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        TooltipArea(
            tooltip = {
                Surface(
                    color = MaterialTheme.colorScheme.inverseSurface,
                    contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                    shape = RoundedCornerShape(8.dp),
                    shadowElevation = 4.dp
                ) {
                    Text(
                        text = tooltip,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            },
            delayMillis = 500,
            tooltipPlacement = TooltipPlacement.ComponentRect(
                anchor = Alignment.TopCenter,
                alignment = Alignment.BottomCenter,
                offset = DpOffset(0.dp, (-8).dp)
            )
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(backgroundColor)
                    .clickable(onClick = onClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = imageVector,
                    contentDescription = contentDescription,
                    tint = iconTint
                )
            }
        }
    }
}
