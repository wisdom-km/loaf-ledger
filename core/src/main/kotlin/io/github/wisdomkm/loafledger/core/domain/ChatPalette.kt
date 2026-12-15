package io.github.wisdomkm.loafledger.core.domain

/** Named bubble colors. Unknown stored values fall back to the first preset. */
data class PalettePreset(val key: String, val name: String)

object ChatPalette {
    val USER_PRESETS = listOf(
        PalettePreset("apricot", "暖杏"),
        PalettePreset("blue", "晴蓝"),
        PalettePreset("crust", "烘焙棕"),
        PalettePreset("green", "松绿"),
        PalettePreset("mist", "雾灰"),
        PalettePreset("rose", "柔粉"),
    )

    val REPLY_PRESETS = listOf(
        PalettePreset("card", "暖白"),
        PalettePreset("gray", "浅灰"),
        PalettePreset("cream", "米黄"),
        PalettePreset("sky", "淡青"),
        PalettePreset("white", "纯白"),
    )

    fun cleanUser(raw: String?): String = known(raw, USER_PRESETS)

    fun cleanReply(raw: String?): String = known(raw, REPLY_PRESETS)

    fun userName(raw: String?): String = USER_PRESETS.first { it.key == cleanUser(raw) }.name

    fun replyName(raw: String?): String = REPLY_PRESETS.first { it.key == cleanReply(raw) }.name

    private fun known(raw: String?, presets: List<PalettePreset>): String {
        return presets.firstOrNull { it.key == raw }?.key ?: presets.first().key
    }
}
