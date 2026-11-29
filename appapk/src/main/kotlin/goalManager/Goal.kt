package com.windows.splanner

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

    val tasks: List<GoalTask> = emptyList()
) {
    val progress: Float
        get() = if (tasks.isEmpty()) 0f
        else tasks.count { it.completed }.toFloat() / tasks.size
}
@Serializable
data class GoalTask(
    val id: Int,
    val title: String,
    val completed: Boolean = false,
    @Serializable(with = LocalDateSerializer::class)
    val deadline: LocalDate? = null
)

