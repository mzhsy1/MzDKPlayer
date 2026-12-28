package org.mz.mzdkplayer.tool.metadata

/**
 * 从文件名解析出的影视信息。
 *
 * @param title      片名；已剔除年份、季集、画质、音轨、发布组等噪音
 * @param year       年份；识别不到时为空串
 * @param season     季号，两位字符串（如 "01"）；非剧集时为空串
 * @param episode    集号，两位字符串（如 "03"）；非剧集时为空串
 * @param mediaType  "movie" 或 "tv"
 * @param resolution 分辨率（如 "1080P"）；识别不到时为空串
 */
data class MediaInfo(
    val title: String,
    val year: String,
    val season: String = "",
    val episode: String = "",
    val mediaType: String = "movie",
    val resolution: String = ""
)

/**
 * 从文件名中提取影视信息（片名 / 年份 / 季 / 集 / 类型 / 分辨率）。
 *
 * 解析能力参考 lomenTV 的 `FileNameParser`，并按本项目的调用约定收敛了三点：
 *
 * 1. 只要识别出「集」，[MediaInfo.season] 必定有值（缺省补 "01"），
 *    调用点 `season.toInt()` / `episode.toInt()` 不会再抛异常；
 * 2. 合集文件名（如 `01-04`）取起始集号，同样保证可安全转 Int；
 * 3. 片名清洗后为空时回退为「去掉扩展名的原始文件名」，避免界面出现空标题。
 *
 * 只依赖 Kotlin 标准库，可直接由 JVM 单元测试覆盖。
 */
object MediaInfoExtractorFormFileName {

    // ────────────────────────────── 内部类型 ──────────────────────────────

    private data class Token<T>(val value: T, val range: IntRange)

    private data class SeasonEpisode(val season: Int = 1, val episode: Int = 1)

    // ────────────────────────────── 常量 ──────────────────────────────

    /** 常见视频扩展名 */
    private val VIDEO_EXTENSIONS = setOf(
        "mp4", "mkv", "avi", "mov", "wmv", "flv", "webm", "m4v", "ts", "m2ts",
        "mpg", "mpeg", "rmvb", "rm", "3gp", "vob", "asf", "ogv", "f4v", "divx", "iso", "mts", "m2t", "m3u8"
    )

    /** 【xxx发布】这类整段噪音，先整段摘掉，避免「高清影视」混进片名 */
    private val BRACKET_SEGMENT = Regex("""【[^】]*】""")

    /** 会被当作分隔符、统一替换为空格（注意保留 '-'，以免 Spider-Man 被拆开） */
    private const val SEPARATOR_CHARS = "._【】《》（）()[]{}　"

    /**
     * 需要从片名中剔除的无意义词。
     *
     * 有意**不**收录 `final` / `complete` / `cut` / `edition` / `extended` / `internal`
     * / `limited` 这类既可能是画质标记、也可能是正经片名的词——它们出现在片名里的
     * 概率远高于作为发布组标记（真正带这些标记的文件，年份切分时通常已被截掉）。
     */
    private val FILTER_WORDS = listOf(
        // 分辨率 / 画质
        "2160p", "1080p", "1080i", "720p", "576p", "480p", "360p", "4k", "8k", "2k", "uhd", "fhd", "hq", "hd",
        // 中文画质词
        "高清", "超清", "标清", "蓝光",
        // 片源
        "bluray", "blu-ray", "bdrip", "brrip", "webrip", "web-dl", "webdl", "hdtv", "hdrip",
        "dvdrip", "dvd", "remux", "hdtc", "hdts", "ts",
        // 视频编码
        "x264", "x265", "h264", "h265", "hevc", "avc", "av1", "10bit", "8bit",
        // 音频编码 / 音轨
        "dts-hd", "dts", "truehd", "dd5.1", "ddp5.1", "ddp", "dd+", "ac3", "eac3", "aac",
        "atmos", "flac", "dual audio", "multi audio",
        // HDR / 杜比
        "hdr10+", "hdr10", "hdr", "dolby vision", "dovi", "sdr",
        // 发布标记
        "proper", "repack",
        // 音轨 / 字幕
        "国语中字", "国英双语", "中英字幕", "中文字幕", "英语中字", "双语字幕", "国语", "粤语",
        "国粤", "国&粤", "中字", "中英", "简中", "繁中", "双语", "内嵌", "外挂", "字幕",
        // 站点水印
        "www", "com", "net", "org", "cc", "迅雷下载", "电影天堂", "阳光电影", "字幕组"
    )

