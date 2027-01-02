package com.chenbrush.smartcampus.util;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;

public class DateUtilTest {

    @Test
    public void formatLocalTime_usesHoursMinutesSeconds() {
        long millis = LocalTime.of(9, 5, 7)
                .atDate(LocalDate.of(2026, 12, 29))
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli();

        assertEquals("09:05:07", DateUtil.formatLocalTime(millis));
    }

    @Test
    public void weekStartDate_usesMondayAsFirstDay() {
        assertEquals(
                "2026-12-28",
                DateUtil.weekStartDate(LocalDate.of(2026, 12, 28))
        );
        assertEquals(
                "2026-12-28",
                DateUtil.weekStartDate(LocalDate.of(2027, 1, 3))
        );
    }

    @Test
    public void weekStartDate_handlesYearBoundary() {
        assertEquals(
                "2026-12-28",
                DateUtil.weekStartDate(LocalDate.of(2027, 1, 1))
        );
    }
}
