package org.crowkit.timetable_widget.jiaowu

import org.crowkit.timetable_widget.data.SOURCE_JW
import org.crowkit.timetable_widget.data.toAppCourses
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.util.Base64

class JiaowuParsingTest {
    @Test
    fun parsesRealSkddLines() {
        val line1 = JiaowuParsing.parseScheduleLine("1-16周 二[1-2节] 十111[79][多媒体教室]")
        assertNotNull(line1)
        assertEquals(2, line1!!.weekday)
        assertEquals(1, line1.startPeriod)
        assertEquals(2, line1.endPeriod)
        assertEquals((1..16).toList(), line1.weeks)
        assertEquals("1-16周", line1.weekSpec)
        assertEquals("十111", line1.location)

        val line2 = JiaowuParsing.parseScheduleLine("1,10-11周 三[9-11节] 七106[60][多媒体教室]")
        assertNotNull(line2)
        assertEquals(3, line2!!.weekday)
        assertEquals(9, line2.startPeriod)
        assertEquals(11, line2.endPeriod)
        assertEquals(listOf(1, 10, 11), line2.weeks)
        assertEquals("七106", line2.location)

        val line3 = JiaowuParsing.parseScheduleLine("1-16双周 四[1-2节] 十110[148][多媒体教室]")
        assertNotNull(line3)
        assertEquals((2..16 step 2).toList(), line3!!.weeks)
        assertEquals("1-16双周", line3.weekSpec)
        assertEquals(4, line3.weekday)
        assertEquals("十110", line3.location)

        val line4 = JiaowuParsing.parseScheduleLine("2-16周 五[5-8节] 普物实验室[40][实验室]")
        assertNotNull(line4)
        assertEquals(5, line4!!.startPeriod)
        assertEquals(8, line4.endPeriod)
        assertEquals("普物实验室", line4.location)

        val line5 = JiaowuParsing.parseScheduleLine("1周 五[5-6节] 八410[60][多媒体教室]")
        assertNotNull(line5)
        assertEquals(listOf(1), line5!!.weeks)

        val line6 = JiaowuParsing.parseScheduleLine("第1-16周 星期一[3-4节] 电106[176][多媒体教室]")
        // "星期一" 不是接口返回的格式（接口用 "一"），应当安全地解析失败
        assertNull(line6)
    }

    @Test
    fun cleansLocationsAndSplitsLines() {
        assertEquals("十111", JiaowuParsing.cleanLocation("十111[79][多媒体教室]"))
        assertEquals("电106", JiaowuParsing.cleanLocation("电106(176)"))
        assertEquals("教106", JiaowuParsing.cleanLocation("教106[176][多媒体教室]"))
        assertEquals("健美室1", JiaowuParsing.cleanLocation("健美室1[40][练功房]"))
        assertEquals("", JiaowuParsing.cleanLocation("[40][实验室]"))
        assertEquals("", JiaowuParsing.cleanLocation(null))

        val lines = JiaowuParsing.splitScheduleLines("1-16周 一[3-4节] 电106[176][多媒体教室]\n;2-4周 三[9-11节] 七106[60][多媒体教室]\n;")
        assertEquals(2, lines.size)
        assertEquals(listOf(3, 4), JiaowuParsing.parsePeriodSpec("3-4"))
        assertEquals(listOf(9, 10, 11), JiaowuParsing.parsePeriodSpec("9,10,11"))
        assertEquals(emptyList<Int>(), JiaowuParsing.parsePeriodSpec("abc"))
    }

    @Test
    fun mapsSelectedCourseJsonToAppCourses() {
        // 字段与真实接口 xk_yxkclist 一致（样例数据，非真实账号）
        val json = JSONObject(
            """
            {
              "pkid": "174d7312-4f01-457c-8c8b-e3581c57dd81",
              "kcdm": "PHY11001",
              "kcmc": "理论力学A",
              "skbh": "03",
              "jsxm": "晁伟",
              "zxf": 4.0,
              "kcsx": "1",
              "kcsxmc": "必修",
              "kclbmc": "专业课程/专业必修课/专业核心课",
              "skdd": "1-16周 一[3-4节] 电106[176][多媒体教室]\n;1-16双周 三[3-4节] 十110[148][多媒体教室]\n;"
            }
            """.trimIndent()
        )
        val selected = JiaowuSelectedCourse.fromApi(json)
        assertEquals("PHY11001-03", selected.classCode)
        assertEquals("03", selected.classNumber)
        assertEquals("晁伟", selected.teacher)
        assertEquals(2, selected.schedules.size)
        val courses = selected.toAppCourses()
        assertEquals(2, courses.size)
        // 只保存班级号（03），不保存 "PHY11001-03"
        assertTrue(courses.all { it.classNumber == "03" })
        assertEquals(listOf("电106", "十110"), courses.map { it.location })
        assertEquals(listOf(1, 3), courses.map { it.weekday })
        assertEquals("4", courses[0].credit)
        assertTrue(courses.all { it.source == SOURCE_JW })
        assertEquals(courses[0].colorIndex, courses[1].colorIndex)
        assertTrue(courses[0].id != courses[1].id)
    }

    @Test
    fun picksCurrentBatch() {
        val active = JiaowuBatch("2026", "1", "pcid-active", "当前批次", 1, "2026-12-17 20:00:00", "2027-01-10 23:59:59")
        val future = JiaowuBatch("2026", "1", "pcid-future", "未来批次", 2, "2027-02-01 08:00:00", "2027-03-01 23:59:59")
        val old = JiaowuBatch("2026", "0", "pcid-old", "旧批次", 1, "2026-06-01 08:00:00", "2026-07-01 23:59:59")
        val now = LocalDateTime.of(2026, 12, 30, 12, 0)
        assertEquals("pcid-active", JiaowuClient.pickCurrentBatch(listOf(old, future, active), now).pcid)
        // 没有进行中的批次时，选开始时间最晚的批次
        assertEquals("pcid-future", JiaowuClient.pickCurrentBatch(listOf(old, future), now).pcid)
        assertEquals("2026-2027学年第二学期", active.termLabel)
        assertEquals("2026-2027学年第一学期", old.termLabel)
        assertTrue(active.isActive(now))
        assertTrue(future.copy(startText = "2026-12-30 11:00:00", endText = "2026-12-30 13:00:00").isActive(now))
        assertEquals("2026-12-30T11:00", future.copy(startText = "2026-12-30 11:00:00").startAt.toString())
    }

    @Test
    fun miniBase64MatchesJdk() {
        for (length in 0..40) {
            val data = ByteArray(length) { (it * 37 + 11).toByte() }
            val expected = Base64.getEncoder().encodeToString(data)
            assertEquals(expected, MiniBase64.encode(data))
            assertTrue(MiniBase64.decode(expected).contentEquals(data))
        }
        val rsaKey = "MIGfMA0GCSqGSIb3DQEBAQUAA4GNADCBiQKBgQCinB8TqVlDiDO22eXTjmABm+kReAt4YXP825PTjcskgLcUBT11oEuUTWvz4bHyEsUgXFMSayMv3F6gZxEnylt2kAc9WWoZxoeBrtDWK6C5Tb8cd96/UNkjllKiKQ0kXkAMCqfIlBdMHWKjFz55q8J4+BkOJdaCGXMpDdRx0G2D4QIDAQAB"
        assertTrue(MiniBase64.decode(rsaKey).contentEquals(Base64.getDecoder().decode(rsaKey)))
    }
}
