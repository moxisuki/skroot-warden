package dev.skroot.warden.core.di

import dev.skroot.warden.contract.port.RootKeyProvider
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 进程内 root key 持有者。onboarding 验证通过后写入，登出时清空。
 * 持久化（Keystore 加密存储）由 app 层的仓储实现，此处只负责运行期传递。
 */
@Singleton
class RootKeyHolder @Inject constructor() : RootKeyProvider {

    @Volatile
    private var key: String? = null

    override fun currentKey(): String? = key

    fun set(value: String?) {
        key = value?.takeIf { it.isNotEmpty() }
    }

    fun clear() {
        key = null
    }
}
