package com.ht.cloud.utils;


import com.ht.cloud.enums.RadixEnum;
import lombok.extern.slf4j.Slf4j;

import javax.script.ScriptEngine;
import javax.script.ScriptEngineManager;
import javax.script.ScriptException;

/**
 * @program: sat_manager
 * @description: 计算工具类
 * @author: JiachengLai
 * @create: 2020-05-22
 **/

@Slf4j
public class CalculateUtil {
    /**
     * 字符串多字节异或（已优化）
     * HexUtil
     *
     * @param v1          异或内容1（要求 v1字节数 >= v2字节数）
     * @param radix1      异或内容1进制（仅支持2进制与16进制）
     * @param v2          异或内容2
     * @param radix2      异或内容2进制（仅支持2进制与16进制）
     * @param resultRadix 结果进制（仅支持2进制与16进制）
     */
    public static String xor(String v1, RadixEnum radix1, String v2, RadixEnum radix2, RadixEnum resultRadix) {
        /* 计算v1字节数 */
        final int v1OneByteStrLen = radix1 == RadixEnum.HEX ? HexUtil.ONE_BYTE_HEX_STR_LEN : HexUtil.ONE_BYTE_BIN_STR_LEN;
        final int v1Len = v1.length();
        final int v1ByteNum = v1Len / v1OneByteStrLen;
        /* v2拆分成单字节 */
        final int v2OneByteStrLen = radix2 == RadixEnum.HEX ? HexUtil.ONE_BYTE_HEX_STR_LEN : HexUtil.ONE_BYTE_BIN_STR_LEN;
        String[] v2ByteArr = StrUtil.splitByFixLength(v2, v2OneByteStrLen).toArray(new String[]{});
        final int v2ByteNum = v2ByteArr.length;

        int index = 0;
        StringBuilder result = new StringBuilder(v1ByteNum * (resultRadix == RadixEnum.HEX ? HexUtil.ONE_BYTE_HEX_STR_LEN : HexUtil.ONE_BYTE_BIN_STR_LEN));
        for (int i = 0; i < v1Len; i = index) {
            // 第二层循环故意写成fori以提高性能
            for (int j = 0; j < v2ByteNum; j++) {
                i = index;
                index += v1OneByteStrLen;
                if (i >= v1Len) {
                    break;
                }
                result.append(CacheUtil.getSingleByteXorResult(v1.substring(i, index), v2ByteArr[j], resultRadix.getType()));
            }
        }

        return result.toString();
    }

    /**
     * 与09D7双字节异或
     *
     * @param val 异或字符串
     */
    public static String xorFor09D7(String val) {
        final int valLen = val.length();
        boolean isPad = false;
        if ((valLen & 3) != 0) { // 使用位运算替代v1Len%4
            val += "00";
            isPad = true;
        }

        StringBuilder result = new StringBuilder(val.length() >> 2);
        int start = 0;
        while (start < valLen) {
            int end = start + 4;
            result.append(CacheUtil.doubleByteXor09D7ResultMap.get(val.substring(start, end)));
            start = end;
        }

        if (isPad) {
            return result.substring(0, valLen);
        }
        return result.toString();
    }

    /**
     * 计算累加校验和（获取双字节异或结果）
     *
     * @param hexData 计算内容，十六进制
     */
    public static String getXorSumForHex(String hexData) {
        int totalSingle = 0;
        int len = hexData.length();
        int index = 0;
        while (index < len) {
            // 双字节累加
            String s1 = hexData.substring(index, index + 4);
            totalSingle = totalSingle ^ Integer.parseInt(s1, 16);
            index += 4;
        }

        /* 取低2字节 */
        int mod = totalSingle & 0xFFFF;

        return HexUtil.toFixedLengthHexString(mod, 4);
    }

    /**
     * 计算累加校验和（已优化）
     *
     * @param binData 计算内容，二进制
     */
    public static String calcCheckSumForBin(String binData) {
        int len = binData.length();
        int index = 0;
        long total = 0;

        while (index < len) {
            // 展开内部循环并使用位运算和索引计算
            long value = ((binData.charAt(index) - '0') << 15)
                    | ((binData.charAt(index + 1) - '0') << 14)
                    | ((binData.charAt(index + 2) - '0') << 13)
                    | ((binData.charAt(index + 3) - '0') << 12)
                    | ((binData.charAt(index + 4) - '0') << 11)
                    | ((binData.charAt(index + 5) - '0') << 10)
                    | ((binData.charAt(index + 6) - '0') << 9)
                    | ((binData.charAt(index + 7) - '0') << 8)
                    | ((binData.charAt(index + 8) - '0') << 7)
                    | ((binData.charAt(index + 9) - '0') << 6)
                    | ((binData.charAt(index + 10) - '0') << 5)
                    | ((binData.charAt(index + 11) - '0') << 4)
                    | ((binData.charAt(index + 12) - '0') << 3)
                    | ((binData.charAt(index + 13) - '0') << 2)
                    | ((binData.charAt(index + 14) - '0') << 1)
                    | (binData.charAt(index + 15) - '0');

            total += value;
            index += 16;
        }

        // 取低2字节
        long mod = total & 0xFFFF;
        return HexUtil.toFixedLengthBinString((int) mod, 16);
    }

    /**
     * 计算累加校验和（已优化）
     *
     * @param hexData 计算内容，十六进制
     */
    public static String calcCheckSumForHex(String hexData) {
        int len = hexData.length();
        long total = 0;

        for (int i = 0; i < len; i += 4) {
            char c1 = hexData.charAt(i);
            char c2 = hexData.charAt(i + 1);
            char c3 = hexData.charAt(i + 2);
            char c4 = hexData.charAt(i + 3);

            int val1 = (c1 >= '0' && c1 <= '9') ? c1 - '0' : c1 - 'A' + 10;
            int val2 = (c2 >= '0' && c2 <= '9') ? c2 - '0' : c2 - 'A' + 10;
            int val3 = (c3 >= '0' && c3 <= '9') ? c3 - '0' : c3 - 'A' + 10;
            int val4 = (c4 >= '0' && c4 <= '9') ? c4 - '0' : c4 - 'A' + 10;

            total += (val1 << 12) | (val2 << 8) | (val3 << 4) | val4;
        }

        // 取低2字节
        long mod = total & 0xFFFF;
        return HexUtil.toFixedLengthHexString((int) mod, 4);
    }

    /**
     * 计算累加校验和
     *
     * @param hexData 计算内容，十六进制
     */
    public static String getSumForHex(String hexData) {
        int len = hexData.length();

        int index = 0;
        int total = 0;
        while (index < len) {
            // 按字节累加
            String s = hexData.substring(index, index + 2);
            total += Integer.parseInt(s, 16);
            index += 2;
        }

        /*取低1字节*/
        int mod = total & 0xFF;
        return HexUtil.toFixedLengthHexString(mod, 2);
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

    /**
     * 使用JS Engine计算字符串算式
     */
    public static Double eval(String formula) throws ScriptException {
        ScriptEngineManager manager = new ScriptEngineManager();
        ScriptEngine se = manager.getEngineByName("js");
        return (double) se.eval(formula);
    }
}
