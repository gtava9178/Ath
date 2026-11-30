package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.SandboxDatabase
import com.example.model.AppInfo
import com.example.model.ClonedAppEntity
import com.example.model.LogSeverity
import com.example.model.RootPermissionStatus
import com.example.model.SandboxAppStatus
import com.example.model.SandboxLogEntity
import com.example.repository.AppScannerRepository
import com.example.sandbox.VirtualSandboxEngine
import com.example.sandbox.VirtualStorageManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class MainTab {
    SANDBOX,
    PHONE_APPS,
    ROOT_MANAGER,
    CONSOLE
}

enum class AppFilter {
    ALL,
    USER,
    SYSTEM
}

data class RootPromptRequest(
    val appName: String,
    val packageName: String,
    val command: String = "/system/bin/su --mount-master",
    val timeoutSeconds: Int = 15
)

class RootBoxViewModel(application: Application) : AndroidViewModel(application) {

    private val database = SandboxDatabase.getInstance(application)
    private val storageManager = VirtualStorageManager(application)
    val repository = AppScannerRepository(
        context = application,
        clonedAppDao = database.clonedAppDao(),
        sandboxLogDao = database.sandboxLogDao(),
        storageManager = storageManager
    )
    private val sandboxEngine = VirtualSandboxEngine(application, repository, storageManager)

    // Current Tab
    private val _currentTab = MutableStateFlow(MainTab.SANDBOX)
    val currentTab: StateFlow<MainTab> = _currentTab.asStateFlow()

    // Cloned Apps Flow
    val clonedApps: StateFlow<List<ClonedAppEntity>> = repository.clonedApps
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Logs Flow
    val sandboxLogs: StateFlow<List<SandboxLogEntity>> = repository.sandboxLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Phone Apps State
    private val _phoneApps = MutableStateFlow<List<AppInfo>>(emptyList())
    val phoneApps: StateFlow<List<AppInfo>> = _phoneApps.asStateFlow()

    private val _isLoadingPhoneApps = MutableStateFlow(false)
    val isLoadingPhoneApps: StateFlow<Boolean> = _isLoadingPhoneApps.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedFilter = MutableStateFlow(AppFilter.USER)
    val selectedFilter: StateFlow<AppFilter> = _selectedFilter.asStateFlow()

    // Cloning Progress Dialog State
    private val _isCloning = MutableStateFlow(false)
    val isCloning: StateFlow<Boolean> = _isCloning.asStateFlow()

    private val _cloningProgress = MutableStateFlow(0f)
    val cloningProgress: StateFlow<Float> = _cloningProgress.asStateFlow()

    private val _cloningStatusMessage = MutableStateFlow("")
    val cloningStatusMessage: StateFlow<String> = _cloningStatusMessage.asStateFlow()

    private val _cloningTargetApp = MutableStateFlow<AppInfo?>(null)
    val cloningTargetApp: StateFlow<AppInfo?> = _cloningTargetApp.asStateFlow()

    // Launch Simulation Dialog
    private val _launchingApp = MutableStateFlow<ClonedAppEntity?>(null)
    val launchingApp: StateFlow<ClonedAppEntity?> = _launchingApp.asStateFlow()

    private val _launchConsoleLogs = MutableStateFlow<List<String>>(emptyList())
    val launchConsoleLogs: StateFlow<List<String>> = _launchConsoleLogs.asStateFlow()

    // Root Permission Prompt Dialog
    private val _rootPrompt = MutableStateFlow<RootPromptRequest?>(null)
    val rootPrompt: StateFlow<RootPromptRequest?> = _rootPrompt.asStateFlow()

    // Delete Confirmation Dialog
    private val _appToDelete = MutableStateFlow<ClonedAppEntity?>(null)
    val appToDelete: StateFlow<ClonedAppEntity?> = _appToDelete.asStateFlow()

    // Storage Metric
    private val _virtualStorageUsage = MutableStateFlow("0 B")
    val virtualStorageUsage: StateFlow<String> = _virtualStorageUsage.asStateFlow()

    init {
        refreshStorageUsage()
        loadPhoneApps()
        // Record initial start
        viewModelScope.launch {
            repository.recordLog(
                tag = "ROOTBOX_INIT",
                message = "تهيئة نواة RootBox (Virtual User-Space Sandbox Engine Ready)",
                severity = LogSeverity.SUCCESS
            )
        }
    }

