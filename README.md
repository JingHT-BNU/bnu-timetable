# 北师大课程表（bnu-timetable）

北京师范大学课程表 Android 应用 + 桌面小组件。使用 Jetpack Compose 编写界面，使用 Jetpack Glance 编写桌面小组件；通过仿写自 `jiaowu-sdk`（Python，原项目位于 `D:\PythonProjects\jiaowu-sdk`）的 Kotlin 版教务 SDK 登录学校统一身份认证并获取已选课程。

- 应用包名：`org.crowkit.timetable_widget`
- 最低系统：Android 7.0（API 24），目标系统：Android 17（API 37）
- 主要依赖：Jetpack Compose Material 3、Glance AppWidget 1.2.0、WorkManager、OkHttp

## 界面截图

| 应用内周课表 | 课程管理 | 设置 |
| --- | --- | --- |
| ![周课表](docs/screenshots/timetable.png) | ![课程管理](docs/screenshots/courses.png) | ![设置](docs/screenshots/settings.png) |

| 小组件：21:00 前（今天剩余课程） | 小组件：21:00 后（明天全天课程） | 小组件：深色模式 |
| --- | --- | --- |
| ![小组件-今天](docs/screenshots/widget-today.png) | ![小组件-明天](docs/screenshots/widget-tomorrow.png) | ![小组件-深色](docs/screenshots/widget-dark.png) |

## 功能

### 1. 应用内课表

- **周课表**：7 列 × 12 节网格，课程块按节次跨行显示并自动配色；支持上一周 / 下一周 / 回到本周，今天所在列高亮。
- **自动推算周次**：在设置页指定「学年学期」和「第一周周一日期」后，应用与小组件都会按此推算当前周次和每天对应的日期。
- **手动添加课程**：点击课表任意空白格子（自动带入星期和节次）或右上角「+」，填写课程名、教师、地点、星期、节次、周次（支持 `1-16`、`1-8,10-12`、`1-16单周`、`1-16双周` 等写法）和颜色。
- **课程管理**：查看全部上课安排、课程详情，删除单条课程或清除教务导入的课程（手动添加的课程会保留）。
- **课程时间**：使用北师大教务部公布的作息时间（第 1 节 08:00 开始，第 12 节 21:30 结束），用于详情展示和小组件判断课程是否已结束 / 是否「上课中」。

### 2. 桌面小组件

小组件展示规则（实现见 `data/ScheduleLogic.kt` 的 `widgetPlan`）：

| 时间 | 展示内容 |
| --- | --- |
| 每天 21:00 之前 | **今天当前时间之后尚未结束的课程**（正在上的课会保留并标记「上课中」） |
| 每天 21:00 起 | **明天全天的课程** |

其他细节：

- 支持自由调整大小（`SizeMode.Responsive`，从 2×2 小尺寸到 5×3 大尺寸自动适配显示条数）。
- 没有课表数据时提示打开应用完成设置；当天课程全部结束、明天没有课程、不在教学周内都有对应的空状态文案。
- 自动刷新：在下一次内容真正变化的时刻（下一节课开始 / 结束、21:00 切换、零点跨天）安排一次性边界闹钟；另外用 WorkManager 每 30 分钟和 `updatePeriodMillis=1800000`（30 分钟）做兜底刷新。开机、系统时间 / 时区变化、应用更新后会重新安排刷新。
- 小组件为纯文本 + 色块布局，**不使用任何 Bitmap / `content://` 图片**，不占用 Android 17 的 RemoteViews 位图内存预算，也不存在跨工作资料夹的 URI 授权问题。
- 每次数据变化或刷新时，会先通过 `updateAppWidgetState` 把最新快照写入 Glance 状态再 `update()`，保证在 Glance 会话活跃期间（约 45 秒）也能立即重组显示新数据。
- 「刷新」按钮使用零参构造的 `ActionCallback`（`WidgetRefreshAction`），并在 `app/src/main/keepRules/rules.keep` 中保留了无参构造函数。
- 组合异常时通过 `onCompositionError` 使用零位图的 `RemoteViews` 文本兜底。

### 3. 教务系统导入

在「设置」页输入教务系统（学校统一身份认证）的学号和密码，点击「登录并获取课表」：

1. 通过学校统一身份认证 CAS 登录（RSA 加密用户名和密码）；
2. 查询选课批次（`xsxk_pclb`），优先匹配当前设置的学年学期；
3. 查询该批次已选课程（`xk_yxkclist`）；
4. 解析每条课程的 `skdd` 上课安排文本，得到课程名、教师、星期、节次、周次和地点；
5. 用教务课程替换之前导入的教务课程（保留手动添加的课程），并立即刷新应用内课表和桌面小组件。

如果教务系统当前只提供其他学期的选课批次，会按当前批次导入并在设置页给出提示；如果该学期还没有已选课程数据，会提示原因且不会清空现有课表。

## 北师大教务 SDK 的 Kotlin 版

Python 版 SDK 位于 `D:\PythonProjects\jiaowu-sdk`，只接受登录后的 Cookie；本项目将其课表相关能力仿写为纯 Kotlin / JVM 实现（`app/src/main/java/org/crowkit/timetable_widget/jiaowu/`），**不引入任何 Python 环境或依赖**。

