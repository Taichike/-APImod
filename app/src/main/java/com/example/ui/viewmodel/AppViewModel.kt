package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.db.AppDatabase
import com.example.data.model.*
import com.example.data.repository.AppRepository
import com.example.network.GeminiApiClient
import com.example.utils.ZipUtils
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.InputStreamReader

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val TAG = "AppViewModel"
    private val repository: AppRepository

    private var selectModProjectJob: kotlinx.coroutines.Job? = null
    private var selectAppProjectJob: kotlinx.coroutines.Job? = null

    // Settings
    val settingsFlow: StateFlow<GlobalSettings>

    // Mod States
    val modProjectsFlow: StateFlow<List<ModProject>>
    private val _currentModProject = MutableStateFlow<ModProject?>(null)
    val currentModProject: StateFlow<ModProject?> = _currentModProject.asStateFlow()

    private val _currentModFiles = MutableStateFlow<List<ModFile>>(emptyList())
    val currentModFiles: StateFlow<List<ModFile>> = _currentModFiles.asStateFlow()

    // App States
    val appProjectsFlow: StateFlow<List<AppProject>>
    private val _currentAppProject = MutableStateFlow<AppProject?>(null)
    val currentAppProject: StateFlow<AppProject?> = _currentAppProject.asStateFlow()

    private val _currentAppFiles = MutableStateFlow<List<AppFile>>(emptyList())
    val currentAppFiles: StateFlow<List<AppFile>> = _currentAppFiles.asStateFlow()

    // --- AI Build Progress Stream & Console State ---
    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val _buildProgress = MutableStateFlow(0f)
    val buildProgress: StateFlow<Float> = _buildProgress.asStateFlow()

    private val _consoleLogs = MutableStateFlow(listOf<String>())
    val consoleLogs: StateFlow<List<String>> = _consoleLogs.asStateFlow()

    init {
        val database = AppDatabase.getDatabase(application)
        repository = AppRepository(database.dao())

        // Load Settings
        settingsFlow = repository.settingsFlow
            .map { it ?: GlobalSettings() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GlobalSettings())

        // Load Mod Projects
        modProjectsFlow = repository.allModProjects
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

        // Load App Projects
        appProjectsFlow = repository.allAppProjects
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    }

    // --- Dynamic Console Logging Helpers ---
    private fun clearConsole() {
        _consoleLogs.value = emptyList()
        _buildProgress.value = 0f
    }

    private fun addConsoleLog(log: String) {
        val current = _consoleLogs.value.toMutableList()
        current.add(log)
        _consoleLogs.value = current
    }

    // --- Settings Management ---
    fun updateSettings(settings: GlobalSettings) {
        viewModelScope.launch {
            repository.updateSettings(settings)
        }
    }

    // ==================== MOD PROJECTS ====================
    fun createModProject(title: String, gameType: String, description: String) {
        viewModelScope.launch {
            val project = ModProject(title = title, gameType = gameType, description = description)
            val id = repository.insertModProject(project)
            selectModProject(id.toInt())
        }
    }

    fun selectModProject(id: Int) {
        selectModProjectJob?.cancel()
        selectModProjectJob = viewModelScope.launch {
            launch {
                repository.getModProject(id).collect {
                    _currentModProject.value = it
                }
            }
            launch {
                repository.getModFiles(id).collect {
                    _currentModFiles.value = it
                }
            }
        }
    }

    fun deleteModProject(id: Int) {
        viewModelScope.launch {
            repository.deleteModProject(id)
            if (_currentModProject.value?.id == id) {
                _currentModProject.value = null
                _currentModFiles.value = emptyList()
            }
        }
    }

    // Import Mod File
    fun importModFile(projectId: Int, path: String, content: String, type: String) {
        viewModelScope.launch {
            val file = ModFile(
                projectId = projectId,
                filePath = path,
                fileContent = content,
                fileType = type,
                isGenerated = false
            )
            repository.insertModFile(file)
        }
    }

    // Read local URI chosen by user and import it in current Project context
    fun importModFileFromUri(uri: Uri, projectId: Int, suggestedPath: String) {
        val contentResolver = getApplication<Application>().contentResolver
        viewModelScope.launch {
            try {
                contentResolver.openInputStream(uri)?.use { stream ->
                    val reader = BufferedReader(InputStreamReader(stream))
                    val stringBuilder = StringBuilder()
                    var line: String?
                    while (reader.readLine().also { line = it } != null) {
                        stringBuilder.append(line).append("\n")
                    }
                    val content = stringBuilder.toString()
                    val fileName = suggestedPath.ifBlank {
                        uri.lastPathSegment?.substringAfterLast('/') ?: "imported_file.txt"
                    }
                    importModFile(projectId, fileName, content, "SOURCE_CODE")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error importing file", e)
            }
        }
    }

    // Direct manual edits of files in the workspace (いつでも修正と調整)
    fun updateModFileContent(fileId: Int, newContent: String) {
        viewModelScope.launch {
            val list = _currentModFiles.value
            val target = list.find { it.id == fileId }
            if (target != null) {
                val updated = target.copy(fileContent = newContent)
                repository.insertModFile(updated)
            }
        }
    }

    fun deleteModFile(fileId: Int) {
        viewModelScope.launch {
            repository.deleteModFile(fileId)
        }
    }

    // Generate Game Mod using AI
    fun generateGameMod(projectId: Int, requirements: String) {
        viewModelScope.launch {
            if (_isGenerating.value) return@launch
            _isGenerating.value = true
            clearConsole()

            try {
                addConsoleLog("[核心总线] 正在启动游戏模组智能锻造编译器...")
                
                // Fetch project & context files
                val project = _currentModProject.value ?: return@launch
                val importedFiles = _currentModFiles.value.filter { !it.isGenerated }
                
                val contextBuilder = StringBuilder()
                importedFiles.forEach { file ->
                    contextBuilder.append("--- 文件名: ${file.filePath} (类型: ${file.fileType}) ---\n")
                    contextBuilder.append(file.fileContent)
                    contextBuilder.append("\n\n")
                }

                val systemInstruction = """
                    You are ForgeAI, an expert Game Mod development framework.
                    Your goal is to generate high quality mod files based on user requirements and imported game source code context.
                    You MUST return the output files as a SINGLE strict, valid JSON array of objects with "path" and "content" fields.
                    Format: 
                    [
                      {
                        "path": "path/to/modfile1.java",
                        "content": "class Modfile1 { ... }"
                      },
                      {
                        "path": "mod.json",
                        "content": "{\n  \"id\": \"mymod\"\n}"
                      }
                    ]
                    Do NOT wrap JSON in any markdown code block indicators like ```json...```. Send raw text JSON.
                    Ensure that all paths are sensible and relative, representing a clean code package structure.
                    Focus on writing fully functional methods and complete scripts instead of comments or placeholder markers.
                """.trimIndent()

                // Call client
                val generated = GeminiApiClient.generateFiles(
                    prompt = requirements,
                    systemInstruction = systemInstruction,
                    settings = settingsFlow.value,
                    importedFilesContext = contextBuilder.toString()
                ) { progress, log ->
                    _buildProgress.value = progress
                    addConsoleLog(log)
                }

                addConsoleLog("[系统层] 正在存储解算文件至本地数据库缓存...")
                // Delete previous generated files for clean generation
                _currentModFiles.value.filter { it.isGenerated }.forEach {
                    repository.deleteModFile(it.id)
                }

                // Insert newly generated files
                val entities = generated.map {
                    ModFile(
                        projectId = projectId,
                        filePath = it.path,
                        fileContent = it.content,
                        fileType = "GENERATED_MOD",
                        isGenerated = true
                    )
                }
                repository.insertModFiles(entities)
                addConsoleLog("[完成] 所有模组文件创建完毕，可在文件树面板进行即时修改调试。")

            } catch (e: Exception) {
                addConsoleLog("[故障] 锻造生成阶段中途崩溃: ${e.message}")
            } finally {
                _isGenerating.value = false
            }
        }
    }

    // Packed ZIP generation for Mod
    fun getModZipBytes(): ByteArray {
        val files = _currentModFiles.value
        val map = files.associate { it.filePath to it.fileContent }
        return ZipUtils.packToZip(map)
    }


    // ==================== APP PROJECTS ====================
    fun createAppProject(title: String, requirements: String) {
        viewModelScope.launch {
            val project = AppProject(title = title, requirements = requirements)
            val id = repository.insertAppProject(project)
            selectAppProject(id.toInt())
        }
    }

    fun selectAppProject(id: Int) {
        selectAppProjectJob?.cancel()
        selectAppProjectJob = viewModelScope.launch {
            launch {
                repository.getAppProject(id).collect {
                    _currentAppProject.value = it
                }
            }
            launch {
                repository.getAppFiles(id).collect {
                    _currentAppFiles.value = it
                }
            }
        }
    }

    fun deleteAppProject(id: Int) {
        viewModelScope.launch {
            repository.deleteAppProject(id)
            if (_currentAppProject.value?.id == id) {
                _currentAppProject.value = null
                _currentAppFiles.value = emptyList()
            }
        }
    }

    // Add/Update app file context (いつでも修正と调整)
    fun addOrUpdateAppFile(projectId: Int, path: String, content: String) {
        viewModelScope.launch {
            val existing = _currentAppFiles.value.find { it.filePath == path }
            val file = if (existing != null) {
                existing.copy(fileContent = content)
            } else {
                AppFile(projectId = projectId, filePath = path, fileContent = content, isGenerated = true)
            }
            repository.insertAppFile(file)
        }
    }

    fun deleteAppFile(fileId: Int) {
        viewModelScope.launch {
            repository.deleteAppFile(fileId)
        }
    }

    // Generate App Files
    fun generateAndroidApp(projectId: Int, requirements: String) {
        viewModelScope.launch {
            if (_isGenerating.value) return@launch
            _isGenerating.value = true
            clearConsole()

            try {
                addConsoleLog("[核心总线] 正在启动 Android 移动应用极速虚拟构建总线...")
                
                val project = _currentAppProject.value ?: return@launch

                val systemInstruction = """
                    You are ForgeAI, an expert Android application designer.
                    You will receive application requirements and produce a fully structural Android project.
                    You MUST return the output files as a SINGLE strict, valid JSON array showing file paths and code text payloads.
                    Required format:
                    [
                      {
                        "path": "AndroidManifest.xml",
                        "content": "xml layout elements"
                      },
                      {
                        "path": "MainActivity.kt",
                        "content": "import statements and Compose classes"
                      },
                      {
                        "path": "build.gradle.kts",
                        "content": "android configurations"
                      },
                      {
                        "path": "README.md",
                        "content": "usage description"
                      }
                    ]
                    Do NOT enclose your output in ```json ... ``` markdown wraps. Let it be clean raw text JSON.
                    Ensure all layout components use Material Design 3 and responsive standards. Provide highly comprehensive file layouts with complete logic.
                """.trimIndent()

                val generated = GeminiApiClient.generateFiles(
                    prompt = requirements,
                    systemInstruction = systemInstruction,
                    settings = settingsFlow.value
                ) { progress, log ->
                    _buildProgress.value = progress
                    addConsoleLog(log)
                }

                addConsoleLog("[系统层] 覆写代码至沙盒存储中...")
                // Clear and insert app files
                _currentAppFiles.value.forEach {
                    repository.deleteAppFile(it.id)
                }

                val entities = generated.map {
                    AppFile(
                        projectId = projectId,
                        filePath = it.path,
                        fileContent = it.content,
                        isGenerated = true
                    )
                }
                repository.insertAppFiles(entities)
                addConsoleLog("[完成] Android 逻辑组件与布局骨架构建成功，导出 ZIP 并在本地随时启动调优。")

            } catch (e: Exception) {
                addConsoleLog("[故障] 应用构建器被迫中断: ${e.message}")
            } finally {
                _isGenerating.value = false
            }
        }
    }

    // Packed ZIP generation for App
    fun getAppZipBytes(): ByteArray {
        val files = _currentAppFiles.value
        val map = files.associate { it.filePath to it.fileContent }
        return ZipUtils.packToZip(map)
    }
}
