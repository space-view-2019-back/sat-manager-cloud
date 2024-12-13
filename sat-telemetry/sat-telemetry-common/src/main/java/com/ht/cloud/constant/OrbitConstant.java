package com.ht.cloud.constant;

/**
 * @program: sat-manager-cloud
 * @description: 轨道常量类，包含地球相关的物理常量
 * @author: JiachengLai
 * @create: 2022-04-20
 **/
public class OrbitConstant {

    /**
     * 星历起始时间（单位：秒）
     */
    public static final double g_dStarTime = 0.0;

    /**
     * 地球二阶非球形引力系数 J2
     */
    public static final double J2 = .1082629989051944e-2;

    /**
     * 地球四阶非球形引力系数 J4
     */
    public static final double J4 = -.16109876099999999e-5;

    /**
     * 浮点计算精度（单位：无）
     */
    public static final float EPS = 1.0e-7f;

    /**
     * 地球赤道平均半径（WGS84标准）（单位：米）
     */
    public static final double AE = 6378137.0;

    /**
     * 地球自转角速度（单位：弧度/秒）
     */
    public static final float WE = 0.7292115e-4f;

    /**
     * 地球引力常数（WGS84标准）（单位：立方米/平方秒）
     */
    public static final float UE = 3.986004418e+14f;

    /**
     * J2000参考系定义的儒略日（单位：无）
     */
    public static final double JDJ2000 = 2451545.0;
}
