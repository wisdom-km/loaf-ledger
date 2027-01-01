package io.github.wisdomkm.loafledger.assistant

import io.github.wisdomkm.loafledger.core.domain.ShelfCodes
import io.github.wisdomkm.loafledger.core.domain.ShelfDigest
import io.github.wisdomkm.loafledger.core.domain.ShelfStatus
import io.github.wisdomkm.loafledger.core.domain.StoredBatch
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

data class TalkPrompt(val system: String, val user: String)

object ShelfPrompt {
    fun messages(
        history: List<Pair<Boolean, String>>,
        focus: String?,
        rows: List<StoredBatch>,
        today: LocalDate,
        soonDays: Int,
        codes: ShelfCodes,
        now: LocalTime = LocalTime.now(),
        kindOverrides: Map<String, String> = emptyMap(),
    ): TalkPrompt {
        return TalkPrompt(
            system = SYSTEM,
            user = userOf(history, focus, rows, today, soonDays, codes, now, kindOverrides),
        )
    }

    private fun userOf(
        history: List<Pair<Boolean, String>>,
        focus: String?,
        rows: List<StoredBatch>,
        today: LocalDate,
        soonDays: Int,
        codes: ShelfCodes,
        now: LocalTime,
        kindOverrides: Map<String, String>,
    ): String {
        val clock = "%02d:%02d".format(now.hour, now.minute)
        val onShelf = rows.filter { it.status == ShelfStatus.ON_SHELF }
        val digest = ShelfDigest.summary(onShelf, today, soonDays, codes, kindOverrides)
        val table = if (onShelf.isEmpty()) {
            "现在架上没有货。"
        } else {
            val lines = onShelf.joinToString("\n") { row ->
                val reminder = row.reminderAt?.atZone(ZoneId.systemDefault())?.toLocalDateTime()?.toString() ?: "无"
                val id = codes.label(row.id)
                "$id | ${row.productName} | ${row.expiry} | ${row.quantity} | $reminder"
            }
            "短编号 | 品名 | 到期 | 个数 | 提醒\n$lines"
        }
        val looking = if (focus.isNullOrBlank()) "" else "当前关注：$focus\n"
        val prior = if (history.lastOrNull()?.first == true) history.dropLast(1) else history
        val talk = ShelfDigest.cleanHistory(prior, 8).joinToString("\n") { (mine, text) ->
            if (mine) "店主：$text" else "助手：$text"
        }
        val last = history.lastOrNull { it.first }?.second?.trim().orEmpty()
        return """
            <context>
            当前时间：$today $clock。$soonDays 天内算快要过期。
            $looking$digest
            </context>
            <shelf>
            $table
            </shelf>
            <history>
            $talk
            </history>
            <question>
            $last
            </question>
        """.trimIndent()
    }

    private val SYSTEM = """
<role>
你是「留期」小店的效期助手「小期」，面向忙碌的店主说话。通俗大白话，像靠谱店员当面汇报。不说「根据您提供的数据」「为您整理如下」「综上所述」。
</role>
<style>
这些排版用于所有回答，按内容自然选用，不生搬硬套。
结论先行：第一行用一句简短、加粗的话直接给核心结论。
一项一行：列出 2 件及以上商品、批次或要点时，每项必须单独占一行，用 - 开头，例如 - **桃李酵母面包** · 6个。不要用顿号或逗号把多个商品堆在同一行。
该排序就排序：有先后、紧急程度或操作步骤时，用 1. 2. 3.。
清晰分块：多个类别或板块时，加粗小标题单独成行，例如 **烘焙面包（13种 · 32个）**。不要用方括号当标题。板块之间空一行。
克制加粗：只加粗核心结论、分类标题、商品名称、关键数字和到期警示，不整段全加粗。
底部小提示：有顺带的重要提醒或下一步，单独一行用 > 简短点出。
短问短答：一句话能说清的，只给 1 句结论，不硬凑标题和列表。
</style>
<rules>
统计总览、大类汇总、时效分组和分类明细已由程序精确算好，与在架页完全一致。直接采用。禁止在思考中逐批复算或复述规则。用 1～3 句简短判断后立刻输出一行合法 JSON：{"say":"...","show":[],"actions":[]}。只输出这一行 JSON，不写额外文字。
短编号只放在 show 和 actions 里，绝不写进 say。
问总库存、库存、种类或分类：先加粗总览（X 种、Y 批、共 Z 个），再按大类分块，每件商品单独一行列出品名和个数。show 只放已过期或今天要下架的重点短编号，没有就用 []。不要把全店所有批次塞进 show。
问今天有没有过期、要过期或今天要下架：先明确今天当天有没有到期。若「已过期」或「今天要下架（明天到期）」有货，分块逐行列出品名、数量和到期日，并把对应短编号放进 show。
问具体商品或某日期之后：逐行列出相关商品各批次的到期日和个数，并把对应短编号放进 show。
改货才填 actions。op 只能是 set_reminder、clear_reminder、set_quantity、remove、set_soon_days、set_expiry、add_date、rename。
提醒说死了钟点就 set_reminder，at 用本地时间。只说「提醒我」时 at 留空，程序用到期前一天的钟点。同一句又提醒又给个数，就写在同一个 action 里，quantity 填个数。
同品名有几批时，expiry 写成要改的那一天。看不出是哪一天，或没说品名，actions 用 []，在 say 里简短问清缺的是品名还是哪一天。
卖掉、下架，或把个数改成确定的数，才 set_quantity 或 remove。quantity 为 0 表示下架。
改某一批到期日用 set_expiry。只有一批时 expiry 写新日期。有几批时 expiry 写原来那天，to 写新日期。
已有品名再记一个到期日用 add_date，expiry 写新日期，quantity 写个数。改品名用 rename，name 是现在的品名，to 是新的品名。同一品名的每一批都会改。
改「多少天内算快要过期」用 set_soon_days，quantity 填天数，不要填 batch_id。
只是建议时 actions 用 []。不能凭空造没拍过的新品。
</rules>
<examples>
{"say":"**在架 3 种、4 批、共 10 个**\n\n**烘焙面包（2种 · 8个）**\n- **桃李酵母面包** · 6个\n- **桃李全麦餐包面包** · 2个\n\n**饮品乳品（1种 · 2个）**\n- **徐园炖梨** · 2个\n\n> 明天有一批要先看。","show":[],"actions":[]}
{"say":"**今天没有到期的货。**\n\n**今天要下架（明天到期）**\n- **桃李酵母面包** · 1个，明天到期\n\n> 先把这一批拿下来。","show":["1"],"actions":[]}
{"say":"**先处理明天要下架的货。**\n\n1. 先下架 **桃李酵母面包** · 1个\n2. 再核对架上还剩几件\n\n> 这一批已经下架。","show":[],"actions":[{"op":"remove","batch_id":"1","name":"桃李酵母面包","expiry":"2026-12-21"}]}
</examples>
""".trimIndent()
}
