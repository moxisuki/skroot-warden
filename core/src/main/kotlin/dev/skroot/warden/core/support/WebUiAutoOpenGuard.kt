package dev.skroot.warden.core.support

import android.content.Context
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import java.io.File

/**
 * SDK 的 webui_loader 在服务启动后会无条件执行 `popen("am start ...")`，
 * 自己打开一次系统浏览器。App 还要按用户偏好再打开一次，导致两个浏览器。
 *
 * 在 native 调用期间把 PATH 指向一个只含假 `am` 的目录：
 * loader 的 `am` 找不到真实命令，自动打开被抑制；调用结束后恢复 PATH。
 * 假 `am` 指向 /system/bin/true，不产生任何窗口。
 */
internal object WebUiAutoOpenGuard {

    private val lock = Any()

    fun <T> suppressSdkAutoOpen(context: Context, block: () -> T): T = synchronized(lock) {
        val fakeDir = File(context.noBackupFilesDir, "webui-bin")
        if (!fakeDir.exists() && !fakeDir.mkdirs()) return block()

        val fakeAm = File(fakeDir, "am")
        if (!fakeAm.exists()) {
            try {
                Os.symlink("/system/bin/true", fakeAm.absolutePath)
            } catch (e: ErrnoException) {
                if (e.errno != OsConstants.EEXIST) return block()
            } catch (_: SecurityException) {
                return block()
            }
        }

        val oldPath = Os.getenv("PATH") ?: ""
        return try {
            // 只给 fake dir：即使 loader 因 SELinux 无法访问该目录，
            // 也不会回退到真实 am，仍然不会打开第二个浏览器。
            Os.setenv("PATH", fakeDir.absolutePath, true)
            block()
        } catch (_: ErrnoException) {
            block()
        } finally {
            try {
                Os.setenv("PATH", oldPath, true)
            } catch (_: ErrnoException) {
            }
        }
    }
}
