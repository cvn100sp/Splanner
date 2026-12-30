
package com.windows.splanner

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.Image
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import io.github.alexzhirkevich.compottie.LottieComposition
import io.github.alexzhirkevich.compottie.LottieCompositionSpec
import io.github.alexzhirkevich.compottie.rememberLottieAnimatable
import io.github.alexzhirkevich.compottie.rememberLottieComposition
import io.github.alexzhirkevich.compottie.rememberLottiePainter
import kotlinx.coroutines.launch
import java.awt.image.BufferedImage
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import javax.imageio.ImageIO

data class WallpaperButtonStyle(
    val containerColor: Color,
    val contentColor: Color
)

object UX {

    val MenuDpVal = 250.dp
    val HeaderDpVal = 50.dp
    val DescriptionHeightIn = 60.dp

    /**
     * Chooses the foreground color with the strongest contrast against the wallpaper.
     * The median luminance makes the result resistant to small bright/dark details.
     */
    fun autoColor(background: ImageBitmap): Color {
        if (background.width <= 0 || background.height <= 0) return Color.Black

        val pixels = background.toPixelMap()
        val columns = minOf(48, background.width)
        val rows = minOf(48, background.height)
        val luminanceSamples = ArrayList<Float>(columns * rows)

        for (row in 0 until rows) {
            val y = ((row + 0.5f) * background.height / rows).toInt()
                .coerceIn(0, background.height - 1)
            for (column in 0 until columns) {
                val x = ((column + 0.5f) * background.width / columns).toInt()
                    .coerceIn(0, background.width - 1)
                luminanceSamples += pixels[x, y].luminance()
            }
        }

        luminanceSamples.sort()
        val medianLuminance = luminanceSamples[luminanceSamples.size / 2]

        // 0.179 is the luminance at which black and white have equal WCAG contrast.
        return if (medianLuminance < 0.179f) Color.White else Color(0xFF171717)
    }

