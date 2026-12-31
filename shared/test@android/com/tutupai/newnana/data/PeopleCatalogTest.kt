package com.tutupai.newnana.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** 人物清单与链接解析：首页所有跳转都从这里出，属于纯逻辑，直接单测。 */
class PeopleCatalogTest {
    @Test
    fun anchorsAreTheThreeWithAudioLibrary() {
        assertEquals(listOf("nana", "kaixin", "sanmeng"), PeopleCatalog.anchors.map { it.id })
        assertTrue(PeopleCatalog.anchors.all { it.hasAudioLibrary })
    }

    @Test
    fun liveRoomsCoverAllSevenPeople() {
        assertEquals(
            listOf("娜娜", "开心姐", "三梦", "带刺玫瑰", "徐老太太", "钱老太太", "于姐"),
            PeopleCatalog.liveRooms.map { it.name },
        )
        // 主播同时在两个分区出现，但必须是同一个实例（id 唯一，方便反查）。
        assertEquals(
            7,
            PeopleCatalog.liveRooms
                .map { it.id }
                .distinct()
                .size,
        )
    }

    @Test
    fun liveRoomEntriesExcludePeopleAlreadyListedAsAnchors() {
        // 首页「直播间」分区展示的条目：三位主播已在「人物」分区出现，不再重复列出。
        assertEquals(
            listOf("dici_meigui", "xu_laotaitai", "qian_laotaitai", "yu_jie"),
            PeopleCatalog.liveRoomEntries.map { it.id },
        )
        val anchorIds = PeopleCatalog.anchors.map { it.id }.toSet()
        assertTrue(
            PeopleCatalog.liveRoomEntries.none { it.id in anchorIds },
            "直播间分区不应再出现人物分区里已有的人",
        )
        // 主播的直播间链接本身没有丢：卡片上同时给了「主页」与「直播」两档入口。
        PeopleCatalog.anchors.forEach { anchor ->
            assertEquals(
                2,
                anchor.accounts.size,
                "${anchor.name} 应登记两个平台，以便同时提供主页与直播入口",
            )
        }
    }

    @Test
    fun allDeduplicatesSharedPeople() {
        assertEquals(7, PeopleCatalog.all.size)
        assertEquals("开心姐", PeopleCatalog.byId("kaixin")?.name)
        assertNull(PeopleCatalog.byId("nobody"))
    }

    @Test
    fun unconfiguredAccountFallsBackToPlatformSearch() {
        val nana = PeopleCatalog.byId("nana")!!
        val target = nana.linkTarget(SocialPlatform.Douyin, EntryKind.Homepage)
        assertEquals("抖音主页", target.label)
        // 未登记账号 → 落到抖音站内搜索，且中文名已百分号编码。
        assertEquals("https://www.douyin.com/search/%E5%A8%9C%E5%A8%9C?type=user", target.url)
    }

    @Test
    fun configuredAccountWinsOverSearch() {
        val person =
            Person(
                id = "test",
                name = "测试",
                summary = "",
                accounts =
                    listOf(
                        PlatformAccount(
                            platform = SocialPlatform.Douyin,
                            homepageUrl = "https://www.douyin.com/user/abc",
                            liveUrl = "https://live.douyin.com/123",
                        ),
                    ),
            )
        assertEquals(
            "https://www.douyin.com/user/abc",
            person.linkTarget(SocialPlatform.Douyin, EntryKind.Homepage).url,
        )
        assertEquals(
            "https://live.douyin.com/123",
            person.linkTarget(SocialPlatform.Douyin, EntryKind.LiveRoom).url,
        )
    }

    @Test
    fun blankConfiguredUrlIsTreatedAsMissing() {
        val person =
            Person(
                id = "test",
                name = "测试",
                summary = "",
                accounts = listOf(PlatformAccount(SocialPlatform.Kuaishou, homepageUrl = "  ")),
            )
        assertEquals(
            SocialLinks.search(SocialPlatform.Kuaishou, "测试"),
            person.linkTarget(SocialPlatform.Kuaishou, EntryKind.Homepage).url,
        )
    }

    @Test
    fun urlEncodeKeepsUnreservedAndEscapesUtf8() {
        assertEquals("abcXYZ089-_.~", urlEncode("abcXYZ089-_.~"))
        assertEquals("%E5%B8%A6%E5%88%BA%E7%8E%AB%E7%91%B0", urlEncode("带刺玫瑰"))
        assertEquals("a%20b", urlEncode("a b"))
        assertEquals("%26%3D%3F", urlEncode("&=?"))
    }

    @Test
    fun everyPlatformHasAndroidPackages() {
        SocialPlatform.entries.forEach { platform ->
            assertTrue(platform.androidPackages.isNotEmpty(), "${platform.label} 缺少包名")
            assertTrue(platform.androidPackages.none { it.isBlank() })
        }
    }
}
