package com.windows.splanner

import java.io.File
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Base64
import com.sun.jna.NativeLibrary
import java.time.Instant

/**
 * Installs the machine-wide Splanner COM protocol handler and registers the
 * current user's Windows Search crawl root.
 *
 * The DLL is extracted from the packaged application resources because
 * Windows Search loads it in SearchProtocolHost.exe, outside the JVM process.
 */
object WindowsSearchProviderRegistration {
    private const val PROVIDER_CLSID = "{8b6a1d20-7a31-4e2d-9f10-2c5e6a7b8c90}"
    private const val VERSION_INDEPENDENT_PROG_ID = "Splanner.SearchProtocolHandler"
    private const val VERSION_DEPENDENT_PROG_ID = "Splanner.SearchProtocolHandler.1"
    private const val RESOURCE_PATH = "/windows-x64/SplannerSearchProvider.dll"

    @Synchronized
    fun register(): Int {
        check(System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) {
            "Windows Search provider registration is only supported on Windows."
        }

        return runCatching {
            // Publish the latest SQLite contents before Windows Search starts
            // crawling the root. A snapshot write failure aborts registration.
            val snapshotItemCount = WindowsSearchIndex.syncForReindex()
            val dll = extractProviderDll()
            registerComServer(dll)
            registerAndReindexCrawlScope(dll)
            markRegistered()
            writeRegistrationLog(
                "Snapshot refreshed with $snapshotItemCount items; COM protocol handler registered; " +
                    "crawl root saved, initial reindex accepted, and automatic refresh enabled."
            )
            snapshotItemCount
        }.onFailure {
            writeRegistrationLog("ERROR: ${it.message}")
            System.err.println("Unable to register Splanner Windows Search provider: ${it.message}")
        }.getOrThrow()
    }

    /**
     * Called for every goalsRefreshKey change. The snapshot is committed before
     * Windows Search is asked to reindex, so the protocol handler never crawls
     * a snapshot that is older than the mutation which triggered this call.
     *
     * The per-user marker is created only after the user explicitly completes
     * provider registration. Before that, snapshot updates still happen but
     * there is no crawl root to reindex.
     */
    @Synchronized
    fun refreshIndexAfterGoalChange(): Boolean {
        if (!System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) {
            return false
        }

        val snapshotItemCount = WindowsSearchIndex.syncForReindex()
        val registrationMarker = File(sandboxDir, "windows-search-provider.registered")
        if (!registrationMarker.isFile) {
            writeRegistrationLog(
                "Snapshot refreshed with $snapshotItemCount items; provider has not been " +
                    "registered by the user, so reindex was skipped."
            )
            return false
        }

        val dll = extractProviderDll()
        val library = NativeLibrary.getInstance(dll.absolutePath)
        val result = try {
            library.getFunction("SplannerReindexSearchRoot").invokeInt(emptyArray<Any>())
        } finally {
            library.close()
        }

        if (result == 1) {
            writeRegistrationLog(
                "Snapshot refreshed with $snapshotItemCount items; crawl root is not included " +
                    "in the current user's Windows Search scope, so reindex was skipped."
            )
            return false
        }

        check(result >= 0) {
            "Windows Search reindex request failed with HRESULT 0x${result.toUInt().toString(16)}"
        }
        writeRegistrationLog(
            "Snapshot refreshed with $snapshotItemCount items; incremental reindex request accepted."
        )
        return true
    }

    private fun markRegistered() {
        val marker = File(sandboxDir, "windows-search-provider.registered")
        marker.parentFile?.mkdirs()
        marker.writeText(Instant.now().toString(), StandardCharsets.UTF_8)
    }

    private fun writeRegistrationLog(message: String) {
        runCatching {
            val log = File(sandboxDir, "logs/windows-search-registration.log")
            log.parentFile?.mkdirs()
            log.appendText("${Instant.now()} $message${System.lineSeparator()}")
        }
    }

