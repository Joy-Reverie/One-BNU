# 参与贡献

## 反馈问题

用 Issue 模板提交，写清应用版本、设备与系统版本、复现步骤。截图或日志请先遮掉学号、姓名等个人信息。
涉及账号安全的问题按 [SECURITY.md](SECURITY.md) 私下报告。

## 开发环境

环境：JDK 17、Android SDK 35。`local.properties` 需指向本机 SDK（该文件不入库）。

```bash
./gradlew :app:testDebugUnitTest   # 单元测试
./gradlew :app:lintDebug            # Android lint（CI 也跑，当前 0 error）
./gradlew :app:assembleDebug        # 调试包 → app/build/outputs/apk/debug/
./gradlew :app:assembleRelease      # 正式包（R8 混淆 + 资源收缩）
```

版本命名规则见 [docs/architecture.md](docs/architecture.md#版本命名)。

依赖仓库默认先走阿里云镜像；设置了 `CI` 环境变量的环境（如 GitHub Actions）直连官方源。Gradle wrapper 使用腾讯云镜像，
可自行改回 `services.gradle.org`。

## release 签名

在项目根目录放一个 `keystore.properties`（已被 `.gitignore` 排除）：

```properties
storeFile=/absolute/path/to/your.jks
storePassword=…
keyAlias=…
keyPassword=…
```

缺少该文件时 release 包不签名，构建时会打印一行提醒。

fork 后若要让「检查更新」指向自己的仓库，改 `app/build.gradle.kts` 里的 `GITHUB_REPO`。

## 调试预览

debug 包内置了几个不登录就能打开的页面，没有可用账号时也能看界面，用 adb 直接拉起：

```bash
P=io.github.joyreverie.onebnu
adb shell am start -n $P/.widget.HomePreviewActivity                       # 首页时间轴（--es mode empty 看空态；--es pinned exam,pan 指定默认展示的服务入口，none 全部折叠，--ez expanded true 展开）
adb shell am start -n $P/.widget.SchedulePreviewActivity                   # 课表网格与日程编辑（--es now 09:00 钉住「现在」指针，--ez others true 显示非本周课程，--ei week 9 --ez detail true 打开分周任课的课程详情）
adb shell am start -n $P/.widget.WidgetPreviewActivity --es mode sample    # 小组件各尺寸（mode: sample|empty|loggedout|error）
adb shell am start -n $P/.widget.ContactsPreviewActivity                   # 校内联系方式
adb shell am start -n $P/.widget.CreditsPreviewActivity                    # 学分核算
adb shell am start -n $P/.widget.GradePreviewActivity                      # 成绩、缓考与手动计算范围
adb shell am start -n $P/.widget.CultivationPlanPreviewActivity            # 培养方案入口页
adb shell am start -n $P/.widget.OneVpnPreviewActivity                     # OneVPN / CAS 中转（不提供账号数据）
adb shell am start -n $P/.widget.ExamPreviewActivity                       # 考试安排的日历（--ez list true 看列表）
adb shell am start -n $P/.widget.ProfileCardsPreviewActivity               # 「我的」页的提醒与小组件卡
adb shell am start -n $P/.widget.ProfileCardsPreviewActivity --ez alarm true --ei delay 8  # 延迟起铃，可先锁屏看闹钟全屏页
adb shell am start -n $P/.widget.SettingsPreviewActivity --es version 1.0.0  # 设置页；伪装旧版本以演练更新流程
adb shell am start -n $P/.widget.SettingsPreviewActivity --es page services  # 首页「校园服务」入口管理
adb shell am start -n $P/.widget.AutoUpdatePreviewActivity --es version 1.0.0  # 启动时自动检查更新的弹窗
```

各预览页都认这几个外观参数（前三个会写进应用的外观设置）：

- `--es style glass|classic`：界面风格
- `--es theme system|light|dark`：深浅色
- `--es color INDIGO`：色系，取 `ColorTheme` 的名字
- `--es tier refract|blur|plain`：在新系统上查看旧系统的玻璃降级效果，只在这次进程里有效

「新功能推荐」弹窗（`ui/update/WhatsNewPrompt.kt`）只在覆盖安装后弹一次，从 2627s1.30 及以前的任何版本升上来都会弹；全新安装的当场记为看过。要再看一遍，先连续装两次，再删掉 `onebnu_announcement.xml` 里对应的已读标记。以后有新功能要推荐时换掉 `WHATS_NEW_ID`。

## 界面风格

「经典」与「液态玻璃」两套风格和色系、深浅色互不影响，代码在 `ui/glass/`。写页面时留意：

- 按钮、开关、筛选片、分段选择用 `ui/components/Controls.kt` 里的 `Bnu*` 控件，页面骨架用 `BnuScaffold`，两套风格会自动切换；经典风格下它们就是 Material 原件。
- 实时模糊与折射（`Modifier.liquidGlass`）只给浮在内容之上的少数控件用，列表里的卡片用半透明底加 `glassRim`，否则滚动会掉帧。
- 凸起的按钮、筛选片用 `Modifier.glassKnob` 当底，和开关的滑块同一种质感；页面里的小按钮有现成的 `BnuCompactButton`、`BnuRoundButton`。
- 自己画的可点元素加 `Modifier.glassTouch`，按下会鼓起、发亮，按着拖会拉长；它只旁听触摸，不影响点击，经典风格下没有效果。
- 弹窗、菜单、底部弹层、日期选择用 `ui/components/Popups.kt` 里的 `BnuAlertDialog`、`BnuPanelDialog`（内容自己排版）、`BnuDropdownMenu`、`BnuBottomSheet`、`BnuDatePickerDialog`，不要直接用 Material 的；玻璃底板在 `ui/glass/GlassPanel.kt`，弹出时拍一张页面、模糊后垫在下面。
- 水面（`Modifier.water`）常开的只有考试日历那一小块；整屏的内容用 `always = false`，点一下才起涟漪，散尽后不再产生任何一帧。
- 桌面小组件跑不了着色器，玻璃面板由 `widget/WidgetGlass.kt` 事先画成半透明的图。
- 玻璃风格的 `colorScheme.surface` 是半透明的：浮在其他内容上的面用 `colorScheme.popup`，想再淡一档用 `faintSurface`，不要直接改它的 alpha。

## 项目结构

```
app/src/main/java/io/github/joyreverie/onebnu/
├── core/
│   ├── crypto/    统一认证使用的 RSA 公钥加密，以及旧版非标准三重 DES
│   ├── net/       CAS 登录、HTTP 封装（GBK 判定、重定向协议升级）、Cookie、网络诊断
│   ├── notify/    上课提醒的定时与通知
│   ├── store/     凭据、设置、课表缓存、个人日程、设备标识
│   └── update/    应用内检查更新与下载安装
├── data/
│   ├── model/     数据模型、校历、学分归类、校内联系方式
│   ├── parse/     教务页面解析（Jsoup）
│   ├── remote/    教务接口
│   └── repo/      会话与学业数据仓库
├── ui/            Jetpack Compose 界面，按功能分包；glass/ 是液态玻璃风格
└── widget/        今日课表桌面小组件
app/src/debug/     不登录即可预览各页面的调试入口
app/src/test/      单元测试与脱敏后的页面样本
docs/              技术说明、截图、校内联系方式的原始整理稿
```

技术栈：Kotlin、Jetpack Compose（Material 3）、OkHttp、Jsoup，minSdk 26 / targetSdk 35。
与学校系统对接的细节见 [docs/architecture.md](docs/architecture.md)。

## 提交代码

1. 从 `main` 新建分支，改动尽量聚焦一件事。
2. 解析学校页面的改动请附上脱敏后的页面样本放进 `app/src/test/resources/fixtures/`，并补对应的单元测试。
   样本里的学号、姓名、院系、课程、教师一律替换成虚构值，只保留页面结构。
3. 提交前跑一遍 `./gradlew :app:testDebugUnitTest`，CI 也会跑同样的命令。
4. 提交信息用一句话说明「改了什么、为什么」，中英文均可。

## 数据维护

- **校历**：每学期学校公布新校历后，把图放到 `app/src/main/res/drawable-nodpi/calendar_<学年起始年>_<autumn|spring>.jpg`，
  在 `data/model/OfficialCalendar.kt` 里照现有条目补一条并加入 `ALL`。`AcademicCalendarTest` 会检查起点是否周一、周数与日期是否合理。
- **校内联系方式**：数据在 `app/src/main/res/raw/campus_contacts.json`，每条带来源页面地址与该页面标注的发布日期。
  改完后同步 `CampusContactsTest` 里的分区数、条数与号码数。
- **作息时间**：`core/store/Settings.kt` 的 `PERIOD_TIMES`。

## 代码风格

Kotlin 官方风格（`kotlin.code.style=official`），四空格缩进，行宽 120。界面文案用简体中文，
不写多余的说明性小字；注释解释「为什么这么做」，而不是复述代码。
