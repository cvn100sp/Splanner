
package com.windows.splanner

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.file.Files
import java.nio.file.StandardCopyOption

object WindowsHelloManager {

    init {
        val dllStream = WindowsHelloManager::class.java
            .getResourceAsStream("/native/windows-x64/windowshello.dll")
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

    suspend fun isTouchIDsuccess(hwnd: Long): Boolean {
        return withContext(Dispatchers.IO) {
            println("Windows Hello: HWND = 0x${hwnd.toString(16)}")

            val result = authenticate(hwnd)

            println("Windows Hello: result = $result")

            result == 0
        }
    }
}
