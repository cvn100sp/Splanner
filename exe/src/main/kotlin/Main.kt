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
import java.io.File

var notificationOpenHandler: ((Int) -> Unit)? = null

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
}
private var hwnd: Long =0L
fun main() = application {

    sandboxDir.mkdirs()
    GoalsDatabase.initialize()
    SecureGoalsDatabase.initialize()
    SettingsProvider.initialize()
    NotificationDatabase.initialize()

    Window(
        onCloseRequest = ::exitApplication,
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
    SideEffect {
        notificationOpenHandler = { goalId ->
            navController.navigate(Routes.MAIN) {
                launchSingleTop = true
            }
            openGoalFromNotification(goalId)
        }
    }

    NavHost(
        navController = navController,
        startDestination = Routes.STARTUP
    ) {
        composable(Routes.STARTUP) {
            LaunchedEffect(Unit) {
                notifySend.post_all()
            }
            StartupScreen(
                onContinue = {
                    navController.navigate(Routes.MAIN)
                },
                onReports = {
                    navController.navigate(Routes.REPORTS)
                },
                onSettings = {
                    navController.navigate(Routes.SETTINGS)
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
    }
}
