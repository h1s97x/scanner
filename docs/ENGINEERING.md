# 工程化基线（Scanner）

更新于 2026-12-30。记录本仓 CI、测试、覆盖率与静态检查的现状，作为后续趋势对比的基线。

构建环境：Gradle `9.8.2`、AGP `9.4.1`、Kotlin `2.4.21`、JVM `17`。

## CI（CNB）

`.cnb.yml` 在 `main.push` 下沿用原有作业，并包含 `build-and-test` 与 `sync-to-github` 流水线。

- 构建环境：`ci/android.Dockerfile`（`eclipse-temurin:17-jdk-jammy` + Android cmdline-tools + `platforms;android-36`、`build-tools;36.0.0`、`platform-tools`），由 CNB 的 `docker.build` 构建并缓存。
- 公共库：通过 JitPack 坐标 `com.github.h1s97x:common:v0.1.0` 解析（`settings.gradle.kts` 中 JitPack 仓库置于首位且仅匹配该 group，腾讯镜像排除该 group），流水线不克隆 `zenkit-common`。本地如需源码联调，仍可通过 `-PzenkitCommonPath=<zenkit-common 目录>` 走 composite build。
- 命令：

  ```bash
  chmod +x ./gradlew
  ./gradlew :app:testDebugUnitTest :app:assembleDebug :app:ktlintCheck \
    --no-daemon --console=plain
  ```

- Gradle 缓存：声明 `gradle:/root/.gradle:copy-on-write` 数据卷。

## 本地基线（2026-12-30）

- `:app:testDebugUnitTest`：11 个测试类、87 项单元测试全部通过（0 失败 / 0 错误 / 0 跳过）。
- `:app:assembleDebug`：构建成功，产物 `app/build/outputs/apk/debug/app-debug.apk`。
- `:app:ktlintCheck`：主源码、单测源码与 Kotlin 脚本均通过，0 项告警。
- 本地命令：`./gradlew :app:testDebugUnitTest :app:assembleDebug :app:ktlintCheck`（未运行 `gradlew --stop`）。

## 覆盖率（Kover）

- 已接入 Kover Gradle 插件 `0.9.11`（`org.jetbrains.kotlinx.kover`）：版本写在 `gradle/libs.versions.toml`，根 `build.gradle.kts` 声明 `apply false`，`app/build.gradle.kts` 应用插件。
- 首次解析需要联网，之后可复用 Gradle 缓存；已验证与当前 Gradle `9.8.2` / Kotlin `2.4.21` / AGP `9.4.1` 兼容。
- 生成报告：

  ```bash
  ./gradlew :app:koverHtmlReportDebug :app:koverXmlReportDebug
  ```

  报告位置：`app/build/reports/kover/htmlDebug/index.html`、`app/build/reports/kover/reportDebug.xml`。报告任务会自动触发该构建变体的单元测试。
- 基线（2026-12-30，`:app` debug 变体，87 项 JVM 单元测试）：

  | 指标 | 已覆盖 / 总数 | 覆盖率 |
  | --- | --- | --- |
  | 行（LINE） | 591 / 3381 | 17.48% |
  | 指令（INSTRUCTION） | 4683 / 29354 | 15.95% |
  | 分支（BRANCH） | 444 / 1359 | 32.67% |
  | 方法（METHOD） | 115 / 415 | 27.71% |
  | 类（CLASS） | 33 / 71 | 46.48% |

- 说明：当前只统计本地 JVM 单元测试（不含 `androidTest` / 真机插桩测试），统计范围包含 Compose UI、生成的 `BuildConfig` 等；本基线用于后续趋势对比，暂未配置 `koverVerify` 门禁阈值。
- 2026-12-30 补充一轮纯 JVM 边界单测（`ScannerViewModel` 一图多码空/单条结果分支、无闪光灯重新绑定关闭手电筒并取消超时、已完成任务迟到回调保护、`onCleared` 清理任务与释放相机、默认内存存储装配；`ContactInfo` 主电话/主邮箱与重复字段取首条；`ContactActionParser` 短信分支与空白正文；`CoroutineScanScheduler` 延时执行与取消），行覆盖率由 17.04% 提升至 17.48%。剩余未覆盖行几乎全部位于 Compose 界面、依赖 `Context`/`SharedPreferences`/`CameraX`/`ZXing` 的实现与 `ScannerViewModel` 中依赖主线程作用域与 `ViewModelProvider.Factory` 的装配代码，纯 JVM 单测无法触达；如需继续提升需引入 Robolectric 或仪器化测试。

## 静态检查（ktlint）

- 已接入 ktlint Gradle 插件 `15.0.1`（`org.jlleitschuh.gradle.ktlint`，使用插件默认 ktlint `1.5.0`）：版本写在 `gradle/libs.versions.toml`，根 `build.gradle.kts` 声明 `apply false`，`app/build.gradle.kts` 应用插件；未额外接入 detekt。
- 配置（根 `.editorconfig`）：采用 `ktlint_code_style = intellij_idea` 对齐现有写法；`ktlint_function_naming_ignore_when_annotated_with = Composable` 允许 Compose 组件首字母大写；关闭 6 条换行类规则（`argument-list-wrapping`、`class-signature`、`comment-wrapping`、`condition-wrapping`、`function-signature`、`multiline-if-else`），其余规则全部启用。
- 为通过检查只做了不改变语义的格式化修正：7 个文件的缩进/换行、import 排序与枚举分号位置（如 `ScanFormat`）自动格式化，无逻辑改动。
- 当前基线：`./gradlew :app:ktlintCheck` **0 项告警**；已纳入 CNB 的 `build-and-test` 流水线。
- 后续可逐步开启上述关闭的规则并在 CI 中收紧，不建议使用 `ignoreFailures` 掩盖新告警。
