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

// P0.1(当前)：只编译公开的客户端 SDK `:android_framework:base`，验证
// 工具链(JDK21/AGP8.10/Kotlin2.1.20/Gradle8.11.1) + AIDL 代码生成 + lombok + buildSrc 插件。
// 后续阶段逐步放开下面被注释的公开模块（P0.2 补 res/module_common，P0.3 补 app UI）。
// 私有模块（:android_framework:services|db|patchx*、:modules:module_sub|feature_launcher、
//   :shizuku:*、:third_party:sec_net）不在公开仓，永不 include；其能力由我们的 XposedServer 适配层替代。
include(":android_framework:base")
// include(":android_framework:res")

// include(":modules:module_common")
// include(":modules:module_filepicker")
// include(":shortcut_stub")
// include(":annotation_processors:xposed_hook_annotation")
// include(":annotation_processors:xposed_hook_compiler")
// include(":third_party:dateformatter")
// include(":third_party:recyclerview-fastscroll")
// include(":third_party:search")
// include(":third_party:apkbuilder")
// include(":third_party:time-duration-picker")
// include(":third_party:remix")
// include(":third_party:compose-color-picker")
// include(":third_party:reorderable")
// include(":third_party:libxposed:interface")
// include(":third_party:libxposed:service")
// include(":third_party:libxposed:api")
// include(":android_framework:res")
// include(":android_framework:patchx-lib")
// include(":android_framework:hidden-api")
// include(":android_framework:dex-maker")
// include(":android_framework:patch-common")
// include(":android_framework:patch-magisk:module")
// include(":android_framework:patch-magisk:bridge")
// include(":android_framework:patch-magisk:bridge-dex-app")
// include(":android_framework:patch-magisk:patch-framework")
// include(":app")
