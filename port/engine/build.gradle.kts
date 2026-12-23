plugins {
    alias(libs.plugins.agp.lib)
    alias(libs.plugins.kotlin.android)
}

// 单 APK 合并（Phase 4）：原引擎（com.tomcat927.thanox.pro）作为 Android 库模块并入 port。
// compileSdk / minSdk / Java 版本由根 build.gradle.kts 的 subprojects{} 统一注入。
android {
    // 保留引擎原包名。namespace 与最终 applicationId 可独立；:app 的 namespace 仍为
    // github.tornaco.android.thanos，两者各自生成 R 类，互不冲突。
    namespace = "com.tomcat927.thanox.pro"
}

dependencies {
    // 4.1：空壳模块，先验证「以 port 为唯一构建根 + :app 依赖 :engine」能编译通过。
    // 4.2 迁入引擎 core/xposed 代码后，在此补依赖（libsu / xposed-api-82 / coroutines / shizuku 等）。
}
