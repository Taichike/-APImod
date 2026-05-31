package com.example

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.*
import com.example.ui.components.BuildConsoleView
import com.example.ui.components.CodeEditorView
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.AppViewModel
import java.io.OutputStream

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                MainAppScreen()
            }
        }
    }
}

// Visual Palette constants - High Density Theme (Ivory & Forest Green)
val DarkBackground = Color(0xFFFDFCF5)        // Overall backdrop color
val GraySurface = Color(0xFFF4F4E9)           // Main card container backgrounds
val NeonTeal = Color(0xFF386A20)              // Primary buttons / accents: Moss green
val AccentTeal = Color(0xFF386A20)            // Highlight text & indicator state: Moss green
val BorderColor = Color(0xFFE2E3D8)           // High density borders: warm gray/olive
val LightText = Color(0xFF1B1C17)             // Core text color: dark slate/olive rather than white

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppScreen() {
    val viewModel: AppViewModel = viewModel()
    val context = LocalContext.current
    
    // States and collections
    var selectedTab by remember { mutableStateOf(0) }
    
    val settings by viewModel.settingsFlow.collectAsState()
    val isGenerating by viewModel.isGenerating.collectAsState()
    val compileProgress by viewModel.buildProgress.collectAsState()
    val consoleLogs by viewModel.consoleLogs.collectAsState()
    
    val modProjects by viewModel.modProjectsFlow.collectAsState()
    val activeModProject by viewModel.currentModProject.collectAsState()
    val activeModFiles by viewModel.currentModFiles.collectAsState()
    
    val appProjects by viewModel.appProjectsFlow.collectAsState()
    val activeAppProject by viewModel.currentAppProject.collectAsState()
    val activeAppFiles by viewModel.currentAppFiles.collectAsState()

    // Workspace Editor Overlay States
    var editingModFile by remember { mutableStateOf<ModFile?>(null) }
    var editingAppFile by remember { mutableStateOf<AppFile?>(null) }
    
    // Dialog triggers
    var showCreateModDialog by remember { mutableStateOf(false) }
    var showCreateAppDialog by remember { mutableStateOf(false) }
    var showManualAddFileDialog by remember { mutableStateOf(false) }
    var showBuildTerminalOverlay by remember { mutableStateOf(false) }

    // --- Activity SAF Launchers ---
    // Save Mod Package ZIP
    val saveModZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val outputStream: OutputStream? = context.contentResolver.openOutputStream(uri)
                if (outputStream != null) {
                    val bytes = viewModel.getModZipBytes()
                    outputStream.write(bytes)
                    outputStream.close()
                    Toast.makeText(context, "模组源码包成功保存至所选路径", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(context, "导出模组失败: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    // Save App Package ZIP
    val saveAppZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val outputStream: OutputStream? = context.contentResolver.openOutputStream(uri)
                if (outputStream != null) {
                    val bytes = viewModel.getAppZipBytes()
                    outputStream.write(bytes)
                    outputStream.close()
                    Toast.makeText(context, "应用源码包已导出成功", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(context, "导出应用失败: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    // Import Local Mod Source File
    val importModFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null && activeModProject != null) {
            viewModel.importModFileFromUri(uri, activeModProject!!.id, "")
            Toast.makeText(context, "已成功将其导入为项目文本源依赖", Toast.LENGTH_SHORT).show()
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground),
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(
                                    if (settings.isOfflineMode) Color(0xFFF59E0B) else Color(0xFF10B981),
                                    RoundedCornerShape(4.dp)
                                )
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "ForgeAI 极速开发平台", 
                            style = TextStyle(fontWeight = FontWeight.Bold, fontSize = 18.sp, color = LightText)
                        )
                    }
                },
                actions = {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFFDCE7C8))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (settings.isOfflineMode) Icons.Default.Warning else Icons.Default.Check,
                            contentDescription = "Status",
                            tint = if (settings.isOfflineMode) Color(0xFFF59E0B) else Color(0xFF151E0B),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (settings.isOfflineMode) "离线沙盒模式" else "Gemini AI 连接",
                            style = TextStyle(fontSize = 10.sp, color = Color(0xFF151E0B))
                        )
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = GraySurface,
                    titleContentColor = LightText
                )
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = GraySurface,
                tonalElevation = 8.dp,
                windowInsets = WindowInsets.navigationBars
            ) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Build, "Game Mod Workspace") },
                    label = { Text("游戏模组") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = AccentTeal,
                        selectedTextColor = AccentTeal,
                        unselectedIconColor = Color(0xFF44483D),
                        unselectedTextColor = Color(0xFF44483D),
                        indicatorColor = Color(0xFFDCE7C8)
                    )
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Edit, "Android App Workspace") },
                    label = { Text("独立应用") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = AccentTeal,
                        selectedTextColor = AccentTeal,
                        unselectedIconColor = Color(0xFF44483D),
                        unselectedTextColor = Color(0xFF44483D),
                        indicatorColor = Color(0xFFDCE7C8)
                    )
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.Settings, "API Configuration Dashboard") },
                    label = { Text("AI配置") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = AccentTeal,
                        selectedTextColor = AccentTeal,
                        unselectedIconColor = Color(0xFF44483D),
                        unselectedTextColor = Color(0xFF44483D),
                        indicatorColor = Color(0xFFDCE7C8)
                    )
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(DarkBackground)
                .padding(innerPadding)
        ) {
            // Main views layout router
            when (selectedTab) {
                0 -> ModWorkspaceTab(
                    viewModel = viewModel,
                    projects = modProjects,
                    activeProject = activeModProject,
                    activeFiles = activeModFiles,
                    onCreateProject = { showCreateModDialog = true },
                    onImportLocalFile = { importModFileLauncher.launch("text/*") },
                    onManualAddFile = { showManualAddFileDialog = true },
                    onStartCompile = { req ->
                        activeModProject?.let { viewModel.generateGameMod(it.id, req) }
                        showBuildTerminalOverlay = true
                    },
                    onExportZip = {
                        val nameStr = "${activeModProject?.title ?: "mod"}_forge.zip"
                        saveModZipLauncher.launch(nameStr)
                    },
                    onSelectFileToEdit = { file ->
                        editingModFile = file
                    },
                    onDeleteFile = { fileId ->
                        viewModel.deleteModFile(fileId)
                    }
                )
                
                1 -> AppWorkspaceTab(
                    viewModel = viewModel,
                    projects = appProjects,
                    activeProject = activeAppProject,
                    activeFiles = activeAppFiles,
                    onCreateProject = { showCreateAppDialog = true },
                    onStartCompile = { req ->
                        activeAppProject?.let { viewModel.generateAndroidApp(it.id, req) }
                        showBuildTerminalOverlay = true
                    },
                    onExportZip = {
                        val nameStr = "${activeAppProject?.title ?: "app"}_code.zip"
                        saveAppZipLauncher.launch(nameStr)
                    },
                    onSelectFileToEdit = { file ->
                        editingAppFile = file
                    },
                    onDeleteFile = { fileId ->
                        viewModel.deleteAppFile(fileId)
                    },
                    onManualAddFile = { path, content ->
                        activeAppProject?.let { viewModel.addOrUpdateAppFile(it.id, path, content) }
                    }
                )
                
                2 -> AIConfigTab(
                    settings = settings,
                    onSaveSettings = { updated ->
                        viewModel.updateSettings(updated)
                        Toast.makeText(context, "AI引擎配置保存成功", Toast.LENGTH_SHORT).show()
                    }
                )
            }

            // Real-time console logs compile modal Overlay
            if (showBuildTerminalOverlay) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.7f))
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BuildConsoleView(
                        isGenerating = isGenerating,
                        progress = compileProgress,
                        logs = consoleLogs,
                        onDismiss = { showBuildTerminalOverlay = false }
                    )
                }
            }

            // Floating monospaced file editor for Mod File Adjustment (いつでも修正と调整)
            if (editingModFile != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.8f))
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CodeEditorView(
                        fileName = editingModFile!!.filePath,
                        initialContent = editingModFile!!.fileContent,
                        onSave = { content ->
                            viewModel.updateModFileContent(editingModFile!!.id, content)
                            editingModFile = null
                            Toast.makeText(context, "文件已成功保存修整并写入沙盒", Toast.LENGTH_SHORT).show()
                        },
                        onClose = { editingModFile = null }
                    )
                }
            }

            // Monospaced code editor for App File Modification
            if (editingAppFile != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.8f))
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CodeEditorView(
                        fileName = editingAppFile!!.filePath,
                        initialContent = editingAppFile!!.fileContent,
                        onSave = { content ->
                            editingAppFile?.let { viewModel.addOrUpdateAppFile(it.projectId, it.filePath, content) }
                            editingAppFile = null
                            Toast.makeText(context, "代码修订已动态载入应用节点", Toast.LENGTH_SHORT).show()
                        },
                        onClose = { editingAppFile = null }
                    )
                }
            }

            // Dialog Popups
            if (showCreateModDialog) {
                CreateModProjectDialog(
                    onDismiss = { showCreateModDialog = false },
                    onConfirm = { title, gameType, desc ->
                        viewModel.createModProject(title, gameType, desc)
                        showCreateModDialog = false
                    }
                )
            }

            if (showCreateAppDialog) {
                CreateAppProjectDialog(
                    onDismiss = { showCreateAppDialog = false },
                    onConfirm = { title, requirements ->
                        viewModel.createAppProject(title, requirements)
                        showCreateAppDialog = false
                    }
                )
            }

            if (showManualAddFileDialog && activeModProject != null) {
                CreateModFileDialog(
                    onDismiss = { showManualAddFileDialog = false },
                    onConfirm = { path, content, type ->
                        viewModel.importModFile(activeModProject!!.id, path, content, type)
                        showManualAddFileDialog = false
                    }
                )
            }
        }
    }
}

