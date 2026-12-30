# BNU课表（bnu-timetable）

北京师范大学课程表 Android 应用 + 桌面小组件。界面使用 Jetpack Compose，小组件使用 Jetpack Glance；通过仿写自 `jiaowu-sdk`（Python 版，原项目位于 `D:\PythonProjects\jiaowu-sdk`）的 Kotlin 版教务 SDK 登录学校统一身份认证并获取已选课程，**不引入任何 Python 环境**。

- 应用名称：**BNU课表**（桌面图标、桌面小组件、最近任务中均显示此名称；包名保持 `org.crowkit.timetable_widget`）
- 最低系统：Android 7.0（API 24），目标系统：Android 17（API 37）
- 主要依赖：Compose Material 3、Glance AppWidget 1.2.0、WorkManager、OkHttp、core-splashscreen 1.0.1
- 发布签名：使用项目发布 keystore 签名（见“签名与发布”），已签名 APK 见 GitHub Releases

## 界面截图

| 应用图标（SVG 设计） | 桌面图标 | 开屏加载界面 |
| --- | --- | --- |
| ![图标设计](docs/screenshots/app-icon-design.png) | ![桌面图标](docs/screenshots/app-icon.png) | ![开屏](docs/screenshots/splash.png) |

| 周课表（窄周次条 + 无课周末自动隐藏） | 周次选择弹窗 | 课程管理（清空 / 手动添加） |
| --- | --- | --- |
| ![周课表](docs/screenshots/timetable.png) | ![周次选择](docs/screenshots/week-picker.png) | ![课程管理](docs/screenshots/courses.png) |

| 清空确认弹窗 | 设置（实时保存、添加到桌面） | 第一周日期选择（固定中文星期） |
| --- | --- | --- |
| ![清空确认](docs/screenshots/clear-confirm.png) | ![设置](docs/screenshots/settings.png) | ![日期选择](docs/screenshots/date-picker.png) |

| 一键添加到桌面（系统弹窗） | 课程详情（标题右侧编辑按钮，无「关闭」按钮） | 编辑课程信息（课程标题右侧的铅笔） |
| --- | --- | --- |
| ![添加到桌面](docs/screenshots/pin-widget.png) | ![课程详情](docs/screenshots/course-detail.png) | ![编辑课程信息](docs/screenshots/course-info-edit.png) |

| 编辑上课安排（只改教师/地点/时间） | 小组件：有课未结束 / 上课中 | 小组件：今日课程全部结束后展示明天 |
| --- | --- | --- |
| ![编辑上课安排](docs/screenshots/course-entry-edit.png) | ![小组件-今天](docs/screenshots/widget-today.png) | ![小组件-明天](docs/screenshots/widget-after-ended.png) |

| 小组件：深色模式 |
| --- |
| ![小组件-深色](docs/screenshots/widget-dark.png) |

## 图标与开屏

### SVG 图标

- 图标源文件：[`design/icon.svg`](design/icon.svg)（512×512）：北师大蓝渐变圆角底 + 白色课表卡片（顶部两个活页环、蓝色渐变顶栏、3×3 课程格子），中性格与蓝 / 橙 / 绿 / 紫 / 粉的“课程块”组成一张课表。
- [`design/generate_icons.py`](design/generate_icons.py) 用同一套几何数据生成全部图标资源：
  - `res/drawable/ic_launcher_background.xml` / `ic_launcher_foreground.xml`：自适应图标背景与前景（108dp 矢量；前景内容位于 66dp 安全区内，支持圆形 / 圆角方形 / 水滴等桌面遮罩）；
  - `res/mipmap-*/ic_launcher.png` 与 `ic_launcher_round.png`：Android 7.x 旧版图标（mdpi 48px ~ xxxhdpi 192px）；`mipmap-anydpi-v26` 使用上面的自适应矢量图标；
  - `res/drawable/ic_splash_logo.xml`：开屏 Logo（圆形蓝色徽章 + 课表卡片，适配 Android 12+ 系统开屏的圆形遮罩）；
  - `design/icon-512.png`、`design/splash-logo-preview.png`：预览图。
- 重新生成：`python design/generate_icons.py`（依赖 Pillow 与 numpy）。

