package com.tutupai.newnana.data

/**
 * 外部平台（抖音 / 快手）。
 *
 * @param label 界面文案。
 * @param androidPackages Android 侧定向拉起 App 时依次尝试的包名
 *   （含极速版，用户装的是哪个都能命中）。
 */
enum class SocialPlatform(
    val label: String,
    val androidPackages: List<String>,
) {
    Douyin(
        label = "抖音",
        androidPackages = listOf("com.ss.android.ugc.aweme", "com.ss.android.ugc.aweme.lite"),
    ),
    Kuaishou(
        label = "快手",
        androidPackages = listOf("com.smile.gifmaker", "com.kuaishou.nebula"),
    ),
}

/** 人物在某个平台的账号登记。字段留空表示「尚未登记具体账号」，跳转自动回落到站内搜索。 */
data class PlatformAccount(
    val platform: SocialPlatform,
    /** 主页直链，如 `https://www.douyin.com/user/MS4wLjAB...`。 */
    val homepageUrl: String? = null,
    /** 直播间直链，如 `https://live.douyin.com/123456789`。 */
    val liveUrl: String? = null,
)

/** 首页展示的一个人物。新增人物 = 往 [PeopleCatalog] 里加一条，界面无需改动。 */
data class Person(
    val id: String,
    val name: String,
    /** 卡片副标题：音频数量 / 身份说明。 */
    val summary: String,
    val accounts: List<PlatformAccount>,
) {
    fun account(platform: SocialPlatform): PlatformAccount? = accounts.firstOrNull { it.platform == platform }
}

/** 入口类型：主页 / 直播间。文案直接拼进按钮（「抖音主页」「快手直播」）。 */
enum class EntryKind(
    val label: String,
) {
    Homepage("主页"),
    LiveRoom("直播"),
}

/** 一次跳转的最终目标：平台 + 类型 + 已解析好的 URL。 */
data class LinkTarget(
    val personId: String,
    val personName: String,
    val platform: SocialPlatform,
    val kind: EntryKind,
    val url: String,
) {
    /** 按钮文案，如「抖音主页」「快手直播」。 */
    val label: String get() = platform.label + kind.label
}

/**
 * 解析人物在指定平台、指定类型的跳转目标。
 *
 * 优先级：**登记的直链 → 平台站内搜索**。这样即使还没填真实账号，
 * 点击也一定落到「这个人在该平台的搜索结果」，不会出现死链。
 */
fun Person.linkTarget(
    platform: SocialPlatform,
    kind: EntryKind,
): LinkTarget {
    val account = account(platform)
    val configured =
        when (kind) {
            EntryKind.Homepage -> account?.homepageUrl
            EntryKind.LiveRoom -> account?.liveUrl
        }
    return LinkTarget(
        personId = id,
        personName = name,
        platform = platform,
        kind = kind,
        url = configured?.takeIf { it.isNotBlank() } ?: SocialLinks.search(platform, name),
    )
}

/** 平台 URL 模板。集中在这里，新增平台只需补一个 [SocialPlatform] 分支。 */
object SocialLinks {
    /** 站内搜索页：未登记账号时的兜底落点。 */
    fun search(
        platform: SocialPlatform,
        keyword: String,
    ): String {
        val q = urlEncode(keyword)
        return when (platform) {
            SocialPlatform.Douyin -> "https://www.douyin.com/search/$q?type=user"
            SocialPlatform.Kuaishou -> "https://www.kuaishou.com/search/video?searchKey=$q"
        }
    }
}

/**
 * 最小百分号编码（RFC 3986 unreserved 之外全部转义）。
 *
 * common 里没有 `URLEncoder`，而人物名是中文，直接拼进 URL 会被浏览器二次解码成乱码，
 * 因此这里按 UTF-8 字节手工编码；纯函数，可在 JVM 单测里直接验证。
 */
