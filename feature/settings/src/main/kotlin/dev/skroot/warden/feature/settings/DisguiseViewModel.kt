package dev.skroot.warden.feature.settings

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.skroot.warden.contract.WardenError
import dev.skroot.warden.contract.WardenResult
import dev.skroot.warden.contract.model.DisguiseCert
import dev.skroot.warden.contract.model.DisguiseConfig
import dev.skroot.warden.contract.model.DisguiseTarget
import dev.skroot.warden.contract.port.DisguisePort
import dev.skroot.warden.contract.port.RootKeyStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DisguiseTargetUi(
    val target: DisguiseTarget,
    val icon: ImageBitmap?,
)

data class DisguiseResultUi(
    val success: Boolean,
    val message: String,
)

data class DisguiseUiState(
    val loadingTargets: Boolean = false,
    val targets: List<DisguiseTargetUi> = emptyList(),
    val filteredTargets: List<DisguiseTargetUi> = emptyList(),
    val pickerQuery: String = "",
    val targetsError: String? = null,
    val selected: DisguiseTargetUi? = null,
    val showPicker: Boolean = false,
    val showCertDialog: Boolean = false,
    val showConfirm: Boolean = false,
    val busy: Boolean = false,
    val busyMessage: String = "",
    val appName: String = "",
    val packageName: String = "",
    val launchActivity: String = "",
    val versionName: String = "",
    val versionCode: String = "",
    val removeIcon: Boolean = false,
    val fakeSize: Boolean = true,
    val cert: DisguiseCert = DisguiseCert(),
    val error: String? = null,
    val result: DisguiseResultUi? = null,
)

