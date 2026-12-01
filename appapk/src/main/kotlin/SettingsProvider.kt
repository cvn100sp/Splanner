
package com.windows.splanner

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import java.io.File

object SettingsProvider {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    private val settingsFile = File(sandboxDir, "properties.json")

    private fun loadProperties(): MutableList<Setupform> {
        if (!settingsFile.exists()) return mutableListOf()

        return try {
            json.decodeFromString<MutableList<Setupform>>(
                settingsFile.readText()
            )
        } catch (e: Exception) {
            mutableListOf()
        }
    }

    private fun saveProperties(properties: List<Setupform>) {
        settingsFile.parentFile?.mkdirs()
        settingsFile.writeText(json.encodeToString(properties))
    }

    fun getProperty(property: String): Int? {
        return loadProperties()
            .find { it.property == property }
            ?.value
    }

    fun setProperty(property: String, value: Int) {
        val properties = loadProperties()
        val index = properties.indexOfFirst { it.property == property }

        if (index != -1) {
            properties[index] = Setupform(property, value)
        } else {
            properties.add(Setupform(property, value))
        }

        saveProperties(properties)
    }

    fun removeProperty(property: String) {
        val properties = loadProperties()
        properties.removeAll { it.property == property }
        saveProperties(properties)
    }
}

@Serializable
data class Setupform(
    val property: String,
    val value: Int
)
