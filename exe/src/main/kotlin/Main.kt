package com.windows.splanner

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.delay
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.res.painterResource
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
import com.materialkolor.Contrast
import com.materialkolor.ktx.rememberThemeColor
import com.materialkolor.material3.rememberDynamicColorScheme

var notificationOpenHandler: ((Int, Int?) -> Unit)? = null
private var pendingUriTarget: SplannerUriTarget? = null
private var pendingJumpListAction: String? = null

var sandboxDir = File(
    System.getProperty("user.home"),
    "com.windows.splanner"
)

private object Routes {
    const val STARTUP = "startup"
    const val TUTORIAL = "tutorial"
    const val MAIN = "main"
    const val REPORTS = "reports"
    const val SETTINGS = "settings"
    const val TRUSTEDFOLDER = "trustedstored"
    const val CALENDARVIEW = "calendar"
}
private var hwnd: Long = 0L
private var keyboardShortcutHandler: ((KeyEvent) -> Boolean)? = null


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
        // Only the URI scheme is registered at startup. The Windows Search
        // provider is installed explicitly from the Startup screen button.
        WindowsUriHandler.register()
    }

    Window(
        onCloseRequest = {
            notifySend.shutdown()
            exitApplication()
        },
        title = "Splanner",
        icon = painterResource("mipmap/ic_launcher-0.png"),
        onPreviewKeyEvent = { event ->
            keyboardShortcutHandler?.invoke(event) == true
        }
    ) {
        // 0 = dark, 1 = light, 2 = follow Windows system appearance.
        val systemDark = remember { mutableStateOf(isSystemDarkTheme()) }
        LaunchedEffect(SettingsProvider.appTheme) {
            if (SettingsProvider.appTheme == 2) {
                while (true) {
                    systemDark.value = withContext(Dispatchers.IO) {
                        isSystemDarkTheme()
                    }
                    delay(2000)
                }
            }
        }
        val useDarkTheme = SettingsProvider.appTheme == 0 ||
            (SettingsProvider.appTheme == 2 && systemDark.value)

        // Keep the selected appearance mode, but derive the complete Material 3
        // palette from the selected wallpaper so every destination shares it.
        val wallpaper = SettingsProvider.wallpaperTheme
        val wallpaperPath = when (wallpaper) {
            2 -> "/drawable/theme_2.jpeg"
            3 -> "/drawable/theme_3.jpeg"
            4 -> "/drawable/theme_4.jpeg"
            else -> "/drawable/theme_1.jpeg"
        }
        val wallpaperBitmap = remember(wallpaper) {
            loadWallpaper(wallpaperPath)
        }
        val seedFallback = if (useDarkTheme) {
            Color(0xFFB9A6FF)
        } else {
            Color(0xFF6750A4)
        }
        val wallpaperSeedColor = rememberThemeColor(
            image = wallpaperBitmap,
            fallback = seedFallback
        )
        val colorScheme = rememberDynamicColorScheme(
            seedColor = wallpaperSeedColor,
            isDark = useDarkTheme,
            contrastLevel = Contrast.High.value
        )

        MaterialTheme(colorScheme = colorScheme) {
            val navController = rememberNavController()
            val showKeyboardHelp = remember { androidx.compose.runtime.mutableStateOf(false) }
            hwnd = remember(window) {
                val handle = Pointer.nativeValue(Native.getWindowPointer(window))
                println("Compose HWND = 0x${handle.toString(16)}")
                handle
            }
            keyboardShortcutHandler = { event ->
                if (event.type != KeyEventType.KeyDown) {
                    false
                } else {
                    val ctrl = event.isCtrlPressed
                    when {
                        ctrl && event.key == Key.One -> {
                            navController.navigate(Routes.MAIN) { launchSingleTop = true }
                            true
                        }
                        ctrl && event.key == Key.Two -> {
                            navController.navigate(Routes.REPORTS) { launchSingleTop = true }
                            true
                        }
                        ctrl && event.key == Key.Three -> {
                            navController.navigate(Routes.CALENDARVIEW) { launchSingleTop = true }
                            true
                        }
                        ctrl && event.key == Key.Comma -> {
                            navController.navigate(Routes.SETTINGS) { launchSingleTop = true }
                            true
                        }
                        ctrl && event.key == Key.N -> {
                            navController.navigate(Routes.MAIN) { launchSingleTop = true }
                            currentSelection = 1
                            showAddGoalDialog = true
                            true
                        }
                        ctrl && event.key == Key.F -> {
                            navController.navigate(Routes.MAIN) { launchSingleTop = true }
                            mainSearchFocusRequest++
                            true
                        }
                        ctrl && event.key == Key.Slash -> {
                            showKeyboardHelp.value = true
                            true
                        }
                        event.key == Key.Escape -> {
                            if (showKeyboardHelp.value) {
                                showKeyboardHelp.value = false
                            } else if (!navController.popBackStack()) {
                                exitApplication()
                            }
                            true
                        }
                        else -> false
                    }
                }
            }
            androidx.compose.foundation.layout.Box {
                AppNavHost(navController)

                if (showKeyboardHelp.value) {
                    AlertDialog(
                        onDismissRequest = { showKeyboardHelp.value = false },
                        title = { Text("Справка по клавиатуре") },
                        text = {
                            androidx.compose.foundation.layout.Column {
                                Text("Ctrl + 1 — Главная")
                                Text("Ctrl + 2 — Отчёты")
                                Text("Ctrl + 3 — Календарь")
                                Text("Ctrl + , — Настройки")
                                Text("Ctrl + N — Создать цель")
                                Text("Ctrl + F — Поиск")
                                Text("Ctrl + / — Эта справка")
                                Text("Esc — Назад")
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = { showKeyboardHelp.value = false }) {
                                Text("Понятно")
                            }
                        }
                    )
                }
            }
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

    // Every goalsRefreshKey change means the searchable goal/task data changed.
    // Refresh the snapshot first, then ask Windows Search to crawl the registered root.
    LaunchedEffect(goalsRefreshKey) {
        if (System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) {
            withContext(Dispatchers.IO) {
                runCatching {
                    WindowsSearchProviderRegistration.refreshIndexAfterGoalChange()
                }.onFailure { error ->
                    System.err.println(
                        "Unable to refresh and reindex Splanner Windows Search data: ${error.message}"
                    )
                }
            }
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
        startDestination = if (SettingsProvider.getProperty("tutorial_completed") == 1) Routes.STARTUP else Routes.TUTORIAL
    ) {
        composable(Routes.TUTORIAL) {
            TutorialScreen(
                onFinish = {
                    SettingsProvider.setProperty("tutorial_completed", 1)
                    navController.navigate(Routes.STARTUP) {
                        popUpTo(Routes.TUTORIAL) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            )
        }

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
                    },
                    onTutorial = {
                        navController.navigate(Routes.TUTORIAL)
                    }
                )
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


private fun isSystemDarkTheme(): Boolean {
    return try {
        if (!System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) {
            return false
        }
        val process = ProcessBuilder(
            "reg", "query",
            "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize",
            "/v", "AppsUseLightTheme"
        ).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().use { it.readText() }
        val exitCode = process.waitFor()
        if (exitCode != 0) return false

        val value = Regex("""AppsUseLightTheme\s+REG_DWORD\s+0x([0-9a-fA-F]+)""")
            .find(output)
            ?.groupValues
            ?.getOrNull(1)
            ?.toLongOrNull(16)
        value == 0L
    } catch (_: Exception) {
        false
    }
}
