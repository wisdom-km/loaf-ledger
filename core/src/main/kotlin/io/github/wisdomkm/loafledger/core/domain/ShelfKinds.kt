package io.github.wisdomkm.loafledger.core.domain

data class ShelfChip(
    val key: String,
    val sku: Int,
    val pieces: Int,
)

/** Seven shelf categories, plus a shared name prefix. No separate product catalog. */
object ShelfKinds {
    val ALL_CATEGORIES: List<String> = listOf(
        "烘焙面包",
        "饮品乳品",
        "零食饼干",
        "速食主食",
        "粮油调味",
        "日化百货",
        "其他",
    )

    private val rules: List<Pair<String, List<String>>> = listOf(
        "烘焙面包" to listOf(
            "三明治", "汉堡", "吐司", "蛋挞", "面包", "蛋糕", "餐包", "甜品", "麻薯", "泡芙", "月饼", "点心", "酥", "糕",
        ),
        "饮品乳品" to listOf(
            "炖梨", "梨汁", "雪梨", "奶茶", "酸奶", "牛奶", "纯奶", "鲜奶", "豆奶", "豆浆", "果汁", "饮料",
            "可乐", "雪碧", "汽水", "苏打水", "矿泉水", "纯净水", "气泡水", "凉茶", "茶", "咖啡", "拿铁",
            "椰汁", "椰奶", "啤酒", "米酒", "乳", "饮",
            "杏仁露", "核桃露", "椰露", "果露", "椰子水", "植物蛋白", "山泉", "矿泉", "饮用水", "苏打",
            "乳酸菌", "养乐多", "燕麦奶", "酸酸乳", "果茶", "柠檬茶", "冰红茶", "乌龙茶", "绿茶", "红茶",
            "阿萨姆", "红牛", "脉动", "特饮", "王老吉", "加多宝", "元气森林", "农夫山泉", "怡宝", "百岁山",
            "维他", "旺仔", "六个核桃", "露露",
        ),
        "零食饼干" to listOf(
            "饼干", "薯片", "瓜子", "坚果", "花生", "糖", "巧克力", "果冻", "布丁", "辣条", "豆干", "肉脯",
            "牛肉干", "鸡爪", "凤爪", "卤蛋", "海苔", "米饼", "膨化", "威化", "沙琪玛", "锅巴", "话梅", "蜜饯", "果干", "零食",
        ),
        "速食主食" to listOf(
            "方便面", "泡面", "拌面", "拉面", "挂面", "米粉", "米线", "螺蛳粉", "酸辣粉", "粉丝", "火腿肠", "香肠",
            "烤肠", "午餐肉", "自热", "速冻", "水饺", "汤圆", "八宝粥", "粥", "罐头", "饭团", "便当",
        ),
        "粮油调味" to listOf(
            "酱油", "生抽", "老抽", "醋", "料酒", "蚝油", "食用油", "花生油", "菜籽油", "调和油", "食盐", "白糖",
            "冰糖", "味精", "鸡精", "豆瓣酱", "老干妈", "辣椒酱", "番茄酱", "沙拉酱", "火锅底料", "调料", "大米", "面粉", "杂粮",
        ),
        "日化百货" to listOf(
            "纸巾", "抽纸", "卷纸", "湿巾", "洗发", "沐浴", "牙膏", "牙刷", "香皂", "肥皂", "洗衣液", "洗衣粉",
            "洗洁精", "清洁", "卫生巾", "电池", "垃圾袋", "日用", "沐浴露", "花露水", "护发素", "洗手液",
        ),
    )

    private val cutWords: List<String> = rules.flatMap { it.second }.distinct()
    private val paren = Regex("[（(][^）)]*[）)]")

    fun kind(name: String, overrides: Map<String, String> = emptyMap()): String {
        val chosen = overrides[NameText.normalize(name)]
        if (chosen != null && chosen in ALL_CATEGORIES) return chosen
        return autoKind(name)
    }

    /** Keyword result only. The screen uses this to show 「自动」 and to undo a manual pick. */
    fun autoKind(name: String): String {
        val base = name.replace(paren, "").trim()
        if (base.isNotEmpty()) {
            val fromBase = matchKind(base)
            if (fromBase != "其他") return fromBase
        }
        return matchKind(name)
    }

