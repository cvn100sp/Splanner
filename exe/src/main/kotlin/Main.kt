package com.windows.splanner
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import java.io.File

val sandboxDir = File(System.getProperty("user.home"), "com.windows.splanner")
var currentActivity by mutableStateOf(0)

fun main() = application {
    if(!sandboxDir.exists()){
        sandboxDir.mkdirs()
    }
    Window(
        onCloseRequest = ::exitApplication,
        title = "Цель. Код будущего"
    ) {
        when(currentActivity){
            0 -> StartupActivity()
            1 -> MainActivity()
        }
    }
}