// ==================== COGNITIVE TAB 1: MOD WORKSPACE ====================
@Composable
fun ModWorkspaceTab(
    viewModel: AppViewModel,
    projects: List<ModProject>,
    activeProject: ModProject?,
    activeFiles: List<ModFile>,
    onCreateProject: () -> Unit,
    onImportLocalFile: () -> Unit,
    onManualAddFile: () -> Unit,
    onStartCompile: (String) -> Unit,
    onExportZip: () -> Unit,
    onSelectFileToEdit: (ModFile) -> Unit,
    onDeleteFile: (Int) -> Unit
) {
    var promptInput by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // Line-1 Selector Slider
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "游戏模组开发总线",
                style = TextStyle(fontWeight = FontWeight.Bold, fontSize = 16.sp, color = LightText)
            )
            Button(
                onClick = onCreateProject,
                colors = ButtonDefaults.buttonColors(containerColor = NeonTeal, contentColor = Color.White),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.height(34.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add", modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("新建工程", style = TextStyle(fontSize = 11.sp))
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Horizontal Projects List Slider
        if (projects.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .border(1.dp, BorderColor, RoundedCornerShape(8.dp))
                    .background(GraySurface),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "暂无模组工程，请点击右上角新建", 
                    style = TextStyle(color = Color(0xFF64748B), fontSize = 12.sp)
                )
            }
        } else {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(projects) { proj ->
                    val isActive = activeProject?.id == proj.id
                    Card(
                        modifier = Modifier
                            .width(130.dp)
                            .clickable { viewModel.selectModProject(proj.id) },
                        border = BorderStroke(
                            1.dp,
                            if (isActive) AccentTeal else BorderColor
                        ),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isActive) NeonTeal else GraySurface
                        )
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.List, 
                                    contentDescription = "Project", 
                                    tint = if (isActive) Color.White else Color(0xFF44483D),
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = proj.gameType,
                                    color = if (isActive) Color.White else Color(0xFF44483D),
                                    style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = proj.title,
                                color = if (isActive) Color.White else LightText,
                                style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // If project selected, show interactive visual workspace tree & trigger panels
        if (activeProject != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "工作沙盒 🧭 ${activeProject.title}",
                    style = TextStyle(fontWeight = FontWeight.Bold, color = AccentTeal, fontSize = 13.sp)
                )
                Row {
                    TextButton(onClick = onImportLocalFile) {
                        Icon(Icons.Default.Add, contentDescription = "Import", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("导入依赖源文件", style = TextStyle(fontSize = 11.sp, color = AccentTeal))
                    }
                    TextButton(onClick = onManualAddFile) {
                        Icon(Icons.Default.Edit, contentDescription = "Manual Code", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("手动桩", style = TextStyle(fontSize = 11.sp, color = AccentTeal))
                    }
                }
            }

            // File Tree List Panel
            Card(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                border = BorderStroke(1.dp, BorderColor),
                colors = CardDefaults.cardColors(containerColor = GraySurface)
            ) {
                if (activeFiles.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                            Icon(Icons.Default.Info, "Placeholder", tint = Color(0xFF475569), modifier = Modifier.size(40.dp))
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                "工作区无任何文件，点击上方导入游戏源代码 / 模组文件\n作为编译前提基础。",
                                textAlign = TextAlign.Center,
                                style = TextStyle(color = Color(0xFF64748B), fontSize = 11.sp, lineHeight = 16.sp)
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp)
                    ) {
                        items(activeFiles) { file ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { onSelectFileToEdit(file) }
                                    .padding(vertical = 8.dp, horizontal = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = if (file.isGenerated) Icons.Default.Check else Icons.Default.List,
                                        contentDescription = "File Type",
                                        tint = if (file.isGenerated) Color(0xFF10B981) else Color(0xFF38BDF8),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = file.filePath,
                                            style = TextStyle(color = LightText, fontSize = 12.sp, fontFamily = FontFamily.Monospace),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (file.isGenerated) "AI 生成产物" else "外部引入上下文",
                                            style = TextStyle(color = Color(0xFF44483D), fontSize = 9.sp)
                                        )
                                    }
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { onSelectFileToEdit(file) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Default.Edit, "Edit code", tint = LightText, modifier = Modifier.size(14.dp))
                                    }
                                    Spacer(modifier = Modifier.width(4.dp))
                                    IconButton(
                                        onClick = { onDeleteFile(file.id) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, "Delete file", tint = Color(0xFFB91C1C), modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                            HorizontalDivider(color = BorderColor)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // AI Spec Prompt Box
            Text(
                "1. 输入要增加的游戏模组机制要求 (AI将分析导入文件并注入)：",
                style = TextStyle(color = Color(0xFF44483D), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            )
            Spacer(modifier = Modifier.height(4.dp))
            OutlinedTextField(
                value = promptInput,
                onValueChange = { promptInput = it },
                placeholder = { Text("例：增加在玩家濒死时自动触发的防御罩并掉落一瓶虚弱药水。", fontSize = 12.sp, color = Color(0xFF919283)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp),
                textStyle = TextStyle(fontSize = 12.sp, color = LightText),
                shape = RoundedCornerShape(8.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = GraySurface,
                    unfocusedContainerColor = GraySurface,
                    focusedBorderColor = AccentTeal,
                    unfocusedBorderColor = BorderColor
                )
            )

            // Chips quick ideas helpers
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val helpers = listOf("添加无限HP与防护机理", "增加附魔攻击武器配置", "注册玩家物品放置HOOK")
                items(helpers) { target ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xFFDCE7C8))
                            .clickable { promptInput = target }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(target, style = TextStyle(color = Color(0xFF151E0B), fontSize = 9.sp))
                    }
                }
            }

            // Big gorgeous primary dual compile triggers
            Spacer(modifier = Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { onStartCompile(promptInput) },
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NeonTeal, contentColor = Color.White)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = "Compile", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("智能模组锻造生成", style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold))
                }

                if (activeFiles.any { it.isGenerated }) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = onExportZip,
                        modifier = Modifier
                            .height(40.dp),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDCE7C8), contentColor = NeonTeal)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = "Export ZIP", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("导出ZIP包", style = TextStyle(fontSize = 12.sp))
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.List, "Project File Tree Logo", tint = Color(0xFF1E293B), modifier = Modifier.size(80.dp))
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("请在上方新建工程或选择一个活跃工程板块", style = TextStyle(color = Color(0xFF475569), fontSize = 13.sp))
                }
            }
        }
    }
}