    private fun extractProviderDll(): File {
        val nativeDirectory = File(sandboxDir, "native")
        val destination = File(nativeDirectory, "SplannerSearchProvider.dll")
        val resourceBytes = WindowsSearchProviderRegistration::class.java
            .getResourceAsStream(RESOURCE_PATH)
            ?.use { it.readBytes() }
            ?: error("Packaged resource not found: $RESOURCE_PATH")

        Files.createDirectories(nativeDirectory.toPath())

        fun matches(file: File): Boolean =
            file.isFile &&
                runCatching { Files.readAllBytes(file.toPath()).contentEquals(resourceBytes) }
                    .getOrDefault(false)

        fun moveIntoPlace(temporary: File, target: File) {
            try {
                Files.move(
                    temporary.toPath(),
                    target.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE
                )
            } catch (_: java.nio.file.AtomicMoveNotSupportedException) {
                Files.move(
                    temporary.toPath(),
                    target.toPath(),
                    StandardCopyOption.REPLACE_EXISTING
                )
            }
        }

        if (matches(destination)) return destination.canonicalFile

        val temporary = File(nativeDirectory, destination.name + ".tmp")
        Files.write(temporary.toPath(), resourceBytes)

        val replacementFailure = runCatching {
            moveIntoPlace(temporary, destination)
        }.exceptionOrNull()

        if (replacementFailure == null) {
            writeRegistrationLog("Updated provider DLL: ${destination.absolutePath}")
            return destination.canonicalFile
        }

        // SearchProtocolHost.exe may still have the previous DLL mapped.
        // A loaded module can prevent replacing its file on Windows. Use an
        // immutable, content-addressed filename and register that path instead.
        runCatching { Files.deleteIfExists(temporary.toPath()) }

        val hash = java.security.MessageDigest.getInstance("SHA-256")
            .digest(resourceBytes)
            .joinToString("") { it.toUByte().toString(16).padStart(2, '0') }
        val versioned = File(nativeDirectory, "SplannerSearchProvider-$hash.dll")

        if (!matches(versioned)) {
            val versionedTemporary = File(nativeDirectory, versioned.name + ".tmp")
            Files.write(versionedTemporary.toPath(), resourceBytes)
            try {
                moveIntoPlace(versionedTemporary, versioned)
            } catch (error: Exception) {
                runCatching { Files.deleteIfExists(versionedTemporary.toPath()) }
                throw IllegalStateException(
                    "Unable to install the updated Windows Search provider DLL",
                    error
                )
            }
        }

        writeRegistrationLog(
            "Provider DLL is in use or could not be replaced: ${replacementFailure.message}. " +
                "Using versioned DLL: ${versioned.absolutePath}"
        )
        return versioned.canonicalFile
    }

    private fun registerAndReindexCrawlScope(dll: File) {
        val library = NativeLibrary.getInstance(dll.absolutePath)
        val result = try {
            library.getFunction("SplannerRegisterSearchRoot").invokeInt(emptyArray<Any>())
        } finally {
            library.close()
        }
        check(result >= 0) {
            "Windows Search crawl-root registration or reindex request failed with HRESULT 0x${result.toUInt().toString(16)}"
        }
    }

