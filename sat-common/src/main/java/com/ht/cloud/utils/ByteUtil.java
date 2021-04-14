package com.ht.cloud.utils;

import java.util.Arrays;

/**
 * @program: sat-manager-cloud
 * @description: Byte处理类
 * @author: JiachengLai
 * @create: 2021-04-12
 **/

public class ByteUtil {
    /**
     * 从Byte[]中获取Bits的二进制字符串形式
     */
    public static String getBits(byte[] bytes, int bitOffset, int bitLength) {
        int byteStart = bitOffset >> 3;
        int byteEnd = (int) Math.ceil((bitOffset + bitLength) / 8.0);
        int bitStart = bitOffset % 8;
        int bitEnd = bitStart + bitLength;
        byte[] subBytes = Arrays.copyOfRange(bytes, byteStart, byteEnd);
        return HexUtil.bytesToBin(subBytes).substring(bitStart, bitEnd);
    }
}
