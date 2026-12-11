package com.windows.splanner

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.windows.splanner.notifySend.post_all
import java.io.File

var sandboxDir = File(
    System.getProperty("user.home"),
    "com.windows.splanner"
)

private object Routes {
    const val STARTUP = "startup"
    const val MAIN = "main"
    const val REPORTS = "reports"
    const val SETTINGS = "settings"
}

fun main() = application {
    sandboxDir.mkdirs()

    Window(
        onCloseRequest = ::exitApplication,
        title = "Цель. Код будущего"
    ) {
        MaterialTheme {
            val navController = rememberNavController()

            AppNavHost(navController)
        }
    }
}

@Composable
private fun AppNavHost(navController: NavHostController) {
    NavHost(
        navController = navController,
        startDestination = Routes.STARTUP
    ) {
        composable(Routes.STARTUP) {
            post_all()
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
                onBack={
                    navController.popBackStack()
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
    }
}