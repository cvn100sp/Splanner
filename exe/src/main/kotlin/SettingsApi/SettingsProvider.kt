
package com.windows.splanner

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

object SettingsProvider {
    private val lock = Any()

    var wallpaperTheme by mutableIntStateOf(1)
        private set

    fun initialize() {
        SettingsDatabase.initialize()
        wallpaperTheme = (getProperty("wallpaper") ?: 1).coerceIn(1, 4)
    }

    fun getProperty(property: String): Int? {
        synchronized(lock) {
            SettingsDatabase.connect().use { db ->
                db.prepareStatement(
                    "SELECT value FROM settings WHERE property = ?"
                ).use { statement ->
                    statement.setString(1, property)

                    statement.executeQuery().use { result ->
                        return if (result.next()) {
                            result.getInt("value")
                        } else {
                            null
                        }
                    }
                }
            }
        }
    }

    fun setProperty(property: String, value: Int) {
        synchronized(lock) {
            SettingsDatabase.connect().use { db ->
                db.prepareStatement(
                    """
                    INSERT INTO settings(property, value)
                    VALUES (?, ?)
                    ON CONFLICT(property)
                    DO UPDATE SET value = excluded.value
                    """.trimIndent()
                ).use { statement ->
                    statement.setString(1, property)
                    statement.setInt(2, value)
                    statement.executeUpdate()
                }
            }
        }
        if (property == "wallpaper") {
            wallpaperTheme = value.coerceIn(1, 4)
        }
    }

    fun removeProperty(property: String) {
        synchronized(lock) {
            SettingsDatabase.connect().use { db ->
                db.prepareStatement(
                    "DELETE FROM settings WHERE property = ?"
                ).use { statement ->
                    statement.setString(1, property)
                    statement.executeUpdate()
                }
            }
        }
        if (property == "wallpaper") wallpaperTheme = 1
    }
}
