package io.github.wisdomkm.loafledger.core.domain

object ConfirmNote {
    fun say(barcode: String, name: String, expiryText: String, matchedName: String?): String {
        val missing = buildList {
            if (barcode.isBlank()) add("条码")
            if (name.isBlank()) add("品名")
            if (expiryText.isBlank()) add("到期日")
        }
        val checked = buildList {
            if (barcode.isNotBlank()) add("条码")
            if (name.isNotBlank()) add("品名")
            if (expiryText.isNotBlank()) add("到期日")
        }
        if (missing.isEmpty()) {
            return if (matchedName.isNullOrBlank()) {
                "这是新条码。核对品名和到期日后再入库。"
            } else {
                "条码、品名、到期日都对上了：$matchedName。"
            }
        }
        val gap = missing.joinToString("、") + "没认出来。"
        val known = when {
            checked.isEmpty() -> ""
            !matchedName.isNullOrBlank() -> checked.joinToString("、") + "已经对上以前记过的：$matchedName。"
            else -> checked.joinToString("、") + "已经核对上了。"
        }
        val fill = "把" + missing.joinToString("、") + "填上再入库。"
        return gap + known + fill
    }
}
