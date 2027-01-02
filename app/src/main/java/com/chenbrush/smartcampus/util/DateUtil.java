package com.chenbrush.smartcampus.util;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.TemporalAdjusters;

/**
 * 项目内统一使用 {@code yyyy-MM-dd} 日期格式的工具类。
 */
public final class DateUtil {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ISO_LOCAL_DATE;
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss");

    private DateUtil() {
    }

    public static String today() {
        return LocalDate.now().format(DATE_FORMATTER);
    }

    /**
     * 返回本地日期所在周的周一，用于周运动量按自然周累计。
     */
    public static String currentWeekStartDate() {
        return weekStartDate(LocalDate.now());
    }

    static String weekStartDate(LocalDate date) {
        return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                .format(DATE_FORMATTER);
    }

    public static long toUtcMillis(String date) {
        return LocalDate.parse(date, DATE_FORMATTER)
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli();
    }

    public static String fromUtcMillis(long millis) {
        return Instant.ofEpochMilli(millis)
                .atZone(ZoneOffset.UTC)
                .toLocalDate()
                .format(DATE_FORMATTER);
    }

    public static boolean isValidDate(String date) {
        if (date == null || date.isEmpty()) {
            return false;
        }
        try {
            LocalDate.parse(date, DATE_FORMATTER);
            return true;
        } catch (DateTimeParseException ignored) {
            return false;
        }
    }

    public static String formatLocalTime(long epochMillis) {
        return Instant.ofEpochMilli(epochMillis)
                .atZone(ZoneId.systemDefault())
                .format(TIME_FORMATTER);
    }
}