### 开屏加载界面

- **系统开屏**：使用 AndroidX `core-splashscreen`（`Theme.Timetablewidget.Starting`，父主题 `Theme.SplashScreen`），浅蓝背景 `#F4F8FE` + 圆形 `ic_splash_logo`，`MainActivity.onCreate` 中先调用 `installSplashScreen()`，再切到 `Theme.Timetablewidget`。
- **应用内开屏加载页**：`ui/AppEntry.kt`，显示约 0.9 秒后淡入主界面——浅蓝渐变背景、圆形课表 Logo、应用名「BNU课表」、副标题「北京师范大学课程表」、底部加载指示器与「正在加载课表…」。系统开屏与 Compose 开屏使用同一 Logo 与相近底色，衔接自然。

## 功能

### 1. 应用内课表

- **极简布局**：没有顶部标题栏；顶部只有一条 34dp 的窄周次条（中间「第 X 周 ▾」、右侧「回到本周」），底部是 46dp 的紧凑导航栏（课表 / 课程 / 设置）。
- **切换周次**：在课表区域左右滑动切换上一周 / 下一周；点击「第 X 周 ▾」在弹窗中直接选择第 1–30 周；点击「回到本周」回到当前周。
- **切换动效**：周课表使用横向滑动 + 淡入淡出动画（300ms）——切到下一周时新课表从右侧滑入、旧课表向左滑出；切到上一周时方向相反；弹窗选周 / 回到本周按周次增减方向滑动。
- **高度自适应**：12 节课的格子高度根据屏幕剩余空间动态均分，常见长宽比大于 16:9 的手机可以完整显示 12 节而无需上下滑动；只有单节可用高度小于 44dp 的短屏才会出现上下滚动。
- **周末列自动隐藏**：周六、周日没有任何课程时不显示这两列，周一至周五占满整个宽度；有周末课程时自动恢复 7 列。
- **课程块完整显示**：课程标题与上课地点都不限制行数，只要课程块纵向还有空间就完整显示；只有超出块高度时才裁剪。
- **简称优先**：课程设置简称后，课表中显示简称，否则显示全名。
- 今天所在列的表头和背景高亮；点击课程块打开该课程的详情弹窗。
- 课表页不提供点空格子或顶部「+」添加课程的入口；添加课程统一在「课程」页完成。

### 2. 课程管理（按课程全名合并展示）

- 顶部左侧显示课程数量，右侧依次是 **「清空」**（红色描边按钮，位于「手动添加」左侧）和 **「手动添加」**。点击「清空」会先弹出确认框（“将删除全部 N 门课程的上课安排。”），确认后清空全部课程并刷新课表与小组件。
- 不区分教务导入与手动添加；**课程全名相同**的课程合并为一张卡片；卡片标题只显示课程全名，**不显示简称**（简称只在课表、桌面小组件和课程详情弹窗中体现）。
- 卡片不显示具体时刻，只显示节次区间（如 `3-4节`）。
- 同名列出的上课安排先按 **周次、星期、节次、地点、教师** 完全相同去重。
- **全部课程周次的最小值 m 与最大值 M** 作为学期全部周的上下限：周次正好是全部周（m–M 周）的课程不显示周次；正好是全部单周 / 全部双周时显示「单周」/「双周」；其余显示如 `5-9周`、`1-8周`、`1周`，且周次排在第一位。
- **展示规则**：

| 情形 | 展示方式 | 示例（测试账号真实课表） |
| --- | --- | --- |
| 只有一项信息不同 | 所有信息合并为**一行**，差异项在前并用 `/` 连接（星期写作 `周一/三`，周次非全周时仍在最前） | `理论力学A` → `周一/三 3-4节 电106 晁伟`；仅周次不同 → `1-8周/9-16周 周一 3-4节 电106 晁伟` |
| 两项及以上信息不同 | 先一行展示共同信息（地点、教师等），**与后面的差异行之间多空半行（1.5 倍行距）**，再逐条分行展示不同的信息，周次排第一 | `电动力学A` → `十111 张聪`（空半行）`周二 1-2节` / `周五 3-4节` |
| 同上 | 同上 | `近代物理学` → `七203 章梅`（空半行）`周二 7-8节` / `周四 9-10节` |
| 同上 | 同上 | `数学物理方法IIA` → `十110 周彬`（空半行）`周一 5-6节` / `双周 周四 1-2节` |
| 只有一条安排（周次非全周时排第一） | 一行展示全部 | `形势与政策4` → `5-9周 周一 9-10节 十110 单人俊` |
| 只有一条安排（周次为全周不显示） | 一行展示全部 | `男子健身健美` → `周二 3-4节 健美室1 任越` |

