package dev.skroot.warden

import android.app.Activity
import android.content.Intent
import android.os.Bundle

/**
 * 稳定的 launcher 入口，也是伪装副本要改名的目标类。
 *
 * 真正的 MainActivity 带 Hilt，Hilt 生成类与其必须留在同一包内；
 * 如果直接重命名 MainActivity 到目标应用包，Hilt 生成类的包私有构造会崩溃。
 * 因此只重命名这个无 Hilt 的入口，再显式启动 MainActivity。
 */
class LaunchProxyActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}
