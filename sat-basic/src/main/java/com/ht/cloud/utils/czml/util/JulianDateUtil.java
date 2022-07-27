package com.ht.cloud.utils.czml.util;

import cesiumlanguagewriter.JulianDate;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Date;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-06-09
 **/

public class JulianDateUtil {
    public JulianDateUtil() {
    }

    public static JulianDate fromDate(Date date) {
        return new JulianDate(ZonedDateTime.ofInstant(date.toInstant(), ZoneId.systemDefault()));
    }
}
