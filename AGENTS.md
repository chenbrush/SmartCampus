# SmartCampus 项目规则

本文件适用于整个仓库，是后续开发者和自动化代理必须遵守的项目约束。需求依据为《智慧校园项目规划方案_登录功能版.docx》和《项目一上报排行Android 工程配置.pdf》，需求边界与技术基线整理在 `docs/requirements.md` 和 `docs/architecture.md` 中。

## 1. 当前阶段与范围

- 当前仓库处于“工程初始化”阶段：只包含 Gradle、主题、资源、包目录和一个无业务逻辑的启动壳。
- 除非用户明确要求开始某个功能，否则不要添加登录、注册、打卡、排行榜、宿舍监测等业务代码。
- 文档中的功能均为待实现需求，不代表已经实现。不得用假数据、空实现或演示页面冒充完成。
- 登录与注册是本文档新增的必做扩展，但不能改变原实训核心考核范围。
- 不接入微信运动、Keep、真实物联网平台、支付、即时通信、教务、门禁或一卡通系统。

## 2. 云平台约束

- 班级排行榜云平台已确定为 Bmob；原 LeanCloud 方案不再采用。
- Bmob 直接依赖按文档声明为：Android SDK 4.2.5、RxJava 3.1.9、RxAndroid 3.0.2、OkHttp 4.8.1、Okio 2.2.2、Gson 2.8.5。版本统一维护在 `gradle/libs.versions.toml`。OkHttp 4.8.1 的传递依赖要求 Okio 2.7.0，Gradle 当前按冲突解析实际使用 2.7.0；不要擅自强制降级，除非先完成兼容性验证。
- 当前仅同步了客户端依赖，不代表排行榜已经实现。未得到明确功能任务前，不添加 `BmobApp`、Manifest 权限或 Provider、数据实体、上报、查询或界面代码。
- `network` 包用于后续 Bmob 接入封装；当前不创建 Retrofit 接口、Mock 服务或虚假的上报流程。
- 排行榜云端表为 `CZZYRankRecord`，字段为 `studentId`（String）、`nickName`（String）、`className`（String）、`steps`（Number/Integer）、`date`（String，`yyyy-MM-dd`）。同一学生同一天上报前先按 `studentId + date` 查询，存在则 `update()`，不存在才 `save()`。
- Bmob Application ID 等环境配置只能来自未纳入版本控制的本地配置或环境变量，禁止提交任何密钥，也不得硬编码进源码或资源。

## 3. 技术栈基线

- 开发语言：Java；界面使用 XML Views，不混用 Kotlin 或 Jetpack Compose。
- 包名与 `applicationId`：`com.chenbrush.smartcampus`。
- 构建：Gradle Wrapper 9.6.0、Android Gradle Plugin 9.5.3。
- Android：`minSdk = 29`、`compileSdk = 37`、`targetSdk = 37`。
- UI：AppCompat、Material 3 Expressive（Material Components `1.14.0`）、ConstraintLayout、RecyclerView；统一使用项目主题和资源。
- 本地存储：SharedPreferences 保存轻量配置与会话；SQLite 保存业务数据；不引入 Room 替代方案。
- 页面导航：仅使用显式 Intent、`startActivity()` 和 `finish()`；不使用隐式 Intent、路由框架或 Fragment 导航。
- 不为单一功能随意引入依赖。新增依赖前必须说明用途，并优先使用 Android SDK 或现有依赖。

## 4. 包结构与分层

源码根目录为 `app/src/main/java/com/chenbrush/smartcampus/`：

| 包 | 职责 |
| --- | --- |
| `activity` | Activity、页面生命周期、控件事件、显式页面跳转 |
| `adapter` | RecyclerView Adapter、ViewHolder、DiffUtil |
| `db` | SQLiteOpenHelper、数据库名、表名、列名和迁移 |
| `dao` | 单表或单业务数据的增删改查、条件查询、事务、日期去重 |
| `pref` | SharedPreferences 键名、读写和会话配置封装 |
| `model` | 用户、打卡、环境监测及后续排行榜实体 |
| `util` | 日期、校验、权限、密码哈希等无页面状态工具 |
| `network` | Bmob 接入封装预留；当前已完成依赖同步，尚未实现 |

依赖方向必须保持为：`activity -> adapter/dao/pref/util/model`，`dao -> db/model`，`db -> model`。禁止反向依赖，禁止 Activity 直接拼 SQL、持有 Cursor 或直接访问网络。

## 5. 功能实现规则

### 登录、注册与会话

- 学号是唯一账号；注册校验学号、昵称、班级、密码、确认密码和重复学号。
- 密码不得明文保存或记录到日志。使用随机盐和适合密码的标准派生算法（如 `PBKDF2WithHmacSHA256`），不得使用 MD5 或单次 SHA。
- 登录成功后保存会话及过期时间；启动与进入受保护页面前检查会话。
- 退出时清除会话，并通过任务栈和 Intent 标记确保返回键不能回到受保护页面。
- 数据库操作必须离开主线程，结果回到主线程更新 UI。

