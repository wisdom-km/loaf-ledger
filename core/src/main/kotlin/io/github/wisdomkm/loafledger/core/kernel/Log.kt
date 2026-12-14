package io.github.wisdomkm.loafledger.core.kernel

enum class LogLevel {
    DEBUG,
    INFO,
    WARN,
    ERROR,
}

data class LogEvent(
    val level: LogLevel,
    val event: String,
    val requestId: String?,
    val module: String,
    val fields: Map<String, String> = emptyMap(),
)

fun interface AppLogger {
    fun log(event: LogEvent)
}

object LogRedaction {
    private val secretNames = setOf(
        "apikey",
        "api_key",
        "authorization",
        "token",
        "password",
        "secret",
        "key",
    )

    fun fields(input: Map<String, String>): Map<String, String> {
        val clean = linkedMapOf<String, String>()
        for ((name, value) in input) {
            if (name.lowercase() in secretNames) continue
            clean[name] = value.replace("\r", " ").replace("\n", " ")
        }
        return clean
    }
}

object LogLine {
    fun format(time: String, event: LogEvent): String {
        val fields = LogRedaction.fields(event.fields)
        val tail = fields.entries.joinToString(" ") { "${it.key}=${it.value}" }
        val id = event.requestId ?: "-"
        return listOf(
            time,
            "level=${event.level}",
            "event=${event.event}",
            "request_id=$id",
            "module=${event.module}",
            tail,
        ).filter { it.isNotBlank() }.joinToString(" ")
    }
}
