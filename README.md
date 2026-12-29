# 智慧校园（SmartCampus）

面向在校学生的 Android 原生校园运动健康与服务应用。项目依据《智慧校园项目规划方案_登录功能版.docx》和《项目一上报排行Android 工程配置.pdf》建设，当前已完成工程初始化和 Bmob 客户端依赖同步，不包含任何业务功能实现。

## 当前状态

- Java + XML Views 原生 Android 工程，包名 `com.chenbrush.smartcampus`。
- Material 3 Expressive 主题、传统文化基础色板和资源目录已建立。
- 已建立 `activity / adapter / db / dao / pref / model / network / util` 分层目录。
- 保留最小启动壳 `MainActivity`，列表页提供 Material 3 Expressive 分段列表样式与通用 Adapter，当前展示“运动服务”“寝室监测”两个入口，尚未接入对应业务页面。
- 登录注册、首页、运动打卡、环境监测等功能尚未开发。
- 排行榜已实现只读查询：按“班级 + 日期”查询 Bmob 表 `CZZYRankRecord`，按步数降序展示前 20 名并高亮本人；步数上报（先查后更新或新增）尚未实现。
- 排行榜云平台为 Bmob；客户端依赖已同步，`SmartCampus` 会在本地配置了 Application ID 时初始化，ID 仅从 `local.properties`（`bmob.applicationId`）、Gradle 属性或环境变量读取，不进入版本控制。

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
| 云平台 | Bmob Android SDK 4.2.5 + RxJava 3 / RxAndroid 3 |
| 云平台配套 | OkHttp 4.8.1、Okio 2.2.2（声明版本）、Gson 2.8.5 |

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
│       │   ├── network/        # Bmob 接入预留，当前仅同步依赖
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
- `docs/architecture.md`：包分层、页面边界、数据设计与云服务占位决策。

