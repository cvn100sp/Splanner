package com.windows.splanner

import java.io.BufferedOutputStream
import java.io.DataOutputStream
import java.io.IOException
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

    /**
     * Best-effort background refresh used during normal application operation.
     * Failures are logged but do not interrupt startup or goal editing.
     */
    @Synchronized
    fun sync() {
        if (!System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) return

        runCatching {
            writeSnapshot()
        }.onFailure {
            System.err.println("Unable to update Splanner Windows Search index: ${it.message}")
        }
    }

    /**
     * Refreshes the snapshot and propagates errors to an explicit reindex request.
     * Windows Search must never be asked to crawl a stale or partially-written file.
     *
     * @return number of goal and task records written to the snapshot.
     */
    @Synchronized
    fun syncForReindex(): Int {
        check(System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) {
            "Splanner Windows Search snapshot can only be generated on Windows."
        }
        return writeSnapshot()
    }

    private fun writeSnapshot(): Int {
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
                            if (isNotEmpty()) append('\\n')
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

        replaceWithRetry(temporary, target)
        return records.size
    }

    /**
     * SearchProtocolHost can briefly keep the previous snapshot open.
     * Retry replacement instead of failing the refresh on the first sharing violation.
     */
    private fun replaceWithRetry(source: java.io.File, target: java.io.File, attempts: Int = 5) {
        repeat(attempts) { attempt ->
            try {
                Files.move(source.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
                return
            } catch (error: IOException) {
                if (attempt == attempts - 1) throw error
                Thread.sleep(100)
            }
        }
    }

    private fun writeText(output: DataOutputStream, value: String) {
        val bytes = value.toByteArray(Charsets.UTF_8)
        output.writeInt(bytes.size)
        output.write(bytes)
    }
}
