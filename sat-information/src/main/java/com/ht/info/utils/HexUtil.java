package com.ht.info.utils;


import java.math.BigInteger;

import cn.hutool.core.util.StrUtil;

/**
 * @program: sat_manager
 * @description: 进制处理工具类
 * @author: JiachengLai
 * @create: 2020-05-27
 **/

public class HexUtil extends cn.hutool.core.util.HexUtil {
    /**
     * 16进制字符串转2进制字符串
     */
    public static String hex2Bin(String hex) {
        if (StrUtil.isBlank(hex)) {
            return "";
        }
        int length = hex.length() << 2;
        String bin = new BigInteger(hex, 16).toString(2);
        return StrUtil.padPre(bin, length, '0');
    }

    /**
     * 2进制字符串转16进制字符串
     */
    public static String bin2Hex(String bin) {
        if (StrUtil.isBlank(bin)) {
            return "";
        }
        int length = (int) Math.ceil(bin.length() / 4.0);
        String hex = new BigInteger(bin, 2).toString(16);
        return StrUtil.padPre(hex.toUpperCase(), length, '0');
    }

    /**
     * 将正数转为指定长度的十六进制字符串，长度不够则前面补0
     */
    public static String toFixedLengthHexString(Long num, Integer length) {
        if (num < 0) {
            return "0";
        }
        String hexStr = Long.toHexString(num);
        return StrUtil.padPre(hexStr.toUpperCase(), length, '0');
    }

    /**
     * 将正数转为指定长度的二进制字符串，长度不够则前面补0
     */
    public static String toFixedLengthBinString(Long num, Integer length) {
        if (num < 0) {
            return "0";
        }
        String binStr = Long.toBinaryString(num);
        return StrUtil.padPre(binStr.toUpperCase(), length, '0');
    }

    /**
     * 十六进制字符串转double
     */
    public static Double radixStr2Double(String radixStr, int radix) {
        double sign = radixStr.charAt(0) == '0' ? 1.0 : -1.0;
        String numStr = radixStr.substring(1);
        return sign * Double.longBitsToDouble(Long.parseLong(numStr, radix));
    }

    /**
     * 十六进制字符串转float
     */
    public static Float radixStr2Float(String radixStr, int radix) {
        float sign = radixStr.charAt(0) == '0' ? 1.0f : -1.0f;
        String numStr = radixStr.substring(1);
        return sign * Float.intBitsToFloat(Integer.parseInt(numStr, radix));
    }

    /**
     * hex相加,返回hex
     */
    public static String addHex(String h1, String h2) {
        BigInteger bigInteger1 = new BigInteger(h1, 16);
        BigInteger bigInteger2 = new BigInteger(h2, 16);
        BigInteger add = bigInteger1.add(bigInteger2);
        return add.toString(16);
    }

    /**
     * 二进制字符串按位取反
     */
    public static String reverseBit(String binStr) {
        char[] charArray = binStr.toCharArray();
        char[] temp = {'1', '0'};

        for (int i = 0, len = binStr.length(); i < len; i++) {
            charArray[i] = temp[(int) charArray[i] - (int) '0'];
        }
        return new String(charArray);
    }

    /**
     * To byte array byte [ ].
     */
    public static byte[] hexToBytes(String hexString) {
        hexString = hexString.toLowerCase();
        final byte[] byteArray = new byte[hexString.length() >> 1];
        int index = 0;
        for (int i = 0; i < hexString.length(); i++) {
            if (index > hexString.length() - 1)
                return byteArray;
            byte highDit = (byte) (Character.digit(hexString.charAt(index), 16) & 0xFF);
            byte lowDit = (byte) (Character.digit(hexString.charAt(index + 1), 16) & 0xFF);
            byteArray[i] = (byte) (highDit << 4 | lowDit);
            index += 2;
        }
        return byteArray;
    }


    /**
     * byte[] to Hex string.
     */
    public static String bytesToHex(byte[] byteArray) {
        final StringBuilder hexString = new StringBuilder("");
        if (byteArray == null || byteArray.length <= 0)
            return null;
        for (int i = 0; i < byteArray.length; i++) {
            int v = byteArray[i] & 0xFF;
            String hv = Integer.toHexString(v);
            if (hv.length() < 2) {
                hexString.append(0);
            }
            hexString.append(hv);
        }
        return hexString.toString().toUpperCase();
    }

    /**
     * 获取补码
     */
    public static String getComplementBinStr(boolean isNegative, String binStr, int dataLen) {
        if (isNegative) {
            int data = Integer.parseInt(binStr, 2);
            data = ~data;// 按位取反
            binStr = Integer.toBinaryString(data);
            binStr = binStr.substring(binStr.length() - dataLen);
            binStr = HexUtil.toFixedLengthBinString((long) Integer.parseInt(binStr, 2) + 1, dataLen + 1);// 加1

            binStr = '1' + (binStr.charAt(0) == '0' ? binStr.substring(1) : binStr);
        }
        return binStr;
    }

    /**
     * 十六进制转ASCII码
     */
    public static String asciiHexToStr(String hex) {
        StringBuilder sb = new StringBuilder();

        //49204c6f7665204a617661 split into two characters 49, 20, 4c...
        for (int i = 0; i < hex.length() - 1; i += 2) {
            //grab the hex in pairs
            String output = hex.substring(i, (i + 2));
            //convert hex to decimal
            int decimal = Integer.parseInt(output, 16);
            //convert the decimal to Character
            /* 这里不能转为String*/
            sb.append((char) decimal);
        }
        /* hexStr转为long再转为hex */
        String result = sb.toString();
        result = result.replaceAll("[\u0000]", "0");
        return result;
    }
}
