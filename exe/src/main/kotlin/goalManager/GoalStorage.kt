package com.windows.splanner

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.json.Json

object GoalStorage {
    fun load(): List<Goal> = GoalsDatabase.load(1)
    fun save(goals: List<Goal>) = GoalsDatabase.save(1, goals)
}

object GoalArchiveStorage {
    fun load(): List<Goal> = GoalsDatabase.load(2)
    fun save(goals: List<Goal>) = GoalsDatabase.save(2, goals)
}

object GoalTrashedStorage {
    fun load(): List<Goal> = GoalsDatabase.load(3)
    fun save(goals: List<Goal>) = GoalsDatabase.save(3, goals)
}

fun saveGoal(goal: Goal, mode: Int) {
    when (mode) {
        1 -> GoalStorage.save(
            GoalStorage.load().map { if (it.id == goal.id) goal else it }
        )

        2 -> GoalArchiveStorage.save(
            GoalArchiveStorage.load().map { if (it.id == goal.id) goal else it }
        )

        3 -> GoalTrashedStorage.save(
            GoalTrashedStorage.load().map { if (it.id == goal.id) goal else it }
        )
    }
}

fun archiveGoal(id: Int) {
    GoalsDatabase.move(id, from = 1, to = 2)
}

fun copyGoal(id: Int) {
    val goals = GoalStorage.load()
    val goal = goals.find { it.id == id } ?: return

    val newGoal = goal.copy(
        id = GoalsDatabase.nextId(),
        title = "${goal.title} (копия)",
        state = GoalState.NOT_STARTED,
        tasks = goal.tasks.mapIndexed { index, task ->
            task.copy(
                id = index + 1,
                completed = false,
                completedAt = null,
                folderId = null
            )
        }
    )

    GoalStorage.save(goals + newGoal)
}

fun restoreGoal(id: Int, mode: Int) {
    if (mode !in 2..3) return
    GoalsDatabase.move(id, from = mode, to = 1)
}

fun trashGoal(id: Int, sourceMode: Int) {
    if (sourceMode !in 1..2) return
    GoalsDatabase.move(id, from = sourceMode, to = 3)
}

var showDeleteConfirmation by mutableStateOf(false)
var pendingDeleteGoalId by mutableIntStateOf(-1)

fun deleteGoal(id: Int, sourceMode: Int) {
    if (sourceMode == 3) {
        pendingDeleteGoalId = id
        showDeleteConfirmation = true
        return
    }

    deleteGoalConfirmed(id, sourceMode)
}

fun deleteGoalConfirmed(id: Int, sourceMode: Int) {
    if (sourceMode !in 1..3) return
    GoalsDatabase.delete(id, sourceMode)
    goalsRefreshKey++
}

fun emptyTrash() {
    GoalsDatabase.clear(3)
    goalsRefreshKey++
}

fun restoreAllArchivedGoals() {
    GoalsDatabase.moveAll(from = 2, to = 1)
    goalsRefreshKey++
}

/**
 * Загружает встроенный набор тестовых целей в активный список.
 * Архив и корзина при этом не изменяются.
 */
fun ParseTestData() {
    val input = object {}.javaClass
        .getResourceAsStream("/raw/goals.json")
        ?: throw IllegalStateException(
            "Файл goals.json не найден в resources"
        )

    val goals = input.use {
        Json { ignoreUnknownKeys = true }
            .decodeFromString<List<Goal>>(it.readBytes().decodeToString())
    }

    GoalStorage.save(goals)
    goalsRefreshKey++
}
