package org.crowkit.timetable_widget.data

import org.junit.Assert.assertEquals
import org.junit.Test

class WeekSpecTest {
    @Test
    fun parsesRangesListsAndParity() {
        assertEquals((1..16).toList(), WeekSpec.parse("1-16"))
        assertEquals(listOf(1, 10, 11), WeekSpec.parse("1,10-11"))
        assertEquals(listOf(2, 4, 6, 8), WeekSpec.parse("1-8双"))
        assertEquals(listOf(1, 3, 5), WeekSpec.parse("1-5单周"))
        assertEquals(listOf(7), WeekSpec.parse("第7周"))
        assertEquals((2..16 step 2).toList(), WeekSpec.parse("1-16双周"))
        assertEquals((1..15 step 2).toList(), WeekSpec.parse("1-16单周"))
        assertEquals(emptyList<Int>(), WeekSpec.parse("abc"))
        assertEquals(emptyList<Int>(), WeekSpec.parse("   "))
    }

    @Test
    fun compactsWeekLists() {
        assertEquals("1-3,5,7-8周", WeekSpec.compact(listOf(1, 2, 3, 5, 7, 8)))
        assertEquals("2-4周", WeekSpec.compact(listOf(4, 2, 3)))
        assertEquals("未设置周次", WeekSpec.compact(emptyList()))
    }
}
