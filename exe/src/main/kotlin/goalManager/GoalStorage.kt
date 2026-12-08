
package com.windows.splanner

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.json.Json
import java.io.File

private class GoalJsonStorage(fileName: String) {

    private val file = File(sandboxDir, fileName)

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    fun load(): List<Goal> {
        if (!file.exists()) {
            return emptyList()
        }

        return try {
            json.decodeFromString(file.readText())
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    fun save(goals: List<Goal>) {
        file.parentFile?.mkdirs()
        file.writeText(json.encodeToString(goals))
    }
}

object GoalStorage {

    private val storage = GoalJsonStorage("goals.json")

    fun load(): List<Goal> = storage.load()

    fun save(goals: List<Goal>) = storage.save(goals)
}

object GoalArchiveStorage {

    private val storage = GoalJsonStorage("goals_archive.json")

    fun load(): List<Goal> = storage.load()

    fun save(goals: List<Goal>) = storage.save(goals)
}

object GoalTrashedStorage {

    private val storage = GoalJsonStorage("goals_trashed.json")

    fun load(): List<Goal> = storage.load()

    fun save(goals: List<Goal>) = storage.save(goals)
}

fun saveGoal(goal: Goal, mode: Int) {
    when (mode) {
        1 -> {
            val goals = GoalStorage.load().map {
                if (it.id == goal.id) goal else it
            }
            GoalStorage.save(goals)
        }

        2 -> {
            val goals = GoalArchiveStorage.load().map {
                if (it.id == goal.id) goal else it
            }
            GoalArchiveStorage.save(goals)
        }

        3 -> {
            val goals = GoalTrashedStorage.load().map {
                if (it.id == goal.id) goal else it
            }
            GoalTrashedStorage.save(goals)
        }
    }
}

fun archiveGoal(id: Int) {
    val active = GoalStorage.load().toMutableList()

    val goal = active.firstOrNull { it.id == id } ?: return

    val archive = GoalArchiveStorage.load().toMutableList()

    if (archive.none { it.id == id }) {
        archive.add(goal)
    }

    GoalStorage.save(active.filterNot { it.id == id })
    GoalArchiveStorage.save(archive)
}

fun copyGoal(id: Int) {
    val goals = GoalStorage.load()
    val goal = goals.find { it.id == id } ?: return

    val newGoal = goal.copy(
        id = (goals.maxOfOrNull { it.id } ?: 0) + 1,
        title = "${goal.title} (копия)",
        tasks = goal.tasks.mapIndexed { index, task ->
            task.copy(id = index + 1)
        }
    )

    GoalStorage.save(goals + newGoal)
}

fun restoreGoal(id: Int, mode: Int) {
    val source = when (mode) {
        2 -> GoalArchiveStorage.load().toMutableList()
        3 -> GoalTrashedStorage.load().toMutableList()
        else -> return
    }

    val goal = source.firstOrNull { it.id == id } ?: return

    val storage = GoalStorage.load().toMutableList()

    if (storage.none { it.id == id }) {
        storage.add(goal)
    }

    when (mode) {
        2 -> GoalArchiveStorage.save(source.filterNot { it.id == id })
        3 -> GoalTrashedStorage.save(source.filterNot { it.id == id })
    }

    GoalStorage.save(storage)
}

fun trashGoal(id: Int, sourceMode: Int) {
    val source = when (sourceMode) {
        1 -> GoalStorage.load()
        2 -> GoalArchiveStorage.load()
        else -> return
    }

    val goal = source.firstOrNull { it.id == id } ?: return

    val trash = GoalTrashedStorage.load().toMutableList()

    if (trash.none { it.id == id }) {
        trash.add(goal)
    }

    val updatedSource = source.filterNot { it.id == id }

    when (sourceMode) {
        1 -> GoalStorage.save(updatedSource)
        2 -> GoalArchiveStorage.save(updatedSource)
    }

    GoalTrashedStorage.save(trash)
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
    val source = when (sourceMode) {
        1 -> GoalStorage.load()
        2 -> GoalArchiveStorage.load()
        3 -> GoalTrashedStorage.load()
        else -> return
    }

    val updatedSource = source.filterNot { it.id == id }

    when (sourceMode) {
        1 -> GoalStorage.save(updatedSource)
        2 -> GoalArchiveStorage.save(updatedSource)
        3 -> GoalTrashedStorage.save(updatedSource)
    }

    goalsRefreshKey++
}

fun emptyTrash() {
    GoalTrashedStorage.save(emptyList())
    goalsRefreshKey++
}

fun restoreAllArchivedGoals() {
    val active = GoalStorage.load().toMutableList()
    val archive = GoalArchiveStorage.load()

    if (archive.isEmpty()) return

    GoalStorage.save(active + archive)
    GoalArchiveStorage.save(emptyList())

    goalsRefreshKey++
}

/*
 * Desktop-версия импорта тестовых данных.
 *
 * Файл goals.json должен находиться в resources
 * и быть доступен через classpath.
 */
fun ParseTestData() {
    val target = File(sandboxDir, "goals.json")

    val input = object {}.javaClass
        .getResourceAsStream("/raw/goals.json")
        ?: throw IllegalStateException(
            "Файл goals.json не найден в resources"
        )

    target.parentFile?.mkdirs()

    input.use { source ->
        target.outputStream().use { output ->
            source.copyTo(output)
        }
    }
}
