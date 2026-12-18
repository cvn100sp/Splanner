package com.windows.splanner

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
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
    NavHost(
        navController = navController,
        startDestination = Routes.STARTUP
    ) {
        composable(Routes.STARTUP) {
            post_all()
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                WelcomeAnimation(
                    modifier = Modifier.size(260.dp)
                )

                Text("Splanner")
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
            var TouchIDstatus by remember {
                mutableStateOf(-2)
            }

            LaunchedEffect(Unit) {
                TouchIDstatus = WindowsHelloManager.isTouchIDsuccess(hwnd = hwnd)
            }
            when (TouchIDstatus) {
                -2 -> {

                }

                0 -> {
                    TrustedFolderActivity(
                        onBack = {
                            navController.popBackStack()
                        }
                    )
                }

                1 -> {
                    AuthenticationErrorScreen(
                        message = "Windows Hello не настроен для этого пользователя",
                        onBack = { navController.popBackStack() }
                    )
                }

                2 -> {
                    AuthenticationErrorScreen(
                        message = "Windows Hello не настроен для этого пользователя",
                        onBack = { navController.popBackStack() }
                    )
                }

                3 -> {
                    AuthenticationErrorScreen(
                        message = "Windows Hello отключён системной политикой",
                        onBack = { navController.popBackStack() }
                    )
                }

                4 -> {
                    AuthenticationErrorScreen(
                        message = "Устройство Windows Hello занято. Попробуйте позже",
                        onBack = { navController.popBackStack() }
                    )
                }

                5 -> {
                    AuthenticationErrorScreen(
                        message = "Количество попыток аутентификации исчерпано",
                        onBack = { navController.popBackStack() }
                    )
                }
                6 -> {
                    AuthenticationErrorScreen(
                        message = "Авторизация отменена",
                        onBack = { navController.popBackStack() }
                    )
                }

                else -> {
                    AuthenticationErrorScreen(
                        message = "Не удалось выполнить проверку Windows Hello (код: $TouchIDstatus)",
                        onBack = { navController.popBackStack() }
                    )
                }
            }
        }
    }
}

@Composable
fun AuthenticationErrorScreen(
    message: String,
    onBack: () -> Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Default.Lock,
            contentDescription = null
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = message,
            style = MaterialTheme.typography.titleMedium
        )

        Spacer(modifier = Modifier.height(24.dp))

        Button(onClick = { onBack() }) {
            Text("Назад")
        }
    }
}