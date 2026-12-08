
package com.windows.splanner

import com.notification4J.NotificationManager
import java.time.LocalDate

object notifySend {

    private var initialized = false

    fun initialize() {
        if (initialized) return

        if (!System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) {
            return
        }

        // Инициализация Notification4J
        NotificationManager.init("Splanner", "com.windows.splanner")
        initialized = true
    }

    fun post_notification(
        id: Int,
        title: String,
        notifyData: String
    ) {
        if (SettingsProvider.getProperty("notifications") == 0) return

        initialize()
        if (!initialized) return

        NotificationManager.getInstance()
            .postNotification(title, notifyData, id)
    }

    fun post_all() {
        if (SettingsProvider.getProperty("notifications") == 0) return

        initialize()
        if (!initialized) return

        val events = GoalStorage.load()
        val today = LocalDate.now()

        for (event in events) {
            val deadline = event.deadline ?: continue

            when {
                today > deadline -> {
                    post_notification(
                        event.id,
                        "Задача просрочена",
                        event.title
                    )
                }

                today == deadline -> {
                    post_notification(
                        event.id,
                        "Задача истекает сегодня!",
                        event.title
                    )
                }
            }
        }
    }
}
