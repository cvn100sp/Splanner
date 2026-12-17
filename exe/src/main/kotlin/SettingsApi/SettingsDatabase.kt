
package com.windows.splanner

import java.io.File
import java.sql.Connection
import java.sql.DriverManager

object SettingsDatabase {

    private val databaseFile = File(sandboxDir, "settings.db")

    private val databaseUrl: String
        get() = "jdbc:sqlite:${databaseFile.absolutePath}"

    fun initialize() {
        databaseFile.parentFile?.mkdirs()
        Class.forName("org.sqlite.JDBC")

        connect().use { db ->
            db.createStatement().use { statement ->
                statement.execute("PRAGMA journal_mode = WAL")

                statement.executeUpdate(
                    """
                    CREATE TABLE IF NOT EXISTS settings (
                        property TEXT PRIMARY KEY NOT NULL,
                        value INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }
    }

    fun connect(): Connection {
        return DriverManager.getConnection(databaseUrl).also { db ->
            db.createStatement().use {
                it.execute("PRAGMA busy_timeout = 5000")
            }
        }
    }
}
