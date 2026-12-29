# Changelog

All notable changes to Scanner will be documented in this file.

The format is based on Keep a Changelog.

## [Unreleased]

### Added

- 识别成功反馈：结果出现时触发系统确认触感与短提示音（提示音初始化失败时静默忽略，不影响结果展示）。
- 权限引导页新增「权限说明」卡片，分项介绍实时扫码、相册选图与完全离线，并在底部展示隐私徽标。
- 手电筒开启 60 秒后自动关闭并提示，手动关闭、识别结果、相机断开或重试时取消旧定时。
- 扫描设置面板：可切换扫描帧分辨率（540p / 720p / 1080p）、识别间隔与取景裁切比例，参数越界自动钳制并本机持久化，修改后立即生效。
- 双指捏合变焦与点击画面对焦 / 测光，并显示当前变焦倍率胶囊。
- 连续扫码模式：识别结果以轻提示横幅展示，停留约 1.8 秒后自动回到取景并恢复手电筒。
- 扫描历史：本机保存最近 30 条记录并自动去重，顶部历史入口支持回看与清空，历史打开的结果不触发连续扫码倒计时。
- 一图多码识别与选择：相册图片识别到多个码时暂停取景并弹出选择面板，选定后写入历史，关闭面板恢复取景与手电筒状态。
- Wi-Fi 码解析与快捷动作：展示网络名称、密码与加密方式，支持一键复制密码与跳转系统 Wi-Fi 面板，不申请额外权限。
- 联系人、电话、短信、邮箱码快捷动作：解析 vCard / TEL / SMSTO / MAILTO 与纯邮箱，展示结构化信息卡片，并通过系统 Intent 保存联系人、跳转拨号盘、预填短信与邮件。
- 横屏、平板与折叠屏适配：移除竖屏锁定，相机控制器全局共享以支持配置变更后重新绑定；权限页与结果页居中限宽 560dp，低高度横屏取景页启用紧凑布局。
- 系统分享面板收图：支持 ACTION_SEND image/* 接收图片并直接识别，结果页或选择面板打开时自动收起后识别。
- 桌面快捷方式与 2x1 桌面小组件：长按应用图标可直达「开始扫码」「相册识图」，小组件主体打开扫一扫、右侧按钮直达相册识图。

### Changed

- 界面视觉与动效按 ZenKit v2 标准升级：补充满色板语义层次（顶部暖色晕染背景、强调文字色、渐变端点、危险色前景、轨道与 Snackbar 配色）与圆角 / 字体层级；权限页与结果页改为分层光晕徽标、圆角卡片、渐变胶囊按钮、卡片式快捷操作与错峰入场；取景页新增状态胶囊、预览淡入、提示胶囊、底栏渐变衬底以及控件按压回弹、水波纹和轻触感；结果页转场、图片识别加载遮罩与加载条、相机错误卡片和 Snackbar 统一使用配色与转场。
- 冷启动窗口背景按浅色 / 深色分别使用 `#E3E4E6` / `#1E1E20`，与 Compose 页面背景衔接。
- 启动图标接入 `zenkit-app-icons-v2` 的 `scanner` 正式资产（松针绿 #4E9A3A，取景四角 + 扫描横线）：432×432 自适应前景 / 背景 PNG、五档密度 `ic_launcher.png` / `ic_launcher_round.png` 兜底与 `mipmap-anydpi-v26` 配置，移除原矢量图标；图标包未提供 monochrome 层，未接入 API 33+ 主题图标。
- `MainActivity` 改为 `singleTop` 并新增分享收图入口；新增快捷方式、小组件与对应文案资源，合并权限仍仅保留 `CAMERA`。
- 纯逻辑层单元测试扩充至 80 个：补充扫描设置归一化与持久化、联系人 / 短信 / 邮箱边界、Wi-Fi 与历史编码容错、帧步长与裁切边界、码制映射与解码器尺寸校验等用例。
- 新增 `docs/ACCEPTANCE.md`，按安装冷启、权限、取景扫码、手电筒、相册与分享、结果动作、连续扫码、设置与历史、快捷方式与小组件、深浅色兼容、回归底线 11 个场景整理真机 / 模拟器验收步骤与测试素材清单。

### Fixed

- 关闭结果页后恢复识别前的手电筒状态（仅在相机仍可用且带闪光灯时恢复，结果展示期间忽略手电筒切换）。
- 相机重试前同步清除引擎内的旧手电筒请求，避免重试绑定相机时按旧请求意外点亮；重试后状态与界面保持一致。
- 相册识图与系统分享图片识别展示结果后不再清除相机不可用提示，关闭结果页后错误卡片仍保留，仅在重试或相机重新绑定成功时清除。
- 结果页或一图多码选择面板打开时，点击桌面快捷方式 / 小组件的「扫一扫」会自动收起并回到取景。
- 扫描设置裁切比例遇到 `NaN` / `Infinite` 异常值时回退默认值，避免取景裁切尺寸异常导致整帧无法解码。
- 联系人 vCard 与电话码统一忽略大小写剥离 `tel:` 前缀；vCard 文本反转义改为单遍处理，修正 `\\n` 被误解析为换行的问题并保留未知转义。
- 连续扫码模式下从历史列表打开记录展示完整结果页与快捷动作，不再显示不会自动关闭的「即将继续扫码」轻提示；结果是否使用连续轻提示改由界面状态显式记录。
- 共享相机控制器在页面销毁时重置会话状态（手电筒请求、变焦倍率与扫描开关），避免重新打开页面时手电筒误亮、倍率残留或实时扫码不生效。
- 连续扫码轻提示期间相机断开仍按原定时自动收起；轻提示展示期间关闭连续扫码设置会转为完整结果页，不再停留在不会自动消失的轻提示。
- 打开扫描设置或历史面板时暂停实时扫描并忽略扫码回调，收起面板后恢复，避免面板操作期间被意外弹出的结果打断。

## [0.0.1] - 2026-12-29

### 变更

- 套件统一发布：版本号统一为 `0.0.1`（`VERSION_NAME=0.0.1`，`VERSION_CODE=1`），与 ZenKit 其余 App 对齐。
- 包名 / `applicationId` 未改动，功能与代码逻辑无变更。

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
