# ZenKit 扫一扫（ZenKit Scanner）

面向国内使用习惯的 Android 原生扫码应用，全简体中文界面，纯本地运行：不联网、无账号、无广告、无统计，是 ZenKit 中文化工具套件的一员。

> 当前状态：**MVP（1.0.0）**。JVM 单元测试 30 个全部通过，`:app:assembleDebug` 构建成功；共享主模拟器在本轮被其他会话持续占用，未能完成设备实测，未验项见「已知限制与未完成项」。

## 功能（MVP，对标 ColorOS 17 系统扫一扫）

- **相机扫码**：CameraX `Preview` + `ImageAnalysis`，优先后置摄像头（无后置时回退前置）；分析 `YUV_420_888` 的 Y 平面，按旋转角纠正方向后只裁取画面中心 82% 的方形取景区域，约 180ms 解码一帧；识别到结果后立即暂停扫描并关闭手电筒。
- **本地识别**：ZXing core `MultiFormatReader`，支持二维码与一维码：QR Code、Aztec、Data Matrix、PDF417、Code 128、Code 39、Code 93、EAN-13、EAN-8、UPC-A、UPC-E、ITF、Codabar、RSS-14；`HybridBinarizer` 未命中时改用 `GlobalHistogramBinarizer` 兜底；UTF-8 字符集；不依赖 Google Play 服务、不联网。
- **取景界面**：全屏相机预览 + 取景框（暗色遮罩挖空 24dp 圆角框、四角橙色括号、上下往返扫描线与渐变拖尾光晕）；顶部标题与说明；框下实时提示（正在打开相机 / 放入框内自动识别）；底部「相册」「手电筒」圆形控制按钮；手电筒仅在相机就绪且设备有闪光灯时可用；相机不可用时显示错误卡片，可重试或从相册选图。
- **相册选图**：系统照片选择器（`PickVisualMedia`，无需存储权限）；最长边降采样到 2048 以内，在 IO 线程依次尝试 0° / 90° / 270° / 180° 旋转后识别；API 28+ 用 `ImageDecoder`（自动处理 EXIF 方向），API 26/27 用 `BitmapFactory` + `ExifInterface` 旋转；识别中显示遮罩，未识别或失败用 Snackbar 提示。
- **结果页**：显示「码制 · 内容类型」徽标与可选中文本的识别内容卡片；快捷操作：复制到剪贴板、打开链接（仅当内容是合法的 http/https 链接）、分享（系统分享面板）；「继续扫描」或系统返回键关闭结果页并恢复扫描。
- **内容分类**：网页链接、Wi-Fi 配置（`WIFI:` 前缀）、联系人（`BEGIN:VCARD`）、邮箱（`MAILTO:` 或邮箱格式）、电话（`TEL:`）、短信（`SMSTO:` / `SMS:`）、普通文本；非网页链接不提供「打开链接」。
- **权限引导**：首次启动展示说明页并申请 `CAMERA` 权限；拒绝后按钮变为「重新授权」并引导前往系统设置；从系统设置返回前台自动复查权限；未授权时也可直接从相册选图。
- **主题与视觉**：基于 `zenkit-common` 的 `ZenKitTheme` 扩展 `ScannerPalette` / `ScannerShapes` / `ScannerTypography`，强调橙与浅 / 深两套色板映射到 Material 3 `ColorScheme`，界面深浅色跟随系统；取景页固定深色以突出预览画面；图标全部自绘（`ScannerIcons`），不引入 material-icons。
- **应用图标**：已接入 ZenKit v2 图标包 `scanner`（松针绿 #4E9A3A，取景四角 + 扫描横线）：432×432 自适应前景 / 背景 PNG（`mipmap-xxxhdpi`）+ 五档密度传统 `ic_launcher.png` / `ic_launcher_round.png` 兜底 + `mipmap-anydpi-v26` 自适应配置，Manifest 使用 `@mipmap/ic_launcher` / `@mipmap/ic_launcher_round`；图标包未提供 monochrome 单色层，未接入 API 33+ 主题图标。

