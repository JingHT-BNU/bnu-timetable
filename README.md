# 北师大课程表（bnu-timetable）

北京师范大学课程表 Android 应用 + 桌面小组件。界面使用 Jetpack Compose，小组件使用 Jetpack Glance；通过仿写自 `jiaowu-sdk`（Python 版，原项目位于 `D:\PythonProjects\jiaowu-sdk`）的 Kotlin 版教务 SDK 登录学校统一身份认证并获取已选课程，**不引入任何 Python 环境**。

- 应用包名：`org.crowkit.timetable_widget`
- 最低系统：Android 7.0（API 24），目标系统：Android 17（API 37）
- 主要依赖：Compose Material 3、Glance AppWidget 1.2.0、WorkManager、OkHttp

## 界面截图

| 周课表（窄周次条 + 无课周末自动隐藏） | 周次选择弹窗 | 课程管理（同名合并） |
| --- | --- | --- |
| ![周课表](docs/screenshots/timetable.png) | ![周次选择](docs/screenshots/week-picker.png) | ![课程管理](docs/screenshots/courses.png) |

| 设置（实时保存、添加到桌面） | 第一周日期选择（固定中文星期） | 一键添加到桌面 |
| --- | --- | --- |
| ![设置](docs/screenshots/settings.png) | ![日期选择](docs/screenshots/date-picker.png) | ![添加到桌面](docs/screenshots/pin-widget.png) |

| 课程详情 / 编辑入口 | 编辑课程（简称、班级号、备注等） |
| --- | --- |
| ![课程详情](docs/screenshots/course-detail.png) | ![编辑课程](docs/screenshots/course-edit.png) |

| 小组件：有课未结束 / 上课中 | 小组件：今日课程全部结束后展示明天 | 小组件：深色模式 |
| --- | --- | --- |
| ![小组件-今天](docs/screenshots/widget-today.png) | ![小组件-明天](docs/screenshots/widget-after-ended.png) | ![小组件-深色](docs/screenshots/widget-dark.png) |

## 功能

### 1. 应用内课表

- **极简布局**：没有顶部标题栏；顶部只有一条 34dp 的窄周次条（中间「第 X 周 ▾」、右侧「回到本周」），底部是 46dp 的紧凑导航栏（课表 / 课程 / 设置）。
- **切换周次**：在课表区域左右滑动切换上一周 / 下一周；点击「第 X 周 ▾」在弹窗中直接选择第 1–30 周；点击「回到本周」回到当前周。
- **高度自适应**：12 节课的格子高度根据屏幕剩余空间动态均分，常见长宽比大于 16:9 的手机可以完整显示 12 节而无需上下滑动；只有单节可用高度小于 44dp 的短屏才会出现上下滚动。
- **周末列自动隐藏**：周六、周日没有任何课程时不显示这两列，周一至周五占满整个宽度；有周末课程时自动恢复 7 列。
- **课程块完整显示**：课程标题与上课地点都不限制行数（不再截断为固定行数），只要课程块纵向还有空间就完整显示；只有超出块高度时才裁剪。
- **简称优先**：课程设置简称后，课表中显示简称，否则显示全名。
- **今天高亮**：今天所在列的表头和背景高亮；点击课程块可查看该课程的全部信息并进入编辑。
- 课表页不再提供点空格子或顶部「+」添加课程的入口；添加课程统一在「课程」页完成（未设置学期时课表页只显示「尚未设置学期」与「去设置」按钮）。

### 2. 课程管理（按课程全名合并展示）

- 不区分教务导入与手动添加，**课程全名相同**的课程合并为一张卡片。
- 卡片不显示具体时间（不显示 10:00-11:40 之类的时刻），只显示节次区间（如 `3-4节`）。
- 同名列出的上课安排先按 **周次、星期、节次、地点、教师** 完全相同去重。
- **全部课程周次的最小值 m 与最大值 M** 作为学期全部周的上下限：周次正好是全部周（m–M 周）的课程不显示周次；正好是全部单周 / 全部双周时显示「单周」/「双周」；其余显示如 `5-9周`、`1-8周`、`1周`，且周次排在第一位。
- 展示规则（已在单元测试与模拟器上按测试账号真实课表核对）：

