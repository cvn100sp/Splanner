package com.windows.splanner

import java.net.URI
import java.nio.charset.StandardCharsets
import java.util.Base64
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
            ${'$'}{'ErrorActionPreference = 'Stop'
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
${'$'}{'${'$'}'}ErrorActionPreference = 'Stop'
            ${'$'}{'exe = [Text.Encoding]::Unicode.GetString([Convert]::FromBase64String('$encodedExecutable'))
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
${'$'}{'${'$'}'}exe = [Text.Encoding]::Unicode.GetString([Convert]::FromBase64String('$encodedExecutable'))
            ${'$'}{'schemeKey = [Microsoft.Win32.Registry]::CurrentUser.CreateSubKey('Software\Classes\splanner')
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
${'$'}{'${'$'}'}schemeKey = [Microsoft.Win32.Registry]::CurrentUser.CreateSubKey('Software\Classes\splanner')
            try {
                ${'$'}{'schemeKey.SetValue('', 'URL:Splanner Protocol', [Microsoft.Win32.RegistryValueKind]::String)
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
}schemeKey.SetValue('', 'URL:Splanner Protocol', [Microsoft.Win32.RegistryValueKind]::String)
                ${'$'}{'schemeKey.SetValue('URL Protocol', '', [Microsoft.Win32.RegistryValueKind]::String)
            } finally {
                ${'$'}schemeKey.Dispose()
            }
            ${'$'}commandKey = [Microsoft.Win32.Registry]::CurrentUser.CreateSubKey('Software\Classes\splanner\shell\open\command')
            try {
                ${'$'}commandKey.SetValue('', ('"' + ${'$'}exe + '" "%1"'), [Microsoft.Win32.RegistryValueKind]::String)
            } finally {
                ${'$'}commandKey.Dispose()
            }
}schemeKey.SetValue('URL Protocol', '', [Microsoft.Win32.RegistryValueKind]::String)
            } finally {
                ${'$'}{'schemeKey.Dispose()
            }
            ${'$'}commandKey = [Microsoft.Win32.Registry]::CurrentUser.CreateSubKey('Software\Classes\splanner\shell\open\command')
            try {
                ${'$'}commandKey.SetValue('', ('"' + ${'$'}exe + '" "%1"'), [Microsoft.Win32.RegistryValueKind]::String)
            } finally {
                ${'$'}commandKey.Dispose()
            }
}schemeKey.Dispose()
            }
            ${'$'}{'commandKey = [Microsoft.Win32.Registry]::CurrentUser.CreateSubKey('Software\Classes\splanner\shell\open\command')
            try {
                ${'$'}commandKey.SetValue('', ('"' + ${'$'}exe + '" "%1"'), [Microsoft.Win32.RegistryValueKind]::String)
            } finally {
                ${'$'}commandKey.Dispose()
            }
${'$'}{'${'$'}'}commandKey = [Microsoft.Win32.Registry]::CurrentUser.CreateSubKey('Software\Classes\splanner\shell\open\command')
            try {
                ${'$'}{'commandKey.SetValue('', ('"' + ${'$'}exe + '" "%1"'), [Microsoft.Win32.RegistryValueKind]::String)
            } finally {
                ${'$'}commandKey.Dispose()
            }
}commandKey.SetValue('', ('"' + ${'$'}{'exe + '" "%1"'), [Microsoft.Win32.RegistryValueKind]::String)
            } finally {
                ${'$'}commandKey.Dispose()
            }
}exe + '" "%1"'), [Microsoft.Win32.RegistryValueKind]::String)
            } finally {
                ${'$'}{'commandKey.Dispose()
            }
}commandKey.Dispose()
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
