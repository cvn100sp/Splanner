package com.windows.splanner

import android.Manifest
import android.R
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.PendingIntent.getActivity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.annotation.RequiresApi
import androidx.annotation.RequiresPermission
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat.checkSelfPermission
import androidx.core.content.ContextCompat.getSystemService
import com.google.android.libraries.places.widget.AdvancedPlaceListFragment
import java.time.LocalDate
import kotlin.jvm.java

private val channelID="splanner_reminders"
object notifySend{
    @RequiresPermission(Manifest.permission.POST_NOTIFICATIONS)
    fun post_notification(
        id: Int,
        title: String,
        notifyData: String,
        pendingIntent: PendingIntent,
        context: Context
    ) {
        if (
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_DENIED) ||
            !NotificationManagerCompat.from(context).areNotificationsEnabled()
        ) {
            return
        }
        if(SettingsProvider.getProperty("notifications")==0) {return}
        val notification = NotificationCompat.Builder(
            context,
            channelID
        )
            .setContentTitle(title)
            .setContentText(notifyData)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setSmallIcon(R.drawable.ic_menu_my_calendar)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(context)
            .notify(id, notification)
    }

    @RequiresApi(Build.VERSION_CODES.O)
    fun createNotifyChannel(
        name: String,
        context: Context
    ) {
        val channel = NotificationChannel(
            channelID,
            name,
            NotificationManager.IMPORTANCE_HIGH
        )

        context.getSystemService(NotificationManager::class.java)
               .createNotificationChannel(channel)
    }
    @RequiresPermission(Manifest.permission.POST_NOTIFICATIONS)
    fun post_all(context: Context){
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O){
            notifySend.createNotifyChannel("Напоминания для Splanner",context)
        }

        var events = GoalStorage.load()
        for (event in events) {
            val deadline = event.deadline ?: continue
            when {
                (LocalDate.now() > deadline) -> {
                    notifySend.post_notification(
                        event.id,
                        "Задача просрочена",
                        event.title,
                        getActivity(
                            context,
                            0,
                            Intent(context, MainActivity::class.java),
                            PendingIntent.FLAG_CANCEL_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        ),
                        context
                    )
                }
                (LocalDate.now() == deadline) -> {
                    notifySend.post_notification(
                        event.id,
                        "Задача истекает сегодня!",
                        event.title,
                        getActivity(
                            context,
                            0,
                            Intent(context,MainActivity::class.java),
                            PendingIntent.FLAG_CANCEL_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        ),
                        context
                    )
                }
            }
        }
    }
}