| Python SDK | Kotlin 版 | 说明 |
| --- | --- | --- |
| `JiaowuClient(host, cookie)` | `JiaowuClient(host, cookie)` | 相同的接口路径和请求头（`Origin`、`Referer`、`X-Requested-With` 等） |
| —（SDK 只支持 Cookie） | `JiaowuClient.login(username, password)` | 仿照网页登录流程新增：`GET cas-bnu` → `POST /cas/rsa` → RSA PKCS#1 v1.5 加密 → `POST /cas/secondAuth` → 提交登录表单，成功后获得 `dd.CookieId` 等 Cookie；对学校 CAS 偶发的首次提交回跳登录页做了最多 4 次重试，并用一次真实接口调用校验登录态 |
| `list_batches()` / `current_batch()` | `listBatches()` / `currentBatch()` / `pickCurrentBatch()` | 当前没有进行中批次时选择开始时间最晚的批次 |
| `get_student_profile()` / `get_njzyid()` | `getStudentProfile(xn, xqm)` | `hqxszy`，返回 `njzyid` |
| `list_selected_courses(batch)` | `listSelectedCourses(batch)` | `xk_yxkclist`；`SelectedCourse.fromApi` 解析字段并把 `skdd` 拆成多条 `JiaowuSchedule` |
| `list_course_arrangements()` | `listCourseArrangements(batch, njzyid, params)` | `kcapmx`，按课程代码、班级代码聚合并排序，返回与 Python 版一致的层级结构 |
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
│   ├── Models.kt              # SemesterConfig / Course / AppData / WidgetSnapshot（JSON 持久化）
│   ├── PeriodTimes.kt         # 北师大 1-12 节作息时间
│   ├── ScheduleLogic.kt       # 周次推算、小组件展示规则、下一次刷新边界（纯函数）
│   ├── WeekSpec.kt            # 周次写法解析与压缩
│   ├── CourseColors.kt        # 课程配色
│   ├── CourseImport.kt        # 教务已选课程 -> 应用 Course
│   ├── TimetableRepository.kt # SharedPreferences + StateFlow + 触发小组件刷新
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
    ├── TimetableApp.kt        # 根界面（课表 / 课程 / 设置）
    ├── TimetableScreen.kt     # 周课表网格
    ├── CoursesScreen.kt       # 课程管理
    ├── SettingsScreen.kt      # 学期设置、教务导入、小组件说明
    ├── CourseDialogs.kt       # 添加课程、课程详情、日期选择
    └── theme/
```

## 构建与运行

要求：Android SDK（Platform 37、Build-Tools 37）、JDK 25（Android Studio 自带 JBR 即可）。

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat :app:assembleDebug
```

产物：`app/build/outputs/apk/debug/app-debug.apk`。也可以直接用 Android Studio 打开项目运行。

## 测试

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat :app:testDebugUnitTest
```

- 单元测试覆盖：周次解析、作息时间、周次/日期换算、小组件 21:00 前后的展示规则、下一次刷新边界、`skdd` 上课安排解析、地点清理、批次选择、课程字段映射、Base64。
- 真实教务集成测试 `JiaowuClientIntegrationTest` 默认跳过；设置环境变量后会真实登录并验证已选课程与课程安排明细接口（仓库中不包含任何账号密码）：

```powershell
$env:JIAOWU_TEST_USER = "<学号>"
$env:JIAOWU_TEST_PASSWORD = "<密码>"
.\gradlew.bat :app:testDebugUnitTest --tests "org.crowkit.timetable_widget.jiaowu.JiaowuClientIntegrationTest"
```

### 真机 / 模拟器实测记录

以下流程已在 Android 16（API 36）模拟器上实际验证通过：

- 输入学号密码登录学校统一身份认证，成功获取并解析选课批次、已选课程与上课时间地点（测试账号 10 门课程、16 条合并后的上课安排）。
- 应用内周课表按「学年学期 + 第一周周一」正确显示第 4 周、今天高亮、课程块跨节次显示。
- 点击空白格子 / 右上角「+」手动添加课程、查看课程详情、删除课程，课表与小组件同步更新。
- 桌面小组件添加、缩放、「刷新」按钮（release 混淆后仍可用）。
- 16:40 左右：小组件显示「今天 · 周三 / 还有 1 门课」以及正在上的「国家安全导论」（标记「上课中」，至 17:10）。
- 将模拟器时区切到 UTC+13（本地时间 21:35）：小组件自动刷新为「明天 · 周四 / 共 3 门课」，按时间顺序列出明天全部 3 门课程。
- 深色模式下小组件配色正常；R8 优化后的 release 构建可正常启动、登录同步并显示小组件。

## 隐私与安全

- **不保存密码**：密码只在点击「登录并获取课表」时用于本次统一身份认证，不写入本地存储，也不会上传到北师大以外的服务器。
- 只保存学号（用于下次预填）和登录后的教务 Cookie，关闭了 Android 自动备份（`android:allowBackup="false"`）。
- 明文 HTTP 仅对 `cas.bnu.edu.cn` / `ss.bnu.edu.cn` 放行（`res/xml/network_security_config.xml`），因为教务入口会 302 到 `http://cas.bnu.edu.cn/cas/login`；其余域名只允许 HTTPS。
- 课表数据仅保存在本机 `SharedPreferences` 中。

## 已知限制

- 如果账号开启了二次认证（短信 / 微信验证），自动登录会提示不支持；目前仅支持 `secondAuth` 返回 `noAuth` 的账号。
- 已选课程接口需要对应的选课批次；若设置为教务系统尚未提供批次的学期，会回退到当前批次导入并给出提示。
- 作息时间以教务部公布时间为准；如学校调整作息，请修改 `PeriodTimes.kt`。
- 桌面小组件的边界刷新使用 `AlarmManager.setAndAllowWhileIdle` 单次闹钟，系统深度休眠时可能有几分钟延迟，期间由 WorkManager 周期任务和 `updatePeriodMillis` 兜底。
- 小组件按设备当前时区计算时间；跨时区旅行后会在下一次刷新时自动按新时区显示。
