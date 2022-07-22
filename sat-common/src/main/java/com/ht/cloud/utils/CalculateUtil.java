package com.ht.cloud.utils;

import cn.hutool.core.util.StrUtil;

import javax.script.ScriptEngine;
import javax.script.ScriptEngineManager;
import javax.script.ScriptException;

/**
 * @program: sat_manager
 * @description: 计算工具类
 * @author: JiachengLai
 * @create: 2020-05-22
 **/

public class CalculateUtil {

    /**
     * 十六进制字符串双字节异或
     *
     * @param xorContent 双字节异或的内容,十六进制
     * @param xorKey     被双字节异或的字符串,十六进制
     */
    public static String doubleByteXorForHex(String xorContent, String xorKey) {
        if (xorKey.length() != 4) {
            throw new RuntimeException("用来双字节异或的值不为双字节！");
        }

        /* 大量字符串拼接用StringBuilder优化效率 */
        StringBuilder decryptedDataSB = new StringBuilder();

        int index = 0;
        int len = xorContent.length();
        int stepLen = 12;// 步进stepLen/2字节

        String tripleXorHexValue = StrUtil.repeatByLength(xorKey, stepLen);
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
            String calcByte = xorContent.substring(index, index + stepLen);
            // 进行双字节异或操作
            String decryptedDataTemp = "";

            decryptedDataTemp = HexUtil.toFixedLengthHexString(Long.parseLong(calcByte, 16) ^ xorValue, stepLen);
            decryptedDataSB.append(decryptedDataTemp);

            index += stepLen;
        }

        return decryptedDataSB.toString();
    }

    /**
     * 十六进制字符串多字节异或
     *
     * @param xorContent 双字节异或的内容,十六进制
     * @param xorKey     被字节异或的字符串,十六进制
     */
    public static String xor8ByteHex(String xorContent, String xorKey) {
        /* 大量字符串拼接用StringBuilder优化效率 */
        StringBuilder decryptedDataSB = new StringBuilder();

        int index = 0;
        int len = xorContent.length();
        int stepLen = xorKey.length();// 被字节异或字符串长度

        String tripleXorHexValue = StrUtil.repeatByLength(xorKey, stepLen);
        Long xorValue1 = Long.parseLong(tripleXorHexValue.substring(0, 8), 16),
                xorValue2 = Long.parseLong(tripleXorHexValue.substring(8), 16);
        while (index < len) {
            if (index + stepLen > len) {
                if (index == len) {
                    continue;
                }
                stepLen = (len - index);
                if (stepLen > 8) {
                    xorValue1 = Long.parseLong(tripleXorHexValue.substring(0, 8), 16);
                    xorValue2 = Long.parseLong(tripleXorHexValue.substring(8, stepLen), 16);
                } else {
                    xorValue1 = Long.parseLong(tripleXorHexValue.substring(0, stepLen), 16);
                }
            }
            // 截取需要计算的字节字符串
            String calcByte = xorContent.substring(index, index + stepLen);
            if (stepLen > 8) {
                decryptedDataSB.append(HexUtil.toFixedLengthHexString(Long.parseLong(calcByte.substring(0, 8), 16) ^ xorValue1, 8));
                decryptedDataSB.append(HexUtil.toFixedLengthHexString(Long.parseLong(calcByte.substring(8), 16) ^ xorValue2, stepLen - 8));
            } else {
                decryptedDataSB.append(HexUtil.toFixedLengthHexString(Long.parseLong(calcByte.substring(0, stepLen), 16) ^ xorValue1, 8));
            }
            index += stepLen;
        }
        return decryptedDataSB.toString();
    }

    /**
     * 十六进制字符串多字节异或
     *
     * @param xorContent 双字节异或的内容,十六进制
     * @param xorKey     被字节异或的字符串,十六进制
     */
    public static String xorForHex(String xorContent, String xorKey) {
        /* 大量字符串拼接用StringBuilder优化效率 */
        StringBuilder decryptedDataSB = new StringBuilder();

        int index = 0;
        int len = xorContent.length();
        int stepLen = xorKey.length();// 被字节异或字符串长度

        String tripleXorHexValue = StrUtil.repeatByLength(xorKey, stepLen);
        Long xorValue = Long.parseLong(tripleXorHexValue, 16);

        while (index < len) {
            if (index + stepLen > len) {
                if (index == len) {
                    continue;
                }
                stepLen = (len - index);
                xorValue = Long.parseLong(tripleXorHexValue.substring(0, stepLen), 16);
            }
            // 截取需要计算的字节字符串
            String calcByte = xorContent.substring(index, index + stepLen);
            // 进行字节异或操作
            String decryptedDataTemp = "";
            decryptedDataTemp = HexUtil.toFixedLengthHexString(Long.parseLong(calcByte, 16) ^ xorValue, stepLen);
            decryptedDataSB.append(decryptedDataTemp);
            index += stepLen;
        }
        return decryptedDataSB.toString();
    }

    /**
     * 十六进制字符串双字节异或
     *
     * @param xorContent 双字节异或的内容,二进制
     * @param xorKey     被双字节异或的字符串,十六进制
     */
    public static String doubleByteXorForBin(String xorContent, String xorKey) {
        if (xorKey.length() != 4) {
            throw new RuntimeException("用来双字节异或的值不为双字节！");
        }

        StringBuilder decryptedDataSB = new StringBuilder();

        /* 传进来的是二进制字符故除4 */
        int len = xorContent.length() >> 2;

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
            String calcByte = xorContent.substring(index << 2, (index + stepLen) << 2);
            // 进行双字节异或操作
            String decryptedDataTemp = "";

            decryptedDataTemp = HexUtil.toFixedLengthBinString(Long.parseLong(calcByte, 2) ^ xorValue, stepLen << 2);
            decryptedDataSB.append(decryptedDataTemp);

            index += stepLen;
        }

        return decryptedDataSB.toString();
    }

    /**
     * 计算累加校验和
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
     * 计算累加校验和
     *
     * @param binData 计算内容，二进制
     */
    public static String getCheckSumForBin(String binData) {
        int len = binData.length();

        int index = 0;
        int total = 0;
        while (index < len) {
            // 双字节累加
            String s = binData.substring(index, index + 16);
            total += Integer.parseInt(s, 2);
            index += 16;
        }

        /*取低2字节*/
        int mod = total & 0xFFFF;
        return HexUtil.toFixedLengthBinString(mod, 16);
    }

    /**
     * 计算累加校验和
     *
     * @param hexData 计算内容，十六进制
     */
    public static String getCheckSumForHex(String hexData) {
        int len = hexData.length();

        int index = 0;
        int total = 0;
        while (index < len) {
            // 双字节累加
            String s = hexData.substring(index, index + 4);
            total += Integer.parseInt(s, 16);
            index += 4;
        }

        /*取低2字节*/
        int mod = total & 0xFFFF;
        return HexUtil.toFixedLengthHexString(mod, 4);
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
