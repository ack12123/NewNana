package com.tutupai.newnana.feature.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.tutupai.newnana.ui.UiSpacing
import top.yukonga.miuix.kmp.basic.Card

@Composable
internal fun SettingsGroupCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Card(modifier.fillMaxWidth().padding(horizontal = UiSpacing.Md).padding(bottom = UiSpacing.Md)) {
        content()
    }
}
