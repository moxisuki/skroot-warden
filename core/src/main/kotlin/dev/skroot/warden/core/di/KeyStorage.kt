package dev.skroot.warden.core.di

/** root key 的持久化存储；实现负责加密与擦除，读失败按「未设置」处理。 */
interface KeyStorage {
    fun read(): String?
    fun write(key: String?)
}
