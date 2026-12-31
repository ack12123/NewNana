package com.tutupai.newnana.feature.library

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.tutupai.newnana.data.AudioLibrary
import com.tutupai.newnana.data.AudioLibraryCatalog
import com.tutupai.newnana.data.PeopleCatalog
import com.tutupai.newnana.data.Track
import com.tutupai.newnana.feature.nana.NanaScreen
import com.tutupai.newnana.player.PlayerController
import com.tutupai.newnana.ui.GlassPageScaffold
import com.tutupai.newnana.ui.UiSpacing
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 人物音频库页：按 [AudioLibraryCatalog] 的注册项分发页面形态，不在界面层硬编码人物 id。 */
@Composable
fun AudioLibraryScreen(
    personId: String,
    controller: PlayerController,
    importedTracks: List<Track> = emptyList(),
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
) {
    when (val library = AudioLibraryCatalog.forPerson(personId)) {
        null -> {
            UnknownPersonScreen(personId = personId, modifier = modifier, onBack = onBack)
        }

        AudioLibrary.Nana -> {
            NanaScreen(
                controller = controller,
                importedTracks = importedTracks,
                modifier = modifier,
                onBack = onBack,
            )
        }

        is AudioLibrary.Letter -> {
            LetterLibraryScreen(
                title = library.title,
                allTracks = library.allTracks,
                controller = controller,
                modifier = modifier,
                onBack = onBack,
            )
        }
    }
}

@Composable
private fun UnknownPersonScreen(
    personId: String,
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
) {
    val name = PeopleCatalog.byId(personId)?.name ?: personId
    GlassPageScaffold(title = "音频库", modifier = modifier, onBack = onBack) {
        item(key = "unknown-hint") {
            Text(
                text = "「$name」还没有站内音频库，可从首页进入 TA 的平台主页。",
                modifier = Modifier.fillMaxWidth().padding(horizontal = UiSpacing.Page, vertical = UiSpacing.Md),
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}