    fun selectTab(tab: MainTab) {
        _currentTab.value = tab
        if (tab == MainTab.PHONE_APPS && _phoneApps.value.isEmpty()) {
            loadPhoneApps()
        }
        refreshStorageUsage()
    }

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
        loadPhoneApps()
    }

    fun onFilterChange(filter: AppFilter) {
        _selectedFilter.value = filter
        loadPhoneApps()
    }

    fun loadPhoneApps() {
        viewModelScope.launch {
            _isLoadingPhoneApps.value = true
            val includeSystem = _selectedFilter.value == AppFilter.ALL || _selectedFilter.value == AppFilter.SYSTEM
            val apps = repository.getInstalledApps(
                includeSystemApps = includeSystem,
                searchQuery = _searchQuery.value
            )
            val filtered = when (_selectedFilter.value) {
                AppFilter.ALL -> apps
                AppFilter.USER -> apps.filter { !it.isSystemApp }
                AppFilter.SYSTEM -> apps.filter { it.isSystemApp }
            }
            _phoneApps.value = filtered
            _isLoadingPhoneApps.value = false
        }
    }

    fun startCloningApp(appInfo: AppInfo) {
        if (_isCloning.value) return
        _cloningTargetApp.value = appInfo
        _isCloning.value = true
        _cloningProgress.value = 0f
        _cloningStatusMessage.value = "بدء عملية الاستيراد…"

        viewModelScope.launch {
            val result = repository.cloneAppToSandbox(appInfo) { progress, message ->
                _cloningProgress.value = progress
                _cloningStatusMessage.value = message
            }

            if (result.isSuccess) {
                refreshStorageUsage()
                loadPhoneApps()
                _isCloning.value = false
                _cloningTargetApp.value = null
                _currentTab.value = MainTab.SANDBOX
            } else {
                _cloningStatusMessage.value = "فشل الاستيراد: ${result.exceptionOrNull()?.localizedMessage}"
                kotlinx.coroutines.delay(2000)
                _isCloning.value = false
                _cloningTargetApp.value = null
            }
        }
    }

    fun launchClonedApp(app: ClonedAppEntity) {
        _launchingApp.value = app
        _launchConsoleLogs.value = emptyList()

        viewModelScope.launch {
            sandboxEngine.launchVirtualApp(app) { logLine ->
                _launchConsoleLogs.value = _launchConsoleLogs.value + logLine
            }
        }
    }

    fun dismissLaunchDialog() {
        _launchingApp.value = null
        _launchConsoleLogs.value = emptyList()
    }

    fun updateRootPolicy(packageName: String, status: RootPermissionStatus) {
        viewModelScope.launch {
            repository.updateRootPolicy(packageName, status)
        }
    }

    fun requestDeleteApp(app: ClonedAppEntity) {
        _appToDelete.value = app
    }

    fun confirmDeleteApp() {
        val app = _appToDelete.value ?: return
        viewModelScope.launch {
            repository.removeClonedApp(app)
            _appToDelete.value = null
            refreshStorageUsage()
            loadPhoneApps()
        }
    }

    fun dismissDeleteDialog() {
        _appToDelete.value = null
    }

    fun triggerSimulatedSuRequest(targetApp: ClonedAppEntity?) {
        val appName = targetApp?.appName ?: "Termux (Virtual Environment)"
        val pkg = targetApp?.packageName ?: "com.termux.sandbox"
        _rootPrompt.value = RootPromptRequest(
            appName = appName,
            packageName = pkg,
            command = "/system/bin/su -c 'id; whoami'"
        )
    }

    fun grantRootPrompt(remember: Boolean) {
        val prompt = _rootPrompt.value ?: return
        viewModelScope.launch {
            repository.recordLog(
                tag = "SU_GRANT",
                message = "تم منح صلاحيات الجذر الخارق (UID 0) لـ ${prompt.appName}",
                severity = LogSeverity.SUCCESS,
                packageName = prompt.packageName
            )
            if (remember) {
                repository.updateRootPolicy(prompt.packageName, RootPermissionStatus.GRANTED)
            }
            _rootPrompt.value = null
        }
    }

    fun denyRootPrompt(remember: Boolean) {
        val prompt = _rootPrompt.value ?: return
        viewModelScope.launch {
            repository.recordLog(
                tag = "SU_DENY",
                message = "تم رفض صلاحيات الجذر الخارق لـ ${prompt.appName}",
                severity = LogSeverity.WARN,
                packageName = prompt.packageName
            )
            if (remember) {
                repository.updateRootPolicy(prompt.packageName, RootPermissionStatus.DENIED)
            }
            _rootPrompt.value = null
        }
    }

    fun clearLogs() {
        viewModelScope.launch {
            repository.clearLogs()
            repository.recordLog("LOG_CLEARED", "تم مسح سجل العمليات", LogSeverity.INFO)
        }
    }

    private fun refreshStorageUsage() {
        _virtualStorageUsage.value = repository.getTotalVirtualStorageFormatted()
    }
}