    private fun matchKind(text: String): String {
        var best = "其他"
        var bestLen = 0
        var bestOrder = Int.MAX_VALUE
        rules.forEachIndexed { order, (category, words) ->
            for (word in words) {
                if (!text.contains(word)) continue
                if (word.length > bestLen || (word.length == bestLen && order < bestOrder)) {
                    best = category
                    bestLen = word.length
                    bestOrder = order
                }
            }
        }
        return best
    }

    /** Longest 2–4 character head that another on-shelf name also starts with. */
    fun brand(name: String, names: List<String>): String {
        val head = headOf(name)
        if (head.length < 2) return ""
        val peers = names.filter { it != name }
        val blocked = cutOf(name)?.word.orEmpty()
        var best = ""
        for (length in 2..head.length) {
            val token = head.substring(0, length)
            if (token == blocked) continue
            if (peers.any { it.startsWith(token) }) best = token
        }
        return best
    }

    fun kindChips(rows: List<StoredBatch>, overrides: Map<String, String> = emptyMap()): List<ShelfChip> {
        return chips(rows) { kind(it.productName, overrides) }
    }

    /** Every category, in [ALL_CATEGORIES] order. Empty ones stay, with sku and pieces at 0. */
    fun categoryGrid(rows: List<StoredBatch>, overrides: Map<String, String> = emptyMap()): List<ShelfChip> {
        val onShelf = rows.filter { it.status == ShelfStatus.ON_SHELF }
        val grouped = onShelf.groupBy { kind(it.productName, overrides) }
        return ALL_CATEGORIES.map { category ->
            val list = grouped[category].orEmpty()
            ShelfChip(
                key = category,
                sku = list.map { it.productName }.distinct().size,
                pieces = list.sumOf { it.quantity },
            )
        }
    }

    fun brandChips(rows: List<StoredBatch>): List<ShelfChip> {
        val onShelf = rows.filter { it.status == ShelfStatus.ON_SHELF }
        val index = brandIndex(onShelf.map { it.productName })
        return chips(onShelf) { index[it.productName].orEmpty() }
            .filter { it.key.isNotEmpty() && it.sku >= 2 }
    }

    /** Name to its shared prefix. Distinct names only, so one repeated name is not a brand. */
    fun brandIndex(names: List<String>): Map<String, String> {
        val distinct = names.distinct()
        val heads = distinct.associateWith { headOf(it) }
        val blocked = distinct.associateWith { cutOf(it)?.word.orEmpty() }
        val buckets = HashMap<String, MutableSet<String>>()
        for (name in distinct) {
            val head = heads.getValue(name)
            val kindWord = blocked.getValue(name)
            if (head.length < 2) continue
            for (length in 2..head.length) {
                val token = head.substring(0, length)
                if (token == kindWord) continue
                buckets.getOrPut(token) { linkedSetOf() }.add(name)
            }
        }
        val index = HashMap<String, String>(distinct.size)
        for (name in distinct) {
            val head = heads.getValue(name)
            var best = ""
            if (head.length >= 2) {
                for (length in 2..head.length) {
                    val token = head.substring(0, length)
                    val owners = buckets[token]
                    if (owners != null && owners.size >= 2 && name in owners) best = token
                }
            }
            index[name] = best
        }
        return index
    }

    private fun headOf(name: String): String {
        val cut = cutOf(name)
        val raw = if (cut == null) name else name.substring(0, cut.at)
        return raw.take(4)
    }

    private fun cutOf(name: String): Cut? {
        var best: Cut? = null
        for (word in cutWords) {
            val at = name.indexOf(word)
            if (at < 0) continue
            val current = best
            if (current == null || at < current.at || (at == current.at && word.length > current.word.length)) {
                best = Cut(word, at)
            }
        }
        return best
    }

    private fun chips(rows: List<StoredBatch>, keyOf: (StoredBatch) -> String): List<ShelfChip> {
        val onShelf = rows.filter { it.status == ShelfStatus.ON_SHELF }
        return onShelf.groupBy(keyOf)
            .map { (key, list) ->
                ShelfChip(
                    key = key,
                    sku = list.map { it.productName }.distinct().size,
                    pieces = list.sumOf { it.quantity },
                )
            }
            .sortedByDescending { it.sku }
    }

    private data class Cut(val word: String, val at: Int)
}
