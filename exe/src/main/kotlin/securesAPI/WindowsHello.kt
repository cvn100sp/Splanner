
package com.windows.splanner

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object WindowsHelloManager {

    init {
        System.loadLibrary("windowshello")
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
