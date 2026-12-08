package com.windows.splanner

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.Serializable
import java.time.LocalDate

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

enum class GoalSort {
    DEFAULT,
    TITLE,
    DEADLINE_ASC,
    DEADLINE_DESC,
    PROGRESS
}
enum class GoalDeadlineFilter {
    ALL,
    OVERDUE,
    WITH_DEADLINE,
    WITHOUT_DEADLINE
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

data class GoalStatistics(
    val totalGoals: Int,
    val completedGoals: Int,
    val activeGoals: Int,
    val pausedGoals: Int,
    val cancelledGoals: Int,

    val totalTasks: Int,
    val completedTasks: Int,
    val pendingTasks: Int,

    val overdueGoals: Int,
    val overdueTasks: Int
)

fun calculateStatistics(goals: List<Goal>): GoalStatistics {
    val today = LocalDate.now()
    val tasks = goals.flatMap { it.tasks }

    return GoalStatistics(
        totalGoals = goals.size,

        completedGoals = goals.count {
            it.state == GoalState.COMPLETED
        },

        activeGoals = goals.count {
            it.state == GoalState.NOT_STARTED ||
                    it.state == GoalState.IN_PROGRESS
        },

        pausedGoals = goals.count {
            it.state == GoalState.PAUSED
        },

        cancelledGoals = goals.count {
            it.state == GoalState.CANCELLED
        },

        totalTasks = tasks.size,
        completedTasks = tasks.count { it.completed },
        pendingTasks = tasks.count { !it.completed },

        overdueGoals = goals.count {
            it.deadline != null &&
                    it.deadline < today &&
                    it.state != GoalState.COMPLETED &&
                    it.state != GoalState.CANCELLED
        },

        overdueTasks = goals.sumOf { goal ->
            goal.tasks.count { task ->
                task.deadline != null &&
                        task.deadline < today &&
                        !task.completed
            }
        }
    )
}