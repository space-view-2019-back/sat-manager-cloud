package com.ht.cloud.gnss.util;

import com.ht.cloud.utils.DateUtil;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2024-03-07
 **/
public class MjdUtil {

    /**
     * 根据公历日期（UTC）和时间计算修正儒略日（Modified Julian Date, MJD）。
     *
     * @param utcDate utc时间
     * @return 计算得到的修正儒略日
     */
    public static double calculateMJD(LocalDateTime utcDate) {
        return calculateMJD(utcDate.getYear(), utcDate.getMonthValue(), utcDate.getDayOfYear(), utcDate.getHour(), utcDate.getMinute(), utcDate.getSecond());
    }

    /**
     * 根据公历日期（UTC）和时间计算修正儒略日（Modified Julian Date, MJD）。
     *
     * @param year   年份
     * @param month  月份
     * @param day    日期
     * @param hour   小时
     * @param minute 分钟
     * @param second 秒
     * @return 计算得到的修正儒略日
     */
    public static double calculateMJD(int year, int month, int day, int hour, int minute, int second) {
        // 如果月份小于或等于2，年份减1，月份加12
        if (month <= 2) {
            month += 12;
            year -= 1;
        }

        // 根据日期使用儒略历还是格里高利历进行不同的计算
        int b;
        if ((year * 10000 + month * 100 + day) <= 15821004) {
            // 使用儒略历
            b = -2 + (int) (year + 4716) / 4 - 1179;
        } else {
            // 使用格里高利历
            b = year / 400 - year / 100 + year / 4;
        }

        // 计算午夜时的MJD
        double mjdMidnight = 365 * year - 679004 + b + (int) (30.6001 * (month + 1)) + day;
        // 计算当日的小数部分
        double fracOfDay = (hour + minute / 60.0 + second / 3600.0) / 24.0;

        // 返回修正儒略日
        return mjdMidnight + fracOfDay;
    }

    /**
     * 将修正儒略日(MJD)转换为UTC时间的LocalDateTime对象。
     * <p>
     * 修正儒略日是一种用于天文学的时间表示方法，其起点为1858年11月17日午夜（UTC时间）。此函数接收一个以天为单位的MJD值，
     * 并将其转换为对应的UTC时间。
     *
     * @param mjdDayUTC 要转换的修正儒略日，以双精度浮点数表示
     * @return 转换后的UTC时间，以LocalDateTime对象表示
     */
    public static LocalDateTime toLocalDateTimeUTC(Double mjdDayUTC) {
        // 定义起始时间为1858年11月17日午夜，这是修正儒略日的起点
        LocalDateTime baseTime = DateUtil.toLocalDateTime("1858-11-17 00:00:00");
        // 将MJD值转换为秒数。修正儒略日的每一天对应86400秒。
        // 使用Math.ceil确保对结果进行向上取整，以便正确处理秒数的转换。
        // 然后将计算出的秒数加到基准时间上，得到最终的UTC时间。
        return baseTime.plusSeconds((long) Math.ceil(mjdDayUTC * 86400));
    }

    // 测试方法
    public static void main(String[] args) {
        double mjd = calculateMJD(2022, 5, 27, 0, 0, 0);
        long days = Duration.between(DateUtil.toLocalDateTime("1858-11-17 00:00:00"), DateUtil.toLocalDateTime("2022-05-27 00:00:00")).toDays();

        System.out.println("修正儒略日: " + mjd);
    }
}
