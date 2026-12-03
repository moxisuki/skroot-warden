package dev.skroot.warden.core.di

import dev.skroot.warden.contract.port.RootKeyStore
import java.util.concurrent.CopyOnWriteArrayList
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 进程内 root key 持有者。onboarding 验证通过后写入，登出时清空。
 * 持久化（Keystore 加密存储）由 app 层的仓储实现，此处只负责运行期传递。
 */
@Singleton
class RootKeyHolder @Inject constructor(
    private val storage: KeyStorage,
) : RootKeyStore {

    @Volatile
    private var cached: String? = null

    @Volatile
    private var loaded = false

    private val observers = CopyOnWriteArrayList<(String?) -> Unit>()

    @Synchronized
    override fun currentKey(): String? {
        if (!loaded) {
            cached = storage.read()
            loaded = true
        }
        return cached?.takeIf { it.isNotEmpty() }
    }

    @Synchronized
    override fun setKey(key: String?) {
        val value = key?.takeIf { it.isNotEmpty() }
        cached = value
        loaded = true
        storage.write(value)
        notifyObservers(value)
    }

    @Synchronized
    override fun clearKey() {
        cached = null
        loaded = true
        storage.write(null)
        notifyObservers(null)
    }

    override fun observe(observer: (String?) -> Unit): AutoCloseable {
        observers.add(observer)
        return AutoCloseable { observers.remove(observer) }
    }

    private fun notifyObservers(value: String?) {
        observers.forEach { observer -> observer(value) }
    }
}
