package com.ht.cloud.utils;

import org.apache.commons.math3.analysis.interpolation.SplineInterpolator;
import org.apache.commons.math3.analysis.polynomials.PolynomialSplineFunction;

import java.util.List;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2024-03-14
 **/
public class MathUtil {
    /**
     * 使用三次样条插值对给定的数据进行插值
     *
     * @param xData 插值点的x坐标数组
     * @param yData 插值点的y坐标数组
     * @param x     要插值的点的x坐标
     * @return 插值得到的点的y坐标
     */
    public static double splineInterpolate(List<Double> xData, List<Double> yData, double x) {
        SplineInterpolator interpolator = new SplineInterpolator();
        PolynomialSplineFunction splineFunction = interpolator.interpolate(CollectionUtil.toArray(xData), CollectionUtil.toArray(yData));
        return splineFunction.value(x);
    }

    /**
     * 计算值在给定模数范围内的非负模。
     *
     * @param <T>     数值类型，必须是 Number 的子类
     * @param value   输入值
     * @param modulus 模数
     * @return 非负模结果
     */
    public static <T extends Number> double modInPositiveRange(T value, T modulus) {
        double val = value.doubleValue();
        double mod = modulus.doubleValue();
        double result = val % mod;
        if (result < 0) {
            result += mod;
        }
        return result;
    }

    /**
     * 计算值在给定模数范围内的非正模。
     *
     * @param <T>     数值类型，必须是 Number 的子类
     * @param value   输入值
     * @param modulus 模数
     * @return 非正模结果
     */
    public static <T extends Number> double modInNegativeRange(T value, T modulus) {
        // 将输入的值和模数转换为 double 类型进行计算
        double val = value.doubleValue();
        double mod = modulus.doubleValue();
        // 计算模运算结果
        double result = val % mod;
        // 如果结果为正数，调整到非正范围
        if (result > 0) {
            result -= mod;
        }
        return result;
    }
}
