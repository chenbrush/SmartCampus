# 智慧校园（SmartCampus）

面向在校学生的 Android 原生校园运动健康与服务应用。项目依据《智慧校园项目规划方案_登录功能版.docx》和《项目一上报排行Android 工程配置.pdf》建设，当前已完成本地登录、注册、会话保持与自动登录，接入 Bmob 排行榜上报、更新与查询，并接入 NLE 云平台展示寝室环境、读取设备状态及控制首页风扇和灯光。

## 当前状态

- Java + XML Views 原生 Android 工程，包名 `com.chenbrush.smartcampus`。
- Material 3 Expressive 主题、传统文化基础色板和资源目录已建立。
- 已建立 `activity / adapter / db / dao / pref / model / network / util` 分层目录。
- 本地账号已落地：`users` 表保存学号、昵称、班级、随机盐和密码派生值；登录与注册均在后台线程访问 SQLite，密码使用 `PBKDF2WithHmacSHA256`，不以明文保存或记录。
- 启动入口为 `LoginActivity`，有效会话会自动进入 `MainActivity`；会话有效期为 7 天，过期、退出或会话信息不完整时会清除本地会话并回到登录页。
- 登录页可显式进入注册页，注册成功后返回并预填学号；账户页展示当前用户摘要并提供退出登录。
- 列表页提供 Material 3 Expressive 分段列表样式与通用 Adapter，展示“运动服务”“寝室监测”两个入口。
- 首页与运动页共用真实计步数据源：页面处于前台时监听 `TYPE_STEP_COUNTER`，将开机累计值换算为当日增量并保存跨进程基准；自动处理跨天、应用退到后台期间的步数、设备重启后的累计值归零以及手动修正，不依赖演示数据。首次进入运动页按需申请 `ACTIVITY_RECOGNITION`，拒绝权限或设备无计步传感器时仍可手动录入今日步数。
- 排行榜已实现上报与查询：运动页按 `studentId + date` 将今日步数同步到 Bmob 表 `CZZYRankRecord`，存在则更新、不存在则新增，并读取今日排名、距上一位步数和榜一步数；排行榜详情页按“班级 + 日期”查询，按步数降序展示前 20 名并高亮本人。
- `CZZYRankRecord.steps` 使用 `Number` 接收云端数值，兼容 Bmob Android SDK 4.2.5 在查询时把较大整数转为科学计数法后的二次反序列化，避免读取排行榜时报 `9002 / string to list error`。
- 排行榜云平台为 Bmob；客户端依赖已同步，`SmartCampus` 会在本地配置了 Application ID 时初始化，ID 仅从 `local.properties`（`bmob.applicationId`）、Gradle 属性或环境变量读取，不进入版本控制。
- 寝室监测已接入 NLE 云平台：首页“寝室数据”卡片和寝室监测页共用同一数据源，展示温度、湿度、光照度及风扇、灯光状态；页面处于活跃状态时立即刷新并每 5 秒轮询一次，失败时保留上次成功读数并提示状态。首页可控制风扇（`m_fan`）和灯光（`m_rotating_lamp`），设备离线或云平台不可达时两个开关自动禁用并置灰，恢复在线后重新启用；监测页仍只读展示。
- NLE 账号、密码与设备/传感器配置仅从 `local.properties`、Gradle 属性或环境变量注入 `BuildConfig`，不进入版本控制；Access Token 只保存在进程内存中，不写入 SharedPreferences 或日志。网络请求使用项目既有 OkHttp 4.8.1 + Gson 2.8.5 直连 HTTPS 接口，不引入额外依赖。

## 技术基线

| 项目 | 版本或方案 |
| --- | --- |
| 语言 | Java 11 |
| Gradle / AGP | 9.6.0 / 9.5.3 |
| Android SDK | min 29，compile/target 37 |
| 界面 | XML Views、AppCompat、Material 3 Expressive、ConstraintLayout |
| 列表 | RecyclerView + Adapter/ViewHolder + DiffUtil，Material 3 Expressive 分段列表样式 |
| 本地数据 | SharedPreferences + SQLite，不引入 Room |
| 页面跳转 | 显式 Intent |
| 排行榜云平台 | Bmob Android SDK 4.2.5 + RxJava 3 / RxAndroid 3 |
| 寝室监测云平台 | NLE 开放平台 HTTPS API |
| 网络与序列化配套 | OkHttp 4.8.1、Okio 2.2.2（声明版本）、Gson 2.8.5 |

Okio 按附件在版本目录中声明为 `2.2.2`；因 OkHttp `4.8.1` 的传递依赖要求 `2.7.0`，Gradle 当前实际解析为 `2.7.0`。

## 工程结构

```text
SmartCampus/
├── AGENTS.md
├── app/
│   └── src/main/
│       ├── java/com/chenbrush/smartcampus/
│       │   ├── activity/
│       │   ├── adapter/
│       │   ├── dao/
│       │   ├── db/
│       │   ├── model/
│       │   ├── network/        # Bmob 排行榜与 NLE 寝室监测云接入封装
│       │   ├── pref/
│       │   └── util/
│       └── res/
├── docs/
│   ├── architecture.md
│   └── requirements.md
└── gradle/libs.versions.toml
```

## 本地验证

在项目根目录运行：

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
.\gradlew.bat connectedDebugAndroidTest
```

`local.properties` 由本机 Android Studio 或开发者维护，不纳入版本控制。首次同步依赖需要可访问 Google Maven 和 Maven Central。

## 文档

- `AGENTS.md`：所有后续开发必须遵守的项目规则。
- `docs/requirements.md`：从规划文档提取并确认的需求基线、状态和验收范围。
- `docs/architecture.md`：包分层、页面边界、数据设计与云平台接入决策。