> 共同信息行统一采用「地点 教师」顺序（如 `十110 周彬`）；没有共同信息行时直接逐条分行，不额外空行。

### 3. 课程详情、编辑、简称与扩展字段

- 点击课程卡片或课表中的课程块打开 **课程详情弹窗**：
  - 标题右侧有一个 **编辑按钮（铅笔）**，点击后进入 **编辑课程信息** 弹窗；
  - 弹窗内展示课程级信息（简称、课程代码、班级号、学分、备注，有值时显示）以及每条上课安排；
  - 每条安排右侧的铅笔按钮只编辑这条安排的 **教师、地点、星期、节次、周次**；垃圾桶按钮删除该条安排；「＋ 添加」为同名课程添加一条新安排；
  - 底部只有「删除课程」按钮，**没有「关闭」按钮**（点击弹窗外部或系统返回即可关闭）。
- **编辑课程信息**（标题右侧铅笔）负责课程级信息：**课程名称、简称、班级号、学分、课程代码、备注**（以及课程颜色）。这些字段 **不在上课安排编辑弹窗中出现**，必须通过标题右侧的编辑按钮修改。
- **同名课程信息一致**：课程名称、简称、班级号、学分、课程代码、备注、颜色属于课程级信息，修改后会同步到所有同名课程；重命名时整个同名课程组一起改名；添加同名课程时简称与颜色统一，非空的课程代码/班级号/学分/备注会沿用。教务同步后同样会保留同名课程已有的简称、颜色与备注。
- 课表与桌面小组件中，有简称的课程显示简称（如简称「Theory」时，课表与小组件都显示「Theory」）；课程列表中不显示简称。
- 手动添加的新课程（课程页「手动添加」）可以一次填写课程级信息与第一条上课安排；为已有课程添加安排时只需填写教师、地点、星期、节次、周次。
- 教务系统返回的班级形如 `课程代码-班级号`（如 `PHY11001-03`），应用只显示和保存 **班级号**（如 `03`）；旧版本保存的 `classCode` 在读取时会自动迁移为班级号。
- 教务导入常把同一门课同一时间段按周拆成多行（如「形势与政策4」5-6、7、8、9 周），导入时自动合并为 `5-9周`。

### 4. 桌面小组件

小组件展示规则（实现见 `data/ScheduleLogic.kt` 的 `widgetPlan`）：

| 时间 | 展示内容 |
| --- | --- |
| 每天 21:00 之前，今天仍有未结束的课程 | **今天当前时间之后尚未结束的课程**（正在上的课标记「上课中」） |
| 每天 21:00 之前，但今天课程已全部结束（或今天没有课） | **明天全天的课程** |
| 每天 21:00 起 | **明天全天的课程** |

其他细节：

- 支持自由调整大小（`SizeMode.Responsive`，从 2×2 到 5×3 等尺寸自动适配显示条数）；有简称的课程显示简称；无数据时标题显示「BNU课表」。
- 没有数据时提示打开应用完成设置；明天没有课程、不在教学周内都有对应的空状态文案。
- 自动刷新：在下一次内容真正变化的时刻（下一节课开始 / 结束、今天课程全部结束的时刻、21:00、零点跨天）安排一次性边界闹钟；WorkManager 每 30 分钟与 `updatePeriodMillis=1800000`（30 分钟）兜底；开机、系统时间 / 时区变化、应用更新后重新安排。
- 小组件为纯文本 + 色块布局，**不使用任何 Bitmap / `content://` 图片**，不占用 Android 17 的 RemoteViews 位图内存预算，也不存在跨工作资料夹的 URI 授权问题。
- 每次数据变化或刷新时，先通过 `updateAppWidgetState` 把最新快照写入 Glance 状态再 `update()`，在 Glance 会话活跃期间（约 45 秒）也能立即重组显示新数据。
- 「刷新」按钮使用零参构造的 `ActionCallback`（`WidgetRefreshAction`），并在 `app/src/main/keepRules/rules.keep` 中保留了无参构造函数；组合异常时通过 `onCompositionError` 使用零位图的 `RemoteViews` 文本兜底。

