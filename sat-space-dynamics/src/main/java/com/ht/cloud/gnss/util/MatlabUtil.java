package com.ht.cloud.gnss.util;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2024-03-13
 **/
public class MatlabUtil {

    /**
     * 模拟MATLAB中的mod函数，实现取模操作。
     *
     * @param a 被除数
     * @param b 除数
     * @return 计算结果，其符号与除数b相同
     */
    public static double mod(double a, double b) {
        // MATLAB的mod行为：结果的符号与除数b相同
        // 首先进行取模运算
        double result = a % b;
        // 如果结果的符号与b不同，并且结果不为0，则调整结果
        if ((result < 0 && b > 0) || (result > 0 && b < 0)) {
            result += b;
        }
        return result;
    }

    /**
     * 四象限反正切 (矢量版)。
     *
     * @param a 正弦值或向量的y分量。
     * @param b 余弦值或向量的x分量。
     * @return 以弧度表示的角度，范围在0到2*pi之间。
     */
    public static double atan3(double a, double b) {
        double ang = Math.atan2(a, b);
        // 将结果调整到0到2*pi的范围内
        return mod(ang, Math.PI * 2);
    }
}
