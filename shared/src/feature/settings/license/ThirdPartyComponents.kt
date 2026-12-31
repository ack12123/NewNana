package com.tutupai.newnana.feature.settings.license

/** 随应用分发或参与构建的第三方组件；与 THIRD_PARTY_NOTICES.md 的运行时清单保持一致。 */
internal data class ThirdPartyComponent(
    val name: String,
    val version: String,
    val usage: String,
    val license: LicenseKind?,
    val copyright: String,
    val projectUrl: String,
    val licenseLabel: String = license?.shortName ?: "专有许可",
)

internal val ThirdPartyComponents =
    listOf(
        ThirdPartyComponent(
            name = "Miuix",
            version = "0.9.5-rc07",
            usage = "界面组件、偏好设置、液态玻璃、符号图标与导航转场",
            license = LicenseKind.APACHE_2,
            copyright = "Copyright compose-miuix-ui contributors",
            projectUrl = "https://github.com/compose-miuix-ui/miuix",
        ),
        ThirdPartyComponent(
            name = "Compose Multiplatform",
            version = "1.13.0",
            usage = "共享 UI、布局、动画与 Compose 资源",
            license = LicenseKind.APACHE_2,
            copyright = "Copyright JetBrains s.r.o. and contributors",
            projectUrl = "https://github.com/JetBrains/compose-multiplatform",
        ),
        ThirdPartyComponent(
            name = "Kotlin",
            version = "2.5.0",
            usage = "语言、标准库与 serialization 编译器插件",
            license = LicenseKind.APACHE_2,
            copyright = "Copyright JetBrains s.r.o. and Kotlin contributors",
            projectUrl = "https://github.com/JetBrains/kotlin",
        ),
        ThirdPartyComponent(
            name = "kotlinx.coroutines",
            version = "随 Compose 提供",
            usage = "协程调度与异步任务",
            license = LicenseKind.APACHE_2,
            copyright = "Copyright JetBrains s.r.o. and contributors",
            projectUrl = "https://github.com/Kotlin/kotlinx.coroutines",
        ),
        ThirdPartyComponent(
            name = "kotlinx.serialization",
            version = "1.13.0",
            usage = "数据模型与返回栈序列化",
            license = LicenseKind.APACHE_2,
            copyright = "Copyright JetBrains s.r.o. and contributors",
            projectUrl = "https://github.com/Kotlin/kotlinx.serialization",
        ),
        ThirdPartyComponent(
            name = "AndroidX",
            version = "Activity 1.13.1 等",
            usage = "Activity、Lifecycle、NavigationEvent 与启动页基础设施",
            license = LicenseKind.APACHE_2,
            copyright = "Copyright The Android Open Source Project",
            projectUrl = "https://android.googlesource.com/platform/frameworks/support",
        ),
        ThirdPartyComponent(
            name = "MaterialKolor",
            version = "6.1.0",
            usage = "Material You 配色接口与 Kotlin 移植",
            license = LicenseKind.MIT,
            copyright = "Copyright (c) 2026 Jordon de Hoog",
            projectUrl = "https://github.com/jordond/MaterialKolor",
        ),
        ThirdPartyComponent(
            name = "Material Color Utilities",
            version = "6.1.0",
            usage = "HCT 取色与动态配色算法",
            license = LicenseKind.APACHE_2,
            copyright = "Copyright 2021 Google LLC",
            projectUrl = "https://github.com/material-foundation/material-color-utilities",
        ),
        ThirdPartyComponent(
            name = "Skiko",
            version = "Web 运行时",
            usage = "Compose Web 的 Canvas 与 Skia 绑定",
            license = LicenseKind.APACHE_2,
            copyright = "Copyright JetBrains s.r.o. and contributors",
            projectUrl = "https://github.com/JetBrains/skiko",
        ),
        ThirdPartyComponent(
            name = "Skia",
            version = "随 Skiko 提供",
            usage = "Web 端 2D 图形渲染引擎",
            license = LicenseKind.BSD_3_CLAUSE,
            copyright = "Copyright (c) 2011 Google Inc.",
            projectUrl = "https://skia.org/",
        ),
        ThirdPartyComponent(
            name = "MiSans",
            version = "Web 官方 CDN 按需子集",
            usage = "Web 主字体（Xiaomi HyperOS / MIUI 官方默认字体）；Android 使用系统默认字体",
            license = null,
            licenseLabel = "MiSans 字体协议",
            copyright = "Copyright © 2020-2023 Beijing Xiaomi Mobile Software Co., Ltd.",
            projectUrl = "https://hyperos.mi.com/font/zh/",
        ),
        ThirdPartyComponent(
            name = "Noto Sans SC",
            version = "Web 回退字体子集",
            usage = "Web 字体回退（MiSans 不可用或缺失字符）与生僻字 / emoji 回退",
            license = LicenseKind.OFL_1_1,
            copyright = "Copyright 2014-2021 Adobe，Reserved Font Name 'Source'",
            projectUrl = "https://github.com/google/fonts/tree/main/ofl/notosanssc",
        ),
    )

internal fun componentsUsing(license: LicenseKind): List<ThirdPartyComponent> = ThirdPartyComponents.filter { it.license == license }
