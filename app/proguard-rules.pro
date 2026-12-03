# JNI 入口不可混淆：native 符号由类名/方法名生成
-keep class com.linux.permissionmanager.bridge.NativeBridge { *; }

# 更新检查通过反射读取构建版本，避免伪装副本使用目标应用的 versionName。
-keep class dev.skroot.warden.BuildConfig { *; }
