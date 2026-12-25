package com.windows.splanner

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.sun.jna.Native
import com.sun.jna.Pointer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.File
import javax.imageio.ImageIO

var notificationOpenHandler: ((Int, Int?) -> Unit)? = null
private var pendingUriTarget: SplannerUriTarget? = null
private var pendingJumpListAction: String? = null

var sandboxDir = File(
    System.getProperty("user.home"),
    "com.windows.splanner"
)

private object Routes {
    const val STARTUP = "startup"
    const val MAIN = "main"
    const val REPORTS = "reports"
    const val SETTINGS = "settings"
    const val TRUSTEDFOLDER = "trustedstored"
    const val CALENDARVIEW = "calendar"
}
private var hwnd: Long = 0L

private fun loadWindowIcon(): BitmapPainter? {
    val stream = object {}.javaClass.getResourceAsStream("/mipmap/ic_launcher.ico")
        ?: return null
    return runCatching {
        val bytes = stream.use { it.readBytes() }
        fun uint16(offset: Int) =
            (bytes[offset].toInt() and 0xFF) or
                ((bytes[offset + 1].toInt() and 0xFF) shl 8)
        fun uint32(offset: Int) =
            uint16(offset) or (uint16(offset + 2) shl 16)

        require(uint16(0) == 0 && uint16(2) == 1) { "Invalid ICO file" }
        val count = uint16(4)
        val images = (0 until count).mapNotNull { index ->
            val entry = 6 + index * 16
            val size = uint32(entry + 8)
            val offset = uint32(entry + 12)
            if (size <= 0 || offset < 0 || offset + size > bytes.size) {
                null
            } else {
                val image = ImageIO.read(ByteArrayInputStream(bytes, offset, size))
                image?.let { (it.width * it.height) to it }
            }
        }
        val image = images.maxByOrNull { it.first }?.second
            ?: error("ICO contains no PNG-compatible image")
        BitmapPainter(image.toComposeImageBitmap())
    }.getOrNull()
}

fun shareTaskWithWindows(goal: Goal, task: GoalTask) {
    if (hwnd == 0L) {
        showMessage("Не удалось определить окно Splanner")
        return
    }

    val title = task.title.ifBlank { "Задача" }
    val text = buildString {
        appendLine(title)
        appendLine()
        appendLine("Цель: ${goal.title}")

        if (task.description.isNotBlank()) {
            appendLine()
            appendLine(task.description)
        }

        appendLine()
        appendLine("Статус: ${if (task.completed) "Выполнена" else "Не выполнена"}")

        task.deadline?.let { date ->
            val dateText = date.format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy"))
            val timeText = task.deadlineTime?.format(
                java.time.format.DateTimeFormatter.ofPattern("HH:mm")
            ) ?: "12:00"
            appendLine("Срок: $dateText $timeText")
        }

        append("Создано в Splanner")
    }

    if (!WindowsHelloManager.shareText(hwnd, title, text)) {
        showMessage("Не удалось открыть меню «Поделиться»")
    }
}


fun main(args: Array<String>) = application {
    sandboxDir.mkdirs()
    GoalsDatabase.initialize()
    SettingsProvider.initialize()
    WindowsSearchIndex.sync()
    NotificationDatabase.initialize()
    notifySend.initialize()
    notifySend.post_all()
    notifySend.startScheduler()

    pendingUriTarget = args.firstNotNullOfOrNull(SplannerUriHandler::parse)
    pendingJumpListAction = args.firstOrNull {
        it.startsWith("--splanner-action=")
    }?.substringAfter("=")

    if (System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) {
        WindowsUriHandler.register()
        WindowsSearchProviderRegistration.register()
    }

    Window(
        onCloseRequest = {
            notifySend.shutdown()
            exitApplication()
        },
        title = "Splanner",
        icon = remember { loadWindowIcon() }
    ) {
        val theme = SettingsProvider.wallpaperTheme
        val colorScheme = when (theme) {
            1 -> darkColorScheme(
                primary = Color(0xFFB9A6FF),
                onPrimary = Color(0xFF27134D)
            )
            2 -> lightColorScheme(
                primary = Color(0xFF9B4E00),
                onPrimary = Color.White
            )
            3 -> lightColorScheme(
                primary = Color(0xFF684096),
                onPrimary = Color.White
            )
            4 -> lightColorScheme(
                primary = Color(0xFF3732A8),
                onPrimary = Color.White
            )
            else -> lightColorScheme()
        }

        MaterialTheme(colorScheme = colorScheme) {
            val navController = rememberNavController()
            hwnd = remember(window) {
                val handle = Pointer.nativeValue(Native.getWindowPointer(window))
                println("Compose HWND = 0x${handle.toString(16)}")
                handle
            }
            AppNavHost(navController)
        }
    }
}

