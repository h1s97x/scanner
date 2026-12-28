# Changelog

All notable changes to ZenKit Scanner will be documented in this file.

The format is based on Keep a Changelog.

## [Unreleased]

### Changed

- 启动图标接入 `zenkit-app-icons-v2` 的 `scanner` 正式资产（松针绿 #4E9A3A，取景四角 + 扫描横线）：432×432 自适应前景 / 背景 PNG、五档密度 `ic_launcher.png` / `ic_launcher_round.png` 兜底与 `mipmap-anydpi-v26` 配置，移除原矢量图标；图标包未提供 monochrome 层，未接入 API 33+ 主题图标。

## [1.0.0] - 2026-12-28

### Added

- Android 原生工程骨架：单 `:app` 模块 + 纯 Kotlin `domain/` 包，Kotlin 2.4.21 / AGP 9.4.1 / Gradle 9.8.2，minSdk 26 / targetSdk 36，接入 `zenkit-common` 共享设计系统。
- 领域层与单元测试：`ScanFormat`（14 种二维码 / 条形码码制与中文名）、`ScanContentType`、`ScanContentClassifier`（网页链接 / Wi-Fi / 联系人 / 邮箱 / 电话 / 短信 / 文本分类与严格的 http/https 校验）、`ScanResult`、`PermissionPolicy`、`LuminanceFrame`（旋转、中心裁切、Y 平面搬运）。
- 数据层：`ZxingDecoder`（ZXing core 本地解码，Hybrid + 全局直方图双二值化策略，支持亮度帧与 ARGB 像素）、`ImageScanner` / `AndroidImageScanner`（相册图片降采样、EXIF 方向、0/90/270/180 度旋转重试、中文错误提示）、`AppContainer`。
- 相机层：`ScanCameraController` 抽象、`CameraXScanController`（Preview + ImageAnalysis，后置优先、无后置回退前置、手电筒控制、错误回调与重试）、`CameraScanAnalyzer`（Y 平面取帧、按旋转角纠正、中心区域裁切、约 180ms 限频）。
- 界面层：`MainActivity`、`ScannerApplication`、`ScannerViewModel` / `ScannerUiState`、`ScannerScreen`（全屏预览、取景框、暗色遮罩、四角橙色括号、往返扫描线与拖尾光晕、相册 / 手电筒控制、相机不可用卡片）、`ResultScreen`（内容卡片、徽标、复制 / 打开链接 / 分享 / 继续扫描）、`PermissionScreen`（权限申请、拒绝后引导到系统设置）、`ScannerApp`（权限闸门、系统照片选择器、识别中遮罩、Snackbar、返回键处理）。
- 主题与图标：`ScannerTheme`（浅 / 深双色板、圆角与字体层级，跟随系统深浅色）、自绘 `ScannerIcons`（返回、关闭、对勾、扫描、闪光灯开 / 关、相册、复制、打开链接、分享）。
- 中文文档：`README.md`、`CHANGELOG.md`、`TODO.md`、`LICENSE`（Apache License 2.0）。
- 单元测试 30 个（`ZxingDecoderTest`、`LuminanceFrameTest`、`PermissionPolicyTest`、`ScanContentClassifierTest`、`ScanFormatTest`、`ScannerViewModelTest`），全部通过。

### Changed

- 应用图标为简洁的占位自适应图标（ZenKit 图标包暂无 `scanner`），待正式图标就绪后替换。
- `AndroidManifest.xml` 通过 `tools:node="remove"` 移除 CameraX 依赖链中 `media3-common` 合并带入的 `ACCESS_NETWORK_STATE` 权限，APK 仅保留 `CAMERA` 与应用自用的签名级权限。
