# JNI 入口不可混淆：native 符号由类名/方法名生成
-keep class com.linux.permissionmanager.bridge.NativeBridge { *; }
