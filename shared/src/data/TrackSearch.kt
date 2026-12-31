package com.tutupai.newnana.data

/** 归入 `#` 段的字符：数字、符号，以及拼音表覆盖不到的字符。 */
const val SECTION_OTHER: Char = '#'

/**
 * 词条首字母（A–Z，或 [SECTION_OTHER]）。
 *
 * 规则与桌面抽屉（LawnChair / Pixel Launcher）一致：
 * - 跳过空白与前导标点，取第一个**有意义**的字符；
 * - ASCII 字母直接大写；
 * - 数字归入 `#`（不做「按数值排序」的额外语义）；
 * - 汉字取拼音首字母（见 [PinyinData]）；
 * - 表外字符（生僻字、emoji 等）归入 `#`。
 */
fun initialLetterOf(name: String): Char {
    for (ch in name) {
        when {
            ch.isWhitespace() -> {
                continue
            }

            ch in 'a'..'z' -> {
                return ch.uppercaseChar()
            }

            ch in 'A'..'Z' -> {
                return ch
            }

            ch in '0'..'9' -> {
                return SECTION_OTHER
            }

            ch.code < 0x80 -> {
                continue
            }

            // ASCII 标点：跳过，继续看下一个字
            else -> {
                val py = PinyinData.pinyinOf(ch)
                if (py != null) return py[0].uppercaseChar()
                if (ch.isLetterOrDigit()) return SECTION_OTHER
                // 全角标点等：跳过
            }
        }
    }
    return SECTION_OTHER
}

/** 名称的全拼串（小写、无声调、只保留字母）：`娜娜` → `nana`。 */
fun pinyinOfName(name: String): String =
    buildString(name.length * 3) {
        for (ch in name) {
            if (ch in 'a'..'z' || ch in 'A'..'Z') {
                append(ch.lowercaseChar())
            } else {
                PinyinData.pinyinOf(ch)?.let(::append)
            }
        }
    }

/** 名称的拼音首字母串（小写）：`中国的兄弟姐妹们` → `zgd`. */
fun initialsOfName(name: String): String =
    buildString(name.length) {
        for (ch in name) {
            if (ch in 'a'..'z' || ch in 'A'..'Z') {
                append(ch.lowercaseChar())
            } else {
                PinyinData.pinyinOf(ch)?.let { append(it[0]) }
            }
        }
    }

/** needle 的字符是否按顺序（不必连续）出现在 hay 中。 */
fun isSubsequence(
    needle: String,
    hay: String,
): Boolean {
    if (needle.isEmpty()) return true
    var i = 0
    for (ch in hay) {
        if (ch == needle[i]) {
            i++
            if (i == needle.length) return true
        }
    }
    return false
}

/**
 * 搜索结果只依赖不可变的 Track；保存在外部缓存中，避免给 Track 增加不稳定字段
 * （Track 会作为 Composable 参数使用，保持 data class 的稳定性以便跳过重组）。
 */
private class TrackSearchFields(
    private val name: String,
) {
    val pinyinName: String by lazy { pinyinOfName(name) }
    val pinyinInitials: String by lazy { initialsOfName(name) }
    val compactLowerName: String by lazy { name.lowercase().filterNot { it.isWhitespace() } }
    val sectionLetter: Char by lazy { initialLetterOf(name) }
}

private const val MAX_SEARCH_FIELD_CACHE_ENTRIES = 1024

/**
 * 搜索字段缓存（只在组合线程读写）：曲目总量远小于上限，超限时整体清空，避免长期运行时无限增长。
 */
private val trackSearchFields = HashMap<Track, TrackSearchFields>()

private fun Track.searchFields(): TrackSearchFields {
    trackSearchFields[this]?.let { return it }
    val fields = TrackSearchFields(name)
    if (trackSearchFields.size >= MAX_SEARCH_FIELD_CACHE_ENTRIES) trackSearchFields.clear()
    trackSearchFields[this] = fields
    return fields
}

private fun Track.matchesPreparedQuery(
    q: String,
    needle: String?,
): Boolean {
    if (name.contains(q, ignoreCase = true)) return true
    if (needle == null) return false
    if (needle.isEmpty()) return true
    val fields = searchFields()
    if (fields.pinyinName.contains(needle)) return true
    if (isSubsequence(needle, fields.pinyinInitials)) return true
    return isSubsequence(needle, fields.compactLowerName)
}

/**
 * 单条词条是否命中查询。
 *
 * - [fuzzy] = false（纯匹配）：仅名称的大小写不敏感**子串**匹配——结果可预测、无噪声；
 * - [fuzzy] = true（模糊匹配）依次尝试：
 *   1. 名称子串（与纯匹配一致，保证模糊模式下不会漏掉精确命中）；
 *   2. 全拼子串：`nana` → 娜娜、`xihuan` → 喜欢…；
 *   3. 拼音首字母子序列：`zgd` → 中国的兄弟姐妹们、`nn` → 娜娜…；
 *   4. 名称字符子序列：允许跳过中间字，`性别改变` 也能命中「你们连我的性别都给我改变」。
 *
 * 纯匹配用子串而不是子序列，是因为子序列对中文的噪声太大
 * （任意两个字几乎都能在长句里找到），会让「精确查找」失去意义。
 */
fun Track.matchesQuery(
    query: String,
    fuzzy: Boolean = false,
): Boolean {
    val q = query.trim()
    if (q.isEmpty()) return true
    val needle = if (fuzzy) q.lowercase().filterNot { it.isWhitespace() } else null
    return matchesPreparedQuery(q, needle)
}

/**
 * 按名称过滤曲目。
 *
 * 空白查询视为无过滤（直接返回自身，保持调用方「无查询 = 原列表」的语义）。
 * [fuzzy] 见 [matchesQuery]。
 */
fun List<Track>.filterByQuery(
    query: String,
    fuzzy: Boolean = false,
): List<Track> {
    val q = query.trim()
    if (q.isEmpty()) return this
    // 一次查询只规整一次 needle，避免逐条 Track 重复 trim / lowercase / filterNot。
    val needle = if (fuzzy) q.lowercase().filterNot { it.isWhitespace() } else null
    return filter { it.matchesPreparedQuery(q, needle) }
}

/** 一个字母分段（A–Z 或 `#`）及其曲目。 */
data class LetterSection(
    val letter: Char,
    val tracks: List<Track>,
)

/**
 * 按首字母把曲目切成 A–Z / `#` 分段，供字母索引栏跳转。
 *
 * - 段内保持**输入顺序**（清单顺序），不做二次排序：只按首字母分组已经足够定位，
 *   而按拼音全序排序需要逐字比较全拼，收益低、且会打乱与清单/文件名的一致性；
 * - `#` 段永远排最后（数字/符号开头不参与字母序）。
 */
fun List<Track>.toLetterSections(): List<LetterSection> {
    if (isEmpty()) return emptyList()
    val buckets = LinkedHashMap<Char, MutableList<Track>>()
    for (track in this) {
        buckets.getOrPut(track.searchFields().sectionLetter) { mutableListOf() }.add(track)
    }
    return buckets.entries
        .sortedWith(compareBy({ it.key == SECTION_OTHER }, { it.key }))
        .map { LetterSection(it.key, it.value) }
}
