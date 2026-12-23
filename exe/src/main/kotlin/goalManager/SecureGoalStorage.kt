package com.windows.splanner

import kotlinx.serialization.Serializable

@Serializable
data class SecureCategory(val id: Int, val name: String, val position: Int)

@Serializable
data class SecureGoalEntry(val goal: Goal, val categoryId: Int?, val position: Int = 0)

/** Compatibility facade retained for the existing protected-folder UI. */
object SecureGoalStorage {
    fun loadCategories(): List<SecureCategory> = EncryptedSecureStore.categories()
    fun load(categoryId: Int? = null): List<SecureGoalEntry> = EncryptedSecureStore.entries(categoryId)
    fun save(goal: Goal, categoryId: Int?) = EncryptedSecureStore.save(goal, categoryId)
    fun delete(goalId: Int) = EncryptedSecureStore.delete(goalId)
    fun createCategory(name: String) = EncryptedSecureStore.createCategory(name)
    fun deleteCategory(categoryId: Int) = EncryptedSecureStore.deleteCategory(categoryId)
    fun nextGoalId(): Int = EncryptedSecureStore.nextGoalId()
}
