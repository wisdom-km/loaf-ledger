package io.github.wisdomkm.loafledger.ui

import io.github.wisdomkm.loafledger.core.domain.Due
import io.github.wisdomkm.loafledger.core.domain.RejectReason

fun reasonText(reason: RejectReason): String {
    return when (reason) {
        RejectReason.BLANK_NAME -> "请填写品名"
        RejectReason.BAD_QUANTITY -> "个数至少是 1"
        RejectReason.BLANK_PHOTO -> "没有照片，请重新拍"
        RejectReason.NO_BATCH_TO_MERGE -> "没有可合并的批次"
    }
}

fun dueTitle(due: Due): String {
    return when (due) {
        Due.OVERDUE -> "已过期"
        Due.TODAY -> "今天"
        Due.TOMORROW -> "明天"
        Due.LATER -> "更晚"
    }
}
