package com.windows.splanner

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.file.Files
import java.nio.file.StandardCopyOption

object WindowsHelloManager {

    init {
        val dllStream = WindowsHelloManager::class.java
            .getResourceAsStream("/windows-x64/windowshello.dll")
            ?: error("Windows Hello DLL not found in resources")

        val tempDll = Files.createTempFile("windowshello-", ".dll")

        dllStream.use {
            Files.copy(
                it,
                tempDll,
                StandardCopyOption.REPLACE_EXISTING
            )
        }

        tempDll.toFile().deleteOnExit()

        System.load(tempDll.toAbsolutePath().toString())
    }

    private external fun authenticate(hwnd: Long): Int
    private external fun registerJumpListNative(): Int
    private external fun shareTextNative(hwnd: Long, title: String, text: String): Boolean

    fun shareText(hwnd: Long, title: String, text: String): Boolean {
        return shareTextNative(hwnd, title, text)
    }

    suspend fun isTouchIDsuccess(hwnd: Long): Int {
        return withContext(Dispatchers.IO) {
            authenticate(hwnd)
        }
    }

    suspend fun registerJumpList(): Int {
        return withContext(Dispatchers.IO) {
            registerJumpListNative()
        }
    }
}