## 技术栈

- Kotlin 2.4.21 + Jetpack Compose + Material 3
- AGP 9.4.1（内置 Kotlin）+ Gradle 9.8.2，Java 17 兼容，JDK 22 构建
- minSdk 26 / targetSdk 36 / compileSdk 36
- CameraX 1.6.2（camera-core / camera-camera2 / camera-lifecycle / camera-view）
- ZXing core 3.5.3（仅核心解码库）
- 共享设计系统：`com.zenkit:common`（不修改共享库，通过 `-PzenkitCommonPath` 以组合构建引用本地源码）

## 模块与目录

```text
app/src/main/kotlin/com/zenkit/scanner/
  domain/     纯 Kotlin 业务逻辑（无 Android 依赖，可 JVM 单测）：
              ScanFormat、ScanContentType、ScanContentClassifier、ScanResult、
              PermissionPolicy、LuminanceFrame
  data/       ZxingDecoder（亮度帧 / ARGB 像素解码）、ImageScanner 与 AndroidImageScanner
              （相册图片读取、降采样、旋转重试）、AppContainer
  camera/     ScanCameraController 接口、CameraXScanController（预览 + 分析 + 手电筒）、
              CameraScanAnalyzer（Y 平面取帧、旋转裁切、限频解码）
  ui/         ScannerViewModel + ScannerUiState、ScannerApp（权限 / 结果页 / 加载遮罩 / Snackbar）、
              ScannerScreen（预览、取景框与扫描动画）、ResultScreen、PermissionScreen
  ui/components/ ScannerIcons（自绘矢量图标）
  ui/theme/   ScannerTheme（调色板、形状、字体、深浅色）
  MainActivity.kt / ScannerApplication.kt
app/src/main/res/
  values/strings.xml、values/themes.xml
  mipmap-xxxhdpi/ic_launcher_background.png、ic_launcher_foreground.png（ZenKit v2 自适应前景 / 背景层，432×432）
  mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher.png、ic_launcher_round.png（五档密度传统图标兜底）
  mipmap-anydpi-v26/ic_launcher.xml、ic_launcher_round.xml（Adaptive Icon，引用 @mipmap 前景 / 背景层）
app/src/test/java/com/zenkit/scanner/
  data/       ZxingDecoderTest（中文 URL 二维码、ARGB 像素与 90° 旋转、Code 128、空白帧）
  domain/     LuminanceFrameTest、PermissionPolicyTest、ScanContentClassifierTest、ScanFormatTest
  ui/         ScannerViewModelTest（相机回调、手电筒、结果去重、相册识别、异常与提示）
```

设计要点：

- `domain/` 不依赖 Android；`ScannerViewModel` 只依赖 `ScanCameraController` 与 `ImageScanner` 抽象，构造时可注入协程作用域，在 JVM 上同步驱动测试。
- 解码在单线程 Executor 上执行，命中后切回主线程并校验 `attached` 与扫描开关，避免结果页打开后继续回调或回调到已释放的界面。
- 亮度帧只取 Y 平面并按 `rowStride` / `pixelStride` 搬运，旋转与中心裁切由纯 Kotlin 的 `LuminanceFrame` 完成，便于 JVM 单测。
- 相册识别不依赖存储权限：`PickVisualMedia` 返回 Uri，按最长边降采样后解码；OOM、无法读取、其他异常分别转成中文提示。
- 只有严格通过 `URI` 校验的 http/https 链接才允许调用浏览器打开，避免把任意文本当作 URL。
- 主题：`ZenKitTheme` 之外提供 `ScannerPalette`（背景、卡片、文字、次文字、强调橙、柔和强调底、危险色、遮罩、发丝线等）+ `ScannerShapes` / `ScannerTypography`，通过 `CompositionLocal` 下发；取景页使用独立的黑色背景与固定白字配色。

