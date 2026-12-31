package com.tutupai.newnana.player.import

/** 导入批次结果文案：按失败 / 拒绝 / 重复 / 成功的优先级给出汇总。 */
internal fun buildImportSummary(
    ok: Int,
    dup: Int,
    rej: Int,
    err: Int,
): String =
    when {
        err > 0 -> "导入完成：成功 $ok，重复 $dup，拒绝 $rej，失败 $err"
        rej > 0 -> "导入完成：成功 $ok，重复 $dup，拒绝 $rej"
        dup > 0 -> "导入完成：成功 $ok，重复 $dup"
        ok > 0 -> "成功导入 $ok 个音频"
        else -> "没有可导入的音频"
    }

/** 用户取消导入时的汇总文案：强调已完成入库的音频会保留。 */
internal fun cancelledImportSummary(
    ok: Int,
    dup: Int,
    rej: Int,
    err: Int,
): String = "已取消导入；${buildImportSummary(ok, dup, rej, err)}。已入库音频已保留"