    /**
     * 预编译的噪音词正则。
     *
     * 两点讲究：
     * * 长词优先，避免「国语」先把「国语中字」吃掉一半；
     * * 首尾是字母/数字的词加 ASCII 词边界（`国` 这类 CJK 首尾不加，否则永远匹配不上），
     *   这样 `cc` 不会把 `Accident` 砍成 `Aident`，`hd` 也不会毁掉 `Rhodes`。
     */
    private val FILTER_WORD_REGEXES: List<Regex> = FILTER_WORDS
        .distinct()
        .sortedByDescending { it.length }
        .map { word ->
            val quoted = Regex.escape(word)
            val needBoundary = word.first().isLetterOrDigit() && word.last().isLetterOrDigit()
            if (needBoundary) {
                Regex("(?<![A-Za-z0-9])$quoted(?![A-Za-z0-9])", RegexOption.IGNORE_CASE)
            } else {
                Regex(quoted, RegexOption.IGNORE_CASE)
            }
        }

    // 先去掉宽高和完整日期中的月日，避免把 720x480、2019-02-05 中的 02-05 当作季集。
    private val DIMENSIONS = Regex("""(?<!\d)[1-9]\d{2,3}[xX×][1-9]\d{2,3}(?!\d)""")
    private const val YEAR = """(?:19|20)\d{2}"""
    private val DATE = Regex("""(?<!\d)($YEAR)([-_.])(?:0[1-9]|1[0-2])\2(?:0[1-9]|[12]\d|3[01])(?!\d)""")
    private val YEAR_PATTERN = Regex("""(?<!\d)$YEAR(?!\d)""")

    /** 分辨率 */
    private val RESOLUTION_PATTERN = Regex(
        """(?<![A-Za-z0-9])(2160p|1080p|1080i|720p|576p|480p|360p|8k|4k|2k)(?![A-Za-z0-9])""",
        RegexOption.IGNORE_CASE
    )

    /** 数字后面紧跟画质/音轨标记的写法，如「02 4K」「05 国语」，避免被当成标题 */
    private const val QUALITY_AFTER_NUMBER =
        """(?:(?:2160p|1080p|720p|480p|360p|4k|8k|2k|hd|x264|x265|h264|h265)\b|""" +
            """国语|粤语|国粤|国&粤|中字|中英|简中|繁中|高清|超清)"""

    private const val SEPARATORS = """[.\s_-]*"""
    private const val NUMERALS = "0-9零〇一二三四五六七八九十百两"
    private const val SEASON_EN = """S(?:eason$SEPARATORS)?(\d{1,3})(?!\d)"""
    private const val EPISODE_EN = """E(?:p(?:isode)?)?$SEPARATORS(\d{1,4})(?!\d)"""

    // 紧凑写法优先匹配，避免 24.S02E03 被当成第 24 集。
    private val PAIRED_RULES = listOf(
        Regex("$SEASON_EN$SEPARATORS$EPISODE_EN", RegexOption.IGNORE_CASE),
        Regex("""第?([$NUMERALS]+)季[^$NUMERALS]*第?([$NUMERALS]+)[集话期]"""),
        Regex("""(?<!\d)(\d{1,3})x(\d{1,4})(?!\d)""", RegexOption.IGNORE_CASE)
    )

    // 季和集可以分别出现，例如「第二季.E03」「S02.国语.第03集」。
    private val SEASON_RULES = listOf(
        Regex("""(?<![A-Za-z0-9])$SEASON_EN""", RegexOption.IGNORE_CASE),
        Regex("""第([$NUMERALS]+)季""")
    )
    private val EPISODE_RULES = listOf(
        Regex("""(?<![A-Za-z0-9])$EPISODE_EN""", RegexOption.IGNORE_CASE),
        Regex("""第([$NUMERALS]+)[集话期]"""),
        Regex("""[.\s_-](0\d{1,2})(?!\d)""")
    )

    // 没有季集标记时才猜裸数字。排除「300.2006」「300 (2006)」等数字片名。
    private val NUMBER_RULES = listOf(
        Regex("""^(0[1-9]|[1-9]\d{0,2})(?:\s*[.．、]\s*|\s+)(?!\s*[(（\[]?$YEAR(?!\d))(?=\S)"""),
        Regex("""^(?!$YEAR\z)(\d{1,4})\z"""),
        // 合集只捕获起始集号，保证可安全转 Int。
        Regex("""(?:^|[.\s_-])(\d{1,3})\s*[-~～]\s*\d{1,3}(?!\d)"""),
        Regex("""^(\d{1,3})(?=[.\s_-]+$QUALITY_AFTER_NUMBER)""", RegexOption.IGNORE_CASE)
    )

