package com.ht.cloud.utils;

import lombok.extern.slf4j.Slf4j;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * @program: sat-manager-cloud
 * @description: 参数判读工具类
 * @author: JiachengLai
 * @create: 2021-04-23
 **/
@Slf4j
public class ParamValidateUtil {

    /**
     * 判断阈值
     *
     * @param value 判读值
     * @param min   最小值
     * @param max   最大值
     * @return true-状态正常 false-状态异常
     */
    public static Boolean validateThreshold(Number value, Number min, Number max) {
        double valueD = Double.parseDouble(value.toString());
        double minD = Double.parseDouble(min.toString());
        double maxD = Double.parseDouble(max.toString());
        return valueD >= minD && valueD <= maxD;
    }

    /**
     * 判断正常值
     *
     * @param value        判读值
     * @param normalValues 正常值List
     * @return true-状态正常 false-状态异常
     */
    public static Boolean validateNormalStatus(Long value, List<Long> normalValues) {
        return normalValues.contains(value);
    }

    /**
     * 判断正常值
     *
     * @param value        判读值
     * @param normalValues 正常值Arr
     * @return true-状态正常 false-状态异常
     */
    public static Boolean validateNormalStatus(Long value, String[] normalValues) {
        List<Long> normalValueList = Arrays.stream(normalValues)
                .map(Long::parseLong).collect(Collectors.toList());
        return ParamValidateUtil.validateNormalStatus(value, normalValueList);
    }

    /**
     * 判断异常值
     *
     * @param value          判读值
     * @param abnormalStatus 异常值List
     * @return true-状态正常 false-状态异常
     */
    public static Boolean validateAbnormalStatus(Long value, List<Long> abnormalStatus) {
        return !ParamValidateUtil.validateNormalStatus(value, abnormalStatus);
    }

    /**
     * 判断异常值
     *
     * @param value          判读值
     * @param abnormalStatus 异常值Arr
     * @return true-状态正常 false-状态异常
     */
    public static Boolean validateAbnormalStatus(Long value, String[] abnormalStatus) {
        return !ParamValidateUtil.validateNormalStatus(value, abnormalStatus);
    }

    /**
     * 判断随时间不变
     *
     * @param preValue     上一值
     * @param currentValue 当前值
     * @return true-状态正常 false-状态异常
     */
    public static Boolean validateUnchanged(Number preValue, Number currentValue) {
        /* 转double消除不同类型带来的影响，例如1!=1.0 */
        double preValueD = Double.parseDouble(preValue.toString());
        double currentValueD = Double.parseDouble(currentValue.toString());
        return preValueD == currentValueD;
    }

    /**
     * 判断随时间递增
     *
     * @param preValue     上一值
     * @param currentValue 当前值
     * @return true-状态正常 false-状态异常
     */
    public static Boolean validateIncrease(Number preValue, Number currentValue) {
        double preValueD = Double.parseDouble(preValue.toString());
        double currentValueD = Double.parseDouble(currentValue.toString());
        return preValueD < currentValueD;
    }

    /**
     * 判断随时间递减
     *
     * @param preValue     上一值
     * @param currentValue 当前值
     * @return true-状态正常 false-状态异常
     */
    public static Boolean validateDecrease(Number preValue, Number currentValue) {
        double preValueD = Double.parseDouble(preValue.toString());
        double currentValueD = Double.parseDouble(currentValue.toString());
        return preValueD > currentValueD;
    }

    /**
     * 判断模加
     *
     * @param preValue     上一值
     * @param currentValue 当前值
     * @param addend       加数
     * @param circleNum    模值
     * @return true-状态正常 false-状态异常
     */
    public static Boolean validateModularAddition(Number preValue, Number currentValue, Long addend, Long circleNum) {
        long preValueL = Long.parseLong(preValue.toString());
        long currentValueL = Long.parseLong(currentValue.toString());

        /* 先校验当前值是否在阈值范围内 */
        if (!ParamValidateUtil.validateThreshold(currentValueL, 0, circleNum - 1)) {
            return false;
        }
        /* 判断值是否模加 */
        return currentValueL == CalculateUtil.circleAdd(preValueL, addend, circleNum);
    }

}
