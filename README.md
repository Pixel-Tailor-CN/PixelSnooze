# Pixel Snooze

Pixel Snooze 是一款本地优先、低侵入的 Android 辅助工具，用于在休息日自动跳过目标时钟应用的闹钟通知。

应用不会创建、编辑或删除系统闹钟，也不修改系统时钟应用。它通过 Android
`NotificationListenerService` 监听目标时钟应用通知，在通知内容命中用户配置的关键词、且“今天”命中当前休息日规则时，尝试触发通知里已有的跳过或关闭操作。

## 功能特性

- 仅判断今天是否为休息日，不判断明天或其他日期。
- 支持多种本地休息日规则：节假日 + 双休、节假日 + 单休、节假日 + 大小周、节假日 + 周期排班、完全自定义。
- 节假日数据来自 `holiday.json` 中的 `holidays` 和 `workdays` 集合。
- `workdays` 表示调休上班日；在节假日叠加规则下，调休上班日优先于双休、单休、大小周和周期休息。
- 完全自定义模式只使用用户手动标记的休息日，不叠加节假日或调休上班数据。
- 仅处理 Google/AOSP 时钟应用通知：
    - `com.google.android.deskclock`
    - `com.android.deskclock`
- 支持自定义闹钟通知关键词。
- 支持自定义跳过按钮文本匹配规则。
- 支持休息日规则配置、调休日历查看、后台自动更新和手动更新。
- 支持临时休息模式；开启期间只把今天按休息日处理，关闭或到期后继续使用原有休息日规则。
- 支持通过首页临时休息卡、桌面小部件、快捷设置磁贴和应用图标长按快捷方式开关临时休息模式。
- 临时休息模式开启时可显示静默状态通知，并提供关闭和修改时长入口。
- 应用内置一份 `assets/holiday.json`，首次运行或本地无缓存时使用内置数据。
- 自动更新默认开启，可在“设置 → 节假日数据 → 自动更新调休日历”中关闭。
- 主页面展示自动跳过闹钟记录和最近的闹钟通知处理记录。
- 首页顶栏提供使用引导和设置入口，GitHub 仓库入口位于“设置 → 关于”。
- 设置页面采用分组卡片样式实现，包含“提醒与快捷入口”“节假日数据”和“关于”三个分类。

## 使用方式

1. 在系统时钟应用中创建需要跳过的闹钟。
2. 让目标闹钟通知的标题或正文包含 Pixel Snooze 中配置的关键词。
3. 打开 Pixel Snooze。
4. 点击首页告警横幅的“去开启”或“通知监听”配置行，在系统设置中授予 Pixel Snooze 通知监听权限。
5. 根据需要点击首页的“临时休息”“关键词”“跳过按钮文本”“休息日规则”或“调休日历”进行配置。
6. 如需快速开关临时休息，可在“设置 → 提醒与快捷入口”添加快捷设置磁贴或桌面小部件，或长按应用图标使用快捷方式。

当目标时钟应用发布通知时，Pixel Snooze 会执行以下流程：

1. 检查通知包名，非目标时钟应用直接忽略。
2. 读取目标通知的标题和正文。
3. 判断标题或正文是否包含用户配置的关键词。
4. 命中关键词后，先检查临时休息模式，再根据当前休息日规则判断今天是否休息。
5. 如果今天是休息日，从通知操作中查找匹配的跳过或关闭按钮。
6. 找到可用操作后发送对应 `PendingIntent`。
7. 将自动跳过或忽略通知的结果保存到本地执行记录。

## 调休日历

应用判断今天是否休息时只读取本地日历，通知监听不发起网络请求。没有可用缓存时使用内置的 `app/src/main/assets/holiday.json`。

- 使用默认地址时，应用比较缓存与内置数据，优先保证当年和下一年有数据，再比较最新有效年份及空年份。内置数据更完整或更新时会清除过期缓存。
- 使用自定义地址时，应用优先读取该地址的有效缓存，升级应用不会用内置数据覆盖它。恢复默认会清除缓存和上次云端更新时间。

自动更新由 WorkManager 在有网络时执行，实际时间受系统后台调度影响。