| 情形 | 示例 |
| --- | --- |
| 只有一种信息不同（如只有星期不同） | `理论力学A` → `3-4节 电106 晁伟` / `周一/周三` |
| 两种及以上信息不同（星期、节次不同，地点教师相同） | `近代物理学` → `七203 章梅` / `周二 7-8节` / `周四 9-10节` |
| 周次也不同（地点教师相同） | `数学物理方法IIA` → `十110 周彬` / `周一 5-6节` / `双周 周四 1-2节` |
| 只有一条安排（周次非全周时排第一） | `形势与政策4` → `5-9周 周一 9-10节 十110 单人俊` |
| 只有一条安排（周次为全周不显示） | `男子健身健美` → `周二 3-4节 健美室1 任越` |

> 共同信息行统一采用「地点 教师」顺序（如 `十110 周彬`）。

### 3. 编辑课程、简称与扩展字段

- 点击课程卡片或课表中的课程块打开课程详情弹窗：
  - 展示课程代码、班级号、学分、备注（有值时）以及每条上课安排；每条安排可以单独 **编辑** 或 **删除**，也可以「＋ 添加」新的上课安排；底部可「删除课程」。
- 点击安排右侧的铅笔按钮打开 **编辑课程** 弹窗，可修改：课程名称、**简称**、教师、地点、星期、节次、周次、班级号、学分、课程代码、**备注**、颜色。教务导入的课程与手动添加的课程都可以编辑。
- **同名课程简称一致**：课程名称、简称、课程代码、班级号、学分、备注、颜色属于课程级信息——编辑任意一条安排时会同步到所有同名课程；重命名时整个同名课程组一起改名；添加同名课程时简称与颜色统一，非空的课程代码/班级号/学分/备注会沿用。教务同步后同样会保证同名课程的简称与颜色一致。
- 课表与桌面小组件中，有简称的课程显示简称（如简称「理力」时，课表与小组件都显示「理力」）。
- 手动添加的课程可以填写班级号、课程代码、学分与备注。
- 教务系统返回的班级形如 `课程代码-班级号`（如 `PHY11001-03`），应用只显示和保存 **班级号**（如 `03`）；旧版本保存的 `classCode` 在读取时会自动迁移为班级号。
- 教务导入常把同一门课同一时间段按周拆成多行（如「形势与政策4」5-6、7、8、9 周），导入时自动合并为 `5-9周`。

### 4. 桌面小组件

小组件展示规则（实现见 `data/ScheduleLogic.kt` 的 `widgetPlan`）：

| 时间 | 展示内容 |
| --- | --- |
| 每天 21:00 之前，今天仍有未结束的课程 | **今天当前时间之后尚未结束的课程**（正在上的课标记「上课中」） |
| 每天 21:00 之前，但今天课程已全部结束（或今天没有课） | **明天全天的课程**（下方扩展需求） |
| 每天 21:00 起 | **明天全天的课程** |

其他细节：

- 支持自由调整大小（`SizeMode.Responsive`，从 2×2 到 5×3 等尺寸自动适配显示条数）。
- 没有数据时提示打开应用完成设置；明天没有课程、不在教学周内都有对应的空状态文案。
- 自动刷新：在下一次内容真正变化的时刻（下一节课开始 / 结束、今天课程全部结束的时刻、21:00、零点跨天）安排一次性边界闹钟；WorkManager 每 30 分钟与 `updatePeriodMillis=1800000`（30 分钟）兜底；开机、系统时间 / 时区变化、应用更新后重新安排。
- 小组件为纯文本 + 色块布局，**不使用任何 Bitmap / `content://` 图片**，不占用 Android 17 的 RemoteViews 位图内存预算，也不存在跨工作资料夹的 URI 授权问题。
- 每次数据变化或刷新时，先通过 `updateAppWidgetState` 把最新快照写入 Glance 状态再 `update()`，在 Glance 会话活跃期间（约 45 秒）也能立即重组显示新数据。
- 「刷新」按钮使用零参构造的 `ActionCallback`（`WidgetRefreshAction`），并在 `app/src/main/keepRules/rules.keep` 中保留了无参构造函数。
- 组合异常时通过 `onCompositionError` 使用零位图的 `RemoteViews` 文本兜底。

### 5. 设置（简洁 + 实时保存 + 添加到桌面）

