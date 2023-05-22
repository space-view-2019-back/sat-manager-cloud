package com.ht.cloud.utils;


import cn.hutool.core.util.ObjectUtil;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.ht.cloud.enums.RadixEnum;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.math.BigInteger;
import java.nio.ByteBuffer;

/**
 * @program: sat_manager
 * @description: 进制处理工具类
 * @author: JiachengLai
 * @create: 2020-05-27
 **/

public class HexUtil extends cn.hutool.core.util.HexUtil {
    /**
     * 一个字节用二进制表示需8个字符
     */
    public static final Integer ONE_BYTE_BIN_STR_LEN = 8;

    /**
     * 一个字节用十六进制表示需2个字符
     */
    public static final Integer ONE_BYTE_HEX_STR_LEN = 2;

    /**
     * 各进制与十进制的转换关系存储
     * 测试存满约占16.9MB内容
     */
    private static final Cache<RadixString, Integer> radixIntDecMap = Caffeine.newBuilder().maximumSize(99999).build();
    /**
     * 各进制与十进制的转换关系存储
     * 测试存满约占19.4MB内容
     */
    private static final Cache<RadixString, Long> radixLongDecMap = Caffeine.newBuilder().maximumSize(99999).build();

    /**
     * 将各进制转换为十进制
     */
    public static Integer toIntDec(String val, RadixEnum radix) {
        RadixString radixString = new RadixString(radix, val);
        Integer dec = radixIntDecMap.getIfPresent(radixString);
        if (ObjectUtil.isNotNull(dec)) {
            return dec;
        }
        int result = Integer.parseInt(val, radix.getType());
        radixIntDecMap.put(radixString, result);
        return result;
    }

    /**
     * 将各进制转换为十进制
     */
    public static Long toLongDec(String val, RadixEnum radix) {
        RadixString radixString = new RadixString(radix, val);
        Long dec = radixLongDecMap.getIfPresent(radixString);
        if (ObjectUtil.isNotNull(dec)) {
            return dec;
        }
        long result = Long.parseLong(val, radix.getType());
        radixLongDecMap.put(radixString, result);
        return result;
    }

    /**
     * hex To byte array double[].
     */
    public static double[] hexToDouble8(String hexString) {
        hexString = hexString.toLowerCase();
        final double[] intArray = new double[hexString.length() / 2];
        int index = 0;
        for (int i = 0; i < hexString.length(); i = i + 2) {
            intArray[index] = hexToInt(hexString.substring(i, i + 2));
            index++;
        }
        return intArray;
    }

    /**
     * hex To byte array byte[].
     */
    public static double[] hexToDInts(String hexString) {
        hexString = hexString.toLowerCase();
        final double[] intArray = new double[hexString.length() / 4];
        int index = 0;
        for (int i = 0; i < hexString.length(); i = i + 4) {
            intArray[intArray.length - index - 1] = hexToInt(hexString.substring(i, i + 4));
            index++;
        }
        return intArray;
    }

