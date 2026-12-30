package org.crowkit.timetable_widget.jiaowu

import org.crowkit.timetable_widget.data.PeriodTimes
import org.crowkit.timetable_widget.data.WeekSpec

/** 解析后的一条上课安排。 */
data class JiaowuSchedule(
    val weekSpec: String,
    val weekday: Int,
    val startPeriod: Int,
    val endPeriod: Int,
    val weeks: List<Int>,
    val location: String,
    val rawLine: String = "",
)

/**
 * 教务接口字段解析工具（对应 Python 版 jiaowu_sdk.parsing）。
 */
object JiaowuParsing {
    /**
     * 已选课程接口 `skdd` 的一行示例：
     * `1-16双周 四[1-2节] 十110[148][多媒体教室]`
     * `5-6周 一[9-10节] 十110[148][多媒体教室]`
     */
    private val SCHEDULE_LINE = Regex(
        "^\\s*(.+?)\\s*周\\s*([一二三四五六日天])\\s*[\\[【]\\s*(\\d+)\\s*(?:[-~—]\\s*(\\d+))?\\s*节?\\s*[\\]】]\\s*(.*)$"
    )
    private val BRACKET_TAIL = Regex("\\s*[\\[【(（][^\\[\\]【】()（）]*[\\]】)）]\\s*$")

    /** 把 `skdd` 中按换行/分号分隔的多条安排拆开。 */
    fun splitScheduleLines(value: String?): List<String> {
        val text = value?.trim().orEmpty()
        if (text.isEmpty()) return emptyList()
        return text.split(Regex("[\\r\\n;；]+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    }

    /**
     * 去掉地点末尾的容量、教室类型等附加信息：
     * `十111[79][多媒体教室]` -> `十111`，`电106[176][多媒体教室]` -> `电106`，`电106(176)` -> `电106`。
     */
    fun cleanLocation(raw: String?): String {
        var text = raw?.trim().orEmpty()
        while (text.isNotEmpty()) {
            val match = BRACKET_TAIL.find(text) ?: break
            if (match.range.first <= 0) {
                text = ""
                break
            }
            text = text.substring(0, match.range.first).trim()
        }
        return text.trim()
    }

    fun weekdayFromChar(ch: Char): Int = when (ch) {
        '一' -> 1
        '二' -> 2
        '三' -> 3
        '四' -> 4
        '五' -> 5
        '六' -> 6
        '日', '天' -> 7
        else -> 0
    }

    fun parseScheduleLine(line: String): JiaowuSchedule? {
        val text = line.trim()
        if (text.isEmpty()) return null
        val match = SCHEDULE_LINE.matchEntire(text) ?: return null
        // 保留「周」字，例如 "1-16周"、"1-16双周"，便于界面直接展示
        val weekSpec = match.groupValues[1].trim().removePrefix("第").trim() + "周"
        val weekday = weekdayFromChar(match.groupValues[2].first())
        if (weekday == 0) return null
        val start = match.groupValues[3].toIntOrNull() ?: return null
        val end = match.groupValues[4].toIntOrNull() ?: start
        if (start !in 1..PeriodTimes.COUNT) return null
        val weeks = WeekSpec.parse(weekSpec)
        if (weeks.isEmpty()) return null
        return JiaowuSchedule(
            weekSpec = weekSpec,
            weekday = weekday,
            startPeriod = minOf(start, end).coerceIn(1, PeriodTimes.COUNT),
            endPeriod = maxOf(start, end).coerceIn(1, PeriodTimes.COUNT),
            weeks = weeks,
            location = cleanLocation(match.groupValues[5]),
            rawLine = text,
        )
    }

    /** 解析 `jcxl` / `jc` 这类节次字段，如 "3-4"、"9,10,11"。 */
    fun parsePeriodSpec(value: String?): List<Int> {
        val text = value?.trim().orEmpty()
        if (text.isEmpty()) return emptyList()
        return text.split(',', '，', '、', '-', '~', '—')
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 1..PeriodTimes.COUNT }
            .distinct()
            .sorted()
    }

    fun asText(value: Any?): String = when (value) {
        null -> ""
        is String -> value
        else -> value.toString()
    }

    fun asInt(value: Any?): Int? = when (value) {
        null -> null
        is Number -> value.toInt()
        is String -> value.trim().toIntOrNull() ?: value.trim().toDoubleOrNull()?.toInt()
        else -> null
    }

    fun asDouble(value: Any?): Double = when (value) {
        null -> 0.0
        is Number -> value.toDouble()
        is String -> value.trim().toDoubleOrNull() ?: 0.0
        else -> 0.0
    }
}
