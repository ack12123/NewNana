package com.tutupai.newnana.data

import java.nio.charset.Charset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PinyinDataTest {
    @Test
    fun continuationBoundariesDoNotMergePinyinOrOmitCharacters() {
        assertEquals("nian", PinyinData.pinyinOf('年'))
        assertEquals("nian", PinyinData.pinyinOf('碾'))
        assertEquals("ren", PinyinData.pinyinOf('仁'))
        assertEquals("ren", PinyinData.pinyinOf('人'))
        assertEquals('R', initialLetterOf("人"))
        assertNull(PinyinData.pinyinOf('A'))
        assertNull(PinyinData.pinyinOf('。'))
    }

    @Test
    fun everyGb2312HanziHasOneAsciiSpelling() {
        val charset = Charset.forName("GB2312")
        val chars =
            buildSet {
                for (lead in 0xB0..0xF7) {
                    for (trail in 0xA1..0xFE) {
                        val char = String(byteArrayOf(lead.toByte(), trail.toByte()), charset).singleOrNull()
                        if (char != null && char in '\u4E00'..'\u9FFF') add(char)
                    }
                }
            }
        assertEquals(6763, chars.size, "完整标准字符域不能用抽样代替")
        val asciiSpelling = Regex("[a-z]+")
        chars.forEach { char ->
            val spelling = assertNotNull(PinyinData.pinyinOf(char), "GB2312 字符不能在续行边界丢失：$char")
            assertTrue(asciiSpelling.matches(spelling), "拼音不能粘入另一汉字：$char=$spelling")
        }
    }

    @Test
    fun realLongTitleMatchesFullPinyinAndInitialsOnlyWhenFuzzyEnabled() {
        val track = Track("得到年轻人的关注我很开心", "pinyin-regression.mp3")
        assertEquals("dedaonianqingrendeguanzhuwohenkaixin", pinyinOfName(track.name))
        assertEquals("ddnqrdgzwhkx", initialsOfName(track.name))
        assertTrue(track.matchesQuery("ddnqr", fuzzy = true))
        assertTrue(track.matchesQuery("nianqingren", fuzzy = true))
        assertTrue(!track.matchesQuery("ddnqr", fuzzy = false))
        assertTrue(!track.matchesQuery("nianqingren", fuzzy = false))
    }
}
