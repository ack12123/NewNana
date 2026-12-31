package com.tutupai.newnana.feature.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.tutupai.newnana.player.import.ImportedAudioManager
import com.tutupai.newnana.settings.LocalAppSettings
import com.tutupai.newnana.ui.GlassPageScaffold
import com.tutupai.newnana.ui.handCursor
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference

/** 设置根页：主题、搜索、本地音频与关于入口。 */
@Composable
fun SettingsScreen(
    importManager: ImportedAudioManager,
    onOpenTheme: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenCredits: () -> Unit,
    modifier: Modifier = Modifier,
    onImportedTrackDeleted: (String) -> Unit = {},
) {
    val behavior = LocalAppSettings.current.behavior

    GlassPageScaffold(title = "设置", modifier = modifier) {
        item(key = "appearance-title") { SmallTitle("外观") }
        item(key = "appearance-group") {
            SettingsGroupCard {
                ArrowPreference(
                    title = "主题设置",
                    summary = "颜色模式、Monet 取色与液态玻璃",
                    modifier = Modifier.handCursor(),
                    onClick = onOpenTheme,
                )
            }
        }
        item(key = "search-title") { SmallTitle("搜索") }
        item(key = "search-group") {
            SettingsGroupCard {
                SwitchPreference(
                    title = "模糊匹配",
                    summary = "支持拼音全拼、首字母和跳字匹配",
                    checked = behavior.enableFuzzySearch,
                    onCheckedChange = behavior::setFuzzySearch,
                    modifier = Modifier.handCursor(),
                )
            }
        }
        item(key = "audio-title") { SmallTitle("导入本地音频") }
        item(key = "audio-group") {
            SettingsGroupCard {
                ImportAudioCard(
                    manager = importManager,
                    modifier = Modifier.fillMaxWidth(),
                    onImportedTrackDeleted = onImportedTrackDeleted,
                )
            }
        }
        item(key = "other-title") { SmallTitle("其他") }
        item(key = "other-group") {
            SettingsGroupCard {
                ArrowPreference(
                    title = "关于",
                    summary = "版本与开源信息",
                    modifier = Modifier.handCursor(),
                    onClick = onOpenAbout,
                )
                ArrowPreference(
                    title = "致谢",
                    summary = "开源许可与第三方组件",
                    modifier = Modifier.handCursor(),
                    onClick = onOpenCredits,
                )
            }
        }
    }
}
