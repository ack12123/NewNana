package com.tutupai.newnana.util

/**
 * 执行一段「失败也不该打断主流程」的清理或平台调用，并把异常以 WARN 记入日志，避免静默吞掉问题。
 */
internal inline fun bestEffort(
    tag: String,
    action: String,
    block: () -> Unit,
) {
    try {
        block()
    } catch (e: Exception) {
        AppLog.w(tag, "$action 失败", e)
    }
}