### 5. 设置（简洁 + 实时保存 + 添加到桌面）

- **学期**：只有「学年」「学期」「第一周」三项，没有保存按钮——修改学年、第一/第二学期或选择第一周日期后立即保存并刷新课表与小组件。首次进入设置且尚未配置学期时，立即保存界面上显示的默认配置。未手动选过日期时，切换学年/学期会联动更新推荐的第一周周一。
- **日期选择弹窗**：自绘日历，星期表头固定为中文「一 二 三 四 五 六 日」（避免部分手机把系统 DatePicker 的星期显示成一排「星」字）；周一到周日任意点选一天都会自动取该日期所在周的周一，并提示「已选 / 将调整为 X月X日 周一」。
- **教务系统**：只有学号、密码、「登录并获取课表」按钮。
- **桌面小组件**：只有「添加到桌面」按钮。点击后调用 Android 官方 `AppWidgetManager.requestPinAppWidget` 弹出系统确认框，确认后由桌面直接把小组件添加到主屏幕（Android 8.0+ 且桌面支持 pin widget 时；不支持的桌面会提示长按桌面添加）。
- 界面中没有大段说明文字，也没有「清除教务课程」按钮。

### 6. 教务系统导入

在「设置」页输入教务系统（学校统一身份认证）的学号和密码，点击「登录并获取课表」：

1. 通过学校统一身份认证 CAS 登录（RSA 加密用户名和密码）；
2. 查询选课批次（`xsxk_pclb`），优先匹配当前设置的学年学期；
3. 查询该批次已选课程（`xk_yxkclist`）；
4. 解析每条课程的 `skdd` 上课安排文本，得到课程名、教师、星期、节次、周次和地点，并合并同一时间段的多周碎片；
5. 用教务系统最新返回的课程替换当前全部课程，并立即刷新应用内课表和桌面小组件。同名课程已有的简称、颜色、备注会保留；教务未提供（为空）的课程代码、班级号、学分沿用已有值。

**不再区分教务导入与手动添加**：`Course` 数据模型、JSON 存储（不再有 `source` 字段）和界面中都没有课程来源标记；旧版本数据里的 `source` 字段在读取时会被忽略。因此教务同步是“整表替换”语义，任何课程都可能在下次同步时被替换（同名课程的课程级信息会保留）。如果该学期还没有已选课程数据，会提示原因且不会清空现有课表。

## 签名与发布

