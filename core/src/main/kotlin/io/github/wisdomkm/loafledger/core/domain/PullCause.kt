package io.github.wisdomkm.loafledger.core.domain

import java.time.LocalDate

/** Why a batch left the shelf. Stored outside SQLite so version 5 stays put. */
enum class PullCause {
    EXPIRED,
    SOLD,
}

object PullCauses {
    fun choose(expiry: LocalDate, today: LocalDate, soonDays: Int = SoonWindow.DEFAULT): PullCause {
        return if (ShelfBands.group(expiry, today, soonDays) == "更晚") PullCause.SOLD else PullCause.EXPIRED
    }

    fun token(cause: PullCause): String {
        return when (cause) {
            PullCause.EXPIRED -> "expired"
            PullCause.SOLD -> "sold"
        }
    }

    fun parse(token: String?): PullCause? {
        return when (token?.substringBefore('|')) {
            "expired" -> PullCause.EXPIRED
            "sold" -> PullCause.SOLD
            else -> null
        }
    }

    fun atMillis(token: String?): Long? = token?.substringAfter('|', "")?.toLongOrNull()

    fun label(cause: PullCause): String {
        return when (cause) {
            PullCause.EXPIRED -> "到期下架"
            PullCause.SOLD -> "卖完下架"
        }
    }
}
