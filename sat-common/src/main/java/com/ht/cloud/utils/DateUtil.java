package com.ht.cloud.utils;

import cn.hutool.core.date.DateTime;

import java.sql.Timestamp;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.Calendar;
import java.util.Date;

/**
 * @program: sat_manager
 * @description: 时间工具类
 * @author: JiachengLai
 * @create: 2020-06-04
 **/

public class DateUtil extends cn.hutool.core.date.DateUtil {
    /**
     * 根据时间格式获取当前时间，默认pattern为：yyyy-MM-dd HH:mm:ss
     */
    public static String formatByDefault(Date date) {
        return format(date, "yyyy-MM-dd HH:mm:ss");
    }

    /**
     * 根据时间戳，默认pattern为：yyyy-MM-dd HH:mm:ss
     */
    public static String formatByDefault(long timestamp, String format) {
        return format(toLocalDateTime(timestamp), format);
    }

    /**
     * 根据时间戳，默认pattern为：yyyy-MM-dd HH:mm:ss
     */
    public static String formatByDefault(long timestamp) {
        return format(toLocalDateTime(timestamp), "yyyy-MM-dd HH:mm:ss");
    }

    /**
     * 时间戳转LocalDateTime
     */
    public static LocalDateTime toLocalDateTime(long timestamp) {
        Instant instant = Instant.ofEpochMilli(timestamp);
        return LocalDateTime.ofInstant(instant, ZoneId.systemDefault());
    }

    /**
     * 根据时间格式获取当前时间，默认pattern为：yyyy-MM-dd HH:mm:ss
     */
    public static String formatByDefault(LocalDateTime localDateTime) {
        return format(localDateTime, "yyyy-MM-dd HH:mm:ss");
    }

    /**
     * 根据时间格式获取当前时间，默认pattern为：yyyy-MM-dd HH:mm:ss
     */
    public static String formatByDefault(Timestamp timestamp) {
        return format(timestamp.toLocalDateTime(), "yyyy-MM-dd HH:mm:ss");
    }

    /**
     * 根据Date获取Calendar
     */
    public static Calendar toCalendar(Date date) {
        Calendar calendar = Calendar.getInstance();  // 默认是当前日期
        calendar.setTime(date);
        return calendar;
    }

    /**
     * 根据Date字符串获取Calendar
     */
    public static Calendar toCalendar(String dateStr, String pattern) {
        SimpleDateFormat format = new SimpleDateFormat(pattern);
        Date date;
        try {
            date = format.parse(dateStr);
        } catch (ParseException e) {
            return null;
        }
        Calendar calendar = Calendar.getInstance();  // 默认是当前日期
        calendar.setTime(date);
        return calendar;
    }

    /**
     * localDateTime转Date
     */
    public static Date toDate(LocalDateTime localDateTime) {
        ZoneId zoneId = ZoneId.systemDefault();
        ZonedDateTime zonedDateTime = localDateTime.atZone(zoneId);
        return Date.from(zonedDateTime.toInstant());
    }

    /**
     * 字符串按指定格式转LocalDateTime
     */
    public static LocalDateTime toLocalDateTime(CharSequence dateStr, String format) {
        DateTimeFormatter df = DateTimeFormatter.ofPattern(format);
        return LocalDateTime.parse(dateStr, df);
    }

    /**
     * 字符串按指定格式转LocalDateTime(yyyy-MM-dd HH:mm:ss)
     */
    public static LocalDateTime toLocalDateTime(CharSequence dateStr) {
        DateTimeFormatter df = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        return LocalDateTime.parse(dateStr, df);
    }

    /**
     * 根据字符串转成对应的Date，默认pattern为：yyyy-MM-dd HH:mm:ss
     */
    public static Date toDate(String dateStr, String pattern) {
        if (StrUtil.isBlank(pattern)) {
            pattern = "yyyy-MM-dd HH:mm:ss";
        }
        SimpleDateFormat simpleDateFormat = new SimpleDateFormat(pattern);
        try {
            return simpleDateFormat.parse(dateStr);
        } catch (ParseException e) {
            e.printStackTrace();
        }
        return null;
    }

    /**
     * 两日期相等返回0，否则返回1
     */
    public static int compareByPattern(Date d1, Date d2, String pattern) {
        d1 = toDate(format(d1, pattern), pattern);
        d2 = toDate(format(d2, pattern), pattern);
        return compare(d1, d2);
    }

    /**
     * 获得一天的开始时间
     */
    public static LocalDateTime beginOfDay(LocalDateTime localDateTime) {
        DateTime beginOfDay = beginOfDay(toDate(localDateTime));
        return toLocalDateTime(beginOfDay);
    }

    /**
     * 获得一月的开始时间
     */
    public static LocalDateTime beginOfMonth(LocalDateTime localDateTime) {
        DateTime beginOfMonth = beginOfMonth(toDate(localDateTime));
        return toLocalDateTime(beginOfMonth);
    }

    /**
     * 获得一天的结束时间
     */
    public static LocalDateTime endOfDay(LocalDateTime localDateTime) {
        DateTime endOfDay = endOfDay(toDate(localDateTime));
        return toLocalDateTime(endOfDay);
    }

    /**
     * 清除LocalDateTime的毫秒值
     */
    public static LocalDateTime emptyMillisecond(LocalDateTime localDateTime) {
        String format = DateUtil.formatByDefault(localDateTime);
        return DateUtil.toLocalDateTime(format, "yyyy-MM-dd HH:mm:ss");
    }

    /**
     * LocalDateTime转Corn
     */
    public static String toCorn(LocalDateTime localDateTime) {
        String dateFormat = "ss mm HH dd MM ? yyyy";
        return DateUtil.format(localDateTime, dateFormat);
    }

    /**
     * 获取当前时间（无毫秒值）
     */
    public static LocalDateTime nowWithoutMillisecond() {
        LocalDateTime now = LocalDateTime.now();
        return emptyMillisecond(now);
    }

    public static LocalDateTime timestamToDatetime(long timestamp) {
        Instant instant = Instant.ofEpochMilli(timestamp);
        return LocalDateTime.ofInstant(instant, ZoneId.systemDefault());
    }

    /**
     * 判断一个时间是否在一个时间段内（支持start、end时间顺序互换）
     */
    public static boolean isIn(LocalDateTime time, LocalDateTime start, LocalDateTime end) {
        /* 若start、end顺序错乱，调换顺序 */
        if (start.isAfter(end)) {
            LocalDateTime temp = start;
            start = end;
            end = temp;
        }

        return time.toEpochSecond(ZoneOffset.of("+8")) >= start.toEpochSecond(ZoneOffset.of("+8"))
                && time.toEpochSecond(ZoneOffset.of("+8")) <= end.toEpochSecond(ZoneOffset.of("+8"));
    }

    /**
     * 根据GPS周、GPS秒获取当前时间
     */
    public static LocalDateTime getByGPSTime(int week, long second) {
        LocalDateTime init = toLocalDateTime("1980-01-06 00:00:00");
        return init.plusWeeks(week).plusSeconds(second).plusHours(8);
    }

    public static void main(String[] args) {
        LocalDateTime time = DateUtil.toLocalDateTime("2020-12-05 00:00:00", "yyyy-MM-dd HH:mm:ss");
        LocalDateTime start = DateUtil.toLocalDateTime("2020-12-03 00:00:00", "yyyy-MM-dd HH:mm:ss");
        LocalDateTime end = DateUtil.toLocalDateTime("2020-12-05 00:00:00", "yyyy-MM-dd HH:mm:ss");
        boolean in = DateUtil.isIn(time, start, end);
        System.out.println(in);
    }
}