- 通常每 7 天更新一次。当年数据缺失，或在 11 月、12 月发现下一年数据缺失时，改为每天一次。年份不存在或该年的 `holidays` 和 `workdays` 均为空都算缺失。所需数据补齐后恢复每 7 天一次。
- 启动应用或回到首页时，如果距上次成功同步已满当前周期，或从未同步且缺少所需数据，应用会在后台尝试更新。下载或解析失败会保留原有数据，周期任务每个周期最多退避重试 3 次。
- 如果默认数据源返回的日历不如内置数据完整，应用会保留本地数据，单独记录检查时间，避免在同一周期反复自动下载。此次检查不会计为云端更新。
- 关闭自动更新会取消周期任务和启动、回到首页时的自动检查。仍可在首页点击“调休日历 → 立即更新”手动拉取。

默认云端调休日历地址：

```text
https://raw.githubusercontent.com/Pixel-Tailor-CN/PixelSnooze/refs/heads/main/json/holiday.json
```

用户也可以在设置页配置自己的云端节假日数据地址，用于港澳地区、美国或其他地区的节假日数据。自建数据格式和维护建议见
[自建节假日数据指南](docs/custom-holiday-data.md)。

保存自定义地址时，应用先下载并校验数据，成功后缓存数据并保存 URL。后续自动和手动更新都使用当前配置的地址。

仓库中的 `json/holiday.json` 由 GitHub Actions 更新。workflow 每天北京时间 03:00 执行，也支持手动触发。执行时会从
`NateScarlet/holiday-cn` 获取去年、今年和明年的 `yyyy.json`，把 `isOffDay: true` 写入 `holidays`、把
`isOffDay: false` 写入 `workdays`。如果文件内容有变化，workflow 会自动提交。

### 数据格式

`holiday.json` 外层是数组，每一项表示一个年份：

```json
[
  {
    "year": 2026,
    "holidays": [
      "2026-01-01"
    ],
    "workdays": [
      "2026-09-20"
    ]
  }
]
```

判断规则：

- 每一年份项必须有整数字段 `year`。
- 日期存在于任一年份项的 `holidays` 中时，视为节假日休息日。
- 日期存在于任一年份项的 `workdays` 中时，视为调休上班日，不再按周末或固定休息日跳过闹钟。
- 缺少 `holidays` 或 `workdays` 时，按空集合处理。
- 用户排班规则保存在本地，和 `holiday.json` 分离。
- 完全自定义模式不读取 `holidays` 和 `workdays`。

## 首页与今日作息

首页、通知监听和桌面小部件共用 `RestDayRepository.evaluateToday()`。临时休息最优先。完全自定义仅看今天是否手动标为休息，其他模式按调休上班日、节假日休息日、用户排班的顺序判断。

- 今日作息卡显示今天休息或上班及原因。调休补班使用单独的提示色。未开启通知监听时，卡片下方显示授权横幅，授权后自动隐藏。
- 首页、磁贴和小部件的快捷开关均只开启今天的临时休息。点击“设置有效时长”或“修改有效时长”可选择仅今天、至指定日期（含当天）或直到手动关闭。确认“仅今天”可缩短已经设置的长期休息。
- “闹钟与休息日”分组包括通知监听、关键词、跳过按钮文本、休息日规则和调休日历。关键词留空后无法匹配通知，跳过按钮文本留空保存会恢复默认列表。
- 调休日历可按年展开，分别查看休息日和调休补班日。年份存在但日期集合均为空时显示暂无有效日期，完全自定义的排班不受影响。
- 自动跳过记录最多保留 10 条，默认显示 3 条。最近 5 次闹钟通知默认显示最新一条。点击记录即可查看详情并复制排查信息。发送操作不代表已确认系统闹钟最终是否响铃。

## 休息日规则

- 选择双休、单休、大小周、周期排班或完全自定义后，点击“保存”生效。存在未保存的修改时，返回会询问是否放弃。
- 大小周和周期排班根据已保存的基准日期计算本周类型和今天的周期序号。周期编辑范围为 1 至 60 天，缩短周期并保存会移除超出范围的休息日。
- 完全自定义使用月历点选含今天在内的连续 30 天，可跨月切换。窄屏或大字号下自动改用日期开关列表。月历只编辑本地标记，不预测其他日期的闹钟结果。
- 保存后刷新桌面小部件。最小小部件上方点按进入应用，下方胶囊切换今日临时休息。宽屏可额外显示下次系统闹钟时间，仅供参考。

