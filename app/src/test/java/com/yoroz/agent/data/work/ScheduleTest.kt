package com.yoroz.agent.data.work

import org.junit.Assert.*
import org.junit.Test
import java.time.ZonedDateTime

class ScheduleTest {
    @Test fun localCadence() {
        val monday = ZonedDateTime.parse("2026-12-28T08:00:00+09:00")
        assertTrue(dueToday("毎週月曜 08:00", null, monday))
        assertFalse(dueToday("毎週月曜 08:00", null, monday.plusDays(1)))
        assertFalse(dueToday("平日のみ 08:00", null, monday.minusDays(1)))
        assertFalse(dueToday("毎日 08:00", null, monday.minusMinutes(1)))
        assertFalse(dueToday("毎日 08:00", monday.toInstant().toEpochMilli(), monday.plusHours(1)))
        assertTrue(dueToday("毎日 08:00", monday.toInstant().toEpochMilli(), monday.plusDays(1)))
    }
}
