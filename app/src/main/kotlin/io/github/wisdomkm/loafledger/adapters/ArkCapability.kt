package io.github.wisdomkm.loafledger.adapters

import java.util.concurrent.ConcurrentHashMap

/** Remembers which request shapes this endpoint already rejected, so the next call skips them. */
internal class ArkFlags {
    @Volatile var skipEffort: Boolean = false
    @Volatile var skipThinking: Boolean = false
    @Volatile var skipThinkingField: Boolean = false
    @Volatile var skipStrict: Boolean = false
    @Volatile var skipThinkingOff: Boolean = false
}

internal object ArkCapability {
    private val flags = ConcurrentHashMap<String, ArkFlags>()

    fun of(endpoint: String, model: String): ArkFlags {
        return flags.getOrPut("$endpoint|$model") { ArkFlags() }
    }
}