## 设置页面

- **提醒与快捷入口**包含调休与节假日提醒、提醒时间、添加快捷设置磁贴和添加桌面小部件。提醒默认关闭，默认时间为前一天 20:00，显示跟随系统 12/24 小时制。日历提醒只预告日历安排，不判断次日的跳过结果。
- **节假日数据**包含自动更新开关、云端数据地址和自建指南。列表仅展示自定义地址的域名。恢复默认并确认后会清除缓存和上次更新时间。
- **关于**包含应用版本、GitHub 开源仓库、Pixel Tailor 官网和 Telegram 频道。

## 隐私说明

隐私政策见 [PRIVACY.md](PRIVACY.md)。

核心行为概述：

- 通知监听权限需要用户在系统设置中手动授予。
- 应用逻辑只处理目标时钟应用通知。
- 关键词、跳过按钮文本、休息日规则、临时休息状态、云端节假日数据地址、调休日历缓存和执行记录保存在本地。
- Android 13 及以上的通知权限用于显示临时休息状态通知和调休/节假日提醒；拒绝权限不影响休息日判断。
- 应用不会主动上传通知内容、用户设置或执行记录。
- 自动或手动更新时会请求默认或自定义的 `holiday.json`，保存新地址时会请求该地址进行校验。

## 技术栈

- Kotlin
- Jetpack Compose
- Material 3
- Compose Material Icons Extended
- Koin
- AndroidX WorkManager
- Android `NotificationListenerService`
- Android Gradle Plugin 9.5.3
- Kotlin 2.5.0
- compileSdk 37.2
- targetSdk 37
- minSdk 31
- Java 21

## 项目结构

```text
app/src/main/java/vip/mystery0/pixel/snooze
├── PixelSnoozeApplication.kt
├── MainActivity.kt
├── RestScheduleActivity.kt
├── SettingsActivity.kt
├── di
│   └── AppModule.kt
├── history
│   └── AlarmHistoryRepository.kt
├── holiday
│   ├── AssetHolidayDataSource.kt
│   ├── HolidayCalendar.kt
│   ├── HolidayDataConfig.kt
│   ├── HolidayDataSource.kt
│   ├── HolidayRepository.kt
│   ├── HolidaySyncScheduler.kt
│   ├── HolidaySyncWorker.kt
│   └── LocalFirstHolidayDataSource.kt
├── notification
│   ├── AlarmDismissActionFinder.kt
│   ├── AlarmNotificationParser.kt
│   ├── DeskClockPackages.kt
│   └── PixelSnoozeNotificationListenerService.kt
├── preferences
│   └── UserPreferencesRepository.kt
├── reminder
│   ├── HolidayReminderNotification.kt
│   ├── HolidayReminderReceiver.kt
│   └── HolidayReminderScheduler.kt
├── schedule
│   ├── RestDayRepository.kt
│   ├── RestSchedulePreferencesRepository.kt
│   └── RestScheduleRule.kt
├── temporaryrest
│   ├── TemporaryRestActionReceiver.kt
│   ├── TemporaryRestActions.kt
│   ├── TemporaryRestManager.kt
│   ├── TemporaryRestPreferencesRepository.kt
│   ├── TemporaryRestState.kt
│   ├── TemporaryRestStatusNotification.kt
│   └── TemporaryRestTileService.kt
├── ui
│   ├── component
│   │   ├── DialogComponents.kt
│   │   ├── ExternalLinks.kt
│   │   ├── SectionComponents.kt
│   │   ├── SettingsComponents.kt
│   │   └── StatusComponents.kt
│   ├── home
│   │   ├── AlarmHistoryContent.kt
│   │   ├── HomeDialogs.kt
│   │   ├── HomeScreen.kt
│   │   ├── OnboardingGuideDialog.kt
│   │   └── TemporaryRestCard.kt
│   ├── schedule
│   │   ├── CustomCalendar.kt
│   │   └── RestScheduleScreen.kt
│   ├── settings
│   │   └── SettingsScreen.kt
│   └── theme
│       ├── Dimensions.kt
│       └── Theme.kt
└── widget
    ├── HolidaySnoozeWidget.kt
    └── HolidaySnoozeWidgetReceiver.kt
```

