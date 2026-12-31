package com.tutupai.newnana.feature.library

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.tutupai.newnana.data.Track
import com.tutupai.newnana.data.filterByQuery
import com.tutupai.newnana.data.toLetterSections
import com.tutupai.newnana.player.PlayerController
import com.tutupai.newnana.settings.LocalAppSettings
import com.tutupai.newnana.ui.GlassPageScaffold
import com.tutupai.newnana.ui.components.AlphabetIndexBar
import com.tutupai.newnana.ui.components.IndexBarVerticalMargin
import com.tutupai.newnana.ui.components.LibraryBottomDock
import com.tutupai.newnana.ui.components.MIN_INDEX_BAR_LETTERS
import com.tutupai.newnana.ui.components.PlaybackErrorHint
import com.tutupai.newnana.ui.components.SearchResultsOverlay
import com.tutupai.newnana.ui.components.TrackCardDefaultEndPadding
import com.tutupai.newnana.ui.components.TrackCardIndexedEndPadding
import com.tutupai.newnana.ui.components.letterSectionIndex
import com.tutupai.newnana.ui.components.letterTrackSections
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior

/** 开心姐 / 三梦共用的单字母库页：折叠标题 + 字母分段网格 + 字母索引 + 底部搜索播放停靠栏。 */
@Composable
internal fun LetterLibraryScreen(
    title: String,
    allTracks: List<Track>,
    controller: PlayerController,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
) {
    val behavior = LocalAppSettings.current.behavior
    val scrollBehavior = MiuixScrollBehavior()
    val query = rememberTextFieldState()
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    val fuzzy = behavior.enableFuzzySearch
    val listState = rememberLazyListState()
    val text = query.text.toString()
    // 页面自身的字母分组与索引条始终基于完整曲库，搜索只影响底部悬浮结果面板。
    val sections = remember(allTracks) { allTracks.toLetterSections() }
    val letters = remember(sections) { sections.map { it.letter } }
    val matches =
        remember(allTracks, text, fuzzy) {
            if (text.isBlank()) allTracks else allTracks.filterByQuery(text, fuzzy)
        }
    val showIndexBar = letters.size >= MIN_INDEX_BAR_LETTERS
    val cardEndPadding = if (showIndexBar) TrackCardIndexedEndPadding else TrackCardDefaultEndPadding
    val letterIndex = remember(sections) { letterSectionIndex(sections) }

    GlassPageScaffold(
        title = title,
        modifier = modifier,
        onBack = onBack,
        listState = listState,
        scrollBehavior = scrollBehavior,
        topBarBottom = {
            PlaybackErrorHint(controller)
        },
        bottomBar = { backdrop ->
            LibraryBottomDock(
                query = query,
                expanded = searchExpanded,
                onExpandedChange = { searchExpanded = it },
                resultCount = matches.size,
                totalCount = allTracks.size,
                backdrop = backdrop,
            )
        },
        overlay = { padding, backdrop ->
            if (showIndexBar) {
                AlphabetIndexBar(
                    letters = letters,
                    itemIndexByLetter = letterIndex,
                    listState = listState,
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
                resultCount = matches.size,
                totalCount = allTracks.size,
                matches = matches,
                controller = controller,
                padding = padding,
                backdrop = backdrop,
            )
        },
    ) {
        letterTrackSections(
            sections = sections,
            controller = controller,
            cardEndPadding = cardEndPadding,
            query = "",
            hasImported = false,
        )
    }
}
