package com.ht.cloud.utils;

import cn.hutool.core.util.StrUtil;

/**
 * @program: sat_manager
 * @description: 计算工具类
 * @author: JiachengLai
 * @create: 2020-05-22
 **/

public class CalculateUtil {

    /**
     * 十六进制字符串双字节异或
     * HexStr: 被双字节异或的字符串
     * xorHexValue：用来双字节异或的值
     */
    public static String doubleByteXorForHexStr(String HexStr, String xorHexValue) {
        if (xorHexValue.length() != 4) {
            throw new RuntimeException("用来双字节异或的值不为双字节！");
        }

        /* 大量字符串拼接用StringBuilder优化效率 */
        StringBuilder decryptedDataSB = new StringBuilder();

        int index = 0;
        int len = HexStr.length();
        int stepLen = 12;// 步进stepLen/2字节

        String tripleXorHexValue = StrUtil.repeatByLength(xorHexValue, stepLen);
        Long xorValue = Long.parseLong(tripleXorHexValue, 16);// 6个字节


        while (index < len) {
            if (index + stepLen > len) {
                if (index == len) {
                    continue;
                }
                stepLen = (len - index);
                xorValue = Long.parseLong(tripleXorHexValue.substring(0, stepLen), 16);
            }

            // 取stepLen/2个字节
            String calcByte = HexStr.substring(index, index + stepLen);
            // 进行双字节异或操作
            String decryptedDataTemp = "";

            decryptedDataTemp = HexUtil.toFixedLengthHexString(Long.parseLong(calcByte, 16) ^ xorValue, stepLen);
            decryptedDataSB.append(decryptedDataTemp);

            index += stepLen;
        }

        return decryptedDataSB.toString();
    }

    /**
     * 计算累加校验和
     */
    public static String calculateCheckSum(String calculateStr) {
        int total = 0;
        int len = calculateStr.length();
        int index = 0;
        while (index < len) {
            // 双字节累加
            String s = calculateStr.substring(index, index + 4);
            total += Integer.parseInt(s, 16);
            index += 4;
        }

        /*取低2字节*/
        int mod = total & 0xFFFF;
        return HexUtil.toFixedLengthHexString((long) mod, 4).toUpperCase();

    }

    /**
     * 根据2对xy求解出y=kx+b中的k和b
     */
    public static double[] getConstantsFromLinearEquation(double x1, double y1, double x2, double y2) {
        double k = (y1 - y2) / (x1 - x2);
        double b = y1 - k * x1;
        return new double[]{k, b};
    }

    /**
     * 循环add (eg: 加数15,被加数1,进位值16,计算结果则为0)
     *
     * @param addend    加数
     * @param augend    被加数
     * @param circleNum 进位值
     */
    public static long circleAdd(long addend, long augend, long circleNum) {
        return (addend + augend) % circleNum;
    }

    public static void main(String[] args) {
        System.out.println(circleAdd(256, 3, 256));
    }
}
