plugins {
    alias(libs.plugins.agp.lib)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.compose.compiler)
}

// 单 APK 合并（Phase 4）：原引擎（com.tomcat927.thanox.pro）作为 Android 库模块并入 port。
// compileSdk / minSdk / Java 版本由根 build.gradle.kts 的 subprojects{} 统一注入。
android {
    // 保留引擎原包名。namespace 与最终 applicationId 可独立；:app 的 namespace 仍为
    // github.tornaco.android.thanos，两者各自生成 R 类，互不冲突。
    namespace = "com.tomcat927.thanox.pro"

    buildFeatures {
        compose = true
    }
}

dependencies {
    testImplementation(libs.junit)

    // Xposed 模块 API（与官方同源：xposed-api-82.jar，仅编译期；CI 从上游 android_sdk 拉取）。
    compileOnly(files(project.rootProject.file("android_sdk/xposed-api-82.jar")))

    // 引擎 core/xposed 代码依赖（对齐根工程 app/build.gradle.kts 的版本）。
    implementation(libs.kotlinx.coroutines.android)
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")

    // LockActivity 使用 Compose。
    implementation(libs.core.ktx)
    implementation(libs.activity.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
}
