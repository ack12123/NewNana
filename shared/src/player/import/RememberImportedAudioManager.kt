package com.tutupai.newnana.player.import

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/** 组合内创建一个与宿主同生命周期的导入管理器（仓库与状态只在首次组合时构建）。 */
@Composable
fun rememberImportedAudioManager(): ImportedAudioManager {
    val repo = remember { ImportedAudioRepository() }
    return remember { ImportedAudioManager(repo) }
}
