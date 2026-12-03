# Changelog

本文件记录 SKRoot Warden 的发布版本。发布 workflow 会按 tag 提取对应段落作为 GitHub Release 说明。

## [Unreleased]

## [0.2.0-beta.3] - 2026-12-03

### Added

- 设置页新增「检查更新」，从 GitHub Releases 检查并显示版本、说明与安装包大小。
- 更新 APK 下载后校验包名、versionCode、签名证书与可选 SHA-256，校验通过后交给系统安装器。
- 新增 GitHub Release workflow：tag 与 `app/version.properties` 一致时构建签名 Release 并上传 APK、SHA-256 与 CHANGELOG 说明。
- 伪装副本使用稳定 RSA 签名身份，并支持从官方 Release 重新包装后原地更新，保留包名、图标与数据。

### Changed

- 伪装副本安装后会把更新签名身份写入副本私有目录，后续副本可以自行检查并安装更新。
- 旧版本生成的伪装副本没有稳定签名身份；升级到本版本后无法原地更新，需要重新生成伪装副本。

### Fixed

- 修复 Release 构建未声明安装 APK 权限的问题。

## [0.2.0-beta.2] - 2026-12-01

### Added

- 首页状态机、加密 Root key 存储与设置页重构。
- 四标签页、授权页、模块页、日志页与伪装自身页面。