### 首页与导航

- 每个子页面提供返回入口并调用 `finish()`。
- 页面只通过显式 Intent 跳转；传参使用明确的 key 常量并校验空值。

### 运动打卡

- 步数或运动时长、完成进度、连续打卡天数来自真实本地数据，不展示伪造结果。
- 无计步传感器或权限被拒绝时必须允许手动录入，不得崩溃。
- 历史记录使用 RecyclerView、Adapter 和 ViewHolder，并正确处理数据刷新与复用。
- 每日目标存 SharedPreferences；打卡记录存 SQLite；同一日期由 DAO 去重。
- 仅在实现计步功能时声明并动态申请 `ACTIVITY_RECOGNITION` 权限。

### 智慧宿舍环境监测

- 温湿度、光照可由模拟数据产生，但界面必须明确其模拟属性，且阈值告警、设备开关与历史记录逻辑仍须真实生效。
- 阈值、灯光和风扇当前状态存 SharedPreferences；采集历史存 SQLite 并支持按时间查询。
- 对空数据、异常数值和重复操作进行防御，不崩溃。

### 班级排行榜

- 当前已同步 Bmob 及其配套依赖，但仍未编写任何云端或排行榜业务代码。
- 后续实现必须使用 `CZZYRankRecord` 表及约定字段，按班级和日期筛选，按 `steps` 降序展示前 20 名，并处理本人高亮与异常。
- Bmob 异步回调可直接更新 UI；不得在回调中吞掉异常，重复上报必须遵守先查后更新或新增的规则。

## 6. 数据与安全

- SharedPreferences 仅保存会话、用户摘要、会话过期时间、每日目标、权限申请状态、环境阈值和设备状态。
- SQLite 计划表为 `users`、`step_records`、`environment_records`；表名、列名和类型由 `db` 包集中管理。
- 所有数据库升级必须提供迁移路径，禁止仅改版本号后丢弃用户数据。
- 校验所有输入和外部 Intent 参数；Cursor、流和数据库连接必须正确关闭。
- 不采集真实姓名、位置、通讯录等非必要信息；日志不得包含密码、哈希、盐或会话凭据。
- 关闭不必要的自动备份，并在实现存储功能时补充备份策略评估。

## 7. 界面与资源规范

- 遵循 Material 3 Expressive 设计语义，采用黛青、朱砂、米白、赭石、竹青等传统文化配色；装饰不能降低可读性。
- 主题必须继承 `Theme.Material3Expressive.*`，新页面和新组件优先使用 `Widget.Material3Expressive.*`、Emphasized 文字样式以及 Expressive 组件和动效；默认组件样式由 Expressive 主题统一提供，不要无必要地显式写死为 `Widget.Material3.*`。
- 当前 Material 版本没有对应 `Widget.Material3Expressive.*` 样式时（例如 CardView、TextInputLayout、Chip），可使用 Material 3 对应样式作为兼容基线，并在文档或代码注释中注明原因；依赖升级后应重新评估。
- 页面使用 `MaterialToolbar`、`MaterialCardView`、`TextInputLayout`、Material Button、Chip、ProgressIndicator、Snackbar 等统一组件。
- 用户可见文本放 `strings.xml`，颜色放 `colors.xml`，间距放 `dimens.xml`，主题属性放主题文件。
- 布局文件命名：页面 `activity_*.xml`、列表项 `item_*.xml`、对话框 `dialog_*.xml`、复用块 `view_*.xml`。
- 控件 ID 使用语义前缀：`tv_`、`et_`、`til_`、`btn_`、`iv_`、`rv_`、`card_`、`chip_`、`sw_`、`tb_`、`progress_`。
- 类、方法和常量分别使用大驼峰、小驼峰、大写下划线；资源名使用小写下划线。
- 页面必须适配常见屏幕尺寸、横竖屏、系统栏和字体放大，不能依赖固定像素或截断关键信息。

## 8. 异步、异常与测试

- 数据库和网络操作禁止运行在主线程；异步结果回到主线程后才能操作 View。
- 权限拒绝、无传感器、网络失败、空数据、重复提交、非法输入和页面销毁都必须安全处理。
- 业务规则优先提供可做 JVM 单元测试的纯 Java 逻辑；数据库、RecyclerView 和关键页面流程在有对应功能后补充仪器测试。
- 每个功能任务至少验证编译、相关测试和静态检查；不能以“未写测试”为由跳过手工验收场景。

## 9. 构建与交付

- 优先使用仓库内 Gradle Wrapper：`gradlew.bat :app:assembleDebug`、`gradlew.bat testDebugUnitTest`、`gradlew.bat lintDebug`。
- 不提交 `local.properties`、`.gradle`、`build`、IDE 用户配置、APK、签名文件、密钥或云服务凭据。
- 修改配置或目录后同步更新 `README.md`、`docs/requirements.md` 或 `docs/architecture.md` 中受影响的内容。
- 每个里程碑结束前必须保留可编译状态，并按文档要求记录关键过程与验收证据。

