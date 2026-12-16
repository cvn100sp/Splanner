package com.windows.splanner

import androidx.compose.ui.awt.ComposeWindow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object WindowsHelloManager {

    init {
        System.loadLibrary("windowshello")
    }

    private external fun authenticate(hwnd: Long): Int // winHello.cpp

    suspend fun isTouchIDsuccess(hwnd: Long): Boolean {
        return withContext(Dispatchers.IO) {
            authenticate(hwnd) == 0
        }
    }
}