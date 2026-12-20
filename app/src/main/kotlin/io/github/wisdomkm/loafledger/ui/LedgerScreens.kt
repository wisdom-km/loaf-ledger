package io.github.wisdomkm.loafledger.ui

import io.github.wisdomkm.loafledger.assistant.TalkCard
import io.github.wisdomkm.loafledger.core.domain.OpenBatch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicLong

private val chatIds = AtomicLong(1L)

enum class Place { Shelf, Calendar, Mine }

enum class CaptureKind { Barcode, Front, Date }

data class CaptureStep(
    val kind: CaptureKind,
    val title: String,
    val detail: String,
    val ready: Boolean = false,
)

sealed interface Screen {
    data class Main(val place: Place) : Screen

    data class Confirm(
        val namePhotoPath: String,
        val datePhotoPath: String,
        val name: String,
        val expiryText: String,
        val quantity: String,
        val note: String,
        val requestId: String,
        val merge: OpenBatch?,
        val barcode: String = "",
        val barcodePhotoPath: String = "",
        val nameEdited: Boolean = false,
        val category: String = "",
    ) : Screen

    data class Photos(val batchId: String) : Screen

    data class Dates(val productName: String) : Screen

    data class Revise(
        val batchId: String,
        val adding: Boolean,
        val dateText: String,
        val quantity: String,
        val note: String = "",
    ) : Screen

    data class Zoom(
        val title: String,
        val paths: List<String>,
        val labels: List<String>,
        val start: Int = 0,
    ) : Screen

    data object Engine : Screen

    data class Remind(val batchId: String) : Screen
}

data class ChatLine(
    val mine: Boolean,
    val text: String,
    val thought: String = "",
    val live: Boolean = false,
    val thoughtOpen: Boolean = false,
    val cards: List<TalkCard> = emptyList(),
    val id: Long = chatIds.incrementAndGet(),
    val createdAtMillis: Long = System.currentTimeMillis(),
    val thoughtSeconds: Int = 0,
)

internal fun paintChat(
    chat: MutableStateFlow<List<ChatLine>>,
    thought: String,
    say: String,
    live: Boolean,
    cards: List<TalkCard> = emptyList(),
    seconds: Int = 0,
) {
    chat.update { lines ->
        val index = lines.indexOfLast { !it.mine }
        if (index < 0) return@update lines
        lines.toMutableList().also { copy ->
            val current = copy[index]
            copy[index] = current.copy(
                text = say,
                thought = thought,
                live = live,
                thoughtOpen = if (say.isNotBlank()) false else current.thoughtOpen,
                cards = if (live) emptyList() else cards,
                thoughtSeconds = if (live) current.thoughtSeconds else seconds,
            )
        }
    }
}
