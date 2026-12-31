package com.tutupai.newnana.feature.settings

import com.tutupai.newnana.feature.settings.license.LicenseKind
import com.tutupai.newnana.feature.settings.license.ThirdPartyComponents
import com.tutupai.newnana.feature.settings.license.componentsUsing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 应用内许可目录：四类许可全文齐全，组件清单覆盖运行时依赖且无重复或空项。 */
class LicenseCatalogTest {
    @Test
    fun everyLicenseKindHasTextAndAtLeastOneComponent() {
        LicenseKind.entries.forEach { kind ->
            assertTrue("${kind.id} title blank", kind.title.isNotBlank())
            assertTrue("${kind.id} text too short", kind.fullText.length > 1_000)
            val components = componentsUsing(kind)
            assertTrue("${kind.id} has no components", components.isNotEmpty())
            components.forEach { component ->
                assertEquals(kind, component.license)
                assertTrue(component.name.isNotBlank())
                assertTrue(component.version.isNotBlank())
                assertTrue(component.usage.isNotBlank())
                assertTrue(component.copyright.isNotBlank())
                assertTrue(component.projectUrl.startsWith("https://"))
            }
        }
    }

    @Test
    fun fullTextsAreDistinctAndContainExpectedLicenseHeading() {
        val texts = LicenseKind.entries.associateWith { it.fullText }
        assertEquals(LicenseKind.entries.size, texts.values.toSet().size)
        assertTrue(texts.getValue(LicenseKind.APACHE_2).contains("Apache License"))
        assertTrue(texts.getValue(LicenseKind.APACHE_2).contains("Version 2.0"))
        assertTrue(texts.getValue(LicenseKind.MIT).contains("MIT License"))
        assertTrue(texts.getValue(LicenseKind.BSD_3_CLAUSE).contains("Redistribution and use in source and binary forms"))
        assertTrue(texts.getValue(LicenseKind.OFL_1_1).contains("SIL OPEN FONT LICENSE"))
    }

    @Test
    fun catalogCoversRuntimeDependenciesWithoutDuplicates() {
        val names = ThirdPartyComponents.map { it.name }
        assertEquals(names.size, names.toSet().size)
        val required =
            setOf(
                "Miuix",
                "Compose Multiplatform",
                "Kotlin",
                "kotlinx.coroutines",
                "kotlinx.serialization",
                "AndroidX",
                "MaterialKolor",
                "Material Color Utilities",
                "Skiko",
                "Skia",
                "Noto Sans SC",
            )
        assertTrue("missing: ${required - names.toSet()}", names.containsAll(required))
    }

    @Test
    fun licenseIdLookupRoundTripsAndRejectsUnknownIds() {
        LicenseKind.entries.forEach { kind ->
            assertEquals(kind, LicenseKind.fromId(kind.id))
        }
        assertNotNull(LicenseKind.fromId("mit"))
        assertNull(LicenseKind.fromId("unknown"))
    }
}
