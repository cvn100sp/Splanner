package com.windows.splanner

import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.NativeLibrary
import com.sun.jna.Pointer
import com.sun.jna.win32.StdCallLibrary
import com.sun.jna.win32.W32APIOptions
import java.io.File
import java.security.SecureRandom

/**
 * Manages only the database encryption key.
 *
 * The key is generated randomly and protected for the current Windows user by DPAPI.
 * It is released to the database layer only after the Windows Hello flow calls unlock().
 */
object EncryptedSecureStore {
    private val lock = Any()
    private val random = SecureRandom()
    private val keyFile get() = File(sandboxDir, "protected_goals.key")

    @Volatile
    private var databaseKey: ByteArray? = null

    private interface Crypt32 : StdCallLibrary {
        fun CryptProtectData(
            input: Pointer,
            description: Pointer?,
            entropy: Pointer?,
            reserved: Pointer?,
            prompt: Pointer?,
            flags: Int,
            output: Pointer
        ): Boolean

        fun CryptUnprotectData(
            input: Pointer,
            description: Pointer?,
            entropy: Pointer?,
            reserved: Pointer?,
            prompt: Pointer?,
            flags: Int,
            output: Pointer
        ): Boolean
    }

    private val crypt32: Crypt32 by lazy {
        Native.load("Crypt32", Crypt32::class.java, W32APIOptions.DEFAULT_OPTIONS)
    }

    private fun dpapi(inputBytes: ByteArray, decrypt: Boolean): ByteArray {
        check(System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) {
            "Зашифрованная папка поддерживается только в Windows."
        }

        val pointerSize = Native.POINTER_SIZE
        val blobSize = if (pointerSize == 8) 16L else 8L
        val data = Memory(inputBytes.size.toLong()).also {
            it.write(0, inputBytes, 0, inputBytes.size)
        }
        val input = Memory(blobSize).also {
            it.clear()
            it.setInt(0, inputBytes.size)
            it.setPointer(if (pointerSize == 8) 8 else 4, data)
        }
        val output = Memory(blobSize).also { it.clear() }

        val succeeded = if (decrypt) {
            crypt32.CryptUnprotectData(input, null, null, null, null, 1, output)
        } else {
            crypt32.CryptProtectData(input, null, null, null, null, 1, output)
        }
        check(succeeded) {
            "Windows DPAPI failed (Win32 error ${Native.getLastError()})."
        }

        val length = output.getInt(0)
        val nativeBuffer = output.getPointer(if (pointerSize == 8) 8L else 4L)
            ?: error("DPAPI returned an empty buffer.")

        return try {
            require(length > 0) { "DPAPI returned an invalid buffer length." }
            ByteArray(length).also { nativeBuffer.read(0, it, 0, length) }
        } finally {
            NativeLibrary.getInstance("kernel32")
                .getFunction("LocalFree")
                .invokePointer(arrayOf(nativeBuffer))
        }
    }

    private fun writeProtectedKey(bytes: ByteArray) {
        sandboxDir.mkdirs()
        val temporary = File(sandboxDir, keyFile.name + ".tmp")
        try {
            temporary.writeBytes(dpapi(bytes, decrypt = false))
            try {
                java.nio.file.Files.move(
                    temporary.toPath(),
                    keyFile.toPath(),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                    java.nio.file.StandardCopyOption.ATOMIC_MOVE
                )
            } catch (_: java.nio.file.AtomicMoveNotSupportedException) {
                java.nio.file.Files.move(
                    temporary.toPath(),
                    keyFile.toPath(),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING
                )
            }
        } finally {
            temporary.delete()
        }
    }

    private fun loadOrCreateKey(): ByteArray {
        if (keyFile.exists()) {
            return dpapi(keyFile.readBytes(), decrypt = true).also {
                check(it.size == 32) { "Некорректная длина ключа защищённой базы." }
            }
        }

        val generated = ByteArray(32).also(random::nextBytes)
        writeProtectedKey(generated)
        return generated
    }

    /**
     * Called only after Windows Hello succeeds. Initializes the encrypted DB
     * before the protected-folder screen is allowed to read it.
     */
    fun unlock() {
        synchronized(lock) {
            if (databaseKey == null) {
                sandboxDir.mkdirs()
                databaseKey = loadOrCreateKey()
            }
            try {
                SecureGoalsDatabase.initialize()
            } catch (error: Throwable) {
                lock()
                throw error
            }
        }
    }

    internal fun requireDatabaseKey(): ByteArray =
        databaseKey?.clone()
            ?: error("Защищённая папка заблокирована. Сначала пройдите Windows Hello.")

    fun lock() {
        synchronized(lock) {
            SecureGoalsDatabase.onLock()
            databaseKey?.fill(0)
            databaseKey = null
        }
    }
}
