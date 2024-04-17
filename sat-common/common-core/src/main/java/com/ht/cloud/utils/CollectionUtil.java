package com.ht.cloud.utils;

import java.util.List;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2023-07-06
 **/

public class CollectionUtil extends cn.hutool.core.collection.CollectionUtil {
    /**
     * 将 List<Double> 转换为 double[]。
     *
     * @param doubleList Double类型的列表
     * @return 转换后的double数组
     */
    public static double[] toArray(List<Double> doubleList) {
        return doubleList.stream().mapToDouble(Double::doubleValue).toArray();
    }
}