@HiltViewModel
class DisguiseViewModel @Inject constructor(
    private val disguise: DisguisePort,
    keyStore: RootKeyStore,
) : ViewModel() {

    private var keyRefreshPending = false

    private val keyObserver = keyStore.observe { key ->
        if (!key.isNullOrEmpty()) {
            if (_state.value.loadingTargets) keyRefreshPending = true else loadTargets()
        }
    }

    private val _state = MutableStateFlow(DisguiseUiState())
    val state: StateFlow<DisguiseUiState> = _state.asStateFlow()

    init {
        loadTargets()
    }

    fun loadTargets() {
        if (_state.value.loadingTargets) {
            keyRefreshPending = true
            return
        }
        _state.update { it.copy(loadingTargets = true, targetsError = null) }
        viewModelScope.launch {
            when (val result = disguise.targets()) {
                is WardenResult.Success -> {
                    val targets = result.value.map { target ->
                        DisguiseTargetUi(target, target.iconPng.toImageBitmap())
                    }
                    _state.update {
                        it.copy(
                            loadingTargets = false,
                            targets = targets,
                            filteredTargets = filterTargets(targets, it.pickerQuery),
                        )
                    }
                }

                is WardenResult.Failure -> _state.update {
                    it.copy(
                        loadingTargets = false,
                        targetsError = result.error.disguiseErrorText(),
                    )
                }
            }
            if (keyRefreshPending) {
                keyRefreshPending = false
                loadTargets()
            }
        }
    }

    override fun onCleared() {
        keyObserver.close()
        super.onCleared()
    }

    fun requestPicker() = _state.update { it.copy(showPicker = true) }

    fun dismissPicker() = _state.update { it.copy(showPicker = false) }

    fun onPickerQueryChange(query: String) {
        _state.update {
            it.copy(
                pickerQuery = query,
                filteredTargets = filterTargets(it.targets, query),
            )
        }
    }

    fun selectTarget(target: DisguiseTargetUi) {
        val model = target.target
        _state.update {
            it.copy(
                selected = target,
                showPicker = false,
                appName = model.label,
                packageName = model.packageName,
                launchActivity = model.launchActivity,
                versionName = model.versionName,
                versionCode = model.versionCode.toString(),
                cert = model.cert,
                removeIcon = false,
                fakeSize = true,
                error = null,
                result = null,
            )
        }
    }

    fun setAppName(value: String) = _state.update { it.copy(appName = value) }

    fun setPackageName(value: String) = _state.update { it.copy(packageName = value) }

    fun setLaunchActivity(value: String) = _state.update { it.copy(launchActivity = value) }

    fun setVersionName(value: String) = _state.update { it.copy(versionName = value) }

    fun setVersionCode(value: String) {
        _state.update { it.copy(versionCode = value.filter(Char::isDigit)) }
    }

    fun setRemoveIcon(value: Boolean) = _state.update { it.copy(removeIcon = value) }

    fun setFakeSize(value: Boolean) = _state.update { it.copy(fakeSize = value) }

    fun requestCertDialog() = _state.update { it.copy(showCertDialog = true) }

    fun dismissCertDialog() = _state.update { it.copy(showCertDialog = false) }

    fun saveCert(cert: DisguiseCert) {
        _state.update { it.copy(cert = cert, showCertDialog = false) }
    }

    fun requestStart() {
        val current = _state.value
        if (current.busy) return
        val error = validate(current)
        if (error != null) {
            _state.update { it.copy(error = error) }
            return
        }
        _state.update { it.copy(showConfirm = true, error = null) }
    }

    fun dismissConfirm() = _state.update { it.copy(showConfirm = false) }

    fun confirmStart() {
        val current = _state.value
        val selected = current.selected ?: return
        if (current.busy) return
        val versionCode = current.versionCode.toLongOrNull()
        val config = DisguiseConfig(
            targetPackage = selected.target.packageName,
            packageName = current.packageName.trim(),
            appName = current.appName.trim(),
            launchActivity = current.launchActivity.trim(),
            versionName = current.versionName.trim().takeIf { it.isNotEmpty() },
            versionCode = versionCode?.takeIf { it > 0 },
            removeIcon = current.removeIcon,
            fakeSize = if (current.fakeSize) selected.target.apkSize else null,
            cert = current.cert,
        )
        _state.update {
            it.copy(
                showConfirm = false,
                busy = true,
                busyMessage = "正在生成 APK…",
                result = null,
                error = null,
            )
        }
        viewModelScope.launch {
            when (val generated = disguise.generate(config)) {
                is WardenResult.Failure -> finishFailure(generated.error.disguiseErrorText())
                is WardenResult.Success -> {
                    _state.update { it.copy(busyMessage = "正在安装…") }
                    when (val installed = disguise.install(
                        generated.value,
                        config.packageName,
                        config.launchActivity,
                    )) {
                        is WardenResult.Failure -> finishFailure(installed.error.disguiseErrorText())
                        is WardenResult.Success -> {
                            _state.update {
                                it.copy(
                                    busy = false,
                                    busyMessage = "",
                                    result = DisguiseResultUi(
                                        success = installed.value.succeeded,
                                        message = installed.value.message.ifBlank {
                                            if (installed.value.succeeded) "安装成功" else "安装失败"
                                        },
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    fun dismissResult() = _state.update { it.copy(result = null) }

    private fun finishFailure(message: String) {
        _state.update {
            it.copy(
                busy = false,
                busyMessage = "",
                result = DisguiseResultUi(success = false, message = message),
            )
        }
    }

    private fun validate(state: DisguiseUiState): String? {
        if (state.selected == null) return "请选择目标应用"
        if (state.appName.isBlank()) return "APP 名称不能为空"
        if (state.packageName.isBlank()) return "包名不能为空"
        if (state.launchActivity.isBlank()) return "启动 Activity 不能为空"
        if (state.versionCode.isNotBlank() && state.versionCode.toLongOrNull() == null) {
            return "版本代码必须是数字"
        }
        return null
    }

    private fun filterTargets(
        targets: List<DisguiseTargetUi>,
        query: String,
    ): List<DisguiseTargetUi> {
        if (query.isBlank()) return targets
        return targets.filter { item ->
            item.target.label.contains(query, true) ||
                item.target.packageName.contains(query, true)
        }
    }
}

private fun ByteArray?.toImageBitmap(): ImageBitmap? {
    if (this == null || isEmpty()) return null
    return runCatching { BitmapFactory.decodeByteArray(this, 0, size)?.asImageBitmap() }
        .getOrNull()
}

private fun WardenError.disguiseErrorText(): String = when (this) {
    WardenError.MissingKey -> "缺少密钥，请先在首页设置密钥"
    is WardenError.Native -> message
    is WardenError.Parse -> "返回数据无法解析：$message"
}
