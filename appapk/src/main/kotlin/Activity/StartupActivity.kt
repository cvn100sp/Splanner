
package com.windows.splanner

import android.Manifest
import android.Manifest.permission.POST_NOTIFICATIONS
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.PendingIntent.getActivity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.RequiresPermission
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Airplay
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import java.io.File
import java.time.LocalDate

lateinit var sandboxDir: File
private lateinit var context: Context
class StartupActivity: ComponentActivity() { // id=0
    @RequiresPermission(POST_NOTIFICATIONS)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        context = this
        sandboxDir = filesDir
        enableEdgeToEdge()
        setContent {
            var showDialog: Boolean by remember {
                mutableStateOf(
                    (Build.VERSION.SDK_INT >= 33 &&
                            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_DENIED) ||
                            !NotificationManagerCompat.from(this).areNotificationsEnabled()
                )
            }
            var showPreTestAlert by remember {
                mutableStateOf(false)
            }
            var dialogCanceled by remember {
                mutableStateOf(true)
            }
            if(showDialog && dialogCanceled){
                alert{
                    dialogCanceled=false
                }
            }
            if(showPreTestAlert){
                alert_test_data (
                    {
                        ParseTestData(context)
                        showPreTestAlert=false
                    }
                ){
                    showPreTestAlert=false
                }
            }
            UX.setWallpaper(R.drawable.background)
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
                            .weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = "Добро пожаловать",
                            fontSize = 24.sp,
                            modifier = Modifier.padding(start = 48.dp),
                            color = Color.White
                        )
                    }

                    Column(
                        modifier = Modifier.padding(
                            bottom = 12.dp,
                            start = 48.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        UX.transparentButtonWithImage(
                            "Отчёты",
                            Color.Black,
                            Icons.Default.Airplay
                        ) {
                            startActivity(Intent(context, ReportsActivity::class.java))
                        }

                        UX.transparentButtonWithImage(
                            "Тестовые данные",
                            Color.Black,
                            Icons.Default.Visibility
                        ) {
                            showPreTestAlert=true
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
                        verticalArrangement = Arrangement.spacedBy(56.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        UX.transparentButtonWithImage(
                            "Настройки",
                            Color.Black,
                            Icons.Default.Settings
                        ) {
                            startActivity(Intent(
                                context,
                                SettingsActivity::class.java
                            ))
                        }

                        Button(
                            onClick = {
                                startActivity(
                                    Intent(
                                        this@StartupActivity,
                                        MainActivity::class.java
                                    )
                                )
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFF9B50A),
                                contentColor = Color.Black
                            )
                        ) {
                            Text(text = "Далее")
                        }
                    }
                }
            }
        }
        if (Build.VERSION.SDK_INT >= 33){
            notifySend.createNotifyChannel("Напоминания для Splanner",this)
        }

        var events = GoalStorage.load()
        for (event in events) {
            when {
                (LocalDate.now() > event.deadline) -> {
                    notifySend.post_notification(
                        event.id,
                        "Задача просрочена",
                        event.title,
                        getActivity(
                            this,
                            0,
                            Intent(this, MainActivity::class.java),
                            PendingIntent.FLAG_CANCEL_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        ),
                        this
                    )
                }
                (LocalDate.now() == event.deadline) -> {
                    notifySend.post_notification(
                        event.id,
                        "Задача истекает сегодня!",
                        event.title,
                        getActivity(
                            this,
                            0,
                            Intent(this,MainActivity::class.java),
                            PendingIntent.FLAG_CANCEL_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        ),
                        this
                    )
                }
            }
        }
    }
}
@Composable
private fun alert(onDestroy: () -> Unit){
    AlertDialog(
        onDismissRequest = {},
        title = {
            Text("Запрос разрешения")
        },
        text = {
            Text("Для напоминания о сроке выполнения задач разрешите уведомления")
        },
        confirmButton = {
            TextButton(onClick = {
                context.startActivity(Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package",context.packageName,null)
                ))
            }) {
                Text("Да")
            }
        },
        dismissButton = {
            TextButton(onClick = {
                onDestroy()
            }) {
                Text("Нет")
            }
        }
    )
}
@Composable
private fun alert_test_data(
    onExec: ()->Unit,
    onDestroy: () -> Unit
){
    AlertDialog(
        onDismissRequest = {},
        title = {
            Text("Подтверждение")
        },
        text = {
            Text("Текущие цели будут сброшены и заменены тестовыми")
        },
        confirmButton = {
            TextButton(onClick = {
                onExec()
                Toast.makeText(context,"Успешно", Toast.LENGTH_SHORT).show()
            }) {
                Text("Да")
            }
        },
        dismissButton = {
            TextButton(onClick = {
                onDestroy()
            }) {
                Text("Нет")
            }
        }
    )
}