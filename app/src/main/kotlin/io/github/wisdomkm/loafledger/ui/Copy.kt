package io.github.wisdomkm.loafledger.ui

import io.github.wisdomkm.loafledger.core.domain.Due
import io.github.wisdomkm.loafledger.core.domain.RejectReason
import io.github.wisdomkm.loafledger.core.domain.shelfTitle

fun reasonText(reason: RejectReason): String {
    return when (reason) {
        RejectReason.BLANK_NAME -> "请填写品名"
        RejectReason.BAD_QUANTITY -> "个数至少是 1"
        RejectReason.BLANK_PHOTO -> "正面和日期都要有"
        RejectReason.BLANK_BARCODE -> "条码没写上。重拍，或在这里填数字"
        RejectReason.NO_BATCH_TO_MERGE -> "没有可合并的批次"
    }
}

fun dueTitle(due: Due): String = due.shelfTitle()

fun dueHint(due: Due, soonDays: Int): String {
    return when (due) {
        Due.SOON -> "${soonDays}天内"
        Due.LATER -> "${soonDays}天以后"
        else -> ""
    }
}
