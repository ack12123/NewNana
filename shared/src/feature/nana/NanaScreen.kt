package com.tutupai.newnana.feature.nana

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.tutupai.newnana.data.AudioCatalog
import com.tutupai.newnana.data.Category
import com.tutupai.newnana.data.Track
import com.tutupai.newnana.data.filterByQuery
import com.tutupai.newnana.data.toLetterSections
import com.tutupai.newnana.player.PlayerController
import com.tutupai.newnana.settings.LocalAppSettings
import com.tutupai.newnana.ui.GlassPageScaffold
import com.tutupai.newnana.ui.components.AlphabetIndexBar
import com.tutupai.newnana.ui.components.AudioCategoryTabs
import com.tutupai.newnana.ui.components.IndexBarVerticalMargin
import com.tutupai.newnana.ui.components.LETTER_SECTION_ITEM_STRIDE
import com.tutupai.newnana.ui.components.LibraryBottomDock
import com.tutupai.newnana.ui.components.MIN_INDEX_BAR_LETTERS
import com.tutupai.newnana.ui.components.PlaybackErrorHint
import com.tutupai.newnana.ui.components.SearchResultsOverlay
import com.tutupai.newnana.ui.components.TrackCard
import com.tutupai.newnana.ui.components.TrackCardDefaultEndPadding
import com.tutupai.newnana.ui.components.TrackCardIndexedEndPadding
import com.tutupai.newnana.ui.components.TrackEmptyHint
import com.tutupai.newnana.ui.components.fadeItem
import com.tutupai.newnana.ui.components.letterSectionIndex
import com.tutupai.newnana.ui.components.letterTrackSections
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTitle

private const val TAB_LOSS = 0
private const val TAB_RECOVERY = 1
private const val TAB_MORE = 2
private const val COMPACT_SECTION_MAX_TRACKS = 60
private const val TAB_FADE_DURATION_MILLIS = 220
private const val TAB_FADE_MIN_ALPHA = 0.35f

private val NANA_TABS = listOf("失去", "恢复", "更多")
private val NANA_MORE_CATEGORIES = AudioCatalog.nanaCategories.drop(TAB_MORE)

