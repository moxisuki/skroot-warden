package dev.skroot.warden.feature.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.skroot.warden.contract.WardenError
import dev.skroot.warden.contract.WardenResult
import dev.skroot.warden.contract.model.UpdateInfo
import dev.skroot.warden.contract.port.UpdatePort
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class UpdateUiState(
    val currentVersion: String = "",
    val checking: Boolean = false,
    val checked: Boolean = false,
    val info: UpdateInfo? = null,
    val dialogVisible: Boolean = false,
    val downloading: Boolean = false,
    val downloaded: Long = 0L,
    val total: Long = 0L,
    val apkPath: String? = null,
    val installing: Boolean = false,
    val error: String? = null,
    val message: String? = null,
)

@HiltViewModel
class UpdateViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val updates: UpdatePort,
) : ViewModel() {

    private val _state = MutableStateFlow(
        UpdateUiState(currentVersion = installedVersionName()),
    )
    val state: StateFlow<UpdateUiState> = _state.asStateFlow()

    fun open() {
        _state.update { it.copy(dialogVisible = true) }
        if (!_state.value.checked && !_state.value.checking) check()
    }

    fun dismiss() = _state.update { it.copy(dialogVisible = false) }

    fun check() {
        val current = _state.value
        if (current.checking || current.downloading || current.installing) return
        _state.update {
            it.copy(
                checking = true,
                checked = false,
                info = null,
                apkPath = null,
                downloaded = 0L,
                total = 0L,
                error = null,
                message = null,
            )
        }
        viewModelScope.launch {
            when (val result = updates.latest(_state.value.currentVersion)) {
                is WardenResult.Success -> _state.update {
                    it.copy(
                        checking = false,
                        checked = true,
                        info = result.value,
                        message = if (result.value == null) "当前已是最新版本" else null,
                    )
                }

                is WardenResult.Failure -> _state.update {
                    it.copy(
                        checking = false,
                        checked = true,
                        error = result.error.updateText(),
                    )
                }
            }
        }
    }

    fun download() {
        val current = _state.value
        val info = current.info ?: return
        if (current.downloading || current.checking || current.installing) return
        _state.update {
            it.copy(
                downloading = true,
                downloaded = 0L,
                total = info.apkSize,
                apkPath = null,
                error = null,
                message = null,
            )
        }
        viewModelScope.launch {
            when (val result = updates.download(info) { done, total ->
                _state.update { state ->
                    state.copy(downloaded = done, total = total)
                }
            }) {
                is WardenResult.Success -> _state.update {
                    it.copy(downloading = false, apkPath = result.value)
                }

                is WardenResult.Failure -> _state.update {
                    it.copy(downloading = false, error = result.error.updateText())
                }
            }
        }
    }

    fun install() {
        val current = _state.value
        val path = current.apkPath ?: return
        if (current.installing || current.downloading) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            openUnknownSourcesSettings()
            _state.update { it.copy(error = "请先允许安装未知应用，然后返回重试") }
            return
        }
        _state.update { it.copy(installing = true, error = null, message = null) }
        viewModelScope.launch {
            when (val result = updates.install(path)) {
                is WardenResult.Success -> _state.update {
                    it.copy(
                        installing = false,
                        message = result.value.message.ifBlank { "更新已提交系统安装" },
                    )
                }

                is WardenResult.Failure -> _state.update {
                    it.copy(installing = false, error = result.error.updateText())
                }
            }
        }
    }

    private fun openUnknownSourcesSettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    private fun installedVersionName(): String {
        // 伪装副本的 PackageManager versionName 是目标应用的版本；更新协议必须使用
        // Warden 自身构建版本，否则高版本目标应用永远不会被判断为需要更新。
        runCatching {
            val clazz = Class.forName("dev.skroot.warden.BuildConfig")
            val field = runCatching { clazz.getField("WARDEN_VERSION_NAME") }
                .getOrElse { clazz.getField("VERSION_NAME") }
            field.get(null) as? String
        }.getOrNull()?.takeIf { it.isNotBlank() }?.let { return it }

        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    android.content.pm.PackageManager.PackageInfoFlags.of(0L),
                ).versionName
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0).versionName
            }
        }.getOrNull().orEmpty()
    }
}

private fun WardenError.updateText(): String = when (this) {
    WardenError.MissingKey -> "缺少密钥"
    is WardenError.Native -> message
    is WardenError.Parse -> "返回数据无法解析：$message"
}
