package com.windows.splanner

import java.nio.charset.StandardCharsets
import java.util.Base64

sealed interface SplannerUriTarget {
    val goalId: Int

    data class Goal(override val goalId: Int) : SplannerUriTarget
    data class Task(override val goalId: Int, val taskId: Int) : SplannerUriTarget
}

object SplannerUriHandler {
    private val goalPattern = Regex(
        """^splanner://goal/([0-9]+)$""",
        RegexOption.IGNORE_CASE
    )

    private val taskPattern = Regex(
        """^splanner://task/([0-9]+)/([0-9]+)$""",
        RegexOption.IGNORE_CASE
    )

    /*
     * Windows Search emits a literal braced SID in the authority:
     * splanner://{S-1-5-21-...}/localhost/goal/{goalId}
     *
     * Some URL dispatch paths may percent-encode the braces, so both forms
     * are accepted. Do not route this through java.net.URI: raw braces are
     * not valid RFC URI authority characters and URI parsing rejects them.
     */
    private val windowsSearchGoalPattern = Regex(
        """^splanner://(?:\{S-1-[0-9]+(?:-[0-9]+)*\}|%7BS-1-[0-9]+(?:-[0-9]+)*%7D)/localhost/goal/([0-9]+)$""",
        RegexOption.IGNORE_CASE
    )

    private val windowsSearchTaskPattern = Regex(
        """^splanner://(?:\{S-1-[0-9]+(?:-[0-9]+)*\}|%7BS-1-[0-9]+(?:-[0-9]+)*%7D)/localhost/task/([0-9]+)/([0-9]+)$""",
        RegexOption.IGNORE_CASE
    )

    private fun positiveId(value: String): Int? =
        value.toIntOrNull()?.takeIf { it > 0 }

    /**
     * Supported links:
     *   splanner://goal/{goalId}
     *   splanner://task/{goalId}/{taskId}
     *   splanner://{userSid}/localhost/goal/{goalId} (Windows Search goal result)
     *   splanner://{userSid}/localhost/task/{goalId}/{taskId} (Windows Search task result)
     *
     * Only positive 32-bit decimal IDs and the exact supported URL shapes
     * are accepted. Query strings, fragments, ports and extra path segments
     * are rejected by the anchored patterns.
     */
    fun parse(value: String): SplannerUriTarget? {
        windowsSearchGoalPattern.matchEntire(value)?.let { match ->
            return positiveId(match.groupValues[1])?.let(SplannerUriTarget::Goal)
        }

        windowsSearchTaskPattern.matchEntire(value)?.let { match ->
            val goalId = positiveId(match.groupValues[1]) ?: return null
            val taskId = positiveId(match.groupValues[2]) ?: return null
            return SplannerUriTarget.Task(goalId, taskId)
        }

        goalPattern.matchEntire(value)?.let { match ->
            return positiveId(match.groupValues[1])?.let(SplannerUriTarget::Goal)
        }

        taskPattern.matchEntire(value)?.let { match ->
            val goalId = positiveId(match.groupValues[1]) ?: return null
            val taskId = positiveId(match.groupValues[2]) ?: return null
            return SplannerUriTarget.Task(goalId, taskId)
        }

        return null
    }
}

/**
 * Registers the custom URL protocol for the packaged Windows executable.
 * Gradle's :exe:run uses java.exe, so it is deliberately not registered.
 */
object WindowsUriHandler {
    private const val EXPECTED_EXECUTABLE = "Splanner.exe"

    fun register() {
        if (!System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) return

        val executable = ProcessHandle.current().info().command().orElse(null)
            ?: run {
                System.err.println("Splanner URI protocol was not registered: executable path is unavailable.")
                return
            }

        if (!executable.substringAfterLast('\\').equals(EXPECTED_EXECUTABLE, ignoreCase = true)) {
            System.err.println("Splanner URI protocol registration skipped: current process is not $EXPECTED_EXECUTABLE ($executable).")
            return
        }

        // Pass the executable path as Base64 to avoid command-line quoting issues
        // with spaces, quotes, percent signs or non-ASCII characters.
        val encodedExecutable = Base64.getEncoder().encodeToString(
            executable.toByteArray(StandardCharsets.UTF_16LE)
        )
        val script = """
            ${'$'}ErrorActionPreference = 'Stop'
            ${'$'}exe = [Text.Encoding]::Unicode.GetString([Convert]::FromBase64String('$encodedExecutable'))
            ${'$'}schemeKey = [Microsoft.Win32.Registry]::CurrentUser.CreateSubKey('Software\Classes\splanner')
            try {
                ${'$'}schemeKey.SetValue('', 'URL:Splanner Protocol', [Microsoft.Win32.RegistryValueKind]::String)
                ${'$'}schemeKey.SetValue('URL Protocol', '', [Microsoft.Win32.RegistryValueKind]::String)
            } finally {
                ${'$'}schemeKey.Dispose()
            }
            ${'$'}commandKey = [Microsoft.Win32.Registry]::CurrentUser.CreateSubKey('Software\Classes\splanner\shell\open\command')
            try {
                ${'$'}commandKey.SetValue('', ('"' + ${'$'}exe + '" "%1"'), [Microsoft.Win32.RegistryValueKind]::String)
            } finally {
                ${'$'}commandKey.Dispose()
            }
        """.trimIndent()
        val encodedScript = Base64.getEncoder().encodeToString(
            script.toByteArray(StandardCharsets.UTF_16LE)
        )

        try {
            val process = ProcessBuilder(
                "powershell.exe",
                "-NoProfile",
                "-NonInteractive",
                "-ExecutionPolicy", "Bypass",
                "-EncodedCommand", encodedScript
            ).redirectErrorStream(true).start()
            val output = process.inputStream.bufferedReader().use { it.readText() }
            val exitCode = process.waitFor()
            if (exitCode != 0) {
                throw IllegalStateException("PowerShell exited with code $exitCode: $output")
            }
        } catch (error: Exception) {
            System.err.println("Unable to register Splanner URI protocol: ${error.message}")
        }
    }
}