## 核心模块

- `PixelSnoozeNotificationListenerService`：通知监听入口，负责过滤目标时钟应用通知并执行跳过流程。
- `AlarmNotificationParser`：读取通知标题和正文，并判断是否命中关键词。
- `AlarmDismissActionFinder`：从通知 actions 中查找匹配的跳过或关闭操作。
- `HolidayRepository`：合并并发刷新请求，发布日历和同步时间，并通知小部件刷新。
- `HolidaySyncScheduler` 与 `HolidaySyncWorker`：管理唯一周期任务，联网更新日历并在失败后重试。
- `RestDayRepository`：组合临时休息状态、节假日数据、调休上班日和用户本地规则，判断今天是否休息。
- `RestSchedulePreferencesRepository`：使用 `SharedPreferences` 保存用户选择的休息日规则和自定义日期。
- `TemporaryRestManager`：统一管理临时休息状态变更，并同步状态通知和快捷设置磁贴。
- `TemporaryRestPreferencesRepository`：使用 `SharedPreferences` 保存临时休息模式和结束日期。
- `HolidayReminderScheduler`：管理调休与节假日提醒定时任务的安排与取消。
- `HolidayReminderReceiver`：接收定时和系统广播，按日历安排发送提前一天的提醒。
- `HolidayReminderNotification`：构建并展示明日调休上班或节假日休息的提醒通知。
- `LocalFirstHolidayDataSource`：按数据源选择本地缓存或内置数据，负责下载、校验和替换缓存。
- `AssetHolidayDataSource`：解析内置或缓存的 `holiday.json`。
- `UserPreferencesRepository`：使用 `SharedPreferences` 保存关键词、跳过按钮文本和云端节假日数据地址。
- `AlarmHistoryRepository`：使用 `SharedPreferences` 保存自动跳过记录和通知处理记录。

## 构建

Debug 构建：

```powershell
.\gradlew.bat :app:assembleDebug
```

Lint 检查：

```powershell
.\gradlew.bat :app:lintDebug
```

Release 构建：

```powershell
.\gradlew.bat :app:assembleRelease
```

## 签名配置

Release 签名配置由根目录 `signing.gradle` 读取。可以在 `local.properties` 中配置：

```properties
SIGN_KEY_STORE_FILE=your-keystore.jks
SIGN_KEY_STORE_PASSWORD=your-store-password
SIGN_KEY_ALIAS=your-key-alias
SIGN_KEY_PASSWORD=your-key-password
```

也可以使用同名环境变量提供这些值。

## 自动发版与 Google Play 发布

- [Release 工作流](.github/workflows/release.yml)：推送 `v*` 标签后自动同步最新 `json/holiday.json`、构建签名 AAB 与通用 APK、创建 GitHub Release，并将签名 AAB 与 `CHANGELOG.md` 本地化更新日志提交至 Google Play `production` 正式渠道审核。
- [Google Play 内部测试工作流](.github/workflows/google-play-internal.yml)：当 `main` 主分支推送的最后一个提交信息包含 `ci`（不区分大小写）或手动触发 `workflow_dispatch` 时，构建签名 AAB 并发布到 Google Play `internal` 内部测试轨道（不创建 GitHub Release）。
- 服务账号权限、GitHub Secrets 与常见问题见 [Google Play 自动发布说明](docs/google-play-publishing.md)。

## 当前限制

- 当前仅适配 Google/AOSP 时钟应用包名。
- 是否能跳过闹钟取决于目标时钟通知是否提供可用的通知操作。
- 不同 ROM 或不同版本时钟应用的通知按钮文案可能不同，需要通过“跳过按钮文本”配置适配。
- 调休日历保存节假日休息日和调休上班日集合，用户排班规则单独保存在本地。
- 本项目当前不要求单元测试，默认验证方式为 Android 构建、lint 和必要的人工检查。