- **学期**：只有「学年」「学期」「第一周」三项，没有保存按钮——修改学年、第一/第二学期或选择第一周日期后立即保存并刷新课表与小组件。首次进入设置且尚未配置学期时，立即保存界面上显示的默认配置。未手动选过日期时，切换学年/学期会联动更新推荐的第一周周一。
- **日期选择弹窗**：自绘日历，星期表头固定为中文「一 二 三 四 五 六 日」（不依赖系统 DatePicker 的本地化星期缩写，避免部分手机把星期显示成一排「星」字）；周一到周日任意点选一天都会自动取该日期所在周的周一，并在弹窗中提示「已选 / 将调整为 X月X日 周一」。
- **教务系统**：只有学号、密码、「登录并获取课表」按钮（以及有教务课程时的「清除教务课程」）。
- **桌面小组件**：只有「添加到桌面」按钮。点击后调用 Android 官方 `AppWidgetManager.requestPinAppWidget` 弹出系统确认框，确认后由桌面直接把小组件添加到主屏幕（Android 8.0+ 且桌面支持 pin widget 时；不支持的桌面会提示长按桌面添加）。
- 界面中去掉了所有大段说明文字，只保留必要设置项、按钮与必要的状态提示。

### 6. 教务系统导入

在「设置」页输入教务系统（学校统一身份认证）的学号和密码，点击「登录并获取课表」：

1. 通过学校统一身份认证 CAS 登录（RSA 加密用户名和密码）；
2. 查询选课批次（`xsxk_pclb`），优先匹配当前设置的学年学期；
3. 查询该批次已选课程（`xk_yxkclist`）；
4. 解析每条课程的 `skdd` 上课安排文本，得到课程名、教师、星期、节次、周次和地点，并合并同一时间段的多周碎片；
5. 用教务课程替换之前导入的教务课程（保留手动添加的课程，同名课程保证简称与颜色一致），并立即刷新应用内课表和桌面小组件。

如果教务系统当前只提供其他学期的选课批次，会按该批次导入并给出简短提示；如果该学期还没有已选课程数据，会提示原因且不会清空现有课表。

## 北师大教务 SDK 的 Kotlin 版

Python 版 SDK 只接受登录后的 Cookie；本项目将其课表相关能力仿写为纯 Kotlin / JVM 实现（`app/src/main/java/org/crowkit/timetable_widget/jiaowu/`），API 路径、请求头和解析规则与 Python 版一致。

| Python SDK | Kotlin 版 | 说明 |
| --- | --- | --- |
| `JiaowuClient(host, cookie)` | `JiaowuClient(host, cookie)` | 相同的接口路径与请求头（`Origin`、`Referer`、`X-Requested-With` 等） |
| —（SDK 只支持 Cookie） | `JiaowuClient.login(username, password)` | 仿照网页登录流程新增：`GET cas-bnu` → `POST /cas/rsa` → RSA PKCS#1 v1.5 加密 → `POST /cas/secondAuth` → 提交登录表单，成功后获得 `dd.CookieId` 等 Cookie；对学校 CAS 偶发的首次提交回跳登录页做了最多 4 次重试，并用一次真实接口调用校验登录态 |
| `list_batches()` / `current_batch()` | `listBatches()` / `currentBatch()` / `pickCurrentBatch()` | 当前没有进行中批次时选择开始时间最晚的批次 |
| `get_student_profile()` / `get_njzyid()` | `getStudentProfile(xn, xqm)` | `hqxszy`，返回 `njzyid` |
| `list_selected_courses(batch)` | `listSelectedCourses(batch)` | `xk_yxkclist`；解析字段并把 `skdd` 拆成多条 `JiaowuSchedule` |
| `list_course_arrangements()` | `listCourseArrangements(batch, njzyid, params)` | `kcapmx`，按课程代码、班级代码聚合并排序 |
| `parse_number_spec` / `parse_number_list` | `WeekSpec.parse` / `JiaowuParsing.parsePeriodSpec` | 周次、节次表达式解析 |
| 选课 / 退选 / 收藏相关方法 | 未移植 | 课程表应用不需要 |

解析规则与真实接口数据保持一致，例如：

