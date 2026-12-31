package com.tutupai.newnana.data

/**
 * 站内音频库的页面形态与数据入口。
 *
 * 人物与曲库的对应关系只在本文件注册一次：首页人物卡、侧栏导航、路由分发和随机播放池都从
 * [AudioLibraryCatalog] 读取。新增一位带音频库的人物：在外部音频目录（默认 `../NewNana-audio`）下建以人物名命名的一级
 * 目录（娜娜的新分类则建在 `娜娜/` 下），运行 `tools/gen_catalog.py`，再在 [AudioLibraryCatalog.entries]
 * 里补一条并把人物加入 [PeopleCatalog.all]。
 */
sealed interface AudioLibrary {
    val personId: String
    val title: String

    /** 该音频库包含的全部曲目，供随机播放等跨库功能使用。 */
    val allTracks: List<Track>

    /** 娜娜：拥有「失去 / 恢复 / 更多」分类页签与字母索引的专属曲库页。 */
    data object Nana : AudioLibrary {
        override val personId: String = "nana"
        override val title: String = "娜娜"
        override val allTracks: List<Track>
            get() = AudioCatalog.nanaCategories.flatMap { it.tracks }
    }

    /** 单字母库（开心姐 / 三梦，以及后续新增人物共用）。 */
    data class Letter(
        override val personId: String,
        override val title: String,
        override val allTracks: List<Track>,
    ) : AudioLibrary
}

/** 人物音频库注册表：导航、路由与曲目数据的唯一来源。 */
object AudioLibraryCatalog {
    val entries: List<AudioLibrary> =
        listOf(
            AudioLibrary.Nana,
            AudioLibrary.Letter(
                personId = "kaixin",
                title = "开心姐",
                allTracks = AudioCatalog.tracksOf("开心姐"),
            ),
            AudioLibrary.Letter(
                personId = "sanmeng",
                title = "三梦",
                allTracks = AudioCatalog.tracksOf("三梦"),
            ),
        )

    private val byPersonId: Map<String, AudioLibrary> = entries.associateBy { it.personId }

    /** 曲目路径一级目录 → 来源文案（如 "开心姐" → "开心姐语音库"），从已注册音频库派生，不写死人物名。 */
    private val sourceLabelByFolder: Map<String, String> by lazy {
        entries
            .mapNotNull { library ->
                val folder =
                    library.allTracks
                        .firstOrNull()
                        ?.path
                        ?.substringBefore('/') ?: return@mapNotNull null
                folder to "${library.title}语音库"
            }.toMap()
    }

    /** 曲目所属音频库的来源文案；路径不属于任何已注册音频库时返回 null，由调用方决定兜底文案。 */
    fun sourceLabelOf(track: Track): String? = sourceLabelByFolder[track.path.substringBefore('/')]

    fun forPerson(personId: String): AudioLibrary? = byPersonId[personId]

    fun indexOfPerson(personId: String): Int = entries.indexOfFirst { it.personId == personId }

    /** 侧栏顺序里的索引：0 保留给首页，1..n 对应 [entries] 顺序。 */
    fun railIndexFor(personId: String): Int = indexOfPerson(personId).takeIf { it >= 0 }?.plus(1) ?: 0
}

/** 是否拥有站内音频库，直接以 [AudioLibraryCatalog] 为单一事实来源。 */
val Person.hasAudioLibrary: Boolean
    get() = AudioLibraryCatalog.forPerson(id) != null