    /**
     * 16进制字符串转2进制字符串（已优化）
     */
    public static String hex2Bin(String hex) {
        final int len = hex.length();
        final char[] hexChars = hex.toCharArray();
        final char[] binChars = new char[len << 2];
        for (int i = 0, j = 0; i < len; i++, j += 4) {
            final char c = hexChars[i];
            switch (c) {
                case '0': {
                    binChars[j] = '0';
                    binChars[j + 1] = '0';
                    binChars[j + 2] = '0';
                    binChars[j + 3] = '0';
                    break;
                }
                case '1': {
                    binChars[j] = '0';
                    binChars[j + 1] = '0';
                    binChars[j + 2] = '0';
                    binChars[j + 3] = '1';
                    break;
                }
                case '2': {
                    binChars[j] = '0';
                    binChars[j + 1] = '0';
                    binChars[j + 2] = '1';
                    binChars[j + 3] = '0';
                    break;
                }
                case '3': {
                    binChars[j] = '0';
                    binChars[j + 1] = '0';
                    binChars[j + 2] = '1';
                    binChars[j + 3] = '1';
                    break;
                }
                case '4': {
                    binChars[j] = '0';
                    binChars[j + 1] = '1';
                    binChars[j + 2] = '0';
                    binChars[j + 3] = '0';
                    break;
                }
                case '5': {
                    binChars[j] = '0';
                    binChars[j + 1] = '1';
                    binChars[j + 2] = '0';
                    binChars[j + 3] = '1';
                    break;
                }
                case '6': {
                    binChars[j] = '0';
                    binChars[j + 1] = '1';
                    binChars[j + 2] = '1';
                    binChars[j + 3] = '0';
                    break;
                }
                case '7': {
                    binChars[j] = '0';
                    binChars[j + 1] = '1';
                    binChars[j + 2] = '1';
                    binChars[j + 3] = '1';
                    break;
                }
                case '8': {
                    binChars[j] = '1';
                    binChars[j + 1] = '0';
                    binChars[j + 2] = '0';
                    binChars[j + 3] = '0';
                    break;
                }
                case '9': {
                    binChars[j] = '1';
                    binChars[j + 1] = '0';
                    binChars[j + 2] = '0';
                    binChars[j + 3] = '1';
                    break;
                }
                case 'A':
                case 'a': {
                    binChars[j] = '1';
                    binChars[j + 1] = '0';
                    binChars[j + 2] = '1';
                    binChars[j + 3] = '0';
                    break;
                }
                case 'B':
                case 'b': {
                    binChars[j] = '1';
                    binChars[j + 1] = '0';
                    binChars[j + 2] = '1';
                    binChars[j + 3] = '1';
                    break;
                }
                case 'C':
                case 'c': {
                    binChars[j] = '1';
                    binChars[j + 1] = '1';
                    binChars[j + 2] = '0';
                    binChars[j + 3] = '0';
                    break;
                }
                case 'D':
                case 'd': {
                    binChars[j] = '1';
                    binChars[j + 1] = '1';
                    binChars[j + 2] = '0';
                    binChars[j + 3] = '1';
                    break;
                }
                case 'E':
                case 'e': {
                    binChars[j] = '1';
                    binChars[j + 1] = '1';
                    binChars[j + 2] = '1';
                    binChars[j + 3] = '0';
                    break;
                }
                case 'F':
                case 'f': {
                    binChars[j] = '1';
                    binChars[j + 1] = '1';
                    binChars[j + 2] = '1';
                    binChars[j + 3] = '1';
                    break;
                }
            }
        }
        return new String(binChars);
    }

    /**
     * 2进制字符串转16进制字符串（已优化）
     */
    public static String bin2Hex(String bin) {
        StringBuilder sb = new StringBuilder(bin);
        int remainder = sb.length() & 3;
        int blank = (remainder != 0) ? (4 - remainder) : 0;
        for (int i = 0; i < blank; i++) {
            sb.insert(0, '0');
        }

        int binLen = sb.length();
        char[] hexChars = new char[binLen >> 2];
        int hexIndex = 0;

        for (int i = 0; i < binLen; i += 4) {
            int value = (sb.charAt(i) - '0') << 3 |
                    (sb.charAt(i + 1) - '0') << 2 |
                    (sb.charAt(i + 2) - '0') << 1 |
                    (sb.charAt(i + 3) - '0');
            hexChars[hexIndex++] = value < 10 ? (char) ('0' + value) : (char) ('A' - 10 + value);
        }

        return new String(hexChars);
    }

    /**
     * 二进制字符串转Integer
     */
    public static Integer bin2Int(String bin) {
        return Integer.parseInt(bin, 2);
    }

    /**
     * 二进制字符串转Long
     */
    public static Long bin2Long(String bin) {
        return Long.parseLong(bin, 2);
    }

