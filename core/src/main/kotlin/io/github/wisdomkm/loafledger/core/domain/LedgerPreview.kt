package io.github.wisdomkm.loafledger.core.domain

/** Counts shown before a ledger file replaces the one on this phone. */
data class LedgerPreview(
    val readable: Boolean,
    val onShelf: Int = 0,
    val total: Int = 0,
)
