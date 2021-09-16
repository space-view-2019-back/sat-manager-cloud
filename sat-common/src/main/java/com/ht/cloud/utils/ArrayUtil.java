package com.ht.cloud.utils;

/**
 * @program: sat-manager-cloud
 * @description: 数组工具类
 * @author: JiachengLai
 * @create: 2021-09-15
 **/

public class ArrayUtil extends cn.hutool.core.util.ArrayUtil {
    /**
     * 二维数组拷贝
     */
    public static void copy(Object[][] sourceArr, Object[][] destArr) {
        for (int i = 0, len = sourceArr.length; i < len; i++) {
            System.arraycopy(sourceArr[i], 0, destArr[i], 0, sourceArr[i].length);
        }
    }

    /**
     * 二维数组拷贝
     */
    public static void copy(double[][] sourceArr, double[][] destArr) {
        for (int i = 0, len = sourceArr.length; i < len; i++) {
            System.arraycopy(sourceArr[i], 0, destArr[i], 0, sourceArr[i].length);
        }
    }
}
