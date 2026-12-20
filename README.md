# 时间追踪（TimeTracker）

[![License: MITNC-1.0](https://img.shields.io/badge/License-MITNC--1.0-red.svg)](LICENSE)

一款**完全离线**的 Android 时间记录应用，使用 Kotlin + Jetpack Compose 原生开发。支持「正计时」与「倒计时」两种模式，按项目统计今日 / 本周 / 本月 / 累计时长，并通过 CSV 与 Windows 端「时间追踪」交换数据。

> 当前版本：v1.2.0（versionCode 7）

## 功能

- **正计时**：可随时暂停 / 继续；每满「确认间隔」（默认 40 分钟）响铃并弹出确认弹窗，选择「继续计时」本段计入统计并开启下一段，选择「停止计时」或超时未确认则本段标为未确认。
- **倒计时**：自定义时 / 分 / 秒；到点响铃并提示完成、自动计入统计；中途停止时询问是否计入，超时未回答按未确认处理。
- **项目**：新增 / 编辑 / 删除项目，支持备注与预设颜色；删除时可选择保留或一并删除历史记录。
- **待确认区**：所有「未确认」记录以**红色高亮**集中展示在项目页（红色边框、红字、红色「未确认」标签），可逐条或批量「计入统计 / 丢弃」，确认后才计入统计。
- **统计**：总统计（今日 / 本周 / 本月 / 累计）与按项目占比；只统计已确认的记录，未确认记录单独展示、不混入。
- **外观**：全玻璃态视觉 + 实景照片背景（默认内置一张仰拍院子蓝花楹照片，铺满裁切并叠加柔和遮罩与细颗粒抖动噪点消除色阶）；支持白天 / 黑夜 / 跟随系统（默认跟随系统，自动与小米澎湃OS / MIUI 等系统深色模式保持同步），各页右上角提供日 / 月快捷切换按钮。
- **自定义玻璃背景**：在「设置 → 外观 → 玻璃背景图」点击「选择背景图」，通过系统文件选择器选一张自己的照片即可更换整个应用的背景，所有卡片、按钮、计时盘、导航仍保持玻璃质感；点击「恢复默认」随时回到内置的蓝花楹背景。
- **屏幕适配**：竖屏底部悬浮胶囊导航，横屏自动切换为左侧悬浮竖条导航；适配任意分辨率（已在 1200 × 2608 分辨率上验证）。
- **数据迁移**：CSV 手动导出到系统「下载」目录，手动选择 CSV 文件导入；导入按格式合并去重，不覆盖现有数据。
- **深色 / 浅色玻璃主题**：`ThemeMode` 三档（跟随系统 / 白天 / 黑夜），配色集中在 `ui/theme/Theme.kt`；深色「夜空磨砂」与浅色「清晨磨砂」两套玻璃配色均取自照片里的深色屋檐、晴空蓝与青绿叶片。

## 使用方法

1. 用 Android Studio 打开工程根目录，等待 Gradle 同步完成（需要 JDK 17，Android SDK 37）。
2. 运行到设备或执行 `gradlew :app:assembleDebug` 生成 `app/build/outputs/apk/debug/app-debug.apk` 并自行安装。
3. 首次打开后到「项目」页新建项目（或从 CSV 导入已有项目记录）。
4. 在「计时」页选择项目与模式，点击「开始」开始计时。
5. 正计时满确认间隔会响铃并弹出确认弹窗；务必在「弹窗确认时限」（默认 60 秒）内作答，否则本段会按未确认处理。
6. 到「项目」页的「待确认」区域对未确认记录做二次确认（计入统计 / 丢弃）。
7. 到「统计」页查看已确认时长的汇总与占比。
8. 到「设置」页调整确认间隔、弹窗确认时限、响铃开关与音量、外观主题，更换或恢复玻璃背景图，并执行 CSV 导出 / 导入。

## 规则说明

### 计时与确认

- **正计时**：每满一个「确认间隔」（默认 40 分钟 = 2400 秒）进入待确认状态并响铃：
  - 继续计时：本段按确认间隔时长计入统计（已确认），立即开始新的一段；
  - 停止计时：本段标为未确认；
  - 弹窗超时：自动停止，本段标为未确认。
- **倒计时**：到达设定时长时在前台响铃并弹出完成提示，按目标时长计入统计（已确认）；中途手动停止时弹出询问：
  - 计入统计：按已过时长记为已确认；
  - 不计入：记为未确认；
  - 弹窗超时：记为未确认。
- **暂停**：暂停期间不累计时长，确认周期同步暂停。
- **只在前台计时**：App 退到后台或被系统杀死后不累计后台时长、不响铃、不通知，也不使用前台服务。
- **重新进入时的判定**（退到后台 / 被杀后重进，以被杀前落库保存的开始时间为准）：
  - 正计时本段 ≤ 确认间隔：按「开始时间 → 当前时间」的实际时长直接记为**已确认**；
  - 正计时本段 > 确认间隔：按「开始时间 → 重新进入时间」的**完整实际时长**记录，状态为**未确认**（来源「离开超时」），需在待确认区二次确认后才计入；
  - 倒计时在离开期间已到点：按完整倒计时时长记录为**未确认**（来源「倒计时结束未确认」），不再自动当作已完成；
  - 倒计时未到点但超过确认间隔：按实际离开时长记为**未确认**（来源「离开超时」）；
  - 倒计时未到点且未超过确认间隔：按实际离开时长记为**已确认**（来源「离开后自动记录」）；
  - 暂停状态保持不变；弹窗等待状态在确认时限内保留弹窗，超时自动按未确认处理。
- **未确认记录的处理**：所有「未确认」记录不参与任何统计，并在项目页待确认区、最近记录、项目卡片「未确认 N」、统计页未确认卡片、计时页顶部提示条中统一以红色标出，直到用户选择「计入统计」或「丢弃」。

### CSV 格式

- 编码 UTF-8（带 BOM），换行 `\n`，表头固定为：

  ```text
  项目,模式,开始,结束,有效秒数,状态,来源
  ```

- 示例：`操作系统,倒计时,2026-12-06 21:45:26,2026-12-06 21:45:27,1.1,已确认,倒计时完成`
- 「模式」取值为 `正计时` / `倒计时`；「状态」取值为 `已确认` / `未确认`；「开始」「结束」为本机时区时间，格式 `yyyy-MM-dd HH:mm:ss`；「有效秒数」精确到 0.1 秒。
- 导出路径：系统「下载」目录（`Download/timetracker_export_yyyyMMdd_HHmmss.csv`）。
- 导入去重键：项目 + 模式 + 开始 + 结束 + 有效秒数（0.1 秒精度）+ 状态；重复记录不会重复写入。

## 数据存储与隐私声明

- **完全离线**：`AndroidManifest.xml` 未声明 `INTERNET` 权限，应用内没有任何网络请求、外部链接、统计 SDK 或第三方追踪组件。
- **本地数据**：所有项目、计时记录、设置与会话快照仅保存在应用私有目录的 SQLite 数据库 `databases/timetracker.db`（三张表：`projects`、`records`、`settings`），卸载应用即随之删除。
- **自定义背景图**：用户通过系统文件选择器选中的图片只在本地读取一次，经降采样、EXIF 方向摆正并压缩后保存到应用私有目录 `files/custom_background.jpg`（不写入系统相册、不上传、不联网）；点击「恢复默认」即删除该文件。应用本身不申请读取相册 / 存储权限，选图由系统文件选择器授权单张读取。
- **导出文件**：仅当用户主动点击导出时，才会将全部计时记录写入系统「下载」目录的 CSV 文件；导入时仅读取用户通过系统文件选择器选中的 CSV 文件。
- **权限**：仅 Android 9 及以下为写入「下载」目录声明了 `WRITE_EXTERNAL_STORAGE`（`maxSdkVersion=28`）；Android 10 及以上通过 MediaStore 写入，无需存储权限。不申请定位、通讯录、相机、麦克风、悬浮窗等任何其他权限。
- **无账号、无广告、无埋点**：应用不收集、不上传任何个人信息或使用数据。
- **系统备份**：清单中 `android:allowBackup="true"`，即允许系统按 Android 默认规则将应用数据纳入设备本地 / 云备份，是否启用取决于系统与用户设置。

## 自定义方式

- **主题配色 / 玻璃质感**：修改 `app/src/main/java/com/timetracker/app/ui/theme/Theme.kt` 中的 `DarkAppColors` / `LightAppColors`（背景遮罩、玻璃填充与描边、玻璃高光、强调色、危险色等）。
- **背景照片与玻璃面板**：`ui/components/Common.kt` 中的 `Modifier.glass()`、`Modifier.glassInset()` 与 `GlassBackground()`；内置默认背景图在 `app/src/main/res/drawable-nodpi/bg_framed_tree.webp`，替换它即可更换默认背景。
- **自定义背景存储**：`data/BackgroundStore.kt`（读取、降采样、EXIF 摆正、压缩保存到 `files/custom_background.jpg` 及清除）；入口在 `ui/pages/SettingsPage.kt` 的「玻璃背景图」区域。
- **底部 / 侧边悬浮导航**：`ui/components/Common.kt` 中的 `FloatingNav`。
- **应用名称**：`app/src/main/res/values/strings.xml` 的 `app_name`。
- **应用图标**：`app/src/main/res/drawable/ic_launcher_*.xml` 与 `mipmap-anydpi-v26/ic_launcher*.xml`。
- **默认设置**：`core/Models.kt` 的 `Settings`（默认确认间隔 40 分钟、弹窗确认时限 60 秒、响铃开启、音量 80、主题跟随系统）。
- **包名 / 版本**：`app/build.gradle.kts` 的 `namespace`、`applicationId`、`versionCode`、`versionName`。
- **计时与判定逻辑**：`core/TimerEngine.kt`（纯函数状态机，不依赖 Android，可直接用 JVM 单元测试验证）；修改后运行 `gradlew :app:testDebugUnitTest`。
- **CSV 兼容格式**：`core/CsvCodec.kt`（表头、时间格式、数值精度、去重键）。

## 目录结构

```text
TimeTracker/
├── app/
│   ├── build.gradle.kts
│   ├── proguard-rules.pro
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/timetracker/app/
│       │   │   ├── MainActivity.kt          # 入口 Activity，监听前后台生命周期
│       │   │   ├── core/                    # 纯 Kotlin 核心，不依赖 Android
│       │   │   │   ├── Models.kt            # 数据模型、会话快照、设置
│       │   │   │   ├── TimerEngine.kt       # 计时状态机（含离开/被杀重进判定）
│       │   │   │   ├── Stats.kt             # 统计汇总（只计已确认）
│       │   │   │   ├── CsvCodec.kt          # CSV 编解码与去重键
│       │   │   │   └── TimeFmt.kt           # 时长/时间格式化
│       │   │   ├── data/
│       │   │   │   ├── TimeTrackerDb.kt     # SQLiteOpenHelper
│       │   │   │   ├── Repository.kt        # 项目、记录、设置、会话快照读写
│       │   │   │   ├── CsvStore.kt          # 导出到「下载」目录 / 读取所选 CSV
│       │   │   │   └── BackgroundStore.kt   # 自定义背景图本地读取、压缩、保存与清除
│       │   │   └── ui/
│       │   │       ├── AppRoot.kt           # 根界面、弹窗与响铃调度
│       │   │       ├── AppViewModel.kt      # 状态、持久化、前后台切换处理
│       │   │       ├── theme/Theme.kt       # 深浅玻璃主题配色
│       │   │       ├── components/Common.kt # 玻璃组件、导航、弹窗、进度环等
│       │   │       └── pages/               # 计时 / 项目 / 统计 / 设置 四个页面
│       │   └── res/                         # 图标、主题、字符串与默认背景图
│       │       └── drawable-nodpi/bg_framed_tree.webp  # 默认背景：院子蓝花楹
│       └── test/java/com/timetracker/app/core/
│           ├── TimerEngineTest.kt           # 状态机单元测试
│           ├── StatsTest.kt                 # 统计单元测试
│           └── CsvCodecTest.kt              # CSV 单元测试
├── gradle/
│   ├── libs.versions.toml                   # 依赖版本目录
│   └── wrapper/                             # Gradle Wrapper
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── gradlew / gradlew.bat
├── .gitignore
├── LICENSE
└── README.md
```

## 开源协议

本项目采用 [MIT + NO CLAUDE License (MITNC-1.0)](LICENSE) 授权（source-available，非 OSI 开源协议），版权所有 (c) 2026 LINXI-h。

MITNC-1.0 在 MIT 式宽松条款的基础上增加「No Claude」排除条款：除 Anthropic, PBC 及其关联方、代表其行事的人员，以及其运营的爬虫、模型与产品（含 Claude、Claude Code、ClaudeBot 等）外，任何人都可以自由使用、复制、修改、合并、发布、分发、再许可和销售本项目；Anthropic 及其关联方不获授任何权利。完整条款以 [LICENSE](LICENSE) 为准。