- `app/build.gradle.kts` 在 `signingConfigs` 中新增了 `release` 签名配置：从项目根目录的 `keystore.properties` 读取 `storeFile`、`storePassword`、`keyAlias`、`keyPassword`；`buildTypes.release.signingConfig` 使用该配置。
- **`keystore.properties` 与 `keystore/` 已加入 `.gitignore`，不会提交到公开仓库**；仓库中提供 [`keystore.properties.example`](keystore.properties.example) 作为模板。若本地没有 `keystore.properties`，release 构建会自动回退为 debug 签名，保证任何人都能直接构建。
- 本机已生成发布 keystore：`keystore/bnu-timetable-release.jks`（PKCS12，RSA 2048，别名 `bnutimetable`，有效期约 30 年，证书 `CN=BNU Timetable, OU=Mobile, O=BNU, L=Beijing, ST=Beijing, C=CN`）。请妥善备份该文件与 `keystore.properties` 中的密码——后续版本升级必须使用同一签名。
- 构建已签名发布包：

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat :app:assembleRelease
# 产物：app/build/outputs/apk/release/app-release.apk（已签名，可用 apksigner verify --print-certs 校验）
```

- 已签名的 `app-release.apk` 已作为 GitHub Release `v1.0.0` 的附件发布，可在仓库 Releases 页面直接下载安装。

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
design/
├── icon.svg                   # SVG 图标源文件（512x512）
├── icon-512.png               # 图标 PNG 预览
├── splash-logo-preview.png    # 开屏 Logo 预览
└── generate_icons.py          # 生成 SVG / 矢量图 / 旧版 PNG 图标的脚本
app/src/main/java/org/crowkit/timetable_widget/
├── MainActivity.kt            # installSplashScreen() + Compose 入口
├── data/
│   ├── Models.kt              # SemesterConfig / Course（简称、班级号、备注等，无来源字段）/ AppData / WidgetSnapshot
│   ├── PeriodTimes.kt         # 北师大 1-12 节作息时间
│   ├── ScheduleLogic.kt       # 周次推算、小组件展示规则、下一次刷新边界（纯函数）
│   ├── WeekSpec.kt            # 周次写法解析与压缩
│   ├── CourseColors.kt        # 课程配色
│   ├── CourseImport.kt        # 教务已选课程 -> 应用 Course（合并同时间段多周碎片）
│   ├── CourseGrouping.kt      # 同名课程合并展示、周次上下限 m/M、单行/分行、1.5 倍行距标记
│   ├── TimetableRepository.kt # SharedPreferences + StateFlow + 课程增删改/清空 + 触发小组件刷新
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
    ├── AppEntry.kt            # 开屏加载界面 + 淡入主界面
    ├── TimetableApp.kt        # 根界面（紧凑底部导航、弹窗调度、requestPinAppWidget）
    ├── TimetableScreen.kt     # 窄周次条、滑动切周（含横向滑动动效）、周次选择弹窗、自适应周课表
    ├── CoursesScreen.kt       # 同名合并的课程列表（清空、手动添加、共同/差异信息 1.5 倍行距）
    ├── SettingsScreen.kt      # 学期（实时保存）、教务账号、添加到桌面
    ├── CourseDialogs.kt       # 新建课程、编辑课程信息、编辑/添加上课安排、课程详情、自绘日期选择
    └── theme/
```

## 构建与运行

要求：Android SDK（Platform 37、Build-Tools 37）、JDK 25（Android Studio 自带 JBR 即可）。

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat :app:assembleDebug      # 调试包
.\gradlew.bat :app:assembleRelease    # 已签名发布包（需要 keystore.properties，否则回退 debug 签名）
```

产物：`app/build/outputs/apk/debug/app-debug.apk`、`app/build/outputs/apk/release/app-release.apk`。也可以直接用 Android Studio 打开项目运行。

Release 构建说明：`app/build.gradle.kts` 的 `release.optimization` 只开启 `enable = true`，**不要**再设置只优化部分包的 `packageScope`——在 AGP 9.5 / R8 下只优化 `androidx.**`、`kotlin.**`、`kotlinx.**` 会导致 `kotlin.text` 内部类被跨包合并，运行时在 WorkManager 初始化处抛 `IllegalAccessError`。

## 测试

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat :app:testDebugUnitTest
```

- 单元测试（36 个）覆盖：周次解析、作息时间、周次/日期换算、小组件 21:00 前/后与「今日课程全部结束后展示明天」的规则、下一次刷新边界、`skdd` 上课安排解析、地点清理、批次选择、课程字段映射（班级号只保存 `03`、旧 `classCode` 迁移、不再输出 `source`）、同名课程合并展示（仅一项差异单行 `周一/三 3-4节 电106 晁伟`、`1-8周/9-16周 …`、多项差异的 1.5 倍行距标记、单条/全周省略周次、`/` 分隔、单双周等）。
- 真实教务集成测试 `JiaowuClientIntegrationTest` 默认跳过；设置环境变量后会真实登录并验证已选课程与课程安排明细接口（仓库中不包含任何账号密码）：

```powershell
$env:JIAOWU_TEST_USER = "<学号>"
$env:JIAOWU_TEST_PASSWORD = "<密码>"
.\gradlew.bat :app:testDebugUnitTest --tests "org.crowkit.timetable_widget.jiaowu.JiaowuClientIntegrationTest"
```

### 模拟器实测记录（Android 16 / API 36）