fun urlEncode(value: String): String =
    buildString(value.length) {
        for (byte in value.encodeToByteArray()) {
            val code = byte.toInt() and 0xFF
            val char = code.toChar()
            val unreserved =
                char in 'A'..'Z' || char in 'a'..'z' || char in '0'..'9' ||
                    char == '-' || char == '_' || char == '.' || char == '~'
            if (unreserved) {
                append(char)
            } else {
                append('%')
                append(HEX[code shr 4])
                append(HEX[code and 0x0F])
            }
        }
    }

private const val HEX = "0123456789ABCDEF"

/**
 * 人物清单。
 *
 * 新增人物：往 [all] 里加一条 [Person]；想从「跳站内搜索」升级成「直跳账号」，只补
 * [PlatformAccount.homepageUrl] / [liveUrl]。若同时要开通站内音频库，再到
 * [AudioLibraryCatalog.entries] 注册对应曲库即可——[anchors] 与首页入口会自动跟随。
 */
object PeopleCatalog {
    private val nana =
        Person(
            id = "nana",
            name = "娜娜",
            summary = "俄罗斯娜娜 · 音频 ${AudioCatalog.nanaCategories.sumOf { it.tracks.size }} 首",
            accounts =
                listOf(
                    PlatformAccount(SocialPlatform.Kuaishou),
                    PlatformAccount(SocialPlatform.Douyin),
                ),
        )

    private val kaixin =
        Person(
            id = "kaixin",
            name = "开心姐",
            summary = "音频 ${AudioCatalog.tracksOf("开心姐").size} 首",
            accounts =
                listOf(
                    PlatformAccount(SocialPlatform.Kuaishou),
                    PlatformAccount(SocialPlatform.Douyin),
                ),
        )

    private val sanmeng =
        Person(
            id = "sanmeng",
            name = "三梦",
            summary = "音频 ${AudioCatalog.tracksOf("三梦").size} 首",
            accounts =
                listOf(
                    PlatformAccount(SocialPlatform.Kuaishou),
                    PlatformAccount(SocialPlatform.Douyin),
                ),
        )

    /** 全部人物（人物分区 + 直播间去重），供按 id 反查。 */
    val all: List<Person> =
        listOf(
            nana,
            kaixin,
            sanmeng,
            Person(
                id = "dici_meigui",
                name = "带刺玫瑰",
                summary = "直播间",
                accounts =
                    listOf(
                        PlatformAccount(SocialPlatform.Kuaishou),
                        PlatformAccount(SocialPlatform.Douyin),
                    ),
            ),
            Person(
                id = "xu_laotaitai",
                name = "徐老太太",
                summary = "直播间",
                accounts =
                    listOf(
                        PlatformAccount(SocialPlatform.Kuaishou),
                        PlatformAccount(SocialPlatform.Douyin),
                    ),
            ),
            Person(
                id = "qian_laotaitai",
                name = "钱老太太",
                summary = "直播间",
                accounts =
                    listOf(
                        PlatformAccount(SocialPlatform.Kuaishou),
                        PlatformAccount(SocialPlatform.Douyin),
                    ),
            ),
            Person(
                id = "yu_jie",
                name = "于姐",
                summary = "直播间",
                accounts =
                    listOf(
                        PlatformAccount(SocialPlatform.Kuaishou),
                        PlatformAccount(SocialPlatform.Douyin),
                    ),
            ),
        )

    /** 有音频库的主播：首页「人物」分区的卡片，由 [AudioLibraryCatalog] 自动推导。 */
    val anchors: List<Person> = all.filter { it.hasAudioLibrary }

    /** 直播间分区：所有人物都登记了直播间，展示时排除已在「人物」分区露面的主播。 */
    val liveRooms: List<Person> = all

    /** 首页「直播间」分区实际展示的人物：已在「人物」分区露过面的主播不再重复出现。 */
    val liveRoomEntries: List<Person> = all.filter { !it.hasAudioLibrary }

    private val peopleById: Map<String, Person> = all.associateBy { it.id }

    fun byId(id: String): Person? = peopleById[id]
}
