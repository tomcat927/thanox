@file:Suppress("UnstableApiUsage")

rootProject.name = "Thanox"

pluginManagement {
    repositories {
        gradlePluginPortal()
        google()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.PREFER_SETTINGS)
    repositories {
        google()
        mavenCentral()
        mavenLocal()

        maven(url = "https://maven.aliyun.com/repository/public/")
        maven(url = "https://jitpack.io")
        maven(url = "https://oss.sonatype.org/content/repositories/snapshots")
        jcenter()
    }
}

// 仅包含公开模块。私有子模块（:android_framework:services|db|patchx*、:modules:module_sub|
//   :modules:module_feature_launcher、:shizuku:*、:third_party:sec_net、:android_framework:tests）
// 不在公开仓，永不 include；其运行时能力由本项目自研的 XposedServer 适配层替代。

// ---- 客户端 SDK 与资源 ----
include(":android_framework:base")   // 纯 JVM 客户端 SDK（ThanosManager + 49 个 AIDL）
include(":android_framework:res")    // 公共资源（android library）

// ---- 公共 UI 基础模块（P0.2 验证 Android 库全链路）----
include(":modules:module_common")
include(":modules:module_filepicker")

// ---- 公共第三方模块 ----
include(":third_party:dateformatter")
include(":third_party:recyclerview-fastscroll")
include(":third_party:search")
include(":third_party:apkbuilder")
include(":third_party:time-duration-picker")
include(":third_party:remix")
include(":third_party:compose-color-picker")
include(":third_party:reorderable")
include(":third_party:libxposed:interface")
include(":third_party:libxposed:service")
include(":third_party:libxposed:api")

// ---- 官方 App UI（P0.3）----
include(":app")

// ---- 引擎（单 APK 合并 Phase 4）：原 com.tomcat927.thanox.pro 作为库模块并入 ----
include(":engine")
// include(":shortcut_stub")
