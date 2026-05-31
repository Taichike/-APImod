package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "mod_projects")
data class ModProject(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val gameType: String,
    val description: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "mod_files")
data class ModFile(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val projectId: Int,
    val filePath: String,
    val fileContent: String,
    val fileType: String, // "SOURCE_CODE" (imported) or "OTHER_MOD" (imported) or "GENERATED_MOD" (from AI)
    val isGenerated: Boolean
)

@Entity(tableName = "app_projects")
data class AppProject(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val requirements: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "app_files")
data class AppFile(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val projectId: Int,
    val filePath: String,
    val fileContent: String,
    val isGenerated: Boolean
)

@Entity(tableName = "global_settings")
data class GlobalSettings(
    @PrimaryKey val id: Int = 1,
    val apiKey: String = "",
    val baseUrl: String = "https://generativelanguage.googleapis.com/",
    val selectedModel: String = "gemini-3.5-flash",
    val isOfflineMode: Boolean = false,
    val serverDeploymentUrl: String = "" // Support local/private server deployment
)
