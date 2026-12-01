package dev.skroot.warden.core.support

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** SDK 返回值的线上结构；只在这里出现，不进入 contract。 */

@Serializable
internal data class SuRowDto(
    @SerialName("app_package_name") val packageName: String = "",
)

@Serializable
internal data class ModuleDescDto(
    val name: String = "",
    val ver: String = "",
    val desc: String = "",
    val author: String = "",
    val id32: String = "",
    @SerialName("update_json") val updateJson: String = "",
    @SerialName("web_ui") val supportsWebUi: Boolean = false,
    @SerialName("min_sdk_ver") val minSdkVersion: String = "",
)

@Serializable
internal data class ModuleRowDto(
    val desc: ModuleDescDto = ModuleDescDto(),
    val state: String = "",
)

@Serializable
internal data class SystemStatusDto(
    val selinux: Int? = null,
    val seccomp: Int? = null,
    val adb: Boolean = false,
)
