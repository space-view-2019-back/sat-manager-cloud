package com.ht.cloud.utils;

import java.util.List;

/**
 * @program: SatManager
 * @description:
 * @author: JiachengLai
 * @create: 2020-01-03
 **/

public class CommonUtil {
    /**
     * 在Integer数组中二分查找数组中最接近目标数的数的索引
     */
    public static int binarySearch(List<Double> arr, Double targetNum) {
        int left = 0, right = 0;
        for (right = arr.size() - 1; left != right; ) {
            int midIndex = (right + left) / 2;
            int mid = (right - left);
            double midValue = arr.get(midIndex);
            if (targetNum == midValue) {
                return midIndex;
            }

            if (targetNum > midValue) {
                left = midIndex;
            } else {
                right = midIndex;
            }

            if (mid <= 2) {
                break;
            }
        }

        return (arr.get(right) - arr.get(left)) / 2 > targetNum ? right : left;
    }

    /**
     * 检查所给字符串参数是否都不为空
     */
    public static boolean checkStringsNotBlank(String... args) {
        for (String temp : args) {
            if (StrUtil.isBlank(temp)) {
                return false;
            }
        }
        return true;
    }
}