    @Composable
    fun appButtonStyle(): WallpaperButtonStyle = WallpaperButtonStyle(
        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.92f),
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
    )

    @Composable
    fun SectionButton(
        text: String,
        backgroundColor: Color = MaterialTheme.colorScheme.primary,
        isSelected: Boolean,
        onClick: () -> Unit
    ) {
        Button(
            onClick = onClick,
            modifier = Modifier
                .width(MenuDpVal - 24.dp)
                .height(56.dp),
            shape = RoundedCornerShape(
                topStart = 0.dp,
                bottomStart = 0.dp,
                topEnd = 36.dp,
                bottomEnd = 36.dp
            ),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isSelected) {
                    backgroundColor
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
                contentColor = if (isSelected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            ),
            elevation = ButtonDefaults.buttonElevation(
                defaultElevation = 0.dp,
                pressedElevation = 3.dp
            ),
            contentPadding = PaddingValues(
                horizontal = 20.dp,
                vertical = 0.dp
            )
        ) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = text,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
    }
    @OptIn(ExperimentalFoundationApi::class)
    @Composable
    fun TrustedFolderButton(
        authenticate: suspend () -> Int,
        onAuthorized: () -> Unit,
        onAuthenticationFailed: (Int) -> Unit
    ) {
        val scope = rememberCoroutineScope()
        var isBusy by remember { mutableStateOf(false) }
        val interactionSource = remember { MutableInteractionSource() }
        val isHovered by interactionSource.collectIsHoveredAsState()
        val hoverProgress by animateFloatAsState(
            targetValue = if (isHovered && !isBusy) 1f else 0f,
            animationSpec = tween(durationMillis = 180),
            label = "trustedFolderHoverScale"
        )

        val animationJson = remember {
            UX::class.java.getResourceAsStream("/Lottie/AppleBiometrics.json")
                ?.bufferedReader()
                ?.use { it.readText() }
                ?: error("AppleBiometrics.json not found in resources")
        }
        val compositionResult = rememberLottieComposition {
            LottieCompositionSpec.JsonString(animationJson)
        }
        val composition by compositionResult
        val lottieAnimatable = rememberLottieAnimatable()

        TooltipArea(
            tooltip = {
                Card(
                    shape = RoundedCornerShape(8.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                ) {
                    Text(
                        text = if (isBusy) {
                            "Выполняется авторизация..."
                        } else {
                            "Открыть защищённую папку"
                        },
                        modifier = Modifier.padding(
                            horizontal = 12.dp,
                            vertical = 8.dp
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            delayMillis = 500
        ) {
            Box(
                modifier = Modifier
                    .width(220.dp)
                    .height(185.dp)
                    .graphicsLayer {
                        val scale = 1f + 0.04f * hoverProgress
                        scaleX = scale
                        scaleY = scale
                    }
                    .clickable(
                        indication = null,
                        interactionSource = interactionSource,
                        enabled = !isBusy
                    ) {
                        scope.launch {
                            isBusy = true
                            val result = runCatching { authenticate() }.getOrElse { -1 }

                            if (result == 0) {
                                val readyComposition = compositionResult.await()
                                lottieAnimatable.animate(
                                    composition = readyComposition,
                                    iterations = 1
                                )
                                onAuthorized()
                            } else {
                                isBusy = false
                                onAuthenticationFailed(result)
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 18.dp, vertical = 30.dp),
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    tonalElevation = 6.dp,
                    shadowElevation = 8.dp
                ) {
                    Box(
                        modifier = Modifier.padding(8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = rememberLottiePainter(
                                composition = composition,
                                progress = { lottieAnimatable.progress }
                            ),
                            contentDescription = "Trusted Folder — Windows Hello",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit
                        )
                    }
                }
            }
        }
    }

    @Composable
    fun transparentButtonWithImage(
        text: String,
        textColor: Color,
        icon: ImageVector,
        containerColor: Color = Color.Transparent,
        onClick: () -> Unit
    ) {
        Button(
            onClick = onClick,
            colors = ButtonDefaults.buttonColors(
                containerColor = containerColor,
                contentColor = textColor
            ),
            elevation = ButtonDefaults.buttonElevation(
                defaultElevation = 0.dp,
                pressedElevation = 0.dp,
                focusedElevation = 0.dp,
                hoveredElevation = 0.dp,
                disabledElevation = 0.dp
            )
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null
            )

            Spacer(Modifier.width(8.dp))

            Text(
                text = text,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp
            )
        }
    }

    @Composable
    fun setWallpaper(resourcePath: String) {
        val wallpaper = remember(resourcePath) {
            val stream = object {}.javaClass.getResourceAsStream(resourcePath)
                ?: throw IllegalStateException(
                    "Изображение $resourcePath не найдено"
                )

            val image: BufferedImage = stream.use {
                ImageIO.read(it)
            } ?: throw IllegalStateException(
                "Не удалось загрузить изображение $resourcePath"
            )

            image.toComposeImageBitmap()
        }

        Image(
            bitmap = wallpaper,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
    }

    @Composable
    fun transparentButton(
        text: String,
        textColor: Color,
        onClick: () -> Unit
    ) {
        Button(
            onClick = onClick,
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.Transparent,
                contentColor = textColor
            ),
            elevation = ButtonDefaults.buttonElevation(
                defaultElevation = 0.dp,
                pressedElevation = 0.dp,
                focusedElevation = 0.dp,
                hoveredElevation = 0.dp,
                disabledElevation = 0.dp
            )
        ) {
            Text(
                text = text,
                fontWeight = FontWeight.Bold
            )
        }
    }

    @Composable
    fun GoalCard(
        goal: Goal,
        onClick: () -> Unit,
        onStateChange: (Int) -> Unit
    ) {
        val shape = RoundedCornerShape(20.dp)
        val isOverdue = getDeadlineDateTime(goal.deadline, goal.deadlineTime)
            ?.isBefore(LocalDateTime.now()) == true
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick),
            shape = shape,
            border = if (isOverdue) {
                BorderStroke(7.dp, Color.Red)
            } else {
                null
            },
            elevation = CardDefaults.cardElevation(
                defaultElevation = 2.dp
            ),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = goal.title,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )

                    Spacer(Modifier.width(8.dp))

                    GoalStateLabel(goal.state, onStateChange = onStateChange)
                }

                val descriptionScrollState = rememberScrollState()

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = DescriptionHeightIn)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(descriptionScrollState)
                            .padding(end = 8.dp)
                    ) {
                        Text(
                            text = goal.description,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                        )
                    }

                    VerticalScrollbar(
                        adapter = rememberScrollbarAdapter(descriptionScrollState),
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(8.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Прогресс",
                        fontSize = 13.sp
                    )

                    Text(
                        text = "${(goal.progress * 100).toInt()}%",
                        fontWeight = FontWeight.Bold
                    )
                }

                LinearProgressIndicator(
                    progress = { goal.progress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )

                Text(
                    text = "Срок: ${
                        when(goal.deadline){
                            null -> "Дата не задана"
                            else -> goal.deadline
                        }
                    } | ${
                        when(goal.deadlineTime){
                            null -> "Время не задано"
                            else -> goal.deadlineTime
                        }
                    }",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
            }
        }
    }
    private fun getDeadlineDateTime(
        date: LocalDate?,
        time: LocalTime?
    ): LocalDateTime? {
        return date?.atTime(time ?: LocalTime.of(12, 0))
    }
    @Composable
    fun GoalStateLabel(
        state: Int,
        onStateChange: (Int) -> Unit
    ) {
        var expanded by remember {
            mutableStateOf(false)
        }

        val states = listOf(
            GoalState.NOT_STARTED to "Не начата",
            GoalState.IN_PROGRESS to "В процессе",
            GoalState.PAUSED to "Приостановлена",
            GoalState.COMPLETED to "Выполнена",
            GoalState.CANCELLED to "Отменена"
        )

        val (label, color) = when (state) {
            GoalState.NOT_STARTED -> "Не начата" to Color.Gray
            GoalState.IN_PROGRESS -> "Активна" to Color(0xFF2196F3)
            GoalState.PAUSED -> "Приостановлена" to Color(0xFFFF9800)
            GoalState.COMPLETED -> "Завершена" to Color(0xFF4CAF50)
            GoalState.CANCELLED -> "Отменена" to Color(0xFFF44336)
            else -> "Неизвестно" to Color.Gray
        }

        Box {
            Text(
                text = label,
                color = color,
                fontSize = 12.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(color.copy(alpha = 0.12f))
                    .clickable {
                        expanded = true
                    }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = {
                    expanded = false
                }
            ) {
                states.forEach { (value, name) ->
                    DropdownMenuItem(
                        text = {
                            Text(name)
                        },
                        onClick = {
                            expanded = false
                            onStateChange(value)
                        }
                    )
                }
            }
        }
    }
    @Composable
    fun LiquidGlassButton(
        text: String,
        icon: ImageVector,
        onClick: () -> Unit,
        locked: Boolean=false
    ) {
        Button(
            onClick = onClick,
            modifier = Modifier.height(48.dp),
            shape = RoundedCornerShape(50.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (locked) {
                    MaterialTheme.colorScheme.surfaceVariant
                } else {
                    MaterialTheme.colorScheme.primary
                },
                contentColor = if (locked) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onPrimary
                }
            ),
            elevation = ButtonDefaults.buttonElevation(
                defaultElevation = 0.dp,
                pressedElevation = 0.dp,
                focusedElevation = 0.dp,
                hoveredElevation = 0.dp,
                disabledElevation = 0.dp
            ),
            contentPadding = PaddingValues(
                horizontal = 20.dp,
                vertical = 0.dp
            )
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )

                Spacer(Modifier.width(10.dp))

                Text(
                    text = text,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.sp,
                    maxLines = 1
                )
            }
        }
    }

    @Composable
    fun SpringBoardFolderWindow(
        title: String,
        onDismiss: () -> Unit,
        content: @Composable () -> Unit
    ) {
        Dialog(onDismissRequest = onDismiss) {
            Surface(
                modifier = Modifier
                    .widthIn(min = 420.dp, max = 760.dp)
                    .heightIn(min = 280.dp, max = 660.dp),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 20.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = onDismiss) { Text("Закрыть") }
                    }
                    HorizontalDivider()
                    content()
                }
            }
        }
    }

    @Composable
    fun SpringBoardFolderTile(
        name: String,
        itemCount: Int,
        onOpen: () -> Unit,
        onRename: () -> Unit,
        onDelete: () -> Unit
    ) {
        var menuExpanded by remember(name) { mutableStateOf(false) }
        val wallpaperTextColor = MaterialTheme.colorScheme.onSurface

        Column(
            modifier = Modifier
                .width(140.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.88f))
                .clickable(onClick = onOpen)
                .padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Folder,
                        contentDescription = null,
                        modifier = Modifier.size(40.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Spacer(Modifier.weight(1f))
                Box {
                    val folderMenuStyle = appButtonStyle()
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.background(
                            folderMenuStyle.containerColor,
                            CircleShape
                        ),
                        colors = IconButtonDefaults.iconButtonColors(
                            contentColor = folderMenuStyle.contentColor
                        )
                    ) {
                        Icon(
                            Icons.Default.MoreVert,
                            contentDescription = "Действия с папкой",
                            tint = folderMenuStyle.contentColor
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Переименовать") },
                            onClick = {
                                menuExpanded = false
                                onRename()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Удалить папку") },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            }
                        )
                    }
                }
            }
            Text(
                text = name,
                style = MaterialTheme.typography.titleSmall,
                color = wallpaperTextColor,
                maxLines = 1
            )
            Text(
                text = "$itemCount элементов",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    @Composable
    fun FolderAssignmentMenu(
        currentFolderId: Int?,
        folders: List<Pair<Int, String>>,
        iconTint: Color? = null,
        iconContainerColor: Color? = null,
        onMove: (Int?) -> Unit
    ) {
        var expanded by remember(currentFolderId) { mutableStateOf(false) }
        val buttonStyle = appButtonStyle()
        val resolvedIconTint = iconTint ?: buttonStyle.contentColor
        val resolvedIconContainerColor = iconContainerColor ?: buttonStyle.containerColor

        Box {
            IconButton(
                onClick = { expanded = true },
                modifier = Modifier.background(resolvedIconContainerColor, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "Переместить в папку",
                    tint = resolvedIconTint
                )
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                DropdownMenuItem(
                    text = { Text("Без папки") },
                    onClick = {
                        expanded = false
                        onMove(null)
                    }
                )
                folders.forEach { (id, name) ->
                    DropdownMenuItem(
                        text = { Text(name) },
                        onClick = {
                            expanded = false
                            onMove(id)
                        }
                    )
                }
            }
        }
    }
}