以下流程均已在模拟器上实际操作验证：

- **全新安装已签名 Release 包**：应用名显示「BNU课表」，桌面图标为新的蓝色课表图标（自适应圆形遮罩正常）；启动时先显示系统开屏（圆形 Logo），接着是应用内开屏加载页（Logo + 「BNU课表」+「北京师范大学课程表」+ 加载指示器 +「正在加载课表…」），约 0.9 秒后淡入主界面。
- 课表页：无顶部栏、窄周次条、5 列（无课周末隐藏）、12 节一屏完整显示；左右滑动切周（截取到切换中的横向滑动帧）、点击「第 X 周」弹窗选周、「回到本周」均正常。
- 课程管理：标题栏右侧为「清空」+「手动添加」；`理论力学A` 等展示格式、半行空隙与上一轮一致；点击「清空」弹出确认框，取消后列表仍为 10 门课程，确认后列表清空并提示「已清空全部课程」；重新登录教务后恢复 10 门课程。
- 详情弹窗、编辑课程信息 / 编辑安排、简称、同步整表替换等流程与上一轮实测一致。
- 设置页：只有学期、教务系统、桌面小组件三块；无「清除教务课程」按钮；「添加到桌面」系统弹窗显示「BNU课表」。
- 小组件：今天有课未结束显示「今天 · 周三 / 还有 1 门课」并标记「上课中」；今天课程已全部结束后（尚未到 21:00）显示「明天 · 周四 / 共 3 门课」；21:00 后同样展示明天全天；深色模式正常。
- 发布包通过 `apksigner verify` 校验（APK Signature Scheme v2），`aapt2 dump badging` 显示 `application-label:'BNU课表'`。

## 隐私与安全

- **不保存密码**：密码只在点击「登录并获取课表」时用于本次统一身份认证，不写入本地存储，也不会上传到北师大以外的服务器。
- 只保存学号（用于下次预填）和登录后的教务 Cookie，关闭了 Android 自动备份（`android:allowBackup="false"`，并配置了排除全部内容的备份规则）。
- 明文 HTTP 仅对 `cas.bnu.edu.cn` / `ss.bnu.edu.cn` 放行（`res/xml/network_security_config.xml`），因为教务入口会 302 到 `http://cas.bnu.edu.cn/cas/login`；其余域名只允许 HTTPS。
- 课表数据仅保存在本机 `SharedPreferences` 中。
- 发布签名 keystore 与密码（`keystore/`、`keystore.properties`）不纳入版本控制。

## 已知限制

- 如果账号开启了二次认证（短信 / 微信验证），自动登录会提示不支持；目前仅支持 `secondAuth` 返回 `noAuth` 的账号。
- 已选课程接口需要对应的选课批次；若设置为教务系统尚未提供批次的学期，会回退到当前批次导入并给出提示。
- 课程不区分来源，教务同步是整表替换：同步后当前课程列表以教务返回为准（同名课程已有的简称、颜色、备注会保留）；手工新增且不在教务数据中的课程会在同步后被移除。
- 课程管理页中，同名课程共同信息行统一按「地点 教师」顺序展示；课程级信息在详情弹窗中显示的是同名课程组第一条有值的安排的信息，通过标题右侧编辑按钮统一修改整个课程组。
- 桌面小组件的一键添加依赖桌面支持 `requestPinAppWidget`（Android 8.0+ 的 Pixel Launcher、大多数国产桌面均支持）；不支持的桌面会提示长按桌面添加。
- 桌面小组件的边界刷新使用 `AlarmManager.setAndAllowWhileIdle` 单次闹钟，系统深度休眠时可能有几分钟延迟，期间由 WorkManager 周期任务和 `updatePeriodMillis` 兜底。
- 小组件按设备当前时区计算时间；跨时区旅行后会在下一次刷新时自动按新时区显示。
- 课表网格在单节可用高度低于 44dp 的短屏设备上才会出现上下滚动。
- 作息时间以教务部公布时间为准；如学校调整作息，请修改 `PeriodTimes.kt`。
- 应用内开屏加载页固定展示约 0.9 秒，仅用于品牌展示与过渡，课表数据本身为同步读取。
