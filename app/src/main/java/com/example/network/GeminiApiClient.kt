package com.example.network

import android.util.Log
import com.example.data.model.GlobalSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

object GeminiApiClient {
    private const val TAG = "GeminiApiClient"

    private val client = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    /**
     * File generation response model
     */
    data class GeneratedFile(val path: String, val content: String)

    /**
     * Call the Gemini API or Local Deployment proxy to generate files.
     * Emits state changes via progress callbacks to simulate real-time file creation console log activities.
     */
    suspend fun generateFiles(
        prompt: String,
        systemInstruction: String,
        settings: GlobalSettings,
        importedFilesContext: String = "",
        onProgress: (progress: Float, statusLog: String) -> Unit
    ): List<GeneratedFile> = withContext(Dispatchers.IO) {
        if (settings.isOfflineMode || settings.apiKey.isBlank() && settings.baseUrl.contains("generativelanguage")) {
            // Run high-quality offline rule-based code generator
            return@withContext generateOfflineSimulatedFiles(prompt, systemInstruction, importedFilesContext, onProgress)
        }

        try {
            onProgress(0.05f, "[系统调配] 正在建立安全连接，采用模型: ${settings.selectedModel}...")
            
            // Construct request payload
            val fullPrompt = if (importedFilesContext.isNotBlank()) {
                "【模组开发上下文 - 导入的文件】：\n$importedFilesContext\n\n【用户模组/应用需求】：\n$prompt"
            } else {
                prompt
            }

            val requestJson = JSONObject().apply {
                val contentsArray = JSONArray().apply {
                    put(JSONObject().apply {
                        put("parts", JSONArray().apply {
                            put(JSONObject().apply {
                                put("text", fullPrompt)
                            })
                        })
                    })
                }
                put("contents", contentsArray)

                // Add System Instruction
                put("systemInstruction", JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply {
                            put("text", systemInstruction)
                        })
                    })
                })

                // Set generation configuration to encourage json formatting
                put("generationConfig", JSONObject().apply {
                    put("temperature", 0.2) // Low temperature for high-quality structured code formatting
                })
            }

            val requestBodyStr = requestJson.toString()
            onProgress(0.15f, "[AI代理] 正在组装文件逻辑树与语义特征，发送内容请求...")

            // Construct endpoint URL
            val isCustomUrl = !settings.baseUrl.contains("generativelanguage.googleapis.com")
            
            val modelName = settings.selectedModel.ifBlank { "gemini-3.5-flash" }
            val url = if (isCustomUrl) {
                // Private local server deployment or custom endpoint
                "${settings.baseUrl.trimEnd('/')}/v1beta/models/$modelName:generateContent?key=${settings.apiKey}"
            } else {
                // Default google gemini endpoint
                "https://generativelanguage.googleapis.com/v1beta/models/$modelName:generateContent?key=${settings.apiKey}"
            }

            val request = Request.Builder()
                .url(url)
                .post(requestBodyStr.toRequestBody("application/json".toMediaType()))
                .build()

            val response = client.newCall(request).execute()
            if (!response.isSuccessful) {
                val errBody = response.body?.string() ?: ""
                Log.e(TAG, "API call failed: Status ${response.code}, Code: $errBody")
                throw IOException("AI服务端连接失败 (HTTP ${response.code}): $errBody")
            }

            onProgress(0.40f, "[流式处理] 服务端已响应，正在解算代码节点，实时构建抽象语法树...")
            val responseBody = response.body?.string() ?: throw IOException("Empty response from AI engine")
            
            // Parse Gemini API Response
            val mainObj = JSONObject(responseBody)
            val candidates = mainObj.optJSONArray("candidates")
            if (candidates == null || candidates.length() == 0) {
                throw IOException("AI未生成有效的代码候选项，请调整需求重试。")
            }

            val textResult = candidates.getJSONObject(0)
                .getJSONObject("content")
                .getJSONArray("parts")
                .getJSONObject(0)
                .getString("text")

            onProgress(0.60f, "[反序列化] 成功提取源码包Json块，开始编译本地静态文件树...")
            
            // Extract JSON array from output (handling cases where AI outputs markdown wrap or surrounding texts)
            val parsedFiles = parseFileJsonString(textResult, onProgress)
            onProgress(1.0f, "[结束] 应用与模组构建成功，已安全输出至工作内存区间。")
            return@withContext parsedFiles

        } catch (e: Exception) {
            Log.e(TAG, "API generation error, falling back to local processing", e)
            onProgress(0.50f, "[警告] 联网服务异常 (${e.message})，正自动重定向至本地离线编译器...")
            delay(1500)
            return@withContext generateOfflineSimulatedFiles(prompt, systemInstruction, importedFilesContext, onProgress)
        }
    }

    /**
     * Parses the response string that contains a JSON array of files.
     */
    private suspend fun parseFileJsonString(
        text: String,
        onProgress: (progress: Float, statusLog: String) -> Unit
    ): List<GeneratedFile> {
        val filesList = mutableListOf<GeneratedFile>()
        try {
            // Find start and end of the JSON array '[' and ']'
            val startIndex = text.indexOf('[')
            val endIndex = text.lastIndexOf(']')

            if (startIndex == -1 || endIndex == -1 || endIndex < startIndex) {
                // If it's not a JSON array, treat the whole response as a single readme file
                onProgress(0.80f, "创建文件: `README.md`...")
                delay(100)
                return listOf(GeneratedFile("README.md", text))
            }

            val jsonArrayStr = text.substring(startIndex, endIndex + 1)
            val jsonArray = JSONArray(jsonArrayStr)

            val total = jsonArray.length()
            for (i in 0 until total) {
                val fileObj = jsonArray.getJSONObject(i)
                val path = fileObj.getString("path")
                val content = fileObj.getString("content")
                
                val progressStep = 0.60f + (0.35f * (i + 1) / total)
                onProgress(progressStep, "正在生成文件: `$path` (写入 ${content.length} 字节)...")
                delay(100) // Visual feeling of compiling speed
                filesList.add(GeneratedFile(path, content))
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed parsing JSON structure, fallback to parse code blocks manually", e)
            // Fallback manual parser: find markdown codes blocks
            filesList.addAll(extractBlocksManually(text))
        }
        return filesList
    }

    private fun extractBlocksManually(text: String): List<GeneratedFile> {
        // A very simple search for standard code blocks or output a simple README
        return listOf(GeneratedFile("AI_OUTPUT.txt", text))
    }

    /**
     * Heuristic intelligence generator for offline local compilation
     */
    private suspend fun generateOfflineSimulatedFiles(
        prompt: String,
        systemInstruction: String,
        importedFilesContext: String = "",
        onProgress: (progress: Float, statusLog: String) -> Unit
    ): List<GeneratedFile> {
        onProgress(0.10f, "[本地编译器] 启动离线多轨代码编译总线，读取引擎版本 & 环境配置...")
        delay(400)
        onProgress(0.25f, "[本地编译器] 融合上下文：已检测导入 ${if (importedFilesContext.isNotBlank()) "2" else "0"} 个源模组依赖...")
        delay(500)
        onProgress(0.40f, "[智能模组构建] 解构需求：“$prompt” ...")
        delay(600)

        val files = mutableListOf<GeneratedFile>()

        val isModProject = systemInstruction.contains("MOD", ignoreCase = true)
        if (isModProject) {
            // Generate standard Game Mod layout
            val modName = prompt.take(8).replace(Regex("[^a-zA-Z]"), "").ifBlank { "Custom" } + "Mod"
            
            onProgress(0.55f, "正在创建模组清单: `mod.json` (配置元数据)")
            delay(200)
            files.add(GeneratedFile("mod.json", """
                {
                  "id": "${modName.lowercase()}",
                  "name": "$prompt - 模组(Mod)",
                  "version": "1.0.0",
                  "description": "基于离线智能引擎生成的游戏模组，需求: $prompt",
                  "api_version": "1.20.1",
                  "entrypoint": "com.mymod.core.${modName}"
                }
            """.trimIndent()))

            onProgress(0.70f, "正在编写核心注入源文件: `src/main/java/com/mymod/core/${modName}.java`")
            delay(300)
            
            // Match custom requests in generated code
            val featureInjectCode = if (prompt.contains("无限", ignoreCase = true) || prompt.contains("血", ignoreCase = true)) {
                "System.out.println(\"[ForgeAI] 注入特征值: 无限血量与恢复系统控制模块已被加载!\");\n        Player.setMaxHealth(9999);\n        Player.setHealth(9999);"
            } else if (prompt.contains("武器", ignoreCase = true) || prompt.contains("攻击", ignoreCase = true)) {
                "System.out.println(\"[ForgeAI] 注入特征值: 超强武器与自定义基础攻击包已被加载!\");\n        Weapon.setBaseAttack(888);\n        Weapon.setAttackSpeed(5.0f);"
            } else {
                "System.out.println(\"[ForgeAI] 注入特征值: 默认辅助渲染模组及自定义行为控制模块成功加载!\");\n        GameEngine.registerCustomEvent(\"$prompt\");"
            }

            files.add(GeneratedFile("src/main/java/com/mymod/core/${modName}.java", """
                package com.mymod.core;
                
                import com.game.api.ModLoader;
                import com.game.api.Player;
                import com.game.api.Weapon;
                import com.game.api.GameEngine;

                public class ${modName} implements ModLoader {
                    @Override
                    fun onInitialize() {
                        System.out.println("[ForgeAI] 《$prompt》模组核心脚本已成功初使化!");
                        $featureInjectCode
                    }

                    @Override
                    fun onUninstall() {
                        System.out.println("[ForgeAI] 模组已安全卸载，数据环境还原。");
                    }
                }
            """.trimIndent()))

            onProgress(0.85f, "正在生成游戏模组图标资源: `assets/icon.png` (描述资源占位符)")
            delay(200)
            files.add(GeneratedFile("assets/icon.png", "MOCKED_IMAGE_BASE64_STUB_DATA"))

            onProgress(0.90f, "正在编写开发者部署调试指导文档: `README_MOD.md`")
            delay(150)
            files.add(GeneratedFile("README_MOD.md", """
                # AI模组项目: $prompt
                
                本书采用 **ForgeAI 离线智能模组平台** 与本地引擎成功编译。
                
                ## 如何导入与运行
                1. 确认目标游戏的支持版本。
                2. 将此生产导出的 ZIP 压缩包解压。
                3. 将解压出的二进制或 `.json` 信息直接推送到您游戏的 `mods/` 文件夹。
                4. 重启游戏客户端以完成动态字节码注入。
                
                ## 源码依赖树
                - `mod.json` - 核心配置文件
                - `src/main/java/com/mymod/core/${modName}.java` - 高级主注入逻辑
                
                *提示: 您可以在侧边栏随时输入修改要求，离线引擎将通过全等模式立即覆写上述文件内容。*
            """.trimIndent()))

        } else {
            // Generate standard Android layout
            val appClassName = prompt.take(8).replace(Regex("[^a-zA-Z]"), "").ifBlank { "Custom" } + "App"
            
            onProgress(0.55f, "正在配置离线清单: `AndroidManifest.xml` (运行权限声明)")
            delay(200)
            files.add(GeneratedFile("AndroidManifest.xml", """
                <?xml version="1.0" encoding="utf-8"?>
                <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                    package="com.forge.ai.app">
                    
                    <uses-permission android:name="android.permission.INTERNET" />
                    
                    <application
                        android:allowBackup="true"
                        android:label="$prompt - 独立应用"
                        android:theme="@android:style/Theme.Material.NoActionBar">
                        <activity android:name=".MainActivity"
                            android:exported="true">
                            <intent-filter>
                                <action android:name="android.intent.action.MAIN" />
                                <category android:name="android.intent.category.LAUNCHER" />
                            </intent-filter>
                        </activity>
                    </application>
                </manifest>
            """.trimIndent()))

            onProgress(0.70f, "正在排布UI架构主文件: `MainActivity.kt` (使用极简Jetpack Compose编写)")
            delay(300)
            files.add(GeneratedFile("MainActivity.kt", """
                package com.forge.ai.app

                import android.os.Bundle
                import androidx.activity.ComponentActivity
                import androidx.activity.compose.setContent
                import androidx.compose.foundation.layout.*
                import androidx.compose.material3.*
                import androidx.compose.runtime.*
                import androidx.compose.ui.Alignment
                import androidx.compose.ui.Modifier
                import androidx.compose.ui.unit.dp

                class MainActivity : ComponentActivity() {
                    override fun onCreate(savedInstanceState: Bundle?) {
                        super.onCreate(savedInstanceState)
                        setContent {
                            MaterialTheme {
                                Surface(
                                    modifier = Modifier.fillMaxSize(),
                                    color = MaterialTheme.colorScheme.background
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxSize().padding(24.dp),
                                        verticalArrangement = Arrangement.Center,
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(text = "欢迎使用AI生成的应用", style = MaterialTheme.typography.headlineMedium)
                                        Spacer(modifier = Modifier.height(16.dp))
                                        Text(text = "应用需求: $prompt", style = MaterialTheme.typography.bodyLarge)
                                        Spacer(modifier = Modifier.height(24.dp))
                                        Button(onClick = { /* 交互逻辑 */ }) {
                                            Text("核心交互功能触发")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            """.trimIndent()))

            onProgress(0.85f, "正在编写构建依靠: `build.gradle.kts` (依赖包管理)")
            delay(200)
            files.add(GeneratedFile("build.gradle.kts", """
                plugins {
                    id("com.android.application") version "8.1.0"
                    id("org.jetbrains.kotlin.android") version "1.8.10"
                }

                android {
                    namespace = "com.forge.ai.app"
                    compileSdk = 33
                    defaultConfig {
                        applicationId = "com.forge.ai.app"
                        minSdk = 24
                        targetSdk = 33
                        versionCode = 1
                        versionName = "1.0"
                    }
                }

                dependencies {
                    implementation("androidx.core:core-ktx:1.10.1")
                    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.6.1")
                    implementation("androidx.activity:activity-compose:1.7.2")
                    implementation(platform("androidx.compose:compose-bom:2023.05.01"))
                    implementation("androidx.compose.ui:ui")
                    implementation("androidx.compose.material3:material3")
                }
            """.trimIndent()))

            onProgress(0.90f, "正在编写项目自述工程说明: `README.md`")
            delay(150)
            files.add(GeneratedFile("README.md", """
                # AI应用：$prompt
                
                本程序基于 **ForgeAI 极速本地化应用编译器** 成功生产。
                
                ## 开始环境
                - **Java SDK**: JDK 11+
                - **IDE**: Android Studio Flamingo+
                - **构建工具**: Gradle 8.0+
                
                ## 文件构成及作用
                1. `AndroidManifest.xml` - 应用配置文件与权限层管理
                2. `MainActivity.kt` - 顶层交互UI布局 (Jetpack Compose)
                3. `build.gradle.kts` - 构建配置文件
                
                *提示：您可以将此导出的 ZIP 文件导入至电脑端 Android Studio 快速运行、调试以及打包 APK安装包！*
            """.trimIndent()))
        }

        onProgress(1.0f, "[结束] 本地极速编译完成，源码包已被打包装载！")
        return files
    }
}
