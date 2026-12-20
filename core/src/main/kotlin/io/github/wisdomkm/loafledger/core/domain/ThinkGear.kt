package io.github.wisdomkm.loafledger.core.domain

/** Assistant thinking depth. The default is the lowest gear. */
object ThinkGear {
    const val LOW = "low"
    const val MID = "mid"
    const val HIGH = "high"

    fun stored(raw: String?): String = when (raw) {
        MID, HIGH -> raw
        else -> LOW
    }

    /** What the model call should send. This model's middle gear is high, and the top gear is max. */
    fun effort(stored: String): String = when (stored(stored)) {
        HIGH -> "max"
        MID -> "high"
        else -> "low"
    }

    /** Room for the thought plus the final JSON. A short cap cuts the answer off. */
    fun tokens(stored: String): Int = when (stored(stored)) {
        HIGH -> 8192
        MID -> 6144
        else -> 4096
    }
}
