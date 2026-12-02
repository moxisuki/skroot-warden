package dev.skroot.warden.core.support

import dev.skroot.warden.contract.WardenError
import dev.skroot.warden.contract.WardenResult
import dev.skroot.warden.contract.model.CommandReport
import dev.skroot.warden.contract.port.RootKeyProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.net.URLDecoder

internal val WardenJson = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
}

/** SDK 会把字符串字段做 URL 编码，解码失败时保留原值而不是丢数据。 */
internal fun decodeComponent(value: String): String = try {
    URLDecoder.decode(value, "UTF-8")
} catch (_: Exception) {
    value
}

/**
 * native 调用统一入口：取 key、切 IO，并把异常映射为 WardenResult；
 * CancellationException 必须继续抛出，不能被当作业务失败。
 * 注意：SDK 的 JNI 方法是同步阻塞调用（上游在主线程直接调用）。
 */
internal suspend fun <T> nativeCall(
    keys: RootKeyProvider,
    block: (String) -> T?,
): WardenResult<T> = withContext(Dispatchers.IO) {
    val key = keys.currentKey()?.takeIf { it.isNotEmpty() }
        ?: return@withContext WardenResult.Failure(WardenError.MissingKey)
    try {
        val value = block(key)
        if (value == null) {
            WardenResult.Failure(WardenError.Native("native returned null"))
        } else {
            WardenResult.Success(value)
        }
    } catch (c: CancellationException) {
        throw c
    } catch (t: Throwable) {
        WardenResult.Failure(WardenError.Native(t.message ?: t.javaClass.simpleName))
    }
}

/** SDK 约定：回执文本包含 "OK" 视为成功。 */
internal fun commandReport(message: String): CommandReport =
    CommandReport(message = message, succeeded = message.contains("OK"))

/** 不需要 root key 的 native 调用（如系统状态、SDK 版本）。 */
internal suspend fun <T> nativeCallKeyless(
    block: () -> T?,
): WardenResult<T> = withContext(Dispatchers.IO) {
    try {
        val value = block()
        if (value == null) {
            WardenResult.Failure(WardenError.Native("native returned null"))
        } else {
            WardenResult.Success(value)
        }
    } catch (c: CancellationException) {
        throw c
    } catch (t: Throwable) {
        WardenResult.Failure(WardenError.Native(t.message ?: t.javaClass.simpleName))
    }
}

/** 对成功结果做解析；解析异常转成 [WardenError.Parse]。 */
internal inline fun <T, R> WardenResult<T>.parse(block: (T) -> R): WardenResult<R> = when (this) {
    is WardenResult.Success -> try {
        WardenResult.Success(block(value))
    } catch (t: Throwable) {
        WardenResult.Failure(WardenError.Parse(t.message ?: t.javaClass.simpleName))
    }

    is WardenResult.Failure -> this
}
