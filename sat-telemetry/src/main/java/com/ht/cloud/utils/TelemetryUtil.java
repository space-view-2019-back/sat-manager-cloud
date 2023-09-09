package com.ht.cloud.utils;

/**
 * @program: sat-manager-cloud
 * @description: 遥测解析工具类
 * @author: JiachengLai
 * @create: 2023-08-26
 **/
public class TelemetryUtil {
    private static byte[] xorWith0x09Array = new byte[256];
    private static byte[] xorWith0xD7Array = new byte[256];

    static {
        for (int i = 0; i <= 0xFF; i++) {
            // 预先计算与 0x09 异或后的结果并存储在数组中
            xorWith0x09Array[i] = (byte) (i ^ 0x09);
            // 预先计算与 0xD7 异或后的结果并存储在数组中
            xorWith0xD7Array[i] = (byte) (i ^ 0xD7);
        }
    }

    /**
     * 与09D7双字节异或
     *
     * @param val 异或字符串
     */
    public static byte[] xorFor09D7(byte[] val) {
        int valLen = val.length;
        byte[] result = new byte[valLen];
        boolean isOdd = (valLen & 1) != 0;// 使用位运算替代v1Len%4
        if (isOdd) {
            valLen--;
        }

        for (int i = 0; i < valLen; i += 2) {
            result[i] = xorWith0x09Array[val[i] & 0xFF];
            int next = i + 1;
            result[next] = xorWith0xD7Array[val[next] & 0xFF];
        }

        if (isOdd) {
            result[valLen] = xorWith0x09Array[val[valLen] & 0xFF];
        }
        return result;
    }

    /**
     * 双字节累加，结果取低2字节，从而计算checksum
     */
    public static long calculateChecksum(byte[] data) {
        long sum = 0;
        for (int i = 0; i < data.length; i += 2) {
            sum += (((data[i] & 0xFF) << 8) | (data[i + 1] & 0xFF));
        }
        return sum & 0xFFFFL; // 取低2字节
    }
}
