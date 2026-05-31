package com.example.data.dao

import androidx.room.*
import com.example.data.model.*
import kotlinx.coroutines.flow.Flow

@Dao
interface AppDao {
    // --- Mod Projects ---
    @Query("SELECT * FROM mod_projects ORDER BY createdAt DESC")
    fun getAllModProjects(): Flow<List<ModProject>>

    @Query("SELECT * FROM mod_projects WHERE id = :id")
    fun getModProjectById(id: Int): Flow<ModProject?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertModProject(project: ModProject): Long

    @Query("DELETE FROM mod_projects WHERE id = :id")
    suspend fun deleteModProjectById(id: Int)

    // --- Mod Files ---
    @Query("SELECT * FROM mod_files WHERE projectId = :projectId")
    fun getModFilesForProject(projectId: Int): Flow<List<ModFile>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertModFile(file: ModFile): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertModFiles(files: List<ModFile>)

    @Query("DELETE FROM mod_files WHERE id = :id")
    suspend fun deleteModFileById(id: Int)

    @Query("DELETE FROM mod_files WHERE projectId = :projectId")
    suspend fun deleteModFilesForProject(projectId: Int)

    // --- App Projects ---
    @Query("SELECT * FROM app_projects ORDER BY createdAt DESC")
    fun getAllAppProjects(): Flow<List<AppProject>>

    @Query("SELECT * FROM app_projects WHERE id = :id")
    fun getAppProjectById(id: Int): Flow<AppProject?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAppProject(project: AppProject): Long

    @Query("DELETE FROM app_projects WHERE id = :id")
    suspend fun deleteAppProjectById(id: Int)

    // --- App Files ---
    @Query("SELECT * FROM app_files WHERE projectId = :projectId")
    fun getAppFilesForProject(projectId: Int): Flow<List<AppFile>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAppFile(file: AppFile): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAppFiles(files: List<AppFile>)

    @Query("DELETE FROM app_files WHERE id = :id")
    suspend fun deleteAppFileById(id: Int)

    @Query("DELETE FROM app_files WHERE projectId = :projectId")
    suspend fun deleteAppFilesForProject(projectId: Int)

    // --- Global Settings ---
    @Query("SELECT * FROM global_settings WHERE id = 1")
    fun getSettingsFlow(): Flow<GlobalSettings?>

    @Query("SELECT * FROM global_settings WHERE id = 1")
    suspend fun getSettings(): GlobalSettings?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateSettings(settings: GlobalSettings)
}
