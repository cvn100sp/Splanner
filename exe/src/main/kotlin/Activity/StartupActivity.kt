package com.windows.splanner

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Airplay
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.awt.Desktop
import javax.imageio.ImageIO
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers

// Папка данных приложения
private fun initializeSandbox() {
    if (!sandboxDir.exists()) {
        sandboxDir.mkdirs()
    }
}

// Загрузка изображения из src/main/resources
private fun loadStartupBackground(): ImageBitmap {
    val stream = object {}.javaClass.getResourceAsStream("/drawable/background.png")
        ?: throw IllegalStateException(
            "Файл background.png не найден в src/main/resources"
        )

    val bufferedImage = stream.use {
        ImageIO.read(it)
    } ?: throw IllegalStateException(
        "Не удалось загрузить background.png"
    )

    return bufferedImage.toComposeImageBitmap()
}

@Composable
fun StartupScreen(
    onContinue: () -> Unit,
    onReports: () -> Unit,
    onSettings: () -> Unit,
    onCalendarView: () -> Unit,
    onTutorial: () -> Unit
) {
    initializeSandbox()

    var showPreTestAlert by remember {
        mutableStateOf(false)
    }
    var isSearchProviderRegistering by remember {
        mutableStateOf(false)
    }
    var searchProviderRegistrationMessage by remember {
        mutableStateOf<String?>(null)
    }
    val scope = rememberCoroutineScope()

    val background = remember {
        loadStartupBackground()
    }

    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        Image(
            bitmap = background,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )

        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.fillMaxHeight(),
                horizontalAlignment = Alignment.Start
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(UX.MenuDpVal)
                        .weight(1f)
                        .padding(start=48.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        WelcomeAnimation(
                            modifier = Modifier.size(260.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.padding(
                        bottom = 12.dp,
                        start = 48.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    UX.transparentButtonWithImage(
                        "Папка приложения",
                        MaterialTheme.colorScheme.onSurface,
                        Icons.Default.Storage
                    ) {
                        openSandboxFolder()
                    }

                    UX.transparentButtonWithImage(
                        "Отчёты",
                        MaterialTheme.colorScheme.onSurface,
                        Icons.Default.Airplay
                    ) {
                        onReports()
                    }

                    UX.transparentButtonWithImage(
                        "Календарь целей",
                        MaterialTheme.colorScheme.onSurface,
                        Icons.Default.CalendarMonth
                    ) {
                        onCalendarView()
                    }

                    UX.transparentButtonWithImage(
                        "Тестовые данные",
                        MaterialTheme.colorScheme.onSurface,
                        Icons.Default.Visibility
                    ) {
                        showPreTestAlert = true
                    }

                    UX.transparentButtonWithImage(
                        "Регистрация поискового провайдера",
                        MaterialTheme.colorScheme.onSurface,
                        Icons.Default.PersonSearch
                    ) {
                        if (!isSearchProviderRegistering) {
                            isSearchProviderRegistering = true
                            scope.launch {
                                val result = withContext(Dispatchers.IO) {
                                    runCatching {
                                        WindowsSearchProviderRegistration.register()
                                    }
                                }

                                isSearchProviderRegistering = false
                                searchProviderRegistrationMessage = result.fold(
                                    onSuccess = { itemCount ->
                                        "Снимок обновлён: $itemCount элементов. Windows Search получил запрос " +
                                            "на переиндексацию Splanner; обработка продолжится в фоне."
                                    },
                                    onFailure = { error ->
                                        "Не удалось зарегистрировать поисковый провайдер: " +
                                            (error.message ?: error.javaClass.simpleName)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    UX.transparentButtonWithImage(
                        "Обучение",
                        MaterialTheme.colorScheme.onSurface,
                        Icons.Default.HelpOutline
                    ) {
                        onTutorial()
                    }

                    UX.transparentButtonWithImage(
                        "Настройки",
                        MaterialTheme.colorScheme.onSurface,
                        Icons.Default.Settings
                    ) {
                        onSettings()
                    }

                    Button(
                        onClick = onContinue,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFF9B50A),
                            contentColor = Color.Black
                        )
                    ) {
                        Text(text = "Начать работу")
                    }
                }
            }
        }
    }

    if (isSearchProviderRegistering) {
        AlertDialog(
            onDismissRequest = {},
            title = {
                Text("Регистрация поискового провайдера")
            },
            text = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp)
                    )
                    Text("Выполняется регистрация. При необходимости подтвердите запрос UAC.")
                }
            },
            confirmButton = {}
        )
    }

    searchProviderRegistrationMessage?.let { message ->
        AlertDialog(
            onDismissRequest = {
                searchProviderRegistrationMessage = null
            },
            title = {
                Text("Регистрация поискового провайдера")
            },
            text = {
                Text(message)
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        searchProviderRegistrationMessage = null
                    }
                ) {
                    Text("OK")
                }
            }
        )
    }

    if (showPreTestAlert) {
        AlertTestData(
            onExec = {
                try {
                    ParseTestData()
                    showMessage("Тестовые данные успешно загружены")
                } catch (e: Exception) {
                    e.printStackTrace()
                    showMessage("Не удалось загрузить тестовые данные")
                }

                showPreTestAlert = false
            },
            onDestroy = {
                showPreTestAlert = false
            }
        )
    }
}

private fun openSandboxFolder() {
    try {
        initializeSandbox()

        if (Desktop.isDesktopSupported()) {
            Desktop.getDesktop().open(sandboxDir)
        } else {
            showMessage("Открытие папки не поддерживается этой системой")
        }
    } catch (e: Exception) {
        e.printStackTrace()
        showMessage("Не удалось открыть папку приложения")
    }
}

@Composable
private fun AlertTestData(
    onExec: () -> Unit,
    onDestroy: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDestroy,
        title = {
            Text("Подтверждение")
        },
        text = {
            Text(
                "Текущие цели будут сброшены и заменены тестовыми"
            )
        },
        confirmButton = {
            TextButton(
                onClick = onExec
            ) {
                Text("Да")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDestroy
            ) {
                Text("Нет")
            }
        }
    )
}