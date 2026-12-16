package com.windows.splanner

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.sun.jna.Native
import com.sun.jna.Pointer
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
    const val TRUSTEDFOLDER = "trustedstored"
}
private var hwnd: Long =0L
fun main() = application {
    sandboxDir.mkdirs()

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
                },
                onSecureIntent={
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
        composable(Routes.TRUSTEDFOLDER){
            var authenticated by remember {
                mutableStateOf(false)
            }

            var authenticationFinished by remember {
                mutableStateOf(false)
            }

            LaunchedEffect(Unit) {
                authenticated = WindowsHelloManager.isTouchIDsuccess(hwnd = hwnd)
                authenticationFinished = true
            }
            when {
                authenticated -> {
                    TrustedFolderScreen(
                        onBack = {
                            navController.popBackStack()
                        }
                    )
                }

                authenticationFinished -> {
                    navController.popBackStack()
                }
            }
        }
    }
}