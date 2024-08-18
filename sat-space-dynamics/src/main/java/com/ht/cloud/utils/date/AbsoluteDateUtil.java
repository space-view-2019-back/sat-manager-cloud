package com.ht.cloud.utils.date;

import org.orekit.time.AbsoluteDate;
import org.orekit.time.TimeScalesFactory;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2024-02-12
 **/
public class AbsoluteDateUtil {
    public static final ZoneId UTC_ZONE_ID = ZoneId.of("UTC");
    public static final ZoneId UTC8_ZONE_ID = ZoneId.of("UTC+8");

    /**
     * LocalDateTime转AbsoluteDate，考虑时区。
     *
     * @param localDateTime 本地日期和时间
     * @param zoneId        时区ID
     * @return 对应的AbsoluteDate
     */
    public static AbsoluteDate toAbsoluteDate(LocalDateTime localDateTime, ZoneId zoneId) {
        // 将LocalDateTime转换为ZonedDateTime，附加时区信息
        ZonedDateTime zonedDateTime = localDateTime.atZone(zoneId);

        // 将ZonedDateTime转换为UTC
        Instant instant = zonedDateTime.toInstant();

        // 最后创建AbsoluteDate，使用UTC时间尺度
        return new AbsoluteDate(instant, TimeScalesFactory.getUTC());
    }

    /**
     * 将UTC的LocalDateTime转换为AbsoluteDate。
     *
     * @param localDateTime 以UTC时区表示的本地日期和时间
     * @return 对应的AbsoluteDate
     */
    public static AbsoluteDate utcToAbsoluteDate(LocalDateTime localDateTime) {
        return toAbsoluteDate(localDateTime, UTC_ZONE_ID);
    }

    /**
     * 将UTC+8的LocalDateTime转换为AbsoluteDate。
     *
     * @param localDateTime 以UTC+8时区表示的本地日期和时间
     * @return 对应的AbsoluteDate
     */
    public static AbsoluteDate utc8ToAbsoluteDate(LocalDateTime localDateTime) {
        return toAbsoluteDate(localDateTime, UTC8_ZONE_ID);
    }

    /**
     * 将AbsoluteDate转换为UTC时区的LocalDateTime，考虑时区。
     *
     * @param absoluteDate 需要转换的AbsoluteDate
     * @param zoneId       时区ID
     * @return 对应的UTC时区的LocalDateTime
     */
    public static LocalDateTime toLocaldateTime(AbsoluteDate absoluteDate, ZoneId zoneId) {
        // 将AbsoluteDate转换为Instant
        Instant instant = absoluteDate.toDate(TimeScalesFactory.getUTC()).toInstant();
        // 将Instant转换为指定时区的ZonedDateTime
        ZonedDateTime zonedDateTime = instant.atZone(zoneId);
        // 将ZonedDateTime转换为LocalDateTime
        return zonedDateTime.toLocalDateTime();
    }

    /**
     * 将AbsoluteDate转换为UTC时区的LocalDateTime。
     *
     * @param absoluteDate 需要转换的AbsoluteDate
     * @return 对应的UTC时区的LocalDateTime
     */
    public static LocalDateTime toUTCLocaldateTime(AbsoluteDate absoluteDate) {
        return toLocaldateTime(absoluteDate, UTC_ZONE_ID);
    }

    /**
     * 将AbsoluteDate转换为UTC+8时区的LocalDateTime。
     *
     * @param absoluteDate 需要转换的AbsoluteDate
     * @return 对应的UTC+8时区的LocalDateTime
     */
    public static LocalDateTime toUTC8LocaldateTime(AbsoluteDate absoluteDate) {
        return toLocaldateTime(absoluteDate, UTC8_ZONE_ID);
    }
}
