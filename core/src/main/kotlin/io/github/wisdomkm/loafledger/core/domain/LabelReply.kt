package io.github.wisdomkm.loafledger.core.domain

object LabelReply {
    private val name = Regex(""""name"\s*:\s*"([^"\\]*)"""")
    private val expiry = Regex(""""expiry"\s*:\s*"([^"\\]*)"""")
    private val barcode = Regex(""""barcode"\s*:\s*"([^"\\]*)"""")

    fun parse(content: String): ParsedLabel {
        return ParsedLabel(
            name = name.find(content)?.groupValues?.get(1)?.trim().orEmpty(),
            expiryText = expiry.find(content)?.groupValues?.get(1)?.trim().orEmpty(),
            barcode = barcode.find(content)?.groupValues?.get(1)?.trim().orEmpty(),
        )
    }
}
