package com.tutupai.newnana.navigation

import kotlin.test.Test
import kotlin.test.assertEquals

/** ShellDestination：顶层对等目的地枚举与底栏/Pager 顺序一致性单测。 */
class ShellDestinationTest {
    @Test
    fun entriesMatchBottomBarAndPagerOrder() {
        assertEquals(listOf("首页", "设置"), ShellDestination.entries.map { it.label })
        assertEquals("首页", ShellDestination.Home.label)
        assertEquals("设置", ShellDestination.Settings.label)
        assertEquals(0, ShellDestination.entries.indexOf(ShellDestination.Home))
        assertEquals(1, ShellDestination.entries.indexOf(ShellDestination.Settings))
    }
}
