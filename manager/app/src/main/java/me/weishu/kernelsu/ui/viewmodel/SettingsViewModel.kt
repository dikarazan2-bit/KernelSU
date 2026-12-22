package me.weishu.kernelsu.ui.viewmodel

import android.system.OsConstants
import android.util.Log
import android.widget.Toast
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.Natives
import me.weishu.kernelsu.R
import me.weishu.kernelsu.data.repository.SettingsRepository
import me.weishu.kernelsu.data.repository.SettingsRepositoryImpl
import me.weishu.kernelsu.ksuApp
import me.weishu.kernelsu.ui.screen.settings.SettingsUiState
import me.weishu.kernelsu.ui.theme.ColorMode
import me.weishu.kernelsu.ui.util.isWebuiModuleInstalled
import me.weishu.kernelsu.ui.util.getRootShell

class SettingsViewModel(
    private val repo: SettingsRepository = SettingsRepositoryImpl(),
    refreshOnInit: Boolean = true,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    // Keep one pending request while a snapshot is being read.
    private val refreshRequests = Channel<Unit>(Channel.CONFLATED)

    // Count edits even when a switch is toggled back to its original value.
    private val stateLock = Any()
    private var editVersion = 0L

    private inline fun updateSettings(transform: (SettingsUiState) -> SettingsUiState) {
        synchronized(stateLock) {
            editVersion++
            _uiState.value = transform(_uiState.value)
        }
    }

    init {
        viewModelScope.launch(Dispatchers.IO) {
            for (request in refreshRequests) {
                val version = synchronized(stateLock) { editVersion }
                try {
                    val snapshot = readSettings()
                    synchronized(stateLock) {
                        if (version == editVersion) {
                            _uiState.value = snapshot
                        } else {
                            refresh()
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w("SettingsViewModel", "Failed to refresh settings", e)
                }
            }
        }
        if (refreshOnInit) refresh()
    }

    fun refresh() {
        refreshRequests.trySend(Unit)
    }

    private suspend fun readSettings(): SettingsUiState {
        val checkUpdate = repo.checkUpdate
        val checkModuleUpdate = repo.checkModuleUpdate
        val checkKsuDriverUpdate = repo.checkKsuDriverUpdate
        val themeMode = repo.themeMode
        val miuixMonet = repo.miuixMonet
        val minimalMonet = repo.minimalMonet
        val minimalWallpaper = repo.minimalWallpaper
        val minimalCardOpacity = repo.minimalCardOpacity
        val keyColor = repo.keyColor
        val enablePredictiveBack = repo.enablePredictiveBack
        val enableSwipeDismiss = repo.enableSwipeDismiss
        val pagerInterceptionMode = repo.pagerInterceptionMode
        val enableBlur = repo.enableBlur
        val enableFloatingBottomBar = repo.enableFloatingBottomBar
        val enableModuleUpdateBadge = repo.enableModuleUpdateBadge
        val pageScale = repo.pageScale
        val moduleDescriptionMaxLines = repo.moduleDescriptionMaxLines
        val enableWebDebugging = repo.enableWebDebugging
        val appIconMode = repo.appIconMode
        val modernBento = repo.modernBento
        val classicUi = repo.classicUi
        val showSwitchIcon = repo.showSwitchIcon
        val scrollAnimation = repo.scrollAnimation
        val colorStyle = repo.colorStyle
        val colorSpec = repo.colorSpec
        val isLkmMode = repo.isLkmMode()

        // WebUI modules shortcut entry
        val isToolkitInstalled = isWebuiModuleInstalled("ksu_toolkit")
        val isKpatchNextInstalled = isWebuiModuleInstalled("KPatch-Next")

        // Async loading for natives/features
        val suCompatStatus = repo.getSuCompatStatus()
        val suCompatPersistValue = repo.getSuCompatPersistValue()
        val isSuEnabled = repo.isSuEnabled()

        // Forced features show the value in effect, the persisted one is ignored
        val suCompatMode = when {
            suCompatStatus == "forced" -> if (isSuEnabled) 0 else 2
            suCompatPersistValue == 0L -> 2
            !isSuEnabled -> 1
            else -> 0
        }

        val kernelUmountStatus = repo.getKernelUmountStatus()
        val isKernelUmountEnabled = repo.isKernelUmountEnabled()
        val selinuxHideStatus = repo.getSelinuxHideStatus()
        val isSelinuxHideEnabled = repo.isSelinuxHideEnabled()
        val isSelinuxEnforcing = runCatching {
            com.topjohnwu.superuser.ShellUtils.fastCmd(getRootShell(true), "getenforce").trim() != "Permissive"
        }.getOrDefault(true)
        val sulogStatus = repo.getSulogStatus()
        val isSulogEnabled = if (sulogStatus == "forced") {
            repo.getSulogValue() == 1L
        } else {
            repo.getSulogPersistValue() == 1L
        }
        val adbRootStatus = repo.getAdbRootStatus()
        val isAdbRootEnabled = if (adbRootStatus == "forced") {
            repo.getAdbRootValue() == 1L
        } else {
            repo.getAdbRootPersistValue() == 1L
        }
        val shellSuAdbOnlyStatus = repo.getShellSuAdbOnlyStatus()
        val isShellSuAdbOnlyEnabled = if (shellSuAdbOnlyStatus == "forced") {
            repo.getShellSuAdbOnlyValue() == 1L
        } else {
            repo.getShellSuAdbOnlyPersistValue() == 1L
        }
        val avcSpoofStatus = repo.getAvcSpoofStatus()
        val isAvcSpoofEnabled = repo.isAvcSpoofEnabled()
        val isDefaultUmountModules = repo.isDefaultUmountModules()
        val uiMode = repo.uiMode
        val autoJailbreak = repo.autoJailbreak
        val useSoftReboot = repo.useSoftReboot
        val isLateLoadMode = Natives.isLateLoadMode

        return SettingsUiState(
            uiMode = uiMode,
            checkUpdate = checkUpdate,
            checkModuleUpdate = checkModuleUpdate,
            checkKsuDriverUpdate = checkKsuDriverUpdate,
            modulePreflashInspection = repo.modulePreflashInspection,
            moduleAutoHotInstall = repo.moduleAutoHotInstall,
            themeMode = themeMode,
            miuixMonet = miuixMonet,
            miuixPureBlack = repo.miuixPureBlack,
            minimalMonet = minimalMonet,
            minimalWallpaper = minimalWallpaper,
            minimalCardOpacity = minimalCardOpacity,
            showGpuVersion = repo.showGpuVersion,
            keyColor = keyColor,
            appIconMode = appIconMode,
            modernBento = modernBento,
            classicUi = classicUi,
            showSwitchIcon = showSwitchIcon,
            scrollAnimation = scrollAnimation,
            enablePredictiveBack = enablePredictiveBack,
            enableSwipeDismiss = enableSwipeDismiss,
            pagerInterceptionMode = pagerInterceptionMode,
            enableBlur = enableBlur,
            enableFloatingBottomBar = enableFloatingBottomBar,
            enableModuleUpdateBadge = enableModuleUpdateBadge,
            pageScale = pageScale,
            moduleDescriptionMaxLines = moduleDescriptionMaxLines,
            enableWebDebugging = enableWebDebugging,
            colorStyle = colorStyle,
            colorSpec = colorSpec,
            isToolkitInstalled = isToolkitInstalled,
            isKpatchNextInstalled = isKpatchNextInstalled,
            suCompatStatus = suCompatStatus,
            suCompatMode = suCompatMode,
            isSuEnabled = isSuEnabled,
            adbRootStatus = adbRootStatus,
            isAdbRootEnabled = isAdbRootEnabled,
            shellSuAdbOnlyStatus = shellSuAdbOnlyStatus,
            isShellSuAdbOnlyEnabled = isShellSuAdbOnlyEnabled,
            kernelUmountStatus = kernelUmountStatus,
            isKernelUmountEnabled = isKernelUmountEnabled,
            selinuxHideStatus = selinuxHideStatus,
            isSelinuxHideEnabled = isSelinuxHideEnabled,
            isSelinuxEnforcing = isSelinuxEnforcing,
            sulogStatus = sulogStatus,
            isSulogEnabled = isSulogEnabled,
            avcSpoofStatus = avcSpoofStatus,
            isAvcSpoofEnabled = isAvcSpoofEnabled,
            isDefaultUmountModules = isDefaultUmountModules,
            isLkmMode = isLkmMode,
            autoJailbreak = autoJailbreak,
            useSoftReboot = useSoftReboot,
            isLateLoadMode = isLateLoadMode,
        )
    }

    fun setCheckUpdate(enabled: Boolean) {
        repo.checkUpdate = enabled
        updateSettings { it.copy(checkUpdate = enabled) }
    }

    fun setUiMode(mode: String) {
        val currentThemeMode = repo.themeMode
        val colorMode = ColorMode.fromValue(currentThemeMode)
        val targetMonet = when (mode) {
            "miuix" -> repo.miuixMonet
            "minimal" -> repo.minimalMonet
            else -> null
        }

        val newThemeMode = when {
            targetMonet == true && !colorMode.isMonet -> colorMode.toBaseMode().toMonetMode()

            targetMonet == false && colorMode.isMonet -> colorMode.toNonMonetMode()

            else -> currentThemeMode
        }

        repo.uiMode = mode
        repo.themeMode = newThemeMode
        updateSettings { it.copy(uiMode = mode, themeMode = newThemeMode) }
    }

    fun setCheckModuleUpdate(enabled: Boolean) {
        repo.checkModuleUpdate = enabled
        updateSettings { it.copy(checkModuleUpdate = enabled) }
    }

    fun setCheckKsuDriverUpdate(enabled: Boolean) {
        repo.checkKsuDriverUpdate = enabled
        updateSettings { it.copy(checkKsuDriverUpdate = enabled) }
    }

    fun setModulePreflashInspection(enabled: Boolean) {
        repo.modulePreflashInspection = enabled
        updateSettings { it.copy(modulePreflashInspection = enabled) }
    }

    fun setModuleAutoHotInstall(enabled: Boolean) {
        repo.moduleAutoHotInstall = enabled
        updateSettings { it.copy(moduleAutoHotInstall = enabled) }
    }

    fun setThemeMode(mode: Int) {
        val currentUiMode = repo.uiMode
        val monetEnabled = when (currentUiMode) {
            "miuix" -> _uiState.value.miuixMonet
            "minimal" -> _uiState.value.minimalMonet
            else -> false
        }
        // Re-apply the Monet bit instead of blind +3, so pitch black (which has
        // its own Monet preset) stays valid.
        val base = ColorMode.fromValue(mode).toBaseMode()
        val effectiveMode = if (monetEnabled) base.toMonetMode() else base.value
        repo.themeMode = effectiveMode
        updateSettings { it.copy(themeMode = effectiveMode) }
    }

    fun setColorMode(mode: ColorMode) {
        repo.themeMode = mode.value
        updateSettings { it.copy(themeMode = mode.value) }
    }

    fun setMiuixPureBlack(enabled: Boolean) {
        repo.miuixPureBlack = enabled
        updateSettings { it.copy(miuixPureBlack = enabled) }
    }

    fun setMiuixMonet(enabled: Boolean) {
        val currentThemeMode = repo.themeMode
        val colorMode = ColorMode.fromValue(currentThemeMode)
        val newThemeMode = if (enabled) {
            if (!colorMode.isMonet) colorMode.toMonetMode() else currentThemeMode
        } else {
            if (colorMode.isMonet) colorMode.toNonMonetMode() else currentThemeMode
        }
        repo.miuixMonet = enabled
        repo.themeMode = newThemeMode
        updateSettings { it.copy(miuixMonet = enabled, themeMode = newThemeMode) }
    }

    fun setMinimalMonet(enabled: Boolean) {
        val currentThemeMode = repo.themeMode
        val colorMode = ColorMode.fromValue(currentThemeMode)
        val newThemeMode = if (enabled) {
            if (!colorMode.isMonet) colorMode.toMonetMode() else currentThemeMode
        } else {
            if (colorMode.isMonet) colorMode.toNonMonetMode() else currentThemeMode
        }
        repo.minimalMonet = enabled
        repo.themeMode = newThemeMode
        updateSettings { it.copy(minimalMonet = enabled, themeMode = newThemeMode) }
    }

    fun setMinimalWallpaper(uri: String) {
        repo.minimalWallpaper = uri
        updateSettings { it.copy(minimalWallpaper = uri) }
    }

    fun setMinimalCardOpacity(opacity: Float) {
        val clamped = opacity.coerceIn(0.2f, 1f)
        repo.minimalCardOpacity = clamped
        updateSettings { it.copy(minimalCardOpacity = clamped) }
    }

    fun setShowGpuVersion(enabled: Boolean) {
        repo.showGpuVersion = enabled
        updateSettings { it.copy(showGpuVersion = enabled) }
    }
    fun setKeyColor(color: Int) {
        repo.keyColor = color
        updateSettings { it.copy(keyColor = color) }
    }

    fun setColorStyle(style: String) {
        repo.colorStyle = style
        updateSettings { it.copy(colorStyle = style) }
    }

    fun setColorSpec(spec: String) {
        repo.colorSpec = spec
        updateSettings { it.copy(colorSpec = spec) }
    }

    fun setAppIconMode(mode: Int) {
        repo.appIconMode = mode
        updateSettings { it.copy(appIconMode = mode) }
    }

    fun setModernBento(enabled: Boolean) {
        repo.modernBento = enabled
        updateSettings { it.copy(modernBento = enabled, classicUi = !enabled) }
    }

    fun setClassicUi(enabled: Boolean) {
        setModernBento(!enabled)
    }

    fun setShowSwitchIcon(enabled: Boolean) {
        repo.showSwitchIcon = enabled
        updateSettings { it.copy(showSwitchIcon = enabled) }
    }

    fun setScrollAnimation(enabled: Boolean) {
        repo.scrollAnimation = enabled
        updateSettings { it.copy(scrollAnimation = enabled) }
    }

    fun setEnablePredictiveBack(enabled: Boolean) {
        repo.enablePredictiveBack = enabled
        updateSettings { it.copy(enablePredictiveBack = enabled) }
    }

    fun setEnableSwipeDismiss(enabled: Boolean) {
        repo.enableSwipeDismiss = enabled
        updateSettings { it.copy(enableSwipeDismiss = enabled) }
    }

    fun setPagerInterceptionMode(mode: Int) {
        repo.pagerInterceptionMode = mode
        val savedMode = repo.pagerInterceptionMode
        updateSettings { it.copy(pagerInterceptionMode = savedMode) }
    }

    fun setEnableBlur(enabled: Boolean) {
        repo.enableBlur = enabled
        updateSettings { it.copy(enableBlur = enabled) }
    }

    fun setEnableFloatingBottomBar(enabled: Boolean) {
        repo.enableFloatingBottomBar = enabled
        updateSettings { it.copy(enableFloatingBottomBar = enabled) }
    }

    fun setEnableModuleUpdateBadge(enabled: Boolean) {
        repo.enableModuleUpdateBadge = enabled
        updateSettings { it.copy(enableModuleUpdateBadge = enabled) }
    }

    fun setPageScale(scale: Float) {
        repo.pageScale = scale
        updateSettings { it.copy(pageScale = scale) }
    }

    fun setModuleDescriptionMaxLines(lines: Int) {
        repo.moduleDescriptionMaxLines = lines
        updateSettings { it.copy(moduleDescriptionMaxLines = lines) }
    }

    fun setEnableWebDebugging(enabled: Boolean) {
        repo.enableWebDebugging = enabled
        updateSettings { it.copy(enableWebDebugging = enabled) }
    }

    fun setSuCompatMode(mode: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            when (mode) {
                0 -> if (repo.setSuEnabled(true)) {
                    repo.execKsudFeatureSave()
                    repo.setSuCompatModePref(0)
                    updateSettings { it.copy(suCompatMode = 0, isSuEnabled = true) }
                }

                1 -> if (repo.setSuEnabled(true)) {
                    repo.execKsudFeatureSave()
                    if (repo.setSuEnabled(false)) {
                        // "Disable until reboot" implies it should be enabled on next boot.
                        // We set the preference to 0 (Enabled) to match the persistent state.
                        repo.setSuCompatModePref(0)
                        updateSettings { it.copy(suCompatMode = 1, isSuEnabled = false) }
                    }
                }

                2 -> if (repo.setSuEnabled(false)) {
                    repo.execKsudFeatureSave()
                    repo.setSuCompatModePref(2)
                    updateSettings { it.copy(suCompatMode = 2, isSuEnabled = false) }
                }
            }
        }
    }

    fun setKernelUmountEnabled(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            if (repo.setKernelUmountEnabled(enabled)) {
                repo.execKsudFeatureSave()
                updateSettings { it.copy(isKernelUmountEnabled = enabled) }
            }
        }
    }

    fun setSelinuxHideEnabled(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val status = repo.setSelinuxHideEnabled(enabled)
            repo.execKsudFeatureSave()
            updateSettings { it.copy(isSelinuxHideEnabled = enabled) }
            when (status) {
                0 -> {}
                -OsConstants.EAGAIN -> {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(ksuApp, R.string.settings_selinux_hide_reboot_required,
                            Toast.LENGTH_LONG).show()
                    }
                }
                else -> {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(ksuApp, ksuApp.getString(R.string.settings_selinux_hide_failed, status),
                            Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    fun setSelinuxEnforcing(enforcing: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val cmd = if (enforcing) "setenforce 1" else "setenforce 0"
            val shell = getRootShell(true)
            com.topjohnwu.superuser.ShellUtils.fastCmd(shell, cmd)
            // Reflect the state actually in effect; setenforce can be refused.
            val actual = runCatching {
                com.topjohnwu.superuser.ShellUtils.fastCmd(shell, "getenforce").trim() != "Permissive"
            }.getOrDefault(!enforcing)
            updateSettings { it.copy(isSelinuxEnforcing = actual) }
        }
    }

    fun setAvcSpoofEnabled(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            if (repo.setAvcSpoofEnabled(enabled)) {
                repo.execKsudFeatureSave()
                updateSettings { it.copy(isAvcSpoofEnabled = enabled) }
            }
        }
    }

    fun setAutoJailbreak(enabled: Boolean) {
        repo.autoJailbreak = enabled
        updateSettings { it.copy(autoJailbreak = enabled) }
    }

    fun setUseSoftReboot(enabled: Boolean) {
        repo.useSoftReboot = enabled
        updateSettings { it.copy(useSoftReboot = enabled) }
    }

    fun setSulogEnabled(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            if (repo.setSulogEnabled(enabled)) {
                repo.execKsudFeatureSave()
                updateSettings { it.copy(isSulogEnabled = enabled) }
            }
        }
    }

    fun setShellSuAdbOnlyEnabled(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            if (repo.setShellSuAdbOnlyEnabled(enabled)) {
                repo.execKsudFeatureSave()
                updateSettings { it.copy(isShellSuAdbOnlyEnabled = enabled) }
            }
        }
    }

    fun setAdbRootEnabled(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            if (repo.setAdbRootEnabled(enabled)) {
                repo.execKsudFeatureSave()
                updateSettings { it.copy(isAdbRootEnabled = enabled) }
            }
        }
    }

    fun setDefaultUmountModules(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            if (repo.setDefaultUmountModules(enabled)) {
                updateSettings { it.copy(isDefaultUmountModules = enabled) }
            }
        }
    }
}
