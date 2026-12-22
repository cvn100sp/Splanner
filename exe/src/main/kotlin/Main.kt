package com.windows.splanner

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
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
import java.io.File

var notificationOpenHandler: ((Int, Int?) -> Unit)? = null
private var pendingUriTarget: SplannerUriTarget? = null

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

fun shareTaskWithWindows(goal: Goal, task: GoalTask) {
    if (hwnd == 0L) {
        showMessage("Не удалось определить окно Splanner")
        return
    }

    val title = task.title.ifBlank { "Задача" }
    val text = buildString {
        appendLine(title)
        appendLine()
        appendLine("Цель: \${goal.title}")

        if (task.description.isNotBlank()) {
            appendLine()
            appendLine(task.description)
        }

        appendLine()
        appendLine("Статус: \${if (task.completed) "Выполнена" else "Не выполнена"}")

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
    SecureGoalsDatabase.initialize()
    SettingsProvider.initialize()
    WindowsSearchIndex.sync()
    NotificationDatabase.initialize()
    notifySend.initialize()
    notifySend.post_all()
    notifySend.startScheduler()

    pendingUriTarget = args.firstNotNullOfOrNull(SplannerUriHandler::parse)

    if (System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) {
        WindowsUriHandler.register()
        WindowsSearchProviderRegistration.register()
    }

    Window(
        onCloseRequest = {
            notifySend.shutdown()
            exitApplication()
        },
        title = "Цель. Код будущего"
    ) {
        MaterialTheme {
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
    }

    NavHost(
        navController = navController,
        startDestination = Routes.STARTUP
    ) {
        composable(Routes.STARTUP) {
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

        composable(Routes.MAIN) {
            MainScreen(
                onBack = {
                    navController.popBackStack()
                },
                onSecureIntent = {
                    WindowsHelloManager.isTouchIDsuccess(hwnd = hwnd)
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
