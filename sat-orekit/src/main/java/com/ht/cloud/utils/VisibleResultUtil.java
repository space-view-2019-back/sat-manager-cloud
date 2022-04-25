package com.ht.cloud.utils;

import java.util.ArrayList;
import java.util.List;

/**
 * @program: sat-manager-cloud
 * @description: 可见结果处理工具类
 * @author: JiachengLai
 * @create: 2022-04-24
 **/

public class VisibleResultUtil {

    /**
     * 升轨状态下，可见结果拼接
     */
    public static double[][] concat(List<double[][]> visibleResults) {
        List<double[]> concatResult = new ArrayList<>();

        /* 开始时，正向搜寻 */
        int visibleResultsNum = visibleResults.size();
        for (int i = 0; i < visibleResultsNum; i++) {
            double[][] currentVisible = visibleResults.get(i);
            if (i == 0) {
                concatResult.add(currentVisible[0]);
            }
            concatResult.add(currentVisible[1]);
            concatResult.add(currentVisible[2]);
        }

        /* 找到最后一个节点后，逆向搜寻 */
        for (int i = visibleResultsNum - 1; i >= 0; i--) {
            double[][] currentVisible = visibleResults.get(i);
            concatResult.add(currentVisible[3]);
            concatResult.add(currentVisible[0]);
        }

        return concatResult.toArray(new double[0][]);
    }
}
