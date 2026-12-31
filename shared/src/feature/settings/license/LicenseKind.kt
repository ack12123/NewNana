package com.tutupai.newnana.feature.settings.license

/** 应用内可完整查看的开源许可证类型；[fullText] 由 tools/sync_license_texts.py 与 licenses/ 同步。 */
internal enum class LicenseKind(
    val id: String,
    val shortName: String,
    val title: String,
    val fullText: String,
) {
    APACHE_2(
        id = "apache-2.0",
        shortName = "Apache-2.0",
        title = "Apache License 2.0",
        fullText = APACHE_2_LICENSE_TEXT,
    ),
    MIT(
        id = "mit",
        shortName = "MIT",
        title = "MIT License",
        fullText = MIT_LICENSE_TEXT,
    ),
    BSD_3_CLAUSE(
        id = "bsd-3-clause",
        shortName = "BSD-3-Clause",
        title = "BSD 3-Clause License",
        fullText = BSD_3_LICENSE_TEXT,
    ),
    OFL_1_1(
        id = "ofl-1.1",
        shortName = "SIL OFL 1.1",
        title = "SIL Open Font License 1.1",
        fullText = OFL_1_1_LICENSE_TEXT,
    ),
    ;

    companion object {
        fun fromId(id: String): LicenseKind? = entries.firstOrNull { it.id == id }
    }
}
