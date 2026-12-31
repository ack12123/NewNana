package com.tutupai.newnana.navigation

import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.tutupai.newnana.util.AppLog
import com.tutupai.newnana.util.AppLogTag
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.utils.springAnimateToPage

/** 顶层对等目的地：由底栏/侧栏与 HorizontalPager 共享同一选择状态。 */
internal enum class ShellDestination(
    val label: String,
) {
    Home("首页"),
    Settings("设置"),
}

/** 底栏与 HorizontalPager 的选择协调：点按动画期间锁住选中态，滑动接管或动画结束后再对齐 currentPage。 */
@Stable
internal class ShellSelectionCoordinator(
    private val pagerState: PagerState,
    private val scope: CoroutineScope,
) {
    var selectedIndex by mutableIntStateOf(pagerState.currentPage)
        private set

    var isNavigating by mutableStateOf(false)
        private set

    private var generation = 0
    private var activeJob: Job? = null

    fun select(target: Int) {
        if (target !in 0 until pagerState.pageCount) return
        AppLog.i(AppLogTag.NAV) {
            "底栏/侧栏选择 → ${ShellDestination.entries.getOrNull(target)?.label ?: target}（当前页 ${pagerState.currentPage}）"
        }
        val token = ++generation
        activeJob?.cancel()
        selectedIndex = target
        isNavigating = true
        val job =
            scope.launch(start = CoroutineStart.LAZY) {
                try {
                    pagerState.springAnimateToPage(target)
                } finally {
                    if (token == generation) {
                        isNavigating = false
                        selectedIndex = pagerState.currentPage
                        activeJob = null
                    }
                }
            }
        activeJob = job
        job.start()
    }

    fun onUserSwipeTakeover() {
        AppLog.i(AppLogTag.NAV) { "用户滑动接管 Pager（当前页 ${pagerState.currentPage}，取消进行中的选择动画）" }
        generation++
        activeJob?.cancel()
        activeJob = null
        isNavigating = false
        selectedIndex = pagerState.currentPage
    }

    fun syncFromCurrentPage(currentPage: Int) {
        if (!isNavigating) {
            if (selectedIndex != currentPage) {
                AppLog.i(AppLogTag.NAV) {
                    "Pager 落定 → ${ShellDestination.entries.getOrNull(currentPage)?.label ?: currentPage}（index $currentPage）"
                }
            }
            selectedIndex = currentPage
        }
    }
}

@Composable
internal fun rememberShellSelection(
    pagerState: PagerState,
    scope: CoroutineScope,
): ShellSelectionCoordinator {
    val coordinator = remember(pagerState, scope) { ShellSelectionCoordinator(pagerState, scope) }
    LaunchedEffect(pagerState, coordinator) {
        snapshotFlow { pagerState.currentPage }
            .distinctUntilChanged()
            .collect(coordinator::syncFromCurrentPage)
    }
    return coordinator
}