## 构建与测试

环境要求：JDK 17+（本机使用 JDK 22）、Android SDK（compileSdk 36）。本机离线开发，需要本地 `zenkit-common` 源码：

```bash
# 单元测试
./gradlew :app:testDebugUnitTest -PzenkitCommonPath=F:/code/h1s97x/zenkit-common --console=plain

# 构建 debug APK（产物：app/build/outputs/apk/debug/app-debug.apk）
./gradlew :app:assembleDebug -PzenkitCommonPath=F:/code/h1s97x/zenkit-common --console=plain
```

- 联网环境下可去掉 `-PzenkitCommonPath`（`settings.gradle.kts` 在未传入时解析仓库中的 `com.zenkit:common`）。
- C 盘紧张时可指定 `GRADLE_USER_HOME=F:/gradle` 复用已有依赖缓存。

## 权限说明

| 权限 | 用途 |
| --- | --- |
| `CAMERA` | 相机预览与扫码；用户拒绝后仍可从相册选图 |

APK 清单已用 `aapt2 dump badging` 校验：仅申请 `CAMERA` 与应用自用的签名级权限 `com.zenkit.scanner.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`（AndroidX Core 自动生成），**不包含 `INTERNET`，也不包含 `ACCESS_NETWORK_STATE`**。CameraX 依赖链带入的 `media3-common` 会在合并清单时加入 `ACCESS_NETWORK_STATE`，应用未使用该能力，已在 `AndroidManifest.xml` 中通过 `tools:node="remove"` 移除。相册选图走系统照片选择器，无需存储权限。

## 隐私说明

- 纯本地：无网络权限、无账号、无云同步、无统计、无广告或分析 SDK。
- 相机预览帧与相册图片只在本机内存中解码，不保存、不上传；应用不写入本地数据文件或 SharedPreferences，也不申请存储权限。

## 已知限制与未完成项

- **模拟器实测未完成**：唯一的共享主模拟器（`CnbPocket_API36`）在本轮被其他会话持续占用（`emulator` 锁一直未释放），按资源协调规则未抢占。以下均未在设备上实机验证，仅通过编译与 JVM 单测覆盖：权限引导页与拒绝后前往系统设置、CameraX 预览与取景框扫描动画、手电筒、相册选图识别、结果页复制 / 打开链接 / 分享、深浅色界面与系统深色切换、进程重建后的权限与页面恢复。
- 扫描成功无声音或震动反馈；手电筒在结果页关闭后不会自动恢复；没有连续扫码模式，每次识别后需点「继续扫描」或返回。
- Wi-Fi、联系人、邮箱、电话、短信等码仅展示原始文本并可复制 / 分享，不能一键连接 Wi-Fi、保存联系人、发邮件、拨号或发短信；不查询商品条码信息。
- 仅支持竖屏（Activity 固定 portrait），未针对横屏、平板、折叠屏做布局适配。
- 未实现 OCR 文字识别、一图多码选择、扫描历史、桌面快捷方式 / 小组件、英文界面。
- 相机分析帧固定请求 1280×720、只解码中心 82% 区域、约 180ms 限频；小码、远距离或强反光场景可能需要靠近一些；不支持双指变焦。
- 相册识别在 API 26/27 的 `ExifInterface` 旋转分支仅通过编译，未实机验证；超大分辨率图片已按 2048 降采样，但仍可能解码失败并给出提示。
- 依赖链带入的 `media3-common`（来自 CameraX）未被应用使用；已移除其合并的网络状态权限，后续升级 CameraX 时需重新用 `aapt2` 核对合并权限。
- 真机验证未做：不同厂商相机对 CameraX 的兼容性、闪光灯行为、相册图片方向与色彩空间差异。

## 相关文档

- 变更记录：`CHANGELOG.md`
- 待办与降级项：`TODO.md`
- 许可证：`LICENSE`（Apache License 2.0）
