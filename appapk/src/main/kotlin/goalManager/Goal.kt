package com.windows.splanner

import androidx.compose.foundation.text.input.UndoState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.time.LocalDate
import kotlinx.serialization.Serializable
import java.text.DateFormat

var goalsRefreshKey by mutableIntStateOf(0)
var showAddGoalDialog by mutableStateOf(false)
@Serializable
data class Goal(
    val id: Int,
    val title: String,
    val description: String = "",

    @Serializable(with = LocalDateSerializer::class)
    val deadline: LocalDate? = null,
    val state: Int = GoalState.NOT_STARTED,

    val tasks: List<GoalTask> = emptyList()
) {
    val progress: Float
        get() = if (tasks.isEmpty()) 0f
        else tasks.count { it.completed }.toFloat() / tasks.size
}
object GoalState {
    const val NOT_STARTED = 0
    const val IN_PROGRESS = 1
    const val PAUSED = 2
    const val COMPLETED = 3
    const val CANCELLED = 4
}

@Serializable
data class GoalTask(
    val id: Int,
    val title: String,
    val description: String = "",
    val completed: Boolean = false,
    @Serializable(with = LocalDateSerializer::class)
    val deadline: LocalDate? = null
)

