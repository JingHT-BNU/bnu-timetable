package org.crowkit.timetable_widget.data

/** 课程配色：accent 用于小组件色条，light/darkContainer 用于应用内周课表课程块。 */
data class CourseColor(
    val accent: Long,
    val lightContainer: Long,
    val darkContainer: Long,
)

val COURSE_COLORS: List<CourseColor> = listOf(
    CourseColor(0xFF3B82F6, 0xFFDCE8FF, 0xFF1E3A6B),
    CourseColor(0xFF14B8A6, 0xFFD2F3EF, 0xFF123F3B),
    CourseColor(0xFFF59E0B, 0xFFFDEBD1, 0xFF5A3716),
    CourseColor(0xFFA78BFA, 0xFFE9E1FC, 0xFF3D2A63),
    CourseColor(0xFFEC4899, 0xFFFBDCE8, 0xFF5C2038),
    CourseColor(0xFF22C55E, 0xFFD9F2DF, 0xFF1C4124),
    CourseColor(0xFFEF4444, 0xFFFADCDB, 0xFF5A2422),
    CourseColor(0xFF06B6D4, 0xFFD5EEF8, 0xFF123B4F),
    CourseColor(0xFFEAB308, 0xFFF9EEC6, 0xFF4A3A0B),
    CourseColor(0xFF6366F1, 0xFFDFE3FA, 0xFF2A305E),
    CourseColor(0xFF84CC16, 0xFFE6F1D0, 0xFF334114),
    CourseColor(0xFFD97706, 0xFFF2E1D2, 0xFF45301E),
)

fun courseColorAt(index: Int): CourseColor = COURSE_COLORS[Math.floorMod(index, COURSE_COLORS.size)]
