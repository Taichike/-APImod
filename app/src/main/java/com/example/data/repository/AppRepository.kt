package com.example.data.repository

import com.example.data.dao.AppDao
import com.example.data.model.*
import kotlinx.coroutines.flow.Flow

class AppRepository(private val dao: AppDao) {

    // --- Mod Projects ---
    val allModProjects: Flow<List<ModProject>> = dao.getAllModProjects()

    fun getModProject(id: Int): Flow<ModProject?> = dao.getModProjectById(id)

    suspend fun insertModProject(project: ModProject): Long = dao.insertModProject(project)

    suspend fun deleteModProject(id: Int) {
        dao.deleteModFilesForProject(id)
        dao.deleteModProjectById(id)
    }

    // --- Mod Files ---
    fun getModFiles(projectId: Int): Flow<List<ModFile>> = dao.getModFilesForProject(projectId)

    suspend fun insertModFile(file: ModFile) = dao.insertModFile(file)

    suspend fun insertModFiles(files: List<ModFile>) = dao.insertModFiles(files)

    suspend fun deleteModFile(id: Int) = dao.deleteModFileById(id)

    // --- App Projects ---
    val allAppProjects: Flow<List<AppProject>> = dao.getAllAppProjects()

    fun getAppProject(id: Int): Flow<AppProject?> = dao.getAppProjectById(id)

    suspend fun insertAppProject(project: AppProject): Long = dao.insertAppProject(project)

    suspend fun deleteAppProject(id: Int) {
        dao.deleteAppFilesForProject(id)
        dao.deleteAppProjectById(id)
    }

    // --- App Files ---
    fun getAppFiles(projectId: Int): Flow<List<AppFile>> = dao.getAppFilesForProject(projectId)

    suspend fun insertAppFile(file: AppFile) = dao.insertAppFile(file)

    suspend fun insertAppFiles(files: List<AppFile>) = dao.insertAppFiles(files)

    suspend fun deleteAppFile(id: Int) = dao.deleteAppFileById(id)

    // --- Settings ---
    val settingsFlow: Flow<GlobalSettings?> = dao.getSettingsFlow()

    suspend fun getSettings(): GlobalSettings {
        return dao.getSettings() ?: GlobalSettings().also {
            dao.insertOrUpdateSettings(it)
        }
    }

    suspend fun updateSettings(settings: GlobalSettings) {
        dao.insertOrUpdateSettings(settings)
    }
}
