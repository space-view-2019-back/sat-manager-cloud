package com.ht.cloud.utils;

import cn.hutool.core.util.StrUtil;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-03-19
 **/

public class CalcUtil {
    /**
     * 十六进制字符串双字节异或
     * binValue: 被双字节异或的字符串(二进制)
     * xorKey：用来双字节异或的值(十六进制)
     */
    public static String doubleByteXor(String binValue, String xorKey) {
        StringBuilder decryptedDataSB = new StringBuilder();

        /* 传进来的是二进制字符故除4 */
        int len = binValue.length() >> 2;

        /* 一次异或6个字节，以减少循环次数 */
        int stepLen = 12;// 步进stepLen/2字节
        String tripleXorHexValue = StrUtil.repeatByLength(xorKey, stepLen);
        long xorValue = Long.parseLong(tripleXorHexValue, 16);// 6个字节

        int index = 0;
        while (index < len) {
            if (index + stepLen > len) {
                stepLen = (len - index);
                xorValue = Long.parseLong(tripleXorHexValue.substring(0, stepLen), 16);
            }

            // 取stepLen/2个字节
            String calcByte = binValue.substring(index << 2, (index + stepLen) << 2);
            // 进行双字节异或操作
            String decryptedDataTemp = "";

            decryptedDataTemp = HexUtil.toFixedLengthBinString(Long.parseLong(calcByte, 2) ^ xorValue, stepLen << 2);
            decryptedDataSB.append(decryptedDataTemp);

            index += stepLen;
        }

        return decryptedDataSB.toString();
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
    public static int circleAdd(int addend, int augend, int circleNum) {
        return (addend + augend) % circleNum;
    }
}