/** 娜娜音频库：「失去 / 恢复 / 更多」三个页签 + 字母分段曲目网格与右侧索引。 */
@Composable
fun NanaScreen(
    controller: PlayerController,
    importedTracks: List<Track> = emptyList(),
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    listState: LazyListState = rememberLazyListState(),
) {
    val behavior = LocalAppSettings.current.behavior
    val scrollBehavior = MiuixScrollBehavior()
    var tab by rememberSaveable { mutableIntStateOf(TAB_LOSS) }
    val query = rememberTextFieldState()
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    val fuzzy = behavior.enableFuzzySearch
    val text = query.text.toString()
    val tabTracks =
        remember(tab) {
            when (tab) {
                TAB_LOSS -> AudioCatalog.nanaCategories[TAB_LOSS].tracks
                TAB_RECOVERY -> AudioCatalog.nanaCategories[TAB_RECOVERY].tracks
                else -> NANA_MORE_CATEGORIES.flatMap { it.tracks }
            }
        }
    // 页面分组只跟随当前页签，不受搜索文本影响；搜索匹配单独计算给底部悬浮结果面板。
    val sections =
        remember(tab, tabTracks) {
            if (tab > TAB_RECOVERY) emptyList() else tabTracks.toLetterSections()
        }
    val moreGroups =
        remember(tab) {
            if (tab < TAB_MORE) emptyList() else NANA_MORE_CATEGORIES.map { it to it.tracks }
        }
    val searchPool =
        remember(tab, importedTracks, tabTracks) {
            importedTracks + if (tab < TAB_MORE) tabTracks else NANA_MORE_CATEGORIES.flatMap { it.tracks }
        }
    val searchMatches =
        remember(searchPool, text, fuzzy) {
            if (text.isBlank()) searchPool else searchPool.filterByQuery(text, fuzzy)
        }

    // 每个顶部 tab 独立持有 LazyListState：切换时各自保留浏览位置，绝不因 item 数变化被钳位而闪跳回顶部。
    val tabListStates = remember(listState) { listOf(listState) + List(NANA_TABS.lastIndex) { LazyListState() } }
    val activeListState = tabListStates[tab]

    // 切 tab 时内容柔和淡入；折叠高度直接同步对齐目标 tab 记忆值，避免大标题伸缩 crossfade 叠影，同时保留独立滚动位置。
    val contentAlpha = remember { Animatable(1f) }
    var lastAnimatedTab by remember { mutableIntStateOf(tab) }
    LaunchedEffect(tab) {
        if (lastAnimatedTab != tab) {
            lastAnimatedTab = tab
            contentAlpha.snapTo(TAB_FADE_MIN_ALPHA)
            contentAlpha.animateTo(
                1f,
                tween(
                    durationMillis = TAB_FADE_DURATION_MILLIS,
                    easing = LinearOutSlowInEasing,
                ),
            )
        }
    }

    val hasImported = importedTracks.isNotEmpty()
    // 曲目少的分类不拆字母段，避免一屏大量一行一首的小分组。
    val compactSection = tab < TAB_MORE && sections.isNotEmpty() && tabTracks.size <= COMPACT_SECTION_MAX_TRACKS
    val sectionBaseIndex = if (hasImported) LETTER_SECTION_ITEM_STRIDE else 0
    val letterIndex =
        remember(sections, sectionBaseIndex, compactSection) {
            if (compactSection) emptyMap() else letterSectionIndex(sections, sectionBaseIndex)
        }
    val letters = remember(sections, compactSection) { if (compactSection) emptyList() else sections.map { it.letter } }
    val showIndexBar = tab < TAB_MORE && !compactSection && letters.size >= MIN_INDEX_BAR_LETTERS
    val cardEndPadding = if (showIndexBar) TrackCardIndexedEndPadding else TrackCardDefaultEndPadding

    GlassPageScaffold(
        title = "俄罗斯娜娜",
        modifier = modifier,
        onBack = onBack,
        listState = activeListState,
        scrollBehavior = scrollBehavior,
        contentAlpha = contentAlpha.value,
        topBarBottom = { backdrop ->
            Column {
                AudioCategoryTabs(
                    tabs = NANA_TABS,
                    selectedIndex = tab,
                    onSelect = { newTab ->
                        if (newTab != tab) {
                            // 保持当前顶栏折叠高度不变：避免 heightOffset 跳变触发折叠/展开大标题交叉叠影与内容位移。
                            tab = newTab
                        }
                    },
                    backdrop = backdrop,
                )
                PlaybackErrorHint(controller)
            }
        },
        bottomBar = { backdrop ->
            LibraryBottomDock(
                query = query,
                expanded = searchExpanded,
                onExpandedChange = { searchExpanded = it },
                resultCount = searchMatches.size,
                totalCount = searchPool.size,
                backdrop = backdrop,
            )
        },
        overlay = { padding, backdrop ->
            if (showIndexBar) {
                AlphabetIndexBar(
                    letters = letters,
                    itemIndexByLetter = letterIndex,
                    listState = activeListState,
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .padding(
                                top = padding.calculateTopPadding() + IndexBarVerticalMargin,
                                bottom = padding.calculateBottomPadding() + IndexBarVerticalMargin,
                            ),
                    scrollBehavior = scrollBehavior,
                    backdrop = backdrop,
                )
            }
            SearchResultsOverlay(
                query = query,
                expanded = searchExpanded,
                fuzzy = fuzzy,
                onFuzzyChange = behavior::setFuzzySearch,
                resultCount = searchMatches.size,
                totalCount = searchPool.size,
                matches = searchMatches,
                controller = controller,
                padding = padding,
                backdrop = backdrop,
            )
        },
    ) {
        if (hasImported) {
            item(key = "imported-title") { SmallTitle("已导入") }
            item(key = "imported-tracks") {
                TrackCard(importedTracks, controller, modifier = fadeItem(), endPadding = cardEndPadding)
            }
        }
        when (tab) {
            TAB_LOSS, TAB_RECOVERY -> {
                if (compactSection) {
                    item(key = "compact-tracks") {
                        TrackCard(
                            sections.flatMap { it.tracks },
                            controller,
                            endPadding = cardEndPadding,
                        )
                    }
                } else {
                    letterTrackSections(sections, controller, cardEndPadding, query = "", hasImported = hasImported)
                }
            }

            else -> {
                categorySections(moreGroups, controller, cardEndPadding, hasImported, query = "")
            }
        }
    }
}

private fun LazyListScope.categorySections(
    groups: List<Pair<Category, List<Track>>>,
    controller: PlayerController,
    cardEndPadding: Dp,
    hasImported: Boolean,
    query: String,
) {
    if (groups.isEmpty()) {
        if (!hasImported) item(key = "empty") { TrackEmptyHint(query, modifier = fadeItem()) }
        return
    }
    groups.forEach { (category, tracks) ->
        item(key = "more-title-${category.id}") { SmallTitle(category.title) }
        item(key = "more-tracks-${category.id}") {
            if (tracks.isEmpty()) {
                TrackEmptyHint(query, modifier = fadeItem())
            } else {
                TrackCard(tracks, controller, modifier = fadeItem(), endPadding = cardEndPadding)
            }
        }
    }
}
