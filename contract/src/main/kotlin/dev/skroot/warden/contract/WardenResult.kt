package dev.skroot.warden.contract

/** 所有 Port 调用的统一返回类型；错误只分三类，UI 只按类型分支。 */
sealed interface WardenResult<out T> {
    data class Success<out T>(val value: T) : WardenResult<T>
    data class Failure(val error: WardenError) : WardenResult<Nothing>
}

sealed interface WardenError {
    /** 未设置 root key（或已失效），需要走 onboarding。 */
    data object MissingKey : WardenError

    /** native/JNI 调用抛异常。 */
    data class Native(val message: String) : WardenError

    /** SDK 返回的 JSON 结构与预期不符。 */
    data class Parse(val message: String) : WardenError
}

inline fun <T, R> WardenResult<T>.map(transform: (T) -> R): WardenResult<R> = when (this) {
    is WardenResult.Success -> WardenResult.Success(transform(value))
    is WardenResult.Failure -> this
}

inline fun <T> WardenResult<T>.onSuccess(action: (T) -> Unit): WardenResult<T> {
    if (this is WardenResult.Success) action(value)
    return this
}

inline fun <T> WardenResult<T>.onFailure(action: (WardenError) -> Unit): WardenResult<T> {
    if (this is WardenResult.Failure) action(error)
    return this
}

fun <T> WardenResult<T>.getOrNull(): T? = (this as? WardenResult.Success)?.value
