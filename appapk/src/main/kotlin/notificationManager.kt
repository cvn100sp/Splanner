package com.windows.splanner

import android.Manifest
import android.R
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.annotation.RequiresPermission
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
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
}