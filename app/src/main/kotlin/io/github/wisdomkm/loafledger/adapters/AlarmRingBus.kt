package io.github.wisdomkm.loafledger.adapters

import android.content.Intent
import io.github.wisdomkm.loafledger.core.domain.AlarmRing
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.jvm.Synchronized

data class RingingState(
    val lines: List<String>,
    val wave: Int,
    val canSnooze: Boolean,
    val testOnly: Boolean,
    val startedAtMillis: Long,
    val againMinutes: Int,
    val requestId: String,
)

internal data class RingPayload(
    val lines: List<String>,
    val sound: String,
    val vibrate: Boolean,
    val wave: Int,
    val againMinutes: Int,
    val againTimes: Int,
    val testOnly: Boolean,
    val requestId: String,
) {
    fun state(now: Long): RingingState {
        return RingingState(
            lines = lines,
            wave = wave,
            canSnooze = AlarmRing.canSnooze(wave, againTimes, testOnly),
            testOnly = testOnly,
            startedAtMillis = now,
            againMinutes = againMinutes,
            requestId = requestId,
        )
    }
}

internal fun readRing(intent: Intent?): RingPayload {
    return RingPayload(
        lines = intent?.getStringArrayListExtra("lines").orEmpty(),
        sound = intent?.getStringExtra("sound").orEmpty(),
        vibrate = intent?.getBooleanExtra("vibrate", true) ?: true,
        wave = intent?.getIntExtra("wave", 0) ?: 0,
        againMinutes = (intent?.getIntExtra("againMinutes", 5) ?: 5).coerceAtLeast(1),
        againTimes = (intent?.getIntExtra("againTimes", 3) ?: 3).coerceIn(1, 3),
        testOnly = intent?.getBooleanExtra("testOnly", false) ?: false,
        requestId = intent?.getStringExtra("requestId").orEmpty(),
    )
}

/** The alarm the screen is showing, plus a token so a 5 second test only starts once. */
object AlarmRingBus {
    private val ringing = MutableStateFlow<RingingState?>(null)
    val activeRing: StateFlow<RingingState?> = ringing

    @Volatile private var testToken = 0L
    @Volatile private var consumedToken = 0L

    fun publish(state: RingingState?) {
        ringing.value = state
    }

    fun peek(intent: Intent?): RingingState? {
        val payload = readRing(intent)
        if (payload.lines.isEmpty()) return null
        return payload.state(0L)
    }

    @Synchronized
    fun armToken() {
        testToken = System.nanoTime()
    }

    @Synchronized
    fun claimTest(): Boolean {
        val token = testToken
        if (token == 0L || token == consumedToken) return false
        consumedToken = token
        return true
    }

    @Synchronized
    fun dropTest() {
        testToken = 0L
    }
}
