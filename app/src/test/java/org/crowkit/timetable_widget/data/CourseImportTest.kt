package org.crowkit.timetable_widget.data

import org.crowkit.timetable_widget.jiaowu.JiaowuParsing
import org.crowkit.timetable_widget.jiaowu.JiaowuSelectedCourse
import org.crowkit.timetable_widget.jiaowu.JiaowuSchedule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CourseImportTest {
    private fun schedule(spec: String): JiaowuSchedule = requireNotNull(JiaowuParsing.parseScheduleLine(spec))

    @Test
    fun mergesWeekFragmentsOfTheSameSlot() {
        // 与真实接口中「形势与政策4」一致：5-6周、7周、8周、9周，周一 9-10 节，同一地点
        val selected = JiaowuSelectedCourse(
            pkid = "pk-xingshi",
            courseCode = "GEN09004",
            courseName = "形势与政策4",
            classNumber = "01",
            classCode = "GEN09004-01",
            teachers = listOf("单人俊"),
            scheduleText = "5-6周 一[9-10节] 十110[148][多媒体教室]；7周 …",
            schedules = listOf(
                schedule("5-6周 一[9-10节] 十110[148][多媒体教室]"),
                schedule("7周 一[9-10节] 十110[148][多媒体教室]"),
                schedule("8周 一[9-10节] 十110[148][多媒体教室]"),
                schedule("9周 一[9-10节] 十110[148][多媒体教室]"),
            ),
            credits = 1.0,
        )
        val courses = selected.toAppCourses()
        assertEquals(1, courses.size)
        val course = courses.single()
        assertEquals(listOf(5, 6, 7, 8, 9), course.weeks)
        assertEquals("5-9周", course.weekText)
        assertEquals("十110", course.location)
        assertEquals(1, course.weekday)
        assertEquals(9, course.startPeriod)
        assertEquals(10, course.endPeriod)
        assertEquals("1", course.credit)
        assertEquals("01", course.classNumber)
        assertEquals("", course.shortName)
        assertEquals("", course.note)
        // 存储结构不区分来源：toJson 中不再包含 source 字段
        assertTrue(!course.toJson().has("source"))
    }

    @Test
    fun keepsDifferentSlotsAndOriginalParitySpec() {
        val selected = JiaowuSelectedCourse(
            pkid = "pk-phy",
            courseCode = "PHY12008",
            courseName = "数学物理方法IIA",
            classNumber = "01",
            classCode = "PHY12008-01",
            teachers = listOf("周彬"),
            schedules = listOf(
                schedule("1-16周 一[5-6节] 十110[148][多媒体教室]"),
                schedule("1-16双周 四[1-2节] 十110[148][多媒体教室]"),
            ),
        )
        val courses = selected.toAppCourses()
        assertEquals(2, courses.size)
        assertEquals("1-16周", courses[0].weekText)
        assertEquals((1..16).toList(), courses[0].weeks)
        assertEquals("1-16双周", courses[1].weekText)
        assertEquals((2..16 step 2).toList(), courses[1].weeks)
        assertEquals(4, courses[1].weekday)
        assertEquals("01", courses[1].classNumber)
        assertEquals(courses[0].colorIndex, courses[1].colorIndex)

        // 同一时间段但地点不同不合并
        val merged = mergeSameSlotSchedules(
            listOf(
                schedule("1周 五[5-6节] 八410[60][多媒体教室]"),
                schedule("1周 五[5-6节] 普物实验室[40][实验室]"),
            )
        )
        assertEquals(2, merged.size)
    }

    @Test
    fun legacyClassCodeIsMigratedToClassNumber() {
        // 旧版本保存的 classCode 为 "PHY11001-03"，读取时只保留班级号 "03"
        val json = org.json.JSONObject(
            """
            {
              "id": "jw:abc:0",
              "name": "理论力学A",
              "teacher": "晁伟",
              "location": "电106",
              "weekday": 1,
              "startPeriod": 3,
              "endPeriod": 4,
              "weeks": [1, 2, 3],
              "weekText": "1-16周",
              "source": "jw",
              "courseCode": "PHY11001",
              "classCode": "PHY11001-03",
              "credit": "4",
              "colorIndex": 1
            }
            """.trimIndent()
        )
        val course = Course.fromJson(json)!!
        assertEquals("03", course.classNumber)
        assertEquals("", course.shortName)
        assertEquals("", course.note)

        // 新字段可以完整往返
        val updated = course.copy(shortName = "理力", note = "带计算器", classNumber = "03")
        val restored = Course.fromJson(updated.toJson())!!
        assertEquals(updated, restored)
        assertEquals("理力", restored.displayName)
    }
}
