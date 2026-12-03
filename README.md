<div align="center">

<img src="docs/icon.png" width="128" alt="SKRoot Warden icon">

# SKRoot Warden

**SKRoot 第三方 Android 管理器**

Miuix 风格重构 · 只做状态展示与 SDK 调用 · 不自行实现 Root / PTY / hook

<br>

<p align="center"><a href="https://github.com/moxisuki/skroot-warden/actions/workflows/android-ci.yml"><img src="https://github.com/moxisuki/skroot-warden/actions/workflows/android-ci.yml/badge.svg?branch=main" alt="Android CI"></a>&nbsp;<img src="https://img.shields.io/badge/上游%20SKRoot-4.7.1-5B8DEF" alt="SKRoot 4.7.1">&nbsp;<img src="https://img.shields.io/badge/Android-26%2B-3DDC84" alt="Android 26+"></p>

</div>

---

## 简介

SKRoot Warden 用来管理 SKRoot 环境、授权和模块。

管理器本身只作为上游 SDK 的调用端，不额外暴露可检测的 Root 能力。

## 功能

| 模块 | 能力 |
| --- | --- |
| 环境 | 检测状态与版本、安装/卸载、热加载、重启 Zygote |
| 密钥 | 设置、校验、加密保存 Root key |
| 授权 | 查看、添加、移除 su 授权应用 |
| 模块 | 列表、安装/卸载、模块信息、打开 WebUI |
| 伪装 | 按目标应用生成并安装伪装副本 |
| 设置 | 开机失败保护、ADB、主题、日志 |
| 诊断 | SELinux、Seccomp、ADB 与基础能力测试 |

## 兼容

- 当前适配上游：**SKRoot SDK 4.7.1**
- 应用版本：**0.2.0-beta.3**
- 架构：**arm64-v8a**
- 使用前需已安装并运行 SKRoot 环境，并持有有效 Root key

## 构建

要求：JDK 21、Android SDK、Android NDK `27.3.13750724`。

```bash
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
```

产物：

```text
app/build/outputs/apk/debug/app-debug.apk
app/build/outputs/apk/release/app-release.apk
```

CI 将 debug 和 release 分别上传为 `warden-debug`、`warden-release` 两个 artifact。

## 发布与自更新

自更新从 GitHub Releases 读取 `warden-release.apk`，下载后校验包名、versionCode、签名证书与可选 SHA-256，再交给系统安装器。

发布流程：

1. 更新 `app/version.properties` 的 `VERSION_NAME` / `VERSION_CODE`。
2. 在 `CHANGELOG.md` 增加对应版本段落。
3. 创建并推送与 `VERSION_NAME` 一致的 tag，例如 `v0.2.0-beta.3`。
4. `.github/workflows/release.yml` 构建签名 Release，上传 APK、`sha256` 和 CHANGELOG 段落。

伪装副本会使用稳定签名身份生成；安装后签名字节写入副本私有目录，因此新副本可以原地更新。旧版本生成的副本没有这份身份，需要重新生成。

## 结构

```text
:app                 应用入口、导航、主题
:contract            Port 接口与领域模型
:core                SDK/JNI 适配、Root key、自更新、伪装签名、Hilt 绑定
:designsystem        Compose / Miuix 设计组件
:feature:home        首页与环境状态
:feature:su          su 授权管理
:feature:module      模块安装与管理
:feature:settings    设置、主题、日志、伪装
:platform:upstream   上游 SKRoot SDK
:platform:apksig     APK 签名
```

## 上游

[abcz316/SKRoot-linuxKernelRoot](https://github.com/abcz316/SKRoot-linuxKernelRoot)

上游以 `git submodule` 引用，固定在 `upstream/`；构建时由 `:platform:upstream` 编译其 SDK 与签名组件。

克隆使用 `git clone --recurse-submodules`；已有仓库执行 `git submodule update --init --recursive`。

> 本项目不是 SKRoot 官方客户端。
