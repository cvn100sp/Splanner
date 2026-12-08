package com.windows.splanner

import java.io.File

object BootCompletedReceiver {

    fun onApplicationStart() {
        sandboxDir = File(
            System.getProperty("user.home"),
            "com.windows.splanner"
        )

        if (!sandboxDir.exists()) {
            sandboxDir.mkdirs()
        }

        notifySend.post_all()
    }
}