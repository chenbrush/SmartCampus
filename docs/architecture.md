# 工程架构

## 1. 当前基线

应用已提供 Material 3 Expressive 主题、基础资源和统一分层。本地登录、注册与自动登录已完成：`db` 包维护 `users` 表，`dao.UserDao` 负责用户查询、注册、登录校验与昵称更新，`util.PasswordHasher` 使用随机盐和 PBKDF2，`pref.SessionPrefs` 保存 7 天有效会话。账户页可进入 `activity.ChangeNicknameActivity` 修改昵称，成功后同时更新数据库和当前会话摘要；学号为登录账号与排行榜关联标识，其修改能力尚未实现。`LoginActivity` 是启动入口，有效会话自动进入 `MainActivity`；主界面、运动、宿舍和排行榜页面均检查会话。列表页已提供可复用的 Material 3 Expressive 分段列表样式与通用 Adapter，并展示“运动服务”“寝室监测”两个入口。首页与运动页共同观察 `util.StepRepository` 的今日步数，前台通过 `util.StepCounterHelper` 监听硬件 `TYPE_STEP_COUNTER`，退到后台或页面暂停时释放监听；“运动服务”可设置每日目标、手动修正今日步数并同步到 Bmob，首页与运动页展示班级排名摘要，“查看排行榜”进入前 20 名详情页。“寝室监测”已通过 `network.DormitoryCloudRepository` 接入 NLE 云平台，首页“寝室数据”卡片与 `DormitorySensorActivity` 共同观察五项云端读数并每 5 秒刷新；首页可按设备在线状态控制风扇与灯光，监测页保持只读；阈值告警、运动打卡历史和环境记录表仍待对应功能实现。

应用不启用 Material You 壁纸动态配色，浅色与深色模式始终使用 `colors.xml` 和对应夜间资源定义的传统文化语义色；工具栏返回图标跟随当前模式的 `colorOnSurface`。

## 2. 分层与依赖

```text
app/src/main/java/com/chenbrush/smartcampus/
├── activity/   页面展示、输入事件、显式 Intent、生命周期
├── adapter/    RecyclerView 列表适配与复用
├── db/         SQLiteOpenHelper、库名、表名、列名、升级迁移
├── dao/        查询、写入、事务、日期去重
├── pref/       SharedPreferences 读写与键名
├── model/      不依赖 Android 视图的业务数据对象
├── network/    Bmob 排行榜与 NLE 寝室监测云接入封装
└── util/       无页面状态的校验、日期、权限、哈希工具
```

依赖方向：

```text
activity -> adapter / dao / pref / util / model
adapter  -> model / util
dao      -> db / model / util
pref     -> model
db       -> model
network  -> model（已实现 Bmob 排行榜与 NLE 寝室数据解析、轮询、在线状态检查和控制）
```

Activity 不写 SQL、不管理 Cursor、不直接调用云 SDK。DAO 不持有 Activity 或 View。工具类不保存页面状态。

## 3. 页面与导航

页面按 `activity` 包内独立 Activity 实现，布局为 `activity_*.xml`。导航仅使用显式 Intent，子页面返回调用 `finish()`。

计划边界：

- 启动分流：`LoginActivity` 根据本地会话进入登录页或首页。
- 登录页 -> 注册页；注册成功返回登录页并预填学号。
- 首页 -> 运动打卡、排行榜、宿舍监测、个人中心。
- 运动打卡 -> 历史记录；目标设置可用页面或对话框。
- 个人中心 -> 资料修改、退出登录。

页面不得通过隐式 Intent、路由表或 Fragment 导航实现。

## 4. 状态与数据所有权

- `pref`：登录会话及过期时间、用户摘要、每日目标、权限状态、环境阈值和设备开关。
- `db`：仅负责数据库定义和版本迁移。
- `dao`：唯一允许访问 SQLite 的层，负责条件查询、事务及同一日期打卡记录去重。
- `model`：用户、打卡记录、环境记录；排行榜实体为 `CZZYRankRecord`，类名与 Bmob 表名保持一致。

### 计步数据流

`TYPE_STEP_COUNTER` 返回设备开机以来累计步数，不能直接作为今日步数展示。`util.DailyStepTracker` 以纯 Java 状态机维护“统计日期、今日步数、最近传感器累计值”：当天首个事件建立基准，后续按增量累加；应用退到后台期间硬件继续累计，返回前台后的首次事件会补上这段增量；传感器累计值变小视为设备重启并保留当天已有步数后重新建立基准；跨天时清零并重新等待基准。`StepAndSportPrefs` 原子保存统计日期、今日步数和最近累计值，因此进程被杀后仍可继续计算。

`util.StepRepository` 以单例和引用计数管理传感器：任意首页或运动页处于前台时只需保持一次注册，全部暂停后卸载监听；若页面持续运行跨过本地零点，会在零点后刷新为 0。`LiveData<Integer>` 是首页和运动页共同观察的唯一 UI 数据源。用户手动修正步数时先更新今日步数并清除旧基准，下一次传感器事件只建立新基准、不追加上一次手动修改前的历史累计值，之后继续累加真实增量。首次进入运动页才申请 `ACTIVITY_RECOGNITION`，无传感器或用户拒绝授权时不注册监听并提示可手动录入。

### 运动计时数据流

从运动页进入 `StartSportActivity` 后立即开始计时，界面按秒显示 `时:分:秒`。`util.SportTimer` 是无 Android 依赖的状态机，页面把 `SystemClock.elapsedRealtime()` 作为单调时钟传入；暂停会结算并冻结累计时长，继续时接着累计，停止后保留最终时长并禁用计时按钮。页面通过主线程 `Handler` 仅刷新显示，切到后台时移除回调但仍按单调时钟保留运行时间，回到前台后直接追赶实际时长；Activity 重建时通过实例状态恢复累计时间、运行/暂停/停止状态。

停止时使用 `SportTimer.elapsedMillis()` 的本次有效运动时长做判断，而不是使用设备开机时长。达到 1 分钟时，把完整分钟数累加到 `StepAndSportPrefs` 的当前自然周汇总；不足 1 分钟时先弹出确认框，取消后继续保留当前计时，确认停止则不保存。周汇总同时保存周一日期 `week_sport_start_date`，跨周后旧累计值不再计入；没有周起始日期的旧版累计值按 0 处理，避免继续展示旧逻辑误存的设备开机分钟数。`SportActivity` 显示并绘制该累计值，目标值仅作为进度上限。

这里的 SharedPreferences 周汇总只服务于现有“周运动量”进度卡片，不是正式的运动打卡记录；按日期去重的时长、历史记录与连续打卡仍应在后续打卡功能中落入 SQLite。通过工具栏或系统返回离开页面不等同于点击“停止”，不会保存本次计时。

会话检查已接入受保护页面与主界面恢复前台流程。登录成功写入用户摘要、登录状态与过期时间；会话过期、缺失或退出登录时清除会话，并通过 `FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_CLEAR_TASK` 回到登录页，阻断返回键回到受保护页面。

## 5. 异步模型

- SQLite 读写和网络请求都必须在工作线程执行；用户注册与登录通过单线程 `ExecutorService` 执行，Bmob 请求通过单线程 `CLOUD_EXECUTOR` 串行执行；NLE 请求通过 OkHttp 异步 `enqueue()` 执行并合并重叠请求，结果统一切回主线程后再更新 UI、进度或提示。
- 页面提交操作后不在结果返回前假定成功；结果切回主线程后再更新 UI、进度或提示。
- `SensorEventListener` 固定注册到主线程 Handler，传感器事件和 `LiveData` UI 更新都在主线程执行；`DailyStepTracker` 的计算无 Android 依赖，可由 JVM 单元测试直接验证。
- Activity 销毁后回调会检查生命周期与 ViewBinding，不再向失效 View 回写结果。

## 6. 云平台接入决策

班级排行榜云平台已由 LeanCloud 改为 Bmob。排行榜使用以下模块级客户端依赖：

- Bmob Android SDK 4.2.5
- RxJava 3.1.9、RxAndroid 3.0.2
- OkHttp 4.8.1、Okio 2.2.2
- Gson 2.8.5

这些版本统一登记在 `gradle/libs.versions.toml`，由模块级 `app/build.gradle.kts` 引用。`settings.gradle.kts` 已包含 Maven Central，无需增加额外仓库。

Okio 的直接依赖声明为文档指定的 `2.2.2`；由于 OkHttp `4.8.1` 的传递依赖要求 `2.7.0`，Gradle 的版本冲突解析实际选择 `2.7.0`。当前不对其强制降级，避免引入与 OkHttp 的运行时兼容风险。

已添加 `SmartCampus` 中的 `Bmob.initialize` 入口（仅在本地配置了 Application ID 时执行）、排行榜实体 `CZZYRankRecord`、网络封装 `RankRepository` 和 `RankActivity` 界面，并在 Manifest 注册 Bmob 官方 `BmobContentProvider`。`RankRepository` 负责今日步数先查后更新或新增、班级当日排名摘要查询，以及按步数降序查询前 20 名；`RankActivity` 仍为只读展示页。未添加 `BmobApp` 或冗余 Bmob 权限。Application ID 从 `local.properties` 的 `bmob.applicationId`、Gradle 属性或环境变量注入，不进入源码和资源。

Bmob `4.2.5` 自带通知辅助类，在目标版本为 Android 37 时会触发 `NotificationPermission` Lint 检查。由于当前没有通知功能或相关调用，`app/build.gradle.kts` 暂不放开通知权限，仅关闭该项 Lint；实现通知能力时必须重新评估并移除该豁免。

后续排行榜采用 Bmob `CZZYRankRecord` 表，字段为 `studentId`、`nickName`、`className`、`steps`、`date`。日期统一使用 `yyyy-MM-dd`；同一学生同一天按 `studentId + date` 查询，存在则更新，否则新增，禁止直接重复 `save()`。

Bmob Android SDK `4.2.5` 查询结果时会先把 JSON 数组解析为 `List`，再把元素转成 JSON 字符串并反序列化为实体。`steps` 若声明为 `Integer`，较大整数会被 Gson 写成科学计数法（例如 `1.88888888E8`），二次解析时抛出 `NumberFormatException`，并被 SDK 吞掉后返回 `9002 / string to list error`。实体因此以 `Number` 保存原始数值，再由 `getSteps()` 还原并限制到非负 `Integer` 范围；上传时 `setSteps(Integer)` 仍序列化为整数。

Bmob SDK 的 Manifest 默认声明 `allowBackup=true`；应用通过 Manifest 合并规则保留自身的 `allowBackup=false` 和备份排除策略，不能为了接入 SDK 放开本地账号数据备份。

### NLE 寝室监测云接入

寝室监测使用 NLE 开放平台 HTTPS API：`POST Users/Login` 获取 Access Token，`GET Devices/Status?devIds=...` 读取目标设备在线状态，`GET devices/{deviceId}/Sensors?apiTags=...` 按标签读取五项传感器。Access Token 通过 `AccessToken` 请求头传递，仅缓存在 `DormitoryCloudRepository` 进程内存中；登录失败、接口拒绝或应用进程重启后重新认证。

仓库未把 `app/libs/nlecloudII.jar` 整包直接加入依赖：该胖包自带旧版 Gson、OkHttp、Okio 与 Retrofit，会与项目基线产生重复类冲突。`app/build.gradle.kts` 中的 `nlecloudCoreJar` 任务会在构建目录生成 `nlecloudII-core.jar`，只提取 `cn.com.newland` 业务类及其所需的 Retrofit 核心与 Gson 转换器，排除内嵌的旧版公共库和 RxJava 适配器。这样既能使用本地 NLE SDK，也继续统一使用项目的 OkHttp 4.8.1 与 Gson 2.8.5，不增加外部依赖。

该 SDK 的 `SensorInfo.Value` 固定声明为 `String`，无法兼容云端实际返回的 JSON 数字。当前 `DormitoryCloudRepository` 仍使用 `DormitoryCloudPayloadParser` 以 JSON 树兼容数字、字符串和布尔读数，不依赖 SDK 的实体反序列化结果。

### 本地 SDK 与原生库

`app/libs` 是本地二进制依赖目录。模块通过 `fileTree` 自动引入其中的普通 JAR；`AMap3DMap_11.3.300_11.3.300.173_AMapSearch_9.8.1_AMapLocation_11.3.300_20261120.jar` 已包含同版本高德搜索与定位 SDK，因此单独重复的 `AMap_Location_V11.3.300_20261110.jar` 保留在目录中但不加入 classpath，`nlecloudII-sources.jar` 仅用于查看源码，也不参与编译和打包。

`app/libs/arm64-v8a` 与 `app/libs/armeabi-v7a` 中的 `libAMapSDK_MAP_v11_3_300.so`（高德地图渲染）和 `libapssdk.so` 通过 `jniLibs.directories` 接入，构建时会分别打包到 APK 对应的 ABI 目录。后续新增本地 JAR 时直接放入 `app/libs` 即可；新增原生库时继续按 ABI 目录存放。

`DormitoryCloudRepository` 以单例 `LiveData<DormitorySensorSnapshot>` 作为首页与监测页唯一数据源：只有存在活跃观察者时启动，首次立即请求，之后每 `5000ms` 请求一次；同一时刻最多一个 NLE 请求在执行。每轮先按设备 ID 解析 `IsOnline`，再读取五项传感器；刷新失败时保留上次成功快照并标记为过期且禁用控制，避免把旧数据伪装成最新数据。账号、密码、设备 ID、基础 URL 与传感器标签通过 `local.properties`、Gradle 属性或环境变量注入 `BuildConfig`，禁止硬编码或提交真实凭据；日志只记录阶段、HTTP 状态码与异常类型，不输出账号、密码、令牌或原始响应。

首页风扇和灯光分别通过 `POST Cmds?deviceId=...&apiTag=m_fan` 与 `apiTag=m_rotating_lamp` 控制，请求体 `1` 表示开启、`0` 表示关闭。`DormitoryCloudRepository` 仅在最近一次刷新成功、目标设备在线且该开关读数有效时允许下发；请求处理中拒绝重复提交。只有云平台响应 `Status == 0` 才视为指令已接受，随后立即作废旧轮询并重新读取真实状态；失败时恢复开关、发布错误快照并禁用控制。`MainFragment` 根据快照动态设置 `MaterialSwitch.enabled`，离线、云平台不可达、读数缺失或控制处理中时开关禁用并按主题禁用态置灰，恢复在线并取得新快照后自动重新启用。`DormitorySensorActivity` 仍为只读状态列表。

## 7. 安全设计

- 密码使用 16 字节随机盐和 `PBKDF2WithHmacSHA256`（210,000 次迭代）派生，验证使用 `MessageDigest.isEqual` 恒定时间比较；禁止明文、MD5 或单次 SHA。
- 仅写入必要用户信息；日志不输出密码、哈希、盐或凭据。
- 自动备份关闭，避免本地账号数据在无明确策略时进入系统备份。
- 外部输入、Intent 参数和数据库查询结果均需校验；Cursor 和资源必须关闭。
- 后续新增网络能力时只允许 HTTPS，密钥不进入版本控制。
- SharedPreferences 会话只保存学号、昵称、班级、登录标记与过期时间，不保存密码、哈希或盐。

## 8. 界面基线

- 主题继承 `Theme.Material3Expressive.DayNight.NoActionBar`，配合动态色彩和统一品牌色板。Toolbar、BottomNavigationView、ProgressIndicator、ButtonGroup 以及未显式覆盖样式的 Button 由该主题映射到 Expressive 样式；描边按钮等非默认变体显式使用 `Widget.Material3Expressive.*`。
- 当前 Material Components `1.14.0` 未提供 CardView、TextInputLayout、Chip 的 `Widget.Material3Expressive.*` 对应样式，这些组件保留 Material 3 基线；`TextAppearance.Material3.*.Emphasized` 属于 Expressive 强调字形，可继续用于标题。后续升级 Material 版本时应复查并优先迁移到 Expressive 样式。
- 基础色包括黛青、朱砂、米白、赭石、竹青；夜间模式使用独立语义色。
- 组件和视觉由资源驱动，不在布局中散落颜色、尺寸和用户文案。
- 登录与注册使用 Material 3 基线 `TextInputLayout`（当前 Material 1.14.0 未提供 Expressive 对应样式）、Expressive 强调标题与按钮样式，并通过可滚动容器适配软键盘和字体放大。
- `ListFragment` 的 `RecyclerView` 使用 `SegmentedListAdapter` 和 `SegmentedListItemStyler`，按 Material 3 Expressive 分段列表基线呈现：项间距 `2dp`，首项 `16dp/4dp`、中间项 `4dp`、末项 `4dp/16dp`，单项为 `16dp` 全圆角。
- 分段列表当前展示“运动服务”“寝室监测”两个入口，不填充运动或监测业务数据；后续接入真实业务数据时映射为 `SegmentedListAdapter.Item` 并调用 `submitItems()`，不得向生产页面填充演示数据。
- 首页“寝室数据”卡片与 `DormitorySensorActivity` 的分段列表共用 `DormitorySensorFormatter`：温度、湿度、光照度带单位展示，状态行显示加载、最近成功更新时间、失败重试、设备离线或数据过期提示。首页风扇与灯光使用可操作 `MaterialSwitch`，以云端最新读数和设备在线状态决定选中态与可用态；监测页对应项继续只读展示“开启/关闭”。
- 传统文化纹样只作低干扰装饰，不能牺牲对比度、触控尺寸或性能。