    private fun registerComServer(dll: File) {
        val encodedDll = Base64.getEncoder().encodeToString(
            dll.absolutePath.toByteArray(StandardCharsets.UTF_16LE)
        )

        // Avoid showing UAC on every launch. The machine-wide registration is
        // already sufficient when both the COM server path and protocol mapping match.
        val checkScript = """
            ${'$'}providerClsid = '$PROVIDER_CLSID'
            ${'$'}expectedDll = [Text.Encoding]::Unicode.GetString([Convert]::FromBase64String('$encodedDll'))
            ${'$'}classes = [Microsoft.Win32.Registry]::LocalMachine.OpenSubKey('Software\Classes')
            if (${'$'}null -eq ${'$'}classes) { exit 1 }
            try {
                ${'$'}inproc = ${'$'}classes.OpenSubKey("CLSID\${'$'}providerClsid\InprocServer32")
                ${'$'}protocols = [Microsoft.Win32.Registry]::LocalMachine.OpenSubKey('Software\Microsoft\Windows Search\ProtocolHandlers')
                try {
                    if (${'$'}null -eq ${'$'}inproc -or ${'$'}null -eq ${'$'}protocols) { exit 1 }
                    ${'$'}registeredDll = [string]${'$'}inproc.GetValue('')
                    ${'$'}registeredProgId = [string]${'$'}protocols.GetValue('splanner')
                    if (${'$'}registeredDll -ieq ${'$'}expectedDll -and ${'$'}registeredProgId -eq '$VERSION_DEPENDENT_PROG_ID') {
                        exit 0
                    }
                    exit 1
                } finally {
                    if (${'$'}null -ne ${'$'}inproc) { ${'$'}inproc.Dispose() }
                    if (${'$'}null -ne ${'$'}protocols) { ${'$'}protocols.Dispose() }
                }
            } finally {
                ${'$'}classes.Dispose()
            }
        """.trimIndent()

        if (runPowerShell(checkScript) == 0) {
            writeRegistrationLog("Machine-wide COM protocol handler registration is up to date.")
            return
        }

        val elevatedScript = """
            ${'$'}ErrorActionPreference = 'Stop'
            ${'$'}dllPath = [Text.Encoding]::Unicode.GetString([Convert]::FromBase64String('$encodedDll'))
            ${'$'}providerClsid = '$PROVIDER_CLSID'
            ${'$'}versionIndependentProgId = '$VERSION_INDEPENDENT_PROG_ID'
            ${'$'}versionDependentProgId = '$VERSION_DEPENDENT_PROG_ID'
            ${'$'}classes = 'Software\Classes\'

            function Set-RegistryValue([string]${'$'}path, [string]${'$'}name, [object]${'$'}value, [Microsoft.Win32.RegistryValueKind]${'$'}kind) {
                ${'$'}key = [Microsoft.Win32.Registry]::LocalMachine.CreateSubKey(${'$'}path)
                if (${'$'}null -eq ${'$'}key) { throw "Unable to create HKLM registry key: ${'$'}path" }
                try {
                    ${'$'}key.SetValue(${'$'}name, ${'$'}value, ${'$'}kind)
                } finally {
                    ${'$'}key.Dispose()
                }
            }

            Set-RegistryValue (${'$'}classes + ${'$'}versionIndependentProgId) '' 'Splanner Windows Search Protocol Handler' ([Microsoft.Win32.RegistryValueKind]::String)
            Set-RegistryValue (${'$'}classes + ${'$'}versionIndependentProgId + '\CLSID') '' ${'$'}providerClsid ([Microsoft.Win32.RegistryValueKind]::String)
            Set-RegistryValue (${'$'}classes + ${'$'}versionIndependentProgId + '\CurVer') '' ${'$'}versionDependentProgId ([Microsoft.Win32.RegistryValueKind]::String)

            Set-RegistryValue (${'$'}classes + ${'$'}versionDependentProgId) '' 'Splanner Windows Search Protocol Handler' ([Microsoft.Win32.RegistryValueKind]::String)
            Set-RegistryValue (${'$'}classes + ${'$'}versionDependentProgId + '\CLSID') '' ${'$'}providerClsid ([Microsoft.Win32.RegistryValueKind]::String)

            ${'$'}clsidPath = ${'$'}classes + 'CLSID\' + ${'$'}providerClsid
            Set-RegistryValue ${'$'}clsidPath '' 'Splanner Windows Search Protocol Handler' ([Microsoft.Win32.RegistryValueKind]::String)
            Set-RegistryValue (${'$'}clsidPath + '\InprocServer32') '' ${'$'}dllPath ([Microsoft.Win32.RegistryValueKind]::String)
            Set-RegistryValue (${'$'}clsidPath + '\InprocServer32') 'ThreadingModel' 'Both' ([Microsoft.Win32.RegistryValueKind]::String)
            Set-RegistryValue (${'$'}clsidPath + '\ProgID') '' ${'$'}versionDependentProgId ([Microsoft.Win32.RegistryValueKind]::String)
            Set-RegistryValue (${'$'}clsidPath + '\VersionIndependentProgID') '' ${'$'}versionIndependentProgId ([Microsoft.Win32.RegistryValueKind]::String)

            Set-RegistryValue 'Software\Microsoft\Windows Search\ProtocolHandlers' 'splanner' ${'$'}versionDependentProgId ([Microsoft.Win32.RegistryValueKind]::String)
        """.trimIndent()

        val encodedScript = Base64.getEncoder().encodeToString(
            elevatedScript.toByteArray(StandardCharsets.UTF_16LE)
        )
        val launcherScript = """
            ${'$'}ErrorActionPreference = 'Stop'
            ${'$'}arguments = '-NoProfile -NonInteractive -ExecutionPolicy Bypass -EncodedCommand $encodedScript'
            ${'$'}elevated = Start-Process -FilePath 'powershell.exe' -Verb RunAs -ArgumentList ${'$'}arguments -Wait -PassThru
            exit ${'$'}elevated.ExitCode
        """.trimIndent()

        val exitCode = runPowerShell(launcherScript)
        check(exitCode == 0) {
            "Elevated HKLM registration failed with exit code $exitCode."
        }
        writeRegistrationLog("Machine-wide COM protocol handler registered in HKLM.")
    }

    private fun runPowerShell(script: String): Int {
        val encodedScript = Base64.getEncoder().encodeToString(
            script.toByteArray(StandardCharsets.UTF_16LE)
        )
        val process = ProcessBuilder(
            "powershell.exe",
            "-NoProfile",
            "-NonInteractive",
            "-ExecutionPolicy", "Bypass",
            "-EncodedCommand", encodedScript
        ).redirectErrorStream(true).start()

        val output = process.inputStream.bufferedReader().use { it.readText() }
        val exitCode = process.waitFor()
        if (exitCode != 0 && output.isNotBlank()) {
            writeRegistrationLog("PowerShell exit code $exitCode: $output")
        }
        return exitCode
    }
}
