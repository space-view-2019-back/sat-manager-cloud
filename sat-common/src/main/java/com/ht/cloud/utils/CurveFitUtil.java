package com.ht.cloud.utils;

import lombok.AllArgsConstructor;
import lombok.Data;
import org.apache.commons.math3.analysis.ParametricUnivariateFunction;
import org.apache.commons.math3.analysis.polynomials.PolynomialFunction;
import org.apache.commons.math3.fitting.SimpleCurveFitter;
import org.apache.commons.math3.fitting.WeightedObservedPoints;

import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

/**
 * @program: sat-manager-cloud
 * @description: 曲线拟合工具类
 * @author: JiachengLai
 * @create: 2023-05-24
 **/

public class CurveFitUtil {
    /**
     * 非线性（曲线）拟合（一元多项式）
     * f(x)=a+bx+cx^2+dx^3+....+mx^n
     *
     * @param points   曲线点
     * @param paramNum 拟合函数参数数量
     */
    public static String curveFit(List<Point> points, Integer paramNum) {
        ParametricUnivariateFunction function = new PolynomialFunction.Parametric();/*多项式函数*/

        double[] guess = new double[paramNum]; /*猜测值 依次为 常数项、1次项、二次项*/
        for (int i = 0; i < paramNum; i++) {
            guess[i] = i + 1;
        }

        // 初始化拟合
        SimpleCurveFitter curveFitter = SimpleCurveFitter.create(function, guess);

        // 添加数据点
        WeightedObservedPoints observedPoints = new WeightedObservedPoints();
        points.forEach(point -> {
            observedPoints.add(point.getX(), point.getY());
        });

        /*
         * best 为拟合结果
         * 依次为 常数项、1次项、二次项
         * 对应 y = a + bx + cx^2 中的 a, b, c
         * */
        List<Double> bests = Arrays.stream(curveFitter.fit(observedPoints.toList()))
                .boxed()
                .collect(Collectors.toList());

        /* 生成公式 */
        StringBuilder formula = new StringBuilder();
        AtomicInteger count = new AtomicInteger();
        bests.forEach(best -> {
            formula.append(String.format("%s*Math.pow(x,%s)", best, count));
            count.getAndIncrement();
            if (count.get() < paramNum) {
                formula.append("+");
            }
        });
        return formula.toString();
    }

    @Data
    @AllArgsConstructor
    public static class Point {
        private Double x;
        private Double y;
    }
}
