package com.mostafanema.wahatimesheet

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.mostafanema.wahatimesheet.presentation.AttendanceController
import com.mostafanema.wahatimesheet.ui.TimesheetApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

fun main() = application {
    val controller = remember { AttendanceController() }
    val closeScope = rememberCoroutineScope()
    var isClosing by remember { mutableStateOf(false) }
    Window(
        onCloseRequest = {
            if (!isClosing) {
                isClosing = true
                closeScope.launch {
                    withContext(Dispatchers.IO) { controller.close() }
                    exitApplication()
                }
            }
        },
        title = "WAHA Timesheet Assistance",
        state = rememberWindowState(size = DpSize(1280.dp, 820.dp)),
    ) {
        TimesheetApp(controller, isClosing = isClosing)
    }
}
