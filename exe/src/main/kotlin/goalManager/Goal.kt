package com.windows.splanner

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

var goalsRefreshKey by mutableIntStateOf(0)
var showAddGoalDialog by mutableStateOf(false)

@Serializable
data class Goal(
    val id: Int,
    val title: String,
    val description: String = "",

    @Serializable(with = LocalDateSerializer::class)
    val deadline: LocalDate? = null,

    @Serializable(with = LocalTimeSerializer::class)
    val deadlineTime: LocalTime? = null,

    val state: Int = GoalState.NOT_STARTED,
    val tasks: List<GoalTask> = emptyList(),
    val folderId: Int? = null
) {
    val progress: Float
        get() = if (tasks.isEmpty()) 0f
        else tasks.count { it.completed }.toFloat() / tasks.size
}

data class GoalFolder(val id: Int, val name: String)
data class TaskFolder(val id: Int, val goalId: Int, val name: String)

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
    val deadline: LocalDate? = null,

    @Serializable(with = LocalTimeSerializer::class)
    val deadlineTime: LocalTime? = null,

    @Serializable(with = LocalDateTimeSerializer::class)
    val completedAt: LocalDateTime? = null,
    val folderId: Int? = null
)

@Serializable
object LocalDateTimeSerializer : KSerializer<LocalDateTime> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("LocalDateTime", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: LocalDateTime) {
        encoder.encodeString(value.toString())
    }

    override fun deserialize(decoder: Decoder): LocalDateTime =
        LocalDateTime.parse(decoder.decodeString())
}

@Serializable
object LocalTimeSerializer : KSerializer<LocalTime> {

    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor(
            "LocalTime",
            PrimitiveKind.STRING
        )

    override fun serialize(
        encoder: Encoder,
        value: LocalTime
    ) {
        encoder.encodeString(value.toString())
    }

    override fun deserialize(decoder: Decoder): LocalTime {
        return LocalTime.parse(decoder.decodeString())
    }
}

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

fun isOverdue(
    deadline: LocalDate?,
    deadlineTime: LocalTime?,
    now: LocalDateTime
): Boolean {
    if (deadline == null) return false

    return when {
        deadline < now.toLocalDate() -> true

        deadline == now.toLocalDate() &&
                deadlineTime != null ->
            deadline.atTime(deadlineTime) < now

        else -> false
    }
}

fun calculateStatistics(goals: List<Goal>): GoalStatistics {
    val now = LocalDateTime.now()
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

        overdueGoals = goals.count { goal ->
            isOverdue(
                goal.deadline,
                goal.deadlineTime,
                now
            ) &&
                    goal.state != GoalState.COMPLETED &&
                    goal.state != GoalState.CANCELLED
        },

        overdueTasks = goals.sumOf { goal ->
            goal.tasks.count { task ->
                !task.completed &&
                        isOverdue(
                            task.deadline,
                            task.deadlineTime,
                            now
                        )
            }
        }
    )
}