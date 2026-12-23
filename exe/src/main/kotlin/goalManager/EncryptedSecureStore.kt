package com.windows.splanner

import com.sun.jna.Memory
import com.sun.jna.NativeLibrary
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.win32.StdCallLibrary
import com.sun.jna.win32.W32APIOptions
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import java.io.File
import java.security.SecureRandom
import java.sql.Connection
import java.sql.DriverManager
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

@Serializable
data class SecureVaultPayload(
    val categories: List<SecureCategory> = emptyList(),
    val entries: List<SecureGoalEntry> = emptyList()
)

/**
 * AES-256-GCM encrypted vault. The random AES key is protected by Windows DPAPI
 * for the current Windows user; no TPM, CNG hardware key or biometric API is used.
 */
object EncryptedSecureStore {
    private const val NONCE_SIZE = 12
    private const val TAG_BITS = 128
    private const val FORMAT_VERSION: Byte = 1
    private val random = SecureRandom()
    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }
    private val lock = Any()

    private val vaultFile get() = File(sandboxDir, "protected_goals.enc")
    private val keyFile get() = File(sandboxDir, "protected_goals.key")
    private val legacyDbFile get() = File(sandboxDir, "secureGoals.db")

    @Volatile private var payload: SecureVaultPayload? = null
    @Volatile private var aesKey: ByteArray? = null

    private interface Crypt32 : StdCallLibrary {
        fun CryptProtectData(input: Pointer, description: Pointer?, entropy: Pointer?,
                             reserved: Pointer?, prompt: Pointer?, flags: Int,
                             output: Pointer): Boolean
        fun CryptUnprotectData(input: Pointer, description: Pointer?,
                               entropy: Pointer?, reserved: Pointer?,
                               prompt: Pointer?, flags: Int, output: Pointer): Boolean
    }

    private val crypt32: Crypt32 by lazy {
        Native.load("Crypt32", Crypt32::class.java, W32APIOptions.DEFAULT_OPTIONS)
    }

    private fun protect(inputBytes: ByteArray, decrypt: Boolean): ByteArray {
        check(System.getProperty("os.name").startsWith("Windows", true)) {
            "Зашифрованная папка поддерживается только в Windows."
        }
        val inputData = Memory(inputBytes.size.toLong()).also { it.write(0, inputBytes, 0, inputBytes.size) }
        val input = Memory((if (Native.POINTER_SIZE == 8) 16 else 8).toLong()).also {
            it.clear()
            it.setInt(0, inputBytes.size)
            it.setPointer(if (Native.POINTER_SIZE == 8) 8 else 4, inputData)
        }
        val output = Memory((if (Native.POINTER_SIZE == 8) 16 else 8).toLong()).also { it.clear() }
        val ok = if (decrypt) {
            crypt32.CryptUnprotectData(input, null, null, null, null, 1, output)
        } else {
            crypt32.CryptProtectData(input, null, null, null, null, 1, output)
        }
        check(ok) { "Windows DPAPI failed (Win32 error ${Native.getLastError()})." }
        val offset = if (Native.POINTER_SIZE == 8) 8L else 4L
        val length = output.getInt(0)
        val pointer = output.getPointer(offset) ?: error("DPAPI returned an empty buffer.")
        return try {
            ByteArray(length).also { pointer.read(0, it, 0, length) }
        } finally {
            NativeLibrary.getInstance("kernel32").getFunction("LocalFree")
                .invokePointer(arrayOf(pointer))
        }
    }

    private fun getKey(): ByteArray {
        aesKey?.let { return it }
        val key = if (keyFile.exists()) {
            protect(keyFile.readBytes(), decrypt = true)
        } else {
            ByteArray(32).also(random::nextBytes).also {
                writeAtomically(keyFile, protect(it, decrypt = false))
            }
        }
        check(key.size == 32) { "Invalid AES key length." }
        aesKey = key
        return key
    }

    fun initialize() {
        synchronized(lock) {
            if (payload != null) return
            sandboxDir.mkdirs()
            val key = getKey()
            payload = when {
                vaultFile.exists() -> decryptVault(vaultFile.readBytes(), key)
                legacyDbFile.exists() -> migrateLegacyDatabase(key)
                else -> SecureVaultPayload().also { savePayload(it, key) }
            }
            cleanupLegacyFiles()
        }
    }

    private fun encryptVault(value: SecureVaultPayload, key: ByteArray): ByteArray {
        val nonce = ByteArray(NONCE_SIZE).also(random::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, nonce))
        val encrypted = cipher.doFinal(json.encodeToString(value).toByteArray(Charsets.UTF_8))
        return byteArrayOf(FORMAT_VERSION) + nonce + encrypted
    }

    private fun decryptVault(bytes: ByteArray, key: ByteArray): SecureVaultPayload {
        require(bytes.size > 1 + NONCE_SIZE + 16 && bytes[0] == FORMAT_VERSION) {
            "Файл защищённой папки имеет неизвестный формат."
        }
        val nonce = bytes.copyOfRange(1, 1 + NONCE_SIZE)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, nonce))
        val clear = cipher.doFinal(bytes, 1 + NONCE_SIZE, bytes.size - 1 - NONCE_SIZE)
        return json.decodeFromString(clear.toString(Charsets.UTF_8))
    }

    private fun savePayload(value: SecureVaultPayload, key: ByteArray = getKey()) {
        writeAtomically(vaultFile, encryptVault(value, key))
        payload = value
    }

    private fun writeAtomically(file: File, bytes: ByteArray) {
        val temp = File(file.parentFile, file.name + ".tmp")
        temp.writeBytes(bytes)
        try {
            try {
                FilesMove.move(temp, file)
            } catch (_: java.nio.file.AtomicMoveNotSupportedException) {
                java.nio.file.Files.move(temp.toPath(), file.toPath(),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING)
            }
        } finally {
            temp.delete()
        }
    }

    private object FilesMove {
        fun move(source: File, target: File) {
            java.nio.file.Files.move(source.toPath(), target.toPath(),
                java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                java.nio.file.StandardCopyOption.ATOMIC_MOVE)
        }
    }

    private fun current(): SecureVaultPayload {
        initialize()
        return payload ?: error("Secure vault is not initialized.")
    }

    fun categories(): List<SecureCategory> = synchronized(lock) {
        current().categories.sortedWith(compareBy<SecureCategory> { it.position }.thenBy { it.id })
    }

    fun entries(categoryId: Int?): List<SecureGoalEntry> = synchronized(lock) {
        current().entries.filter { it.categoryId == categoryId }
            .sortedWith(compareBy<SecureGoalEntry> { it.position }.thenBy { it.goal.id })
    }

    fun save(goal: Goal, categoryId: Int?) = synchronized(lock) {
        val old = current()
        val existing = old.entries.firstOrNull { it.goal.id == goal.id }
        val position = existing?.position
            ?: ((old.entries.filter { it.categoryId == categoryId }.maxOfOrNull { it.position } ?: -1) + 1)
        val updated = old.entries.filterNot { it.goal.id == goal.id } +
            SecureGoalEntry(goal, categoryId, position)
        savePayload(old.copy(entries = updated))
    }

    fun delete(goalId: Int) = synchronized(lock) {
        val old = current()
        savePayload(old.copy(entries = old.entries.filterNot { it.goal.id == goalId }))
    }

    fun createCategory(name: String) = synchronized(lock) {
        val old = current()
        require(old.categories.none { it.name.equals(name.trim(), true) }) {
            "Категория с таким названием уже существует."
        }
        val id = (old.categories.maxOfOrNull { it.id } ?: 0) + 1
        val position = (old.categories.maxOfOrNull { it.position } ?: -1) + 1
        savePayload(old.copy(categories = old.categories + SecureCategory(id, name.trim(), position)))
    }

    fun deleteCategory(categoryId: Int) = synchronized(lock) {
        val old = current()
        savePayload(old.copy(
            categories = old.categories.filterNot { it.id == categoryId },
            entries = old.entries.map {
                if (it.categoryId == categoryId) it.copy(categoryId = null) else it
            }
        ))
    }

    fun nextGoalId(): Int = synchronized(lock) {
        (current().entries.maxOfOrNull { it.goal.id } ?: 0) + 1
    }

    fun unlock() = synchronized(lock) { initialize() }

    fun lock() = synchronized(lock) {
        payload = null
        aesKey?.fill(0)
        aesKey = null
    }

    private fun migrateLegacyDatabase(key: ByteArray): SecureVaultPayload {
        Class.forName("org.sqlite.JDBC")
        val connection = DriverManager.getConnection("jdbc:sqlite:${legacyDbFile.absolutePath}")
        val migrated = connection.use { db ->
            val categories = db.createStatement().use { st ->
                st.executeQuery("SELECT id, name, position FROM categories ORDER BY position, id").use { rs ->
                    buildList {
                        while (rs.next()) add(SecureCategory(rs.getInt(1), rs.getString(2), rs.getInt(3)))
                    }
                }
            }
            val entries = db.createStatement().use { st ->
                st.executeQuery("SELECT id, category_id, title, description, deadline, deadline_time, state, position FROM goals ORDER BY position, id").use { rs ->
                    buildList {
                        while (rs.next()) {
                            val id = rs.getInt("id")
                            val category = rs.getInt("category_id").let { if (rs.wasNull()) null else it }
                            val tasks = db.prepareStatement(
                                "SELECT id, title, description, completed, deadline, deadline_time FROM tasks WHERE goal_id = ? ORDER BY position"
                            ).use { taskStatement ->
                                taskStatement.setInt(1, id)
                                taskStatement.executeQuery().use { tr ->
                                    buildList {
                                        while (tr.next()) add(GoalTask(
                                            id = tr.getInt("id"), title = tr.getString("title"),
                                            description = tr.getString("description"),
                                            completed = tr.getInt("completed") != 0,
                                            deadline = tr.getString("deadline")?.let(java.time.LocalDate::parse),
                                            deadlineTime = tr.getString("deadline_time")?.let(java.time.LocalTime::parse)
                                        ))
                                    }
                                }
                            }
                            add(SecureGoalEntry(Goal(
                                id = id, title = rs.getString("title"),
                                description = rs.getString("description"),
                                deadline = rs.getString("deadline")?.let(java.time.LocalDate::parse),
                                deadlineTime = rs.getString("deadline_time")?.let(java.time.LocalTime::parse),
                                state = rs.getInt("state"), tasks = tasks
                            ), category, rs.getInt("position")))
                        }
                    }
                }
            }
            SecureVaultPayload(categories, entries)
        }
        // Persist and verify the encrypted copy before touching the legacy database.
        writeAtomically(vaultFile, encryptVault(migrated, key))
        decryptVault(vaultFile.readBytes(), key)
        cleanupLegacyFiles()
        return migrated
    }

    private fun cleanupLegacyFiles() {
        // Remove sidecars first; keep the main database until all sidecars are gone.
        listOf("-wal", "-shm", "").forEach { suffix ->
            val source = File(legacyDbFile.absolutePath + suffix)
            if (source.exists() && !source.delete()) {
                error("Зашифрованная копия сохранена, но не удалось удалить старый файл: ${source.name}")
            }
        }
    }
}