    /** 中文数字 */
    private val CHINESE_DIGITS = mapOf(
        '零' to 0, '〇' to 0, '一' to 1, '二' to 2, '两' to 2, '三' to 3, '四' to 4,
        '五' to 5, '六' to 6, '七' to 7, '八' to 8, '九' to 9, '十' to 10, '百' to 100
    )

    // ────────────────────────────── 主入口 ──────────────────────────────

    /**
     * 解析文件名，返回 [MediaInfo]。
     *
     * 传入纯文件名或完整路径/URL 都可以；空串不会抛异常，只是字段全为空。
     */
    fun extract(movieName: String): MediaInfo = extractInternal(movieName, trace = null)

    /**
     * 带调试轨迹的解析：返回 [MediaInfo] 与**逐步清洗记录**。
     *
     * 仅用于排查「文件名清洗」问题（打日志 / 单测断言）：每一步的中间值都留在轨迹里，
     * 能直接看出是哪条规则把片名砍错了。生产路径用 [extract]，不付这份拼接开销。
     */
    fun extractWithTrace(movieName: String): Pair<MediaInfo, List<String>> {
        val trace = mutableListOf<String>()
        return extractInternal(movieName, trace) to trace
    }

    private fun extractInternal(movieName: String, trace: MutableList<String>?): MediaInfo {
        val stem = removeExtension(baseNameOf(movieName))
        trace?.add("去目录/扩展名后 stem=<$stem>")
        if (stem.isEmpty()) return MediaInfo(title = "", year = "")

        val name = BRACKET_SEGMENT.replace(stem, " ")
            .replace(DIMENSIONS, " ")
            .replace(DATE, "$1")
            .trim()
        trace?.add("去发布组、宽高和日期月日后=<$name>")

        val episodeMatch = extractSeasonEpisodeWithPos(name)
        val numbers = episodeMatch?.value
        trace?.add("季集=${numbers ?: "未识别"}")
        val yearMatch = extractYearWithPos(name, episodeMatch, trace)

        val titleSource = titleCandidate(name, yearMatch?.range, episodeMatch?.range)
        trace?.add("标题候选=<$titleSource>")
        val title = finalClean(cleanTitle(titleSource))
            .ifBlank { finalClean(cleanTitle(stem)) }
            .ifBlank { stem }
        trace?.add("清洗后片名=<$title>")

        val info = MediaInfo(
            title = title,
            year = yearMatch?.value.orEmpty(),
            season = numbers?.let { formatNumber(it.season) }.orEmpty(),
            episode = numbers?.let { formatNumber(it.episode) }.orEmpty(),
            mediaType = if (numbers != null) "tv" else "movie",
            resolution = extractResolution(stem)
        )
        trace?.add(
            "结果 title=<$title> year=${info.year} season=${info.season} " +
                "episode=${info.episode} type=${info.mediaType} resolution=${info.resolution}"
        )
        return info
    }

    // ────────────────────────────── 提取 ──────────────────────────────

    /** 去掉目录前缀、URL 查询串，只留文件名（只有形如 URL 的输入才裁剪 `?` / `#`） */
    private fun baseNameOf(fileName: String): String {
        val trimmed = fileName.trim()
        val withoutQuery =
            if (trimmed.contains("://")) trimmed.substringBefore('?').substringBefore('#') else trimmed
        return withoutQuery.substringAfterLast('/').substringAfterLast('\\')
    }

    /** 只摘掉视频扩展名，保留无扩展名输入末尾的 .2019、.S02、.E03 等信息。 */
    private fun removeExtension(fileName: String): String {
        val dot = fileName.lastIndexOf('.')
        return if (dot > 0 && fileName.substring(dot + 1).lowercase() in VIDEO_EXTENSIONS) {
            fileName.substring(0, dot)
        } else fileName
    }

    /**
     * 取**最后一个**年份。
     *
     * 发布名里的年份一般紧挨画质标记，而片名本身可能带年份感的数字
     * （`Blade.Runner.2049.2017`、`1917.2019`），取第一个会误判。
     */
    private fun extractYearWithPos(
        name: String,
        episode: Token<SeasonEpisode>?,
        trace: MutableList<String>?
    ): Token<String>? {
        val match = YEAR_PATTERN.findAll(name).lastOrNull {
            // 只排除实际集号，如 S01E2020。季、集之间也可能有正常年份。
            episode == null || it.range.first !in episode.range || it.value.toInt() != episode.value.episode
        }
        trace?.add("年份=${match?.value ?: "未识别"}")
        return match?.let { Token(it.value, it.range) }
    }

