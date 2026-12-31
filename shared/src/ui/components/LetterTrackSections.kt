package com.tutupai.newnana.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.ui.unit.Dp
import com.tutupai.newnana.data.LetterSection
import com.tutupai.newnana.player.PlayerController

internal const val LETTER_SECTION_ITEM_STRIDE = 2
internal const val MIN_INDEX_BAR_LETTERS = 3

internal fun letterSectionIndex(
    sections: List<LetterSection>,
    startIndex: Int = 0,
): Map<Char, Int> = sections.mapIndexed { index, section -> section.letter to startIndex + index * LETTER_SECTION_ITEM_STRIDE }.toMap()

@OptIn(ExperimentalFoundationApi::class)
fun LazyListScope.letterTrackSections(
    sections: List<LetterSection>,
    controller: PlayerController,
    cardEndPadding: Dp,
    query: String,
    hasImported: Boolean,
) {
    if (sections.isEmpty()) {
        if (!hasImported) item(key = "empty") { TrackEmptyHint(query) }
        return
    }
    sections.forEach { section ->
        stickyHeader(key = "letter-${section.letter}") { LetterHeader(letter = section.letter) }
        item(key = "tracks-${section.letter}") {
            TrackCard(section.tracks, controller, endPadding = cardEndPadding)
        }
    }
}
