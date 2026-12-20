package io.github.wisdomkm.loafledger.assistant

import io.github.wisdomkm.loafledger.core.domain.HomeBoard
import io.github.wisdomkm.loafledger.core.domain.ShelfBands
import io.github.wisdomkm.loafledger.core.domain.ShelfCodes
import io.github.wisdomkm.loafledger.core.domain.ShelfDigest
import io.github.wisdomkm.loafledger.core.domain.StoredBatch
import io.github.wisdomkm.loafledger.core.domain.shelfTitle
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

object ShelfPrompt {
    fun text(
        history: List<Pair<Boolean, String>>,
        focus: String?,
        rows: List<StoredBatch>,
        today: LocalDate,
        soonDays: Int,
        codes: ShelfCodes,
        now: LocalTime = LocalTime.now(),
    ): String {
        val clock = "%02d:%02d".format(now.hour, now.minute)
        val shelf = if (rows.isEmpty()) {
            "现在架上没有货。"
        } else {
            rows.joinToString("\n") { row ->
                val reminder = row.reminderAt?.atZone(ZoneId.systemDefault())?.toLocalDateTime()?.toString() ?: "无"
                val status = HomeBoard.dueOf(row.expiry, today, soonDays).shelfTitle()
                val band = ShelfBands.group(row.expiry, today, soonDays)
                val id = codes.label(row.id)
                "id=$id 名称=${row.productName} 到期=${row.expiry} 状态=$status 分组=$band 个数=${row.quantity} 提醒=$reminder"
            }
        }
        val looking = if (focus.isNullOrBlank()) "没有特别盯着某一件。" else "用户正在看：$focus"
        val digest = ShelfDigest.summary(rows, today, soonDays)
        val talk = ShelfDigest.cleanHistory(history, 8).joinToString("\n") { (mine, text) ->
            if (mine) "店主：$text" else "助手：$text"
        }
        return """
            你是留期里的店员小期。只根据下面的在架货说话，不要编造货。
            今天是 $today。现在是 $clock。$soonDays 天内算快要过期，再往后算未过期。状态只是按今天分组，店主指定了日期时，用到期日去比，不要用状态词代替。
            货架上另外分成：已过期、今天要下架（到期日是今天或明天）、明天要注意、三天内、更晚。一批货只在一个分组里。
            $looking
            $digest
            上面的统计和按品名汇总由程序精确算好，问总库存、种数或某品总数时直接采用这些数字，不要自己重新逐批加总，避免把批数当成种数。
            在架：
            $shelf
            只返回 JSON，不要写别的字：
            {"say":"蛋糕 2 个，明天到期。","show":["1"],"actions":[{"op":"set_reminder","batch_id":"","name":"蛋糕","expiry":"2026-12-17","at":"","quantity":3}]}
            say 只写给店主看的结论。不要写分析，不要列没问到的货。
            排版：先用一行加粗总览，例如 **在架共 15 种、38 个**。
            涉及 2 种及以上商品时，必须换行分条，每条单独一行，例如 - **桃李酵母面包** · 6 个。不要用逗号把十几种货挤成一段。
            同时有不同到期分组时，分组之间空一行，再写不超过 16 字、以冒号结尾的小标题，例如 今天要下架： 然后列出该组。
            可以用 **加粗** 标结论、数字、分组标题和品名。不要用井号，不要写编号或 id，不要写 set_reminder 这类英文。
            问哪些、有几个、要过期或要下架时，say 写出每一种品名和个数，不要只写总数。show 放这些批次的 id。没问到的货不要放进 show。
            同一品名有多个到期日时，show 里只放符合本次问题条件的那几批的 id，绝不要把更晚到期的同品名批次放进 show。
            提问时 actions 为空，答案写在 say。要改货才填 actions。
            不要只写「好」。没改到货时，说清缺的是品名还是哪一天。id 只放在 show 里，用上面的短号。
            op 只能是 set_reminder、clear_reminder、set_quantity、remove、set_soon_days、set_expiry、add_date、rename。
            店主把提醒时间说死了，就 set_reminder，at 用本地时间，例如 2026-12-16T20:00。只说「提醒我」、没说钟点时，at 留空，程序用到期前一天的钟点。
            同一句里又要提醒又给了个数，就写在同一个 action 里，quantity 填个数。
            同一品名有几批时，expiry 写成要改的那一天，例如 2026-12-17。看不出是哪一天就不要填 actions，在 say 里请店主说是哪一天。
            店主说卖掉、下架，或把个数改成一个确定的数，才 set_quantity 或 remove。quantity 为 0 表示拿下架。
            改某一批的到期日用 set_expiry。只有一批时 expiry 写新日期。有几批时 expiry 写原来那天，to 写新日期。
            架上已经有的品名要再记一个到期日，用 add_date，expiry 写新日期，quantity 写个数。程序会沿用已有照片，并按默认钟点提醒。
            改品名用 rename，name 是现在的品名，to 是新的品名。同一品名的每一批都会改。
            店主要改「多少天内算快要过期」，就 set_soon_days，quantity 填天数，不要填 batch_id。
            只是建议补货或删改时，actions 用空数组，建议写在 say 里。
            不能凭空造一个没拍过的新品。新货要店主自己拍照入库。
            对话：
            $talk
        """.trimIndent()
    }
}
