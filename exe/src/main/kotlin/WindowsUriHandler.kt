package com.windows.splanner

import java.net.URI
import java.util.Locale

sealed interface SplannerUriTarget {
    val goalId: Int

    data class Goal(override val goalId: Int) : SplannerUriTarget
    data class Task(override val goalId: Int, val taskId: Int) : SplannerUriTarget
}

object SplannerUriHandler {
    /**
     * Supported links:
     *   splanner://goal/{goalId}
     *   splanner://task/{goalId}/{taskId}
     *
     * Only positive numeric IDs are accepted. Query strings, fragments,
     * credentials, ports and unrelated schemes are rejected.
     */
    fun parse(value: String): SplannerUriTarget? {
        val uri = runCatching { URI(value) }.getOrNull() ?: return null

        if (!uri.scheme.equals("splanner", ignoreCase = true)) return null
        if (uri.rawUserInfo != null || uri.port != -1) return null
        if (uri.rawQuery != null || uri.rawFragment != null) return null

        val segments = uri.rawPath
            ?.split('/')
            ?.filter(String::isNotEmpty)
            ?: return null

        fun positiveId(segment: String): Int? =
            segment.toIntOrNull()?.takeIf { it > 0 }

        return when (uri.host?.lowercase(Locale.ROOT)) {
            "goal" -> {
                if (segments.size != 1) return null
                positiveId(segments[0])?.let(SplannerUriTarget::Goal)
            }
            "task" -> {
                if (segments.size != 2) return null
                val goalId = positiveId(segments[0]) ?: return null
                val taskId = positiveId(segments[1]) ?: return null
                SplannerUriTarget.Task(goalId, taskId)
            }
            else -> null
        }
    }
}

/**
 * Registers the custom URL protocol for the current Windows user.
 * All keys are explicitly created before their values are written.
 * The registration points to the packaged executable and requires no
 * administrator privileges.
 */
object WindowsUriHandler {
    private const val SCHEME = "splanner"
    private const val REGISTRY_KEY = "HKCU\\Software\\Classes\\$SCHEME"
    private const val OPEN_KEY = "$REGISTRY_KEY\\shell\\open"
    private const val COMMAND_KEY = "$OPEN_KEY\\command"

    fun register() {
        if (!System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) return

        val executable = ProcessHandle.current().info().command().orElse(null)
            ?.takeIf { it.endsWith(".exe", ignoreCase = true) }
            ?: run {
                System.err.println("Splanner URI protocol was not registered: executable path is unavailable.")
                return
            }

        val command = "\"$executable\" \"%1\""
        val operations = listOf(
            // Create the complete registry hierarchy first.
            listOf("reg.exe", "add", REGISTRY_KEY, "/f"),
            listOf("reg.exe", "add", "$REGISTRY_KEY\\shell", "/f"),
            listOf("reg.exe", "add", OPEN_KEY, "/f"),
            listOf("reg.exe", "add", COMMAND_KEY, "/f"),

            // Then write the protocol metadata and launch command.
            listOf("reg.exe", "add", REGISTRY_KEY, "/ve", "/t", "REG_SZ", "/d", "URL:Splanner Protocol", "/f"),
            listOf("reg.exe", "add", REGISTRY_KEY, "/v", "URL Protocol", "/t", "REG_SZ", "/d", "", "/f"),
            listOf("reg.exe", "add", COMMAND_KEY, "/ve", "/t", "REG_SZ", "/d", command, "/f")
        )

        try {
            operations.forEach { operation ->
                val process = ProcessBuilder(operation)
                    .redirectErrorStream(true)
                    .start()
                val output = process.inputStream.bufferedReader().use { it.readText() }
                val exitCode = process.waitFor()
                if (exitCode != 0) {
                    throw IllegalStateException("reg.exe exited with code $exitCode: $output")
                }
            }
        } catch (error: Exception) {
            System.err.println("Unable to register Splanner URI protocol: ${error.message}")
        }
    }
}
