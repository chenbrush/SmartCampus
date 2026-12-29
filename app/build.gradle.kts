import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
}

val localProperties = Properties().apply {
    val localPropertiesFile = rootProject.file("local.properties")
    if (localPropertiesFile.exists()) {
        localPropertiesFile.inputStream().use { load(it) }
    }
}

fun bmobApplicationId(): String {
    return localProperties.getProperty("bmob.applicationId")
        ?: providers.gradleProperty("bmob.applicationId").orNull
        ?: System.getenv("BMOB_APPLICATION_ID")
        ?: ""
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
            "\"${bmobApplicationId().replace("\\", "\\\\").replace("\"", "\\\"")}\""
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
    implementation("com.github.Netsnake-TN:ExpressivepullToRefresh:v1.0.5")
    testImplementation(libs.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)
}
