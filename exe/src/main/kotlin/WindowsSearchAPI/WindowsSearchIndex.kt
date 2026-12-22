package com.windows.splanner

import java.io.BufferedOutputStream
import java.io.DataOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Publishes searchable goal and task items for the out-of-process Windows
 * Search COM handler. SQLite remains the source of truth; this file is the
 * small IPC snapshot shared with SearchProtocolHost.exe.
 *
 * Binary format (big-endian):
 *   8-byte magic "SPIDX002", uint32 item count,
 *   repeated:
 *     uint32 kind (1 = goal, 2 = task),
 *     uint32 goalId,
 *     uint32 taskId (0 for a goal),
 *     uint32 UTF-8 title length + title,
 *     uint32 UTF-8 description length + description.
 */
object WindowsSearchIndex {
    private const val MAGIC = "SPIDX002"
    private const val KIND_GOAL = 1
    private const val KIND_TASK = 2

    private data class SearchRecord(
        val kind: Int,
        val goalId: Int,
        val taskId: Int,
        val title: String,
        val description: String
    )

    @Synchronized
    fun sync() {
        if (!System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) return

        runCatching {
            val showCompleted = SettingsProvider.getProperty("show_completed") != 0
            val goals = GoalsDatabase.load(1).filter { goal ->
                showCompleted || goal.state != GoalState.COMPLETED
            }

            val records = buildList {
                goals.forEach { goal ->
                    add(
                        SearchRecord(
                            kind = KIND_GOAL,
                            goalId = goal.id,
                            taskId = 0,
                            title = goal.title,
                            description = goal.description
                        )
                    )

                    goal.tasks.forEach { task ->
                        val taskDescription = buildString {
                            if (goal.title.isNotBlank()) {
                                append("Цель: ")
                                append(goal.title)
                            }
                            if (task.description.isNotBlank()) {
                                if (isNotEmpty()) append('\n')
                                append(task.description)
                            }
                        }
                        add(
                            SearchRecord(
                                kind = KIND_TASK,
                                goalId = goal.id,
                                taskId = task.id,
                                title = task.title,
                                description = taskDescription
                            )
                        )
                    }
                }
            }

            val target = sandboxDir.resolve("search-index.bin")
            val temporary = sandboxDir.resolve("search-index.bin.tmp")
            sandboxDir.mkdirs()

            DataOutputStream(BufferedOutputStream(Files.newOutputStream(temporary.toPath()))).use { output ->
                output.write(MAGIC.toByteArray(Charsets.US_ASCII))
                output.writeInt(records.size)
                records.forEach { record ->
                    output.writeInt(record.kind)
                    output.writeInt(record.goalId)
                    output.writeInt(record.taskId)
                    writeText(output, record.title)
                    writeText(output, record.description)
                }
            }

            try {
                Files.move(
                    temporary.toPath(),
                    target.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE
                )
            } catch (_: java.nio.file.AtomicMoveNotSupportedException) {
                Files.move(temporary.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        }.onFailure {
            System.err.println("Unable to update Splanner Windows Search index: ${it.message}")
        }
    }

    private fun writeText(output: DataOutputStream, value: String) {
        val bytes = value.toByteArray(Charsets.UTF_8)
        output.writeInt(bytes.size)
        output.write(bytes)
    }
}
