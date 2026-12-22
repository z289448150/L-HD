package com.github.avbox.osc.bean

internal object DanmuEpisodeNumber {
    private val seasonEpisode = Regex("(?i)(?:s\\d+\\s*e|\\d+\\s*x)\\s*(\\d+)")
    private val labelled = Regex("(?i)(?:第\\s*|episodes?\\s*|ep\\.?\\s*|e)(\\d+)(?:\\s*[集话話期]|\\b)")
    private val chinese = Regex("第\\s*([零〇一二两兩三四五六七八九十百]+)\\s*[集话話期]")
    private val leading = Regex("^\\s*(\\d{1,4})(?=\\s|[.、_:\\-集话話期]|$)")

    private val seasonTag = Regex("""(?i)(?:s(\d{1,2})(?=e|\b)|\b(\d{1,2})x(?=\d)|第\s*(\d{1,2})\s*季)""")
    fun season(text: String): Int? = seasonTag.find(text)?.groupValues?.drop(1)
        ?.firstNotNullOfOrNull { it.toIntOrNull() }

    fun acceptsFile(title: String, file: String, episode: String, anime: String, label: String): Boolean {
        val target = parse(episode)
        if (target <= 0 || parse(label.removePrefix(title).trimStart(' ', '_', '-', '.')) != target) return false
        if (parse(file.removePrefix(title)).let { it > 0 && it != target }) return false
        val expected = listOf(title, file, episode).mapNotNull(::season).distinct()
        val actual = listOf(anime, label).mapNotNull(::season).distinct()
        return expected.size <= 1 && actual.size <= 1 &&
            (expected.firstOrNull() ?: 1) == (actual.firstOrNull() ?: 1)
    }

    fun parse(text: String?): Int {
        val value = text?.trim().orEmpty()
        for (pattern in listOf(seasonEpisode, labelled)) {
            pattern.find(value)?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it > 0 }?.let { return it }
        }
        chinese.find(value)?.groupValues?.get(1)?.let { token ->
            var total = 0
            var digit = 0
            for (char in token) {
                when (char) {
                    '十', '百' -> { total += digit.coerceAtLeast(1) * if (char == '十') 10 else 100; digit = 0 }
                    else -> digit = when (char) {
                        '零', '〇' -> 0
                        '一' -> 1
                        '二', '两', '兩' -> 2
                        '三' -> 3
                        '四' -> 4
                        '五' -> 5
                        '六' -> 6
                        '七' -> 7
                        '八' -> 8
                        '九' -> 9
                        else -> return -1
                    }
                }
            }
            return (total + digit).takeIf { it > 0 } ?: -1
        }
        return leading.find(value)?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it in 1..999 } ?: -1
    }
}