// ==================== COGNITIVE TAB 2: APP WORKSPACE ====================
@Composable
fun AppWorkspaceTab(
    viewModel: AppViewModel,
    projects: List<AppProject>,
    activeProject: AppProject?,
    activeFiles: List<AppFile>,
    onCreateProject: () -> Unit,
    onStartCompile: (String) -> Unit,
    onExportZip: () -> Unit,
    onSelectFileToEdit: (AppFile) -> Unit,
    onDeleteFile: (Int) -> Unit,
    onManualAddFile: (String, String) -> Unit
) {
    var specInput by remember { mutableStateOf("") }
    var showManualAddPrompt by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // Line-1 Selector Slider
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Android 应用极速构建轴",
                style = TextStyle(fontWeight = FontWeight.Bold, fontSize = 16.sp, color = LightText)
            )
            Button(
                onClick = onCreateProject,
                colors = ButtonDefaults.buttonColors(containerColor = NeonTeal, contentColor = Color.White),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.height(34.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add project", modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("新建应用", style = TextStyle(fontSize = 11.sp))
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Projects Horizontal List Slider
        if (projects.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .border(1.dp, BorderColor, RoundedCornerShape(8.dp))
                    .background(GraySurface),
                contentAlignment = Alignment.Center
            ) {
                Text("暂无应用工程，请点击右上角开始新应用规划", style = TextStyle(color = Color(0xFF64748B), fontSize = 12.sp))
            }
        } else {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(projects) { proj ->
                    val isActive = activeProject?.id == proj.id
                    Card(
                        modifier = Modifier
                            .width(135.dp)
                            .clickable { viewModel.selectAppProject(proj.id) },
                        border = BorderStroke(1.dp, if (isActive) AccentTeal else BorderColor),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isActive) NeonTeal else GraySurface
                        )
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.Build, 
                                    contentDescription = "Project", 
                                    tint = if (isActive) Color.White else Color(0xFF44483D),
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Android App",
                                    color = if (isActive) Color.White else Color(0xFF44483D),
                                    style = TextStyle(fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = proj.title,
                                color = if (isActive) Color.White else LightText,
                                style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Active project layout
        if (activeProject != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "工作沙盒 🧭 ${activeProject.title}",
                    style = TextStyle(fontWeight = FontWeight.Bold, color = AccentTeal, fontSize = 13.sp)
                )

                TextButton(onClick = { showManualAddPrompt = true }) {
                    Icon(Icons.Default.Edit, contentDescription = "Manual app file", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("新增代码文件", style = TextStyle(fontSize = 11.sp, color = AccentTeal))
                }
            }

            // File lists panel
            Card(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                border = BorderStroke(1.dp, BorderColor),
                colors = CardDefaults.cardColors(containerColor = GraySurface)
            ) {
                if (activeFiles.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                            Icon(Icons.Default.Warning, "Code Empty Panel", tint = Color(0xFF475569), modifier = Modifier.size(40.dp))
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                "该应用暂未生成任何文件分支。\n在底部输入您的交互、布局功能需求，调用AI一键生成！",
                                textAlign = TextAlign.Center,
                                style = TextStyle(color = Color(0xFF64748B), fontSize = 11.sp, lineHeight = 16.sp)
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp)
                    ) {
                        items(activeFiles) { file ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { onSelectFileToEdit(file) }
                                    .padding(vertical = 8.dp, horizontal = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        Icons.Default.Edit,
                                        contentDescription = "Code",
                                        tint = if (file.filePath.endsWith(".xml")) Color(0xFFF59E0B) else Color(0xFF10B981),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = file.filePath,
                                            style = TextStyle(color = LightText, fontSize = 12.sp, fontFamily = FontFamily.Monospace),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${file.fileContent.length} 字节",
                                            style = TextStyle(color = Color(0xFF44483D), fontSize = 9.sp)
                                        )
                                    }
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { onSelectFileToEdit(file) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Default.Edit, "Edit", tint = LightText, modifier = Modifier.size(14.dp))
                                    }
                                    Spacer(modifier = Modifier.width(4.dp))
                                    IconButton(
                                        onClick = { onDeleteFile(file.id) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, "Delete", tint = Color(0xFFB91C1C), modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                            HorizontalDivider(color = BorderColor)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // AI Input TextField
            Text(
                "2. 输入您的应用具体业务、逻辑或界面排版机制：",
                style = TextStyle(color = Color(0xFF44483D), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            )
            Spacer(modifier = Modifier.height(4.dp))
            OutlinedTextField(
                value = specInput,
                onValueChange = { specInput = it },
                placeholder = { Text("例：一个科技感暗黑风的代办备忘录，包含本地序列化，多态动画切换，支持按照优先级标签检索。", fontSize = 12.sp, color = Color(0xFF919283)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp),
                textStyle = TextStyle(fontSize = 12.sp, color = LightText),
                shape = RoundedCornerShape(8.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = GraySurface,
                    unfocusedContainerColor = GraySurface,
                    focusedBorderColor = AccentTeal,
                    unfocusedBorderColor = BorderColor
                )
            )

            // Chips quick ideas helpers
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val helpers = listOf("写一个动态密码计算器", "开发音乐播放器的控制器界面", "支持多传感器陀螺仪的应用")
                items(helpers) { target ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xFFDCE7C8))
                            .clickable { specInput = target }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(target, style = TextStyle(color = Color(0xFF151E0B), fontSize = 9.sp))
                    }
                }
            }

            // Trigger Buttons
            Spacer(modifier = Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { onStartCompile(specInput) },
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NeonTeal, contentColor = Color.White)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = "Compile App", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("AI 一键生成移动应用", style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold))
                }

                if (activeFiles.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = onExportZip,
                        modifier = Modifier
                            .height(40.dp),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDCE7C8), contentColor = NeonTeal)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = "Export App ZIP", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("导出工程 ZIP", style = TextStyle(fontSize = 12.sp))
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.Build, "App Center Logo", tint = Color(0xFF1E293B), modifier = Modifier.size(80.dp))
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("请在上方新建应用工程或选择一个激活板块", style = TextStyle(color = Color(0xFF475569), fontSize = 13.sp))
                }
            }
        }
    }

    // Manual App Add custom files Trigger
    if (showManualAddPrompt) {
        var filePathText by remember { mutableStateOf("src/main/java/com/forge/Custom.kt") }
        var fileContentText by remember { mutableStateOf("// write customized code here") }
        
        AlertDialog(
            onDismissRequest = { showManualAddPrompt = false },
            title = { Text("新增虚拟代码桩", style = TextStyle(fontWeight = FontWeight.Bold)) },
            text = {
                Column {
                    OutlinedTextField(
                        value = filePathText,
                        onValueChange = { filePathText = it },
                        label = { Text("文件相对路径") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = fileContentText,
                        onValueChange = { fileContentText = it },
                        label = { Text("代码初始文本内容") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onManualAddFile(filePathText, fileContentText)
                    showManualAddPrompt = false
                }) {
                    Text("添加")
                }
            },
            dismissButton = {
                TextButton(onClick = { showManualAddPrompt = false }) {
                    Text("取消")
                }
            }
        )
    }
}


// ==================== COGNITIVE TAB 3: CONFIGURATION PANEL ====================
@Composable
fun AIConfigTab(
    settings: GlobalSettings,
    onSaveSettings: (GlobalSettings) -> Unit
) {
    var apiKeyText by remember { mutableStateOf(settings.apiKey) }
    var baseUrlText by remember { mutableStateOf(settings.baseUrl) }
    var selectedModelText by remember { mutableStateOf(settings.selectedModel) }
    var isOfflineModeChecked by remember { mutableStateOf(settings.isOfflineMode) }
    var passwordVisible by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            "AI 神经网络交互控制塔",
            style = TextStyle(fontWeight = FontWeight.Bold, fontSize = 16.sp, color = LightText)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            "在此自由替换您的 AI 驱动提供商。支持本地化私有部署(如 LLM Studio / Ollama / 智能逆代理等)及标准离线机制。",
            style = TextStyle(fontSize = 11.sp, color = Color(0xFF64748B), lineHeight = 16.sp)
        )

        Spacer(modifier = Modifier.height(12.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            border = BorderStroke(1.dp, BorderColor),
            colors = CardDefaults.cardColors(containerColor = GraySurface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                // Feature Line 1: Offline Bypass Toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "虚拟高仿离线引擎 Heuristic-Compiler",
                            style = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = LightText)
                        )
                        Text(
                            "开启后将隔绝外部互联网，调用手机本地规则分析器处理模组与应用(零联网100%成功)",
                            style = TextStyle(fontSize = 9.sp, color = Color(0xFF44483D), lineHeight = 12.sp)
                        )
                    }
                    Switch(
                        checked = isOfflineModeChecked,
                        onCheckedChange = { isOfflineModeChecked = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = NeonTeal,
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = Color(0xFFE2E3D8)
                        )
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = BorderColor)
                Spacer(modifier = Modifier.height(16.dp))

                // Feature Line 2: Gemini API Key Setup
                Text(
                    "AI API 凭证钥匙 (密钥)",
                    style = TextStyle(fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color(0xFF44483D))
                )
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = apiKeyText,
                    onValueChange = { apiKeyText = it },
                    placeholder = { Text("请输入 Gemini API 密钥或本地开发验证码", color = Color(0xFF919283), fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 12.sp, color = LightText),
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Text(
                                text = if (passwordVisible) "隐藏" else "显示",
                                color = AccentTeal,
                                style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            )
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AccentTeal,
                        unfocusedBorderColor = BorderColor,
                        focusedContainerColor = DarkBackground,
                        unfocusedContainerColor = DarkBackground
                    ),
                    enabled = !isOfflineModeChecked
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Feature Line 3: API Endpoint (Private url redirection)
                Text(
                    "私有化局域网部署端点 (Endpoint)",
                    style = TextStyle(fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color(0xFF44483D))
                )
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = baseUrlText,
                    onValueChange = { baseUrlText = it },
                    placeholder = { Text("https://generativelanguage.googleapis.com/", color = Color(0xFF919283), fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 12.sp, color = LightText),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AccentTeal,
                        unfocusedBorderColor = BorderColor,
                        focusedContainerColor = DarkBackground,
                        unfocusedContainerColor = DarkBackground
                    ),
                    enabled = !isOfflineModeChecked
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Feature Line 4: Deep Neural Model switching
                Text(
                    "执行模型引擎指定 (Model Name)",
                    style = TextStyle(fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color(0xFF44483D))
                )
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = selectedModelText,
                    onValueChange = { selectedModelText = it },
                    placeholder = { Text("gemini-3.5-flash 或本地私模名", color = Color(0xFF919283), fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 12.sp, color = LightText),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AccentTeal,
                        unfocusedBorderColor = BorderColor,
                        focusedContainerColor = DarkBackground,
                        unfocusedContainerColor = DarkBackground
                    ),
                    enabled = !isOfflineModeChecked
                )

                // Quick model select helper tags
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val presets = listOf("gemini-3.5-flash", "gemini-3.1-pro-preview", "local-ollama-llama3")
                    items(presets) { model ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0xFFDCE7C8))
                                .clickable(enabled = !isOfflineModeChecked) { selectedModelText = model }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(model, style = TextStyle(color = NeonTeal, fontSize = 8.sp))
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Saving button
        Button(
            onClick = {
                val updated = GlobalSettings(
                    apiKey = apiKeyText,
                    baseUrl = baseUrlText,
                    selectedModel = selectedModelText,
                    isOfflineMode = isOfflineModeChecked
                )
                onSaveSettings(updated)
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(containerColor = NeonTeal, contentColor = Color.White)
        ) {
            Icon(Icons.Default.Check, contentDescription = "Save settings")
            Spacer(modifier = Modifier.width(6.dp))
            Text("应用更改并激活配置引擎", style = TextStyle(fontWeight = FontWeight.Bold))
        }
    }
}

