package com.tutupai.newnana.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertTrue

/** TrackSearch：名称包含匹配的纯函数单测。 */
class TrackSearchTest {
    private fun track(
        name: String,
        path: String = "$name.mp3",
    ) = Track(name = name, path = path)

    private val tracks =
        listOf(
            track("你们连我的性别都给我改变"),
            track("中国的兄弟姐妹们好"),
            track("我是俄罗斯娜娜"),
            track("EmptyFolder"),
        )

    @Test
    fun emptyQueryReturnsAll() {
        assertEquals(tracks, tracks.filterByQuery(""))
    }

    @Test
    fun blankQueryReturnsAll() {
        assertEquals(tracks, tracks.filterByQuery("   "))
        assertEquals(tracks, tracks.filterByQuery("\t\n "))
    }

    @Test
    fun matchesCaseInsensitively() {
        val result = tracks.filterByQuery("emptyfolder")
        assertEquals(listOf(tracks[3]), result)
        val upper = tracks.filterByQuery("EMPTYFOLDER")
        assertEquals(listOf(tracks[3]), upper)
    }

    @Test
    fun trimsQueryWhitespace() {
        val result = tracks.filterByQuery("  娜娜  ")
        assertEquals(listOf(tracks[2]), result)
    }

    @Test
    fun noMatchReturnsEmpty() {
        assertTrue(tracks.filterByQuery("不存在的曲目").isEmpty())
    }

    @Test
    fun multipleMatches() {
        val result = tracks.filterByQuery("我")
        assertEquals(listOf(tracks[0], tracks[2]), result)
    }

    @Test
    fun matchesSubstringAnywhere() {
        val result = tracks.filterByQuery("性别")
        assertEquals(listOf(tracks[0]), result)
    }

    @Test
    fun doesNotMatchByPath() {
        val withPath = listOf(track("无关名称", "娜娜.mp3"))
        assertTrue(withPath.filterByQuery("娜娜").isEmpty(), "path 不参与匹配")
    }

    @Test
    fun returnsNewListInstance() {
        // 注意：空 query 走的是 return this 捷径（同一实例）；过滤路径才新建列表。
        val result = tracks.filterByQuery("我")
        assertNotSame(tracks, result)
    }

    @Test
    fun emptySourceList() {
        assertTrue(emptyList<Track>().filterByQuery("任意").isEmpty())
        assertEquals(emptyList(), emptyList<Track>().filterByQuery(""))
    }

    @Test
    fun initialLetterOfChineseUsesPinyin() {
        assertEquals('N', initialLetterOf("娜娜"))
        assertEquals('Z', initialLetterOf("中国的兄弟姐妹们好"))
        assertEquals('E', initialLetterOf("俄罗斯娜娜"))
    }

    @Test
    fun initialLetterOfAsciiAndOther() {
        assertEquals('E', initialLetterOf("EmptyFolder"))
        assertEquals('E', initialLetterOf("emptyfolder"))
        // 数字开头归入 #（与桌面抽屉一致，不按数值排序）
        assertEquals(SECTION_OTHER, initialLetterOf("1没有哈"))
        assertEquals(SECTION_OTHER, initialLetterOf(""))
        assertEquals(SECTION_OTHER, initialLetterOf("   "))
    }

    @Test
    fun initialLetterSkipsLeadingPunctuation() {
        // 前导全角标点不参与定级，取第一个有意义的字
        assertEquals('H', initialLetterOf("，好"))
    }

    @Test
    fun pinyinAndInitials() {
        assertEquals("nana", pinyinOfName("娜娜"))
        assertEquals("zgd", initialsOfName("中国的"))
        // 非汉字字符不贡献拼音
        assertEquals("nanab", pinyinOfName("娜娜b"))
    }

    @Test
    fun subsequenceHelper() {
        assertTrue(isSubsequence("abc", "a-x-b-y-c"))
        assertTrue(isSubsequence("", "任意"))
        assertTrue(!isSubsequence("acb", "abc"))
    }

    private val fuzzyTracks =
        listOf(
            track("娜娜"),
            track("开心姐"),
            track("你们连我的性别都给我改变"),
        )

    @Test
    fun pureModeDoesNotMatchPinyin() {
        assertTrue(fuzzyTracks.filterByQuery("nana").isEmpty(), "纯匹配不看拼音")
    }

    @Test
    fun fuzzyMatchesFullPinyin() {
        assertEquals(listOf(fuzzyTracks[0]), fuzzyTracks.filterByQuery("nana", fuzzy = true))
    }

    @Test
    fun fuzzyMatchesPinyinInitials() {
        assertEquals(listOf(fuzzyTracks[0]), fuzzyTracks.filterByQuery("nn", fuzzy = true))
        assertEquals(listOf(fuzzyTracks[1]), fuzzyTracks.filterByQuery("kxj", fuzzy = true))
    }

    @Test
    fun fuzzyMatchesSkippedCharacters() {
        assertEquals(
            listOf(fuzzyTracks[2]),
            fuzzyTracks.filterByQuery("性别改变", fuzzy = true),
            "模糊模式允许跳过中间字",
        )
        assertTrue(
            fuzzyTracks.filterByQuery("性别改变").isEmpty(),
            "纯模式仍是连续子串",
        )
    }

    @Test
    fun fuzzyStillKeepsExactHits() {
        assertEquals(listOf(fuzzyTracks[2]), fuzzyTracks.filterByQuery("性别", fuzzy = true))
    }

    @Test
    fun blankQueryIgnoresFuzzyFlag() {
        assertEquals(fuzzyTracks, fuzzyTracks.filterByQuery("  ", fuzzy = true))
    }

    @Test
    fun sectionsSortedWithHashLast() {
        val list = listOf(track("1没有哈"), track("中国"), track("安心"), track("3个"))
        val sections = list.toLetterSections()
        assertEquals(listOf('A', 'Z', SECTION_OTHER), sections.map { it.letter })
        assertEquals(listOf(track("1没有哈"), track("3个")), sections.last().tracks)
    }

    @Test
    fun sectionsKeepInputOrderWithinLetter() {
        val list = listOf(track("安心"), track("爱我"), track("骄傲"))
        val sections = list.toLetterSections()
        assertEquals(listOf('A', 'J'), sections.map { it.letter })
        assertEquals(listOf(track("安心"), track("爱我")), sections.first().tracks, "段内保持输入顺序")
    }

    @Test
    fun emptyListHasNoSections() {
        assertTrue(emptyList<Track>().toLetterSections().isEmpty())
    }
}