```
1-16周 二[1-2节] 十111[79][多媒体教室]          -> 周二 第1-2节 第1-16周 地点「十111」
1,10-11周 三[9-11节] 七106[60][多媒体教室]      -> 周三 第9-11节 第1、10、11周 地点「七106」
1-16双周 四[1-2节] 十110[148][多媒体教室]        -> 周四 第1-2节 第2,4,…,16周 地点「十110」
2-16周 五[5-8节] 普物实验室[40][实验室]          -> 周五 第5-8节 第2-16周 地点「普物实验室」
```

`JiaowuClient` 只依赖 OkHttp、`org.json` 和 JDK 标准库（Base64 也是纯 Kotlin 实现），因此可以直接在 JVM 单元测试中运行真实登录集成测试。

## 项目结构

```
app/src/main/java/org/crowkit/timetable_widget/
├── MainActivity.kt
├── data/
│   ├── Models.kt              # SemesterConfig / Course（简称、班级号、备注等）/ AppData / WidgetSnapshot
│   ├── PeriodTimes.kt         # 北师大 1-12 节作息时间
│   ├── ScheduleLogic.kt       # 周次推算、小组件展示规则、下一次刷新边界（纯函数）
│   ├── WeekSpec.kt            # 周次写法解析与压缩
│   ├── CourseColors.kt        # 课程配色
│   ├── CourseImport.kt        # 教务已选课程 -> 应用 Course（合并同时间段多周碎片）
│   ├── CourseGrouping.kt      # 同名课程合并展示、周次上下限 m/M、单/双周与 / 分行规则
│   ├── TimetableRepository.kt # SharedPreferences + StateFlow + 课程增删改 + 触发小组件刷新
│   └── TimetableController.kt # 登录导入流程与状态
├── jiaowu/                    # 北师大教务 SDK Kotlin 仿写版
│   ├── JiaowuClient.kt
│   ├── JiaowuModels.kt
│   ├── JiaowuParsing.kt
│   ├── JiaowuExceptions.kt
│   └── MiniBase64.kt
├── widget/
│   ├── TimetableGlanceWidget.kt  # Glance 小组件 UI、Receiver、onCompositionError 兜底
│   └── WidgetUpdater.kt          # 状态推送、刷新按钮、Worker、边界闹钟、维护 Receiver
└── ui/
    ├── TimetableApp.kt        # 根界面（紧凑底部导航、弹窗调度、requestPinAppWidget）
    ├── TimetableScreen.kt     # 窄周次条、滑动切周、周次选择弹窗、自适应周课表
    ├── CoursesScreen.kt       # 同名合并的课程列表
    ├── SettingsScreen.kt      # 学期（实时保存）、教务账号、添加到桌面
    ├── CourseDialogs.kt       # 添加/编辑课程、课程详情、自绘日期选择弹窗
    └── theme/
```

## 构建与运行

要求：Android SDK（Platform 37、Build-Tools 37）、JDK 25（Android Studio 自带 JBR 即可）。

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat :app:assembleDebug
```

产物：`app/build/outputs/apk/debug/app-debug.apk`。也可以直接用 Android Studio 打开项目运行。

Release 构建说明：`app/build.gradle.kts` 的 `release.optimization` 只开启 `enable = true`，**不要**再设置只优化部分包的 `packageScope`——在 AGP 9.5 / R8 下只优化 `androidx.**`、`kotlin.**`、`kotlinx.**` 会导致 `kotlin.text` 内部类被跨包合并，运行时在 WorkManager 初始化处抛 `IllegalAccessError`。

## 测试

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat :app:testDebugUnitTest
```

- 单元测试（34 个）覆盖：周次解析、作息时间、周次/日期换算、小组件 21:00 前/后与「今日课程全部结束后展示明天」的规则、下一次刷新边界、`skdd` 上课安排解析、地点清理、批次选择、课程字段映射（班级号只保存 `03`、旧 `classCode` 迁移）、同名课程合并展示与全部示例（理论力学A / 近代物理学 / 数学物理方法IIA 等）、单双周与周次上下限。
- 真实教务集成测试 `JiaowuClientIntegrationTest` 默认跳过；设置环境变量后会真实登录并验证已选课程与课程安排明细接口（仓库中不包含任何账号密码）：