// ==================== INTERFACING DIALOGUES POPUPS ====================

@Composable
fun CreateModProjectDialog(
    onDismiss: () -> Unit,
    onConfirm: (title: String, gameType: String, desc: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var gameType by remember { mutableStateOf("Minecraft") }
    var desc by remember { mutableStateOf("") }
    var showDropdown by remember { mutableStateOf(false) }

    val gameOptions = listOf("Minecraft", "GTA 5", "Stardew Valley", "Skyrim", "Other")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("规划新游戏模组项目", style = TextStyle(fontWeight = FontWeight.Bold)) },
        text = {
            Column {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("模组工程名称") },
                    placeholder = { Text("例: 极限生存连锁挖矿机制") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(12.dp))
                
                // Select Game type mock dropdown button
                Text("目标开发游戏", style = TextStyle(fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showDropdown = true }
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(4.dp))
                        .padding(12.dp)
                ) {
                    Text(gameType, style = TextStyle(fontSize = 14.sp))
                }
                
                DropdownMenu(expanded = showDropdown, onDismissRequest = { showDropdown = false }) {
                    gameOptions.forEach { game ->
                        DropdownMenuItem(
                            text = { Text(game) },
                            onClick = {
                                gameType = game
                                showDropdown = false
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("模组目的描述") },
                    placeholder = { Text("简述模组想要达成的机制目的，比如对什么API进行补充...") },
                    modifier = Modifier.fillMaxWidth().height(80.dp)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (title.isNotBlank()) onConfirm(title, gameType, desc) },
                colors = ButtonDefaults.buttonColors(containerColor = NeonTeal)
            ) {
                Text("开启工程板块")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("回退")
            }
        }
    )
}

