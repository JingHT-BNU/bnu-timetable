package org.crowkit.timetable_widget.jiaowu

import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * 真实教务系统集成测试（可选运行）。
 * 只有设置了环境变量 JIAOWU_TEST_USER / JIAOWU_TEST_PASSWORD 才会执行，仓库中不包含任何真实账号密码。
 */
class JiaowuClientIntegrationTest {
    @Test
    fun loginAndFetchSelectedCourses() {
        val user = System.getenv("JIAOWU_TEST_USER").orEmpty()
        val password = System.getenv("JIAOWU_TEST_PASSWORD").orEmpty()
        assumeTrue("未设置 JIAOWU_TEST_USER / JIAOWU_TEST_PASSWORD，跳过真实教务集成测试", user.isNotBlank() && password.isNotBlank())

        val client = JiaowuClient()
        try {
            client.login(user, password)
            val batches = client.listBatches()
            assertTrue("应至少有一个选课批次", batches.isNotEmpty())
            val batch = batches.firstOrNull { it.xn == "2026" && it.xqm == "1" } ?: JiaowuClient.pickCurrentBatch(batches)
            val selected = client.listSelectedCourses(batch)
            println("批次：${batch.termLabel}；已选课程 ${selected.size} 门；Cookie 长度 ${client.cookieHeader().length}")
            selected.forEach { course ->
                println("${course.courseName} | ${course.teacher} | ${course.classCode} | 安排 ${course.schedules.size} 条 | ${course.scheduleText}")
            }
            assertTrue("应能获取到已选课程", selected.isNotEmpty())
            assertTrue("应能解析出上课时间地点", selected.any { it.schedules.isNotEmpty() })
            assertTrue("登录后应拿到教务 Cookie", client.cookieHeader().contains("dd.CookieId"))

            val profile = client.getStudentProfile(batch.xn, batch.xqm)
            assertTrue("应能获取专业 id", profile.majorId.isNotEmpty())

            val arrangements = client.listCourseArrangements(batch)
            println("kcapmx：${arrangements.semester}，${arrangements.totalCourses} 门课程，${arrangements.totalClasses} 个班级，${arrangements.totalSchedules} 条安排")
            assertTrue("kcapmx 应返回课程安排", arrangements.totalCourses > 0)
        } finally {
            client.close()
        }
    }
}
