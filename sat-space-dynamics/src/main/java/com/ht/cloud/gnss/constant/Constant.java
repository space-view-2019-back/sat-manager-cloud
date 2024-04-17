package com.ht.cloud.gnss.constant;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2024-03-14
 **/
public class Constant {
    /* EGM2008地球引力常数(m^3/s^2) */
    public static final Double EGM2008_MU = 398600441500000.0;

    /* EGM2008地球赤道半径(m) */
    public static final Double EGM2008_EARTH_EQUATORIAL_RADIUS = 6378136.3;

    /* % EGM2008地球非球形摄动系数(无量纲) */
    public static final Double EGM2008_C10 = 0.0;
    public static final Double EGM2008_C20 = -0.484165143790815e-03;
    public static final Double EGM2008_C30 = 0.957161207093473e-06;
    public static final Double EGM2008_C40 = 0.539965866638991e-06;
    public static final Double EGM2008_C50 = 0.686702913736681e-07;
    public static final Double EGM2008_C60 = -0.149953927978527e-06;
    public static final Double[] EGM2008_J1J6 = new Double[]{
            -EGM2008_C10 * Math.sqrt(2 * 1 + 1),
            -EGM2008_C20 * Math.sqrt(2 * 2 + 1),
            -EGM2008_C30 * Math.sqrt(2 * 3 + 1),
            -EGM2008_C40 * Math.sqrt(2 * 4 + 1),
            -EGM2008_C50 * Math.sqrt(2 * 5 + 1),
            -EGM2008_C60 * Math.sqrt(2 * 6 + 1)
    };
    public static final Double[] EGM2008_NEGATE_J1J6 = new Double[]{
            EGM2008_C10 * Math.sqrt(2 * 1 + 1),
            EGM2008_C20 * Math.sqrt(2 * 2 + 1),
            EGM2008_C30 * Math.sqrt(2 * 3 + 1),
            EGM2008_C40 * Math.sqrt(2 * 4 + 1),
            EGM2008_C50 * Math.sqrt(2 * 5 + 1),
            EGM2008_C60 * Math.sqrt(2 * 6 + 1)
    };
}