@Composable
fun CreateAppProjectDialog(
    onDismiss: () -> Unit,
    onConfirm: (title: String, requirements: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var requirements by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("创建 Android 智能应用蓝图", style = TextStyle(fontWeight = FontWeight.Bold)) },
        text = {
            Column {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("应用项目标题") },
                    placeholder = { Text("例：炫彩律动倒计时") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = requirements,
                    onValueChange = { requirements = it },
                    label = { Text("第一阶段综合需求书") },
                    placeholder = { Text("请详述应用目标、布局、配色选择、包含的功能子页面...") },
                    modifier = Modifier.fillMaxWidth().height(120.dp)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (title.isNotBlank()) onConfirm(title, requirements) },
                colors = ButtonDefaults.buttonColors(containerColor = NeonTeal)
            ) {
                Text("确立蓝图开始制作")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}

@Composable
fun CreateModFileDialog(
    onDismiss: () -> Unit,
    onConfirm: (path: String, content: String, type: String) -> Unit
) {
    var path by remember { mutableStateOf("src/main/java/com/game/InjectedHook.java") }
    var content by remember { mutableStateOf("// Imported game source contents") }
    var fileType by remember { mutableStateOf("SOURCE_CODE") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("手动配置依赖代码代码桩", style = TextStyle(fontWeight = FontWeight.Bold)) },
        text = {
            Column {
                OutlinedTextField(
                    value = path,
                    onValueChange = { path = it },
                    label = { Text("虚构文件所在路径") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("代码桩逻辑代码") },
                    modifier = Modifier.fillMaxWidth().height(120.dp)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (path.isNotBlank()) onConfirm(path, content, fileType) },
                colors = ButtonDefaults.buttonColors(containerColor = NeonTeal)
            ) {
                Text("创建桩")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}
