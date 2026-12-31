import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
}

val localProperties = Properties().apply {
    val localPropertiesFile = rootProject.file("local.properties")
    if (localPropertiesFile.exists()) {
        localPropertiesFile.reader(Charsets.UTF_8).use { load(it) }
    }
}

fun configValue(
    propertyName: String,
    environmentName: String,
    defaultValue: String = ""
): String {
    return localProperties.getProperty(propertyName)
        ?: providers.gradleProperty(propertyName).orNull
        ?: System.getenv(environmentName)
        ?: defaultValue
}

fun buildConfigString(value: String): String {
    return "\"" + value
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")
        .replace("\n", "\\n")
        .replace("\r", "\\r") + "\""
}

val nlecloudCoreJar = tasks.register<Jar>("nlecloudCoreJar") {
    group = "build"
    description = "从 nlecloudII 胖 JAR 中提取业务类及其所需的 Retrofit 类。"
    archiveFileName = "nlecloudII-core.jar"
    destinationDirectory = layout.buildDirectory.dir("generated/nlecloudLibs")
    from(zipTree(layout.projectDirectory.file("libs/nlecloudII.jar"))) {
        include("cn/com/newland/**")
        include("retrofit2/**")
        exclude("retrofit2/adapter/rxjava/**")
        exclude("retrofit2/converter/scalars/**")
    }
}

android {
    namespace = "com.chenbrush.smartcampus"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.chenbrush.smartcampus"
        minSdk = 29
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField(
            "String",
            "BMOB_APPLICATION_ID",
            buildConfigString(configValue("bmob.applicationId", "BMOB_APPLICATION_ID"))
        )
        buildConfigField(
            "String",
            "NLE_CLOUD_ACCOUNT",
            buildConfigString(configValue("nlecloud.account", "NLE_CLOUD_ACCOUNT"))
        )
        buildConfigField(
            "String",
            "NLE_CLOUD_PASSWORD",
            buildConfigString(configValue("nlecloud.password", "NLE_CLOUD_PASSWORD"))
        )
        buildConfigField(
            "String",
            "NLE_CLOUD_BASE_URL",
            buildConfigString(
                configValue(
                    "nlecloud.baseUrl",
                    "NLE_CLOUD_BASE_URL",
                    "https://api.nlecloud.com/"
                )
            )
        )
        buildConfigField(
            "String",
            "NLE_CLOUD_DEVICE_ID",
            buildConfigString(
                configValue("nlecloud.deviceId", "NLE_CLOUD_DEVICE_ID", "100018969")
            )
        )
        buildConfigField(
            "String",
            "NLE_CLOUD_TAG_TEMP",
            buildConfigString(configValue("nlecloud.tagTemp", "NLE_CLOUD_TAG_TEMP", "m_temp"))
        )
        buildConfigField(
            "String",
            "NLE_CLOUD_TAG_HUM",
            buildConfigString(configValue("nlecloud.tagHum", "NLE_CLOUD_TAG_HUM", "m_hum"))
        )
        buildConfigField(
            "String",
            "NLE_CLOUD_TAG_LIGHT",
            buildConfigString(
                configValue("nlecloud.tagLight", "NLE_CLOUD_TAG_LIGHT", "m_light")
            )
        )
        buildConfigField(
            "String",
            "NLE_CLOUD_TAG_FAN",
            buildConfigString(configValue("nlecloud.tagFan", "NLE_CLOUD_TAG_FAN", "m_fan"))
        )
        buildConfigField(
            "String",
            "NLE_CLOUD_TAG_LAMP",
            buildConfigString(
                configValue(
                    "nlecloud.tagLamp",
                    "NLE_CLOUD_TAG_LAMP",
                    "m_rotating_lamp"
                )
            )
        )
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    sourceSets {
        getByName("main") {
            // 复用 app/libs 下按 ABI 分目录存放的本地 .so 文件。
            jniLibs.directories.add("libs")
        }
    }
    buildFeatures {
        viewBinding = true
        buildConfig = true
    }
    lint {
        // Bmob 4.2.5 自带通知辅助类，但当前启动壳尚未调用；暂不声明通知权限。
        disable += "NotificationPermission"
    }
    testOptions {
        unitTests {
            // BmobObject 构造时会调用 android.util.Log；主机测试不需要其返回值。
            isReturnDefaultValues = true
        }
    }
}

dependencies {
    implementation(libs.activity)
    implementation(libs.activity.ktx)
    implementation(libs.annotation)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.lifecycle.livedata.ktx)
    implementation(libs.lifecycle.viewmodel.ktx)
    implementation(libs.swiperefreshlayout)
    implementation(libs.material)
    implementation(libs.recyclerview)
    implementation(libs.bmob.android.sdk)
    implementation(libs.rxjava)
    implementation(libs.rxandroid)
    implementation(libs.okhttp)
    implementation(libs.okio)
    implementation(libs.gson)
    implementation(libs.fragment)
    // 高德 3D 地图 JAR 已包含同版本的搜索与定位 SDK，需排除单独重复的定位 JAR；
    // 高德原生渲染库与 NLE 原生库统一按 ABI 放在 libs 子目录中。
    // sources JAR 只用于查看源码，不参与编译和 APK 打包。
    // nlecloudII.jar 内嵌了旧版 Gson、OkHttp、Okio，直接使用会与现有依赖冲突，
    // 因此改用上面的任务提取出的干净 JAR。
    implementation(
        fileTree("libs") {
            include("*.jar")
            exclude(
                "AMap_Location_V11.3.300_20261110.jar",
                "nlecloudII.jar",
                "nlecloudII-sources.jar"
            )
        }
    )
    implementation(files("libs\\AMap3DMap_11.3.300_11.3.300.173_AMapSearch_9.8.1_AMapLocation_11.3.300_20261120.jar"))
    implementation(files("libs\\AMap3DMap_11.3.300_11.3.300.173_AMapSearch_9.8.1_AMapLocation_11.3.300_20261120.jar"))
    implementation(files(nlecloudCoreJar))
    testImplementation(libs.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)
}