    private fun extractSeasonEpisodeWithPos(name: String): Token<SeasonEpisode>? {
        for (rule in PAIRED_RULES) {
            val match = rule.find(name) ?: continue
            val season = parseNumber(match.groupValues[1]) ?: continue
            val episode = parseNumber(match.groupValues[2]) ?: continue
            return Token(SeasonEpisode(season, episode), match.range)
        }

        val season = firstNumber(name, SEASON_RULES)
        val episode = firstNumber(name, EPISODE_RULES)
        if (season == null && episode == null) {
            val number = firstNumber(name, NUMBER_RULES) ?: return null
            return Token(SeasonEpisode(episode = number.value), number.range)
        }

        val ranges = listOfNotNull(season?.range, episode?.range)
        val span = ranges.minOf { it.first }..ranges.maxOf { it.last }
        return Token(SeasonEpisode(season?.value ?: 1, episode?.value ?: 1), span)
    }

    private fun firstNumber(name: String, rules: List<Regex>): Token<Int>? {
        for (rule in rules) {
            val match = rule.find(name) ?: continue
            val number = parseNumber(match.groupValues[1]) ?: continue
            return Token(number, match.range)
        }
        return null
    }

    // 按实际命中的位置取片名。再对片名套一遍所有集号规则会误删「12 Monkeys」中的 12。
    private fun titleCandidate(name: String, year: IntRange?, episode: IntRange?): String {
        var start = 0
        for (range in listOfNotNull(year, episode).sortedBy { it.first }) {
            if (range.first < start) continue
            val prefix = name.substring(start, range.first)
            if (prefix.any { !it.isWhitespace() && it !in SEPARATOR_CHARS && it != '-' }) return prefix
            // 「01. 标题」「[S01E02] 标题」等，标题位于标记之后。
            start = range.last + 1
        }
        return name.substring(start)
    }

    private fun extractResolution(fileName: String): String =
        RESOLUTION_PATTERN.find(fileName)?.groupValues?.get(1)?.uppercase().orEmpty()

    // ────────────────────────────── 清洗 ──────────────────────────────

    /** 剔除噪音词 + 统一分隔符 */
    private fun cleanTitle(raw: String): String {
        if (raw.isEmpty()) return raw
        var cleaned = raw
        // 先查噪音词：此时原始分隔符还在，否则 web-dl / dd5.1 这类规则永远匹配不上
        for (regex in FILTER_WORD_REGEXES) {
            cleaned = regex.replace(cleaned, " ")
        }
        // 再统一分隔符
        val sb = StringBuilder(cleaned.length)
        for (ch in cleaned) {
            sb.append(if (SEPARATOR_CHARS.indexOf(ch) >= 0) ' ' else ch)
        }
        return sb.toString()
    }

    /** 收尾：合并空白、去掉首尾空格与悬空标点 */
    private fun finalClean(raw: String): String = raw
        .replace(Regex("""\s+"""), " ")
        .trim()
        .trim('.', '-', '_', '·', '|', '/', '\\', ',', '，', '、', ':', '：', ';', '；', '&')
        .trim()

    // ────────────────────────────── 数字 ──────────────────────────────

    /** 两位字符串，保证调用方 `toInt()` 一定成功 */
    private fun formatNumber(value: Int): String = value.toString().padStart(2, '0')

    /** 解析阿拉伯数字或中文数字 */
    private fun parseNumber(str: String): Int? {
        str.toIntOrNull()?.let { return it }
        return parseChineseNumber(str)
    }

    private fun parseChineseNumber(str: String): Int? {
        if (str.isEmpty()) return null
        var total = 0
        var current = 0
        for (ch in str) {
            val value = CHINESE_DIGITS[ch] ?: return null // 出现非中文数字字符 → 放弃
            when {
                value == 100 -> {
                    if (current == 0) current = 1
                    total += current * 100
                    current = 0
                }

                value == 10 -> {
                    if (current == 0) current = 1
                    total += current * 10
                    current = 0
                }

                else -> current = value
            }
        }
        total += current
        return total.takeIf { it > 0 }
    }
}
