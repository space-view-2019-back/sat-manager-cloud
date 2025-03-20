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

    public static long calculateSignChecksum(byte[] data) {
        long sum = 0;
        for (int i = 0; i < data.length; i++) {
            sum += (data[i] & 0xFF);
        }
        return sum & 0xFFFFL; // 取低2字节
    }

    public static long calculateBdsSignChecksum(byte[] data) {
        long sum = 0;
        for (int i = 0; i < data.length; i++) {
            sum += (data[i] & 0xFF);
        }
        return sum & 0xFFL; // 取低2字节
    }


    /**
     * 将给定的double值格式化为字符串，保留到小数点后四位
     *
     * @param paramVal 需要格式化的double值
     * @return 格式化后的字符串
     */
    public static String formatParamValue(double paramVal) {
        // 处理0的情况
        if (paramVal == 0) {
            return "0";
        }

        StringBuilder sb = new StringBuilder(20); // 预分配StringBuilder大小
        // 处理负数情况
        if (paramVal < 0) {
            sb.append('-'); // 添加负号
            paramVal = -paramVal; // 取绝对值
        }

        long intPart = (long) paramVal; // 获取整数部分
        long fracPart = (long) ((paramVal - intPart) * 10000); // 获取四位小数部分

        sb.append(intPart); // 添加整数部分
        // 如果小数部分大于0，则开始处理小数
        if (fracPart > 0) {
            sb.append('.'); // 添加小数点
            String fracStr = Long.toString(fracPart); // 将小数部分转为字符串

            // 补齐小数位数
            for (int i = 4 - fracStr.length(); i > 0; i--) {
                sb.append('0'); // 补齐四位小数
            }
            sb.append(fracStr); // 添加小数部分
        }
        return sb.toString();
    }
}