```powershell
$env:JIAOWU_TEST_USER = "<学号>"
$env:JIAOWU_TEST_PASSWORD = "<密码>"
.\gradlew.bat :app:testDebugUnitTest --tests "org.crowkit.timetable_widget.jiaowu.JiaowuClientIntegrationTest"
```

### 模拟器实测记录（Android 16 / API 36）

以下流程均已在模拟器上实际操作验证：

- 登录导入：测试账号 10 门课程、16 条合并后的上课安排；课程管理页按预期显示：
  - `理论力学A` → `3-4节 电106 晁伟` / `周一/周三`
  - `近代物理学` → `七203 章梅` / `周二 7-8节` / `周四 9-10节`
  - `数学物理方法IIA` → `十110 周彬` / `周一 5-6节` / `双周 周四 1-2节`
  - `形势与政策4` → `5-9周 周一 9-10节 十110 单人俊`
- 课表页：无顶部栏、窄周次条、5 列（无课周末隐藏）、12 节完整显示无需滑动；左右滑动切周、点击「第 X 周」弹窗选周、「回到本周」均正常。
- 编辑课程：给「理论力学A」设置简称 `Theory` 后，两条同名安排的课表课程块同时变为 `Theory`，课程卡片显示简称标签；重新同步教务后恢复干净数据。
- 设置页：选中第一周非周一日期时自动调整为该周周一，确认后立即保存（第一周由 2026-12-07 改为 2026-12-14，课表当前周从第 4 周变为第 3 周、小组件同步刷新）；自绘日期弹窗星期表头显示「一 二 三 四 五 六 日」。
- 一键添加桌面：点击「添加到桌面」弹出系统「Add to home screen」确认框，确认后小组件被直接添加到主屏幕并显示最新课表。
- 小组件：16:40 左右（有课未结束）显示「今天 · 周三 / 还有 1 门课」与「国家安全导论 上课中 至 17:10」；19:14（今天课程已全部结束、尚未到 21:00）显示「明天 · 周四 / 共 3 门课」并列出明天全部课程；时区切到 UTC+13（本地 21:35）时同样切换为明天全天课程；深色模式配色正常。
- Release 构建（R8）可正常启动、登录同步、显示小组件并响应小组件「刷新」按钮。

## 隐私与安全

- **不保存密码**：密码只在点击「登录并获取课表」时用于本次统一身份认证，不写入本地存储，也不会上传到北师大以外的服务器。
- 只保存学号（用于下次预填）和登录后的教务 Cookie，关闭了 Android 自动备份（`android:allowBackup="false"`，并配置了排除全部内容的备份规则）。
- 明文 HTTP 仅对 `cas.bnu.edu.cn` / `ss.bnu.edu.cn` 放行（`res/xml/network_security_config.xml`），因为教务入口会 302 到 `http://cas.bnu.edu.cn/cas/login`；其余域名只允许 HTTPS。
- 课表数据仅保存在本机 `SharedPreferences` 中。

## 已知限制

- 如果账号开启了二次认证（短信 / 微信验证），自动登录会提示不支持；目前仅支持 `secondAuth` 返回 `noAuth` 的账号。
- 已选课程接口需要对应的选课批次；若设置为教务系统尚未提供批次的学期，会回退到当前批次导入并给出提示。
- 课程管理页中，同名课程共同信息行统一按「地点 教师」顺序展示；单条/多条场景下课程代码、班级号、学分、备注以同名课程组中第一条有值的安排为准，编辑任意一条安排即可统一修改整个课程组。
- 桌面小组件的一键添加依赖桌面支持 `requestPinAppWidget`（Android 8.0+ 的 Pixel Launcher、大多数国产桌面均支持）；不支持的桌面会提示长按桌面添加。
- 桌面小组件的边界刷新使用 `AlarmManager.setAndAllowWhileIdle` 单次闹钟，系统深度休眠时可能有几分钟延迟，期间由 WorkManager 周期任务和 `updatePeriodMillis` 兜底。
- 小组件按设备当前时区计算时间；跨时区旅行后会在下一次刷新时自动按新时区显示。
- 课表网格在单节可用高度低于 44dp 的短屏设备上才会出现上下滚动。
- 作息时间以教务部公布时间为准；如学校调整作息，请修改 `PeriodTimes.kt`。
