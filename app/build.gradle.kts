import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.tomcat927.thanox.pro"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.tomcat927.thanox.pro"
        minSdk = 26
        targetSdk = 35
        // versionCode 自动时间递增：默认「自 2020-01-01 UTC 起的分钟数」，避免手写常量忘记 +1 导致
        // 更新检测永远判定「已是最新」（旧值写死 12 → 新包也是 12 → 12>12 恒 false）。
        // 发布/CI 可显式覆盖：-PthanoxVersionCode=NNN 或环境变量 THANOX_VERSION_CODE。
        val base2020 = Instant.parse("2020-01-01T00:00:00Z").toEpochMilli()
        val autoVersionCode = ((System.currentTimeMillis() - base2020) / 60_000L).toInt()
        versionCode = System.getenv("THANOX_VERSION_CODE")?.toIntOrNull()
            ?: (project.findProperty("thanoxVersionCode") as String?)?.toIntOrNull()
            ?: autoVersionCode
        // versionName 默认日期（UTC），可覆盖：-PthanoxVersionName=X / THANOX_VERSION_NAME。
        versionName = System.getenv("THANOX_VERSION_NAME")
            ?: (project.findProperty("thanoxVersionName") as String?)
            ?: DateTimeFormatter.ofPattern("yyyy.MM.dd").format(Instant.now().atZone(ZoneOffset.UTC))
    }

    signingConfigs {
        create("release") {
            val ksPath = System.getenv("THANOX_KEYSTORE")
            if (!ksPath.isNullOrBlank()) {
                storeFile = file(ksPath)
                storePassword = System.getenv("THANOX_KEYSTORE_PASSWORD") ?: ""
                keyAlias = System.getenv("THANOX_KEY_ALIAS") ?: ""
                keyPassword = System.getenv("THANOX_KEY_PASSWORD") ?: ""
                // 显式指定 keystore 类型：.p12/.pfx => PKCS12，否则 JKS（可用 THANOX_KEYSTORE_TYPE 覆盖）。
                storeType = System.getenv("THANOX_KEYSTORE_TYPE")?.takeIf { it.isNotBlank() }
                    ?: if (ksPath.lowercase().endsWith(".p12") || ksPath.lowercase().endsWith(".pfx")) "PKCS12" else "JKS"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = if (System.getenv("THANOX_KEYSTORE").isNullOrBlank())
                signingConfigs.getByName("debug")
            else
                signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.09.03"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.6")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")
    // Xposed 模块 API（与官方同源：Thanox 仓库自带 xposed-api-82.jar），仅编译期
    compileOnly(files("libs/xposed-api-82.jar"))
    debugImplementation("androidx.compose.ui:ui-tooling")
}
