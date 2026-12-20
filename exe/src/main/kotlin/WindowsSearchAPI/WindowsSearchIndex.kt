package com.windows.splanner

import java.io.BufferedOutputStream
import java.io.DataOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Publishes the active-goal catalog for the out-of-process Windows Search COM
 * handler. The SQLite database remains the source of truth.
 *
 * Binary format (big-endian):
 *   8-byte magic "SPIDX001", uint32 count,
 *   repeated: uint32 id, uint32 UTF-8 title length + title,
 *             uint32 UTF-8 description length + description.
 */
object WindowsSearchIndex {
    private const val MAGIC = "SPIDX001"

    @Synchronized
    fun sync() {
        if (!System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) return

        runCatching {
            val showCompleted = SettingsProvider.getProperty("show_completed") != 0
            val goals = GoalsDatabase.load(1).filter { goal ->
                showCompleted || goal.state != GoalState.COMPLETED
            }
            val target = sandboxDir.resolve("search-index.bin")
            val temporary = sandboxDir.resolve("search-index.bin.tmp")
            sandboxDir.mkdirs()

            DataOutputStream(BufferedOutputStream(Files.newOutputStream(temporary.toPath()))).use { output ->
                output.write(MAGIC.toByteArray(Charsets.US_ASCII))
                output.writeInt(goals.size)
                goals.forEach { goal ->
                    output.writeInt(goal.id)
                    writeText(output, goal.title)
                    writeText(output, goal.description)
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
