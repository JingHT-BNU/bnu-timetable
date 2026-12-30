package org.crowkit.timetable_widget.data

/** 周次写法解析：支持 "1-16"、"1-8,10-12"、"1-16单周"、"1-16双周"、"第3周" 等。 */
object WeekSpec {
    private val RANGE = Regex("^(\\d+)\\s*[-~—]\\s*(\\d+)$")

    fun parse(text: String?): List<Int> {
        val raw = text?.trim().orEmpty()
        if (raw.isEmpty()) return emptyList()
        var body = raw.replace(" ", "")
        var parity: Int? = null
        when {
            body.endsWith("单周") -> { parity = 1; body = body.removeSuffix("单周") }
            body.endsWith("双周") -> { parity = 0; body = body.removeSuffix("双周") }
            body.endsWith("单") -> { parity = 1; body = body.removeSuffix("单") }
            body.endsWith("双") -> { parity = 0; body = body.removeSuffix("双") }
        }
        val result = sortedSetOf<Int>()
        for (part in body.split(',', '，', '、')) {
            val piece = part.trim().removePrefix("第").removeSuffix("周").trim()
            if (piece.isEmpty()) continue
            val match = RANGE.matchEntire(piece)
            if (match != null) {
                var start = match.groupValues[1].toIntOrNull() ?: continue
                var end = match.groupValues[2].toIntOrNull() ?: continue
                if (start > end) { val tmp = start; start = end; end = tmp }
                // 避免异常输入（如 1-99999）占用内存
                if (end - start > 60) continue
                for (n in start..end) result.add(n)
            } else {
                piece.toIntOrNull()?.let { result.add(it) }
            }
        }
        return when (parity) {
            1 -> result.filter { it % 2 == 1 }
            0 -> result.filter { it % 2 == 0 }
            else -> result.toList()
        }.filter { it in 1..60 }
    }

    /** 把周次列表压缩成易读写法，例如 [1,2,3,5,7,8] -> "1-3,5,7-8周"。 */
    fun compact(weeks: Collection<Int>): String {
        val sorted = weeks.filter { it > 0 }.distinct().sorted()
        if (sorted.isEmpty()) return "未设置周次"
        val parts = mutableListOf<String>()
        var start = sorted[0]
        var prev = sorted[0]
        for (i in 1..sorted.size) {
            val current = if (i < sorted.size) sorted[i] else Int.MIN_VALUE
            if (current == prev + 1) {
                prev = current
            } else {
                parts.add(if (start == prev) "$start" else "$start-$prev")
                start = current
                prev = current
            }
        }
        return parts.joinToString(",") + "周"
    }
}