@Composable
private fun AppNavHost(navController: NavHostController) {
    // Register the static Windows task list when the desktop UI is initialized.
    LaunchedEffect(Unit) {
        if (System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) {
            val result = runCatching {
                WindowsHelloManager.registerJumpList()
            }.getOrElse { error ->
                println("Jump List registration failed: ${error.message}")
                -1
            }
            if (result != 0) {
                println("Jump List registration returned HRESULT/status: 0x${result.toUInt().toString(16)}")
            }
        }
    }

    // goalsRefreshKey is the central invalidation signal for goal-list changes.
    // Keep the snapshot in sync even when the mutation came from another screen
    // or a notification action.
    LaunchedEffect(goalsRefreshKey) {
        withContext(Dispatchers.IO) {
            WindowsSearchIndex.sync()
        }
    }

    SideEffect {
        notificationOpenHandler = { goalId, taskId ->
            navController.navigate(Routes.MAIN) {
                launchSingleTop = true
            }
            if (taskId != null) {
                openTaskFromNotification(goalId, taskId)
            } else {
                openGoalFromNotification(goalId)
            }
        }

        pendingUriTarget?.let { target ->
            pendingUriTarget = null
            navController.navigate(Routes.MAIN) {
                launchSingleTop = true
            }
            when (target) {
                is SplannerUriTarget.Goal -> openGoalFromNotification(target.goalId)
                is SplannerUriTarget.Task ->
                    openTaskFromNotification(target.goalId, target.taskId)
            }
        }

        pendingJumpListAction?.let { action ->
            pendingJumpListAction = null
            val destination = when (action) {
                "create-goal", "main" -> Routes.MAIN
                "calendar" -> Routes.CALENDARVIEW
                "reports" -> Routes.REPORTS
                "settings" -> Routes.SETTINGS
                else -> null
            }
            if (destination != null) {
                navController.navigate(destination) {
                    popUpTo(Routes.STARTUP) { inclusive = true }
                    launchSingleTop = true
                }
                if (action == "create-goal") {
                    currentSelection = 1
                    showAddGoalDialog = true
                }
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = Routes.STARTUP
    ) {
        composable(Routes.STARTUP) {
            MaterialTheme(colorScheme = lightColorScheme()) {
                StartupScreen(
                    onContinue = {
                        navController.navigate(Routes.MAIN)
                    },
                    onReports = {
                        navController.navigate(Routes.REPORTS)
                    },
                    onSettings = {
                        navController.navigate(Routes.SETTINGS)
                    },
                    onCalendarView = {
                        navController.navigate(Routes.CALENDARVIEW)
                    }
                )
            }
        }

        composable(Routes.MAIN) {
            MainScreen(
                onBack = {
                    navController.popBackStack()
                },
                onSecureIntent = {
                    val result = WindowsHelloManager.isTouchIDsuccess(hwnd = hwnd)
                    if (result == 0) {
                        runCatching { EncryptedSecureStore.unlock() }
                            .fold(
                                onSuccess = { 0 },
                                onFailure = {
                                    showMessage("Не удалось открыть защищённое хранилище: " + it.message)
                                    -2
                                }
                            )
                    } else {
                        result
                    }
                },
                onTrustedFolderOpened = {
                    navController.navigate(Routes.TRUSTEDFOLDER)
                }
            )
        }

        composable(Routes.REPORTS) {
            ReportsScreen(
                onBack = {
                    navController.popBackStack()
                }
            )
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                onBack = {
                    navController.popBackStack()
                }
            )
        }
        composable(Routes.TRUSTEDFOLDER) {
            TrustedFolderActivity(
                onBack = {
                    navController.popBackStack()
                }
            )
        }
        composable(Routes.CALENDARVIEW) {
            CalendarActivity(
                onBack = {
                    navController.popBackStack()
                },
                onOpenGoal = { goalId ->
                    navController.navigate(Routes.MAIN) {
                        popUpTo(Routes.CALENDARVIEW) { inclusive = true }
                        launchSingleTop = true
                    }
                    openGoalFromNotification(goalId)
                }
            )
        }
    }
}
