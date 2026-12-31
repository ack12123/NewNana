package com.tutupai.newnana.data

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AudioLibraryCatalogTest {
    @Test
    fun registryIsTheSingleSourceForAnchorsNavigationAndTracks() {
        assertEquals(listOf("nana", "kaixin", "sanmeng"), AudioLibraryCatalog.entries.map { it.personId })
        assertEquals(PeopleCatalog.anchors.map { it.id }, AudioLibraryCatalog.entries.map { it.personId })
        assertTrue(PeopleCatalog.anchors.all { it.hasAudioLibrary })
        assertTrue(AudioLibraryCatalog.entries.all { it.allTracks.isNotEmpty() })
    }

    @Test
    fun lookupAndRailIndexFollowRegistrationOrder() {
        assertEquals(AudioLibrary.Nana, AudioLibraryCatalog.forPerson("nana"))
        assertEquals(-1, AudioLibraryCatalog.indexOfPerson("unknown"))
        assertNull(AudioLibraryCatalog.forPerson("unknown"))
        assertEquals(0, AudioLibraryCatalog.railIndexFor("unknown"))
        assertEquals(1, AudioLibraryCatalog.railIndexFor("nana"))
        assertEquals(2, AudioLibraryCatalog.railIndexFor("kaixin"))
        assertEquals(3, AudioLibraryCatalog.railIndexFor("sanmeng"))
    }

    @Test
    fun letterLibrariesExposeExistingCatalogTracks() {
        val kaixin = AudioLibraryCatalog.forPerson("kaixin") as AudioLibrary.Letter
        val sanmeng = AudioLibraryCatalog.forPerson("sanmeng") as AudioLibrary.Letter
        assertEquals("开心姐", kaixin.title)
        assertEquals(AudioCatalog.tracksOf("开心姐"), kaixin.allTracks)
        assertEquals("三梦", sanmeng.title)
        assertEquals(AudioCatalog.tracksOf("三梦"), sanmeng.allTracks)
    }

    @Test
    fun randomPoolCoversAllRegisteredLibraries() {
        val pool = AudioLibraryCatalog.entries.flatMap { it.allTracks }
        assertEquals(
            AudioCatalog.nanaCategories.sumOf { it.tracks.size } +
                AudioCatalog.letterTracks.values.sumOf { it.size },
            pool.size,
        )
    }
}