    /**
     * 将正数转为指定长度的十六进制字符串，长度不够则前面补0
     */
    public static String toFixedLengthHexString(Number num, Integer length) {
        long numL = Long.parseLong(num.toString());
        if (numL < 0) {
            return "0";
        }
        String hexStr = Long.toHexString(numL);
        return StrUtil.padPre(hexStr.toUpperCase(), length, '0');
    }

    /**
     * 将正数转为指定长度的二进制字符串，长度不够则前面补0
     */
    public static String toFixedLengthBinString(Number num, Integer length) {
        long numL = Long.parseLong(num.toString());
        if (numL < 0) {
            return "0";
        }
        String binStr = Long.toBinaryString(numL);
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
     * byte[] to hex string
     */
    public static String bytesToHex(byte... bytes) {
        final char[] hexDigits = {'0', '1', '2', '3', '4', '5', '6', '7', '8', '9', 'A', 'B', 'C', 'D', 'E', 'F'};
        int bytesLen = bytes.length;
        char[] chars = new char[bytesLen << 1];
        for (int i = 0; i < bytesLen; i++) {
            int b = bytes[i];
            int index = i << 1;
            chars[index] = hexDigits[(b >> 4) & 0xF];
            chars[index + 1] = hexDigits[b & 0xF];
        }
        return new String(chars);
    }

    /**
     * byte[] to fixed length hex string
     */
    public static String bytesToHex(byte[] bytes, int length) {
        return StrUtil.padPre(bytesToHex(bytes), length, '0');
    }

    /**
     * byte[] to Bin String
     */
    public static String bytesToBin(byte[] byteArray) {
        return StrUtil.padPre(new BigInteger(1, byteArray).toString(2), byteArray.length << 3, "0");
    }

    /**
     * bin To byte array byte[].
     **/
    public static byte[] binToBytes(String bin) {
        int binLen = bin.length();

        /* 若传入二进制不为整字节，则补为整字节 */
        if (binLen % 8 != 0) {
            binLen = ((binLen + 7) / 8) << 3;
            bin = StrUtil.padPre(bin, binLen, '0');
        }
        /* 二进制转byte[] */
        ByteBuffer buf = ByteBuffer.allocate(binLen >> 3);
        int bitIndex = 7;
        byte curByte = 0;
        for (int i = 0; i < binLen; i++) {
            if (bin.charAt(i) == '1') {
                curByte |= 1 << bitIndex;
            }
            bitIndex--;
            if (bitIndex < 0) {
                buf.put(curByte);
                bitIndex = 7;
                curByte = 0;
            }
        }
        return buf.array();
    }

    /**
     * hex To byte array byte[].
     */
    public static byte[] hexToBytes(String hexString) {
        hexString = hexString.toLowerCase();
        final byte[] byteArray = new byte[hexString.length() >> 1];
        int index = 0;
        for (int i = 0; i < hexString.length(); i++) {
            if (index > hexString.length() - 1) {
                return byteArray;
            }
            byte highDit = (byte) (Character.digit(hexString.charAt(index), 16) & 0xFF);
            byte lowDit = (byte) (Character.digit(hexString.charAt(index + 1), 16) & 0xFF);
            byteArray[i] = (byte) (highDit << 4 | lowDit);
            index += 2;
        }
        return byteArray;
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

    /**
     * 高低位反转
     *
     * @param hex 十六进制字符串
     * @return
     */
    public static String reverseHex(String hex) {
        char[] charArray = hex.toCharArray();
        int length = charArray.length;
        int times = length / 2;
        for (int c1i = 0; c1i < times; c1i += 2) {
            int c2i = c1i + 1;
            char c1 = charArray[c1i];
            char c2 = charArray[c2i];
            int c3i = length - c1i - 2;
            int c4i = length - c1i - 1;
            charArray[c1i] = charArray[c3i];
            charArray[c2i] = charArray[c4i];
            charArray[c3i] = c1;
            charArray[c4i] = c2;
        }
        return new String(charArray);
    }

    @Data
    @AllArgsConstructor
    public static class RadixString {
        private RadixEnum radixEnum;

        private String val;
    }
}
