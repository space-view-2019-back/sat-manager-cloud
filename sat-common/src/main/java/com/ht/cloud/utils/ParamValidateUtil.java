package com.ht.cloud.utils;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import javax.script.ScriptEngine;
import javax.script.ScriptEngineManager;
import javax.script.ScriptException;

import lombok.extern.slf4j.Slf4j;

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
     * 判断阈值
     *
     * @param value 判读值
     * @param min   最小值
     * @param max   最大值
     * @return true-状态正常 false-状态异常
     */
    public static Boolean validateThreshold(String value, String min, String max) {
        double valueD = Double.parseDouble(value);
        double minD = Double.parseDouble(min);
        double maxD = Double.parseDouble(max);
        return ParamValidateUtil.validateThreshold(valueD, minD, maxD);
    }

    /**
     * 判断正常值
     *
     * @param value        判读值
     * @param normalValues 正常值List
     * @return true-状态正常 false-状态异常
     */
    public static Boolean validateNormalStatus(Number value, List<? extends Number> normalValues) {
        Long valueL = Long.parseLong(value.toString());
        List<Long> valueList = normalValues.stream().map(e -> Long.parseLong(e.toString())).collect(Collectors.toList());
        return valueList.contains(valueL);
    }

    /**
     * 判断正常值
     *
     * @param value        判读值
     * @param normalValues 正常值Arr
     * @return true-状态正常 false-状态异常
     */
    public static Boolean validateNormalStatus(Number value, String[] normalValues) {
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
    public static Boolean validateAbnormalStatus(Number value, List<? extends Number> abnormalStatus) {
        return !ParamValidateUtil.validateNormalStatus(value, abnormalStatus);
    }

    /**
     * 判断异常值
     *
     * @param value          判读值
     * @param abnormalStatus 异常值Arr
     * @return true-状态正常 false-状态异常
     */
    public static Boolean validateAbnormalStatus(Number value, String[] abnormalStatus) {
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
     * 判断随时间递减
     *
     * @param preValue     上一值
     * @param currentValue 当前值
     * @return true-状态正常 false-状态异常
     */
    public static Boolean validateDecrease(String hexVal,Number preValue, Number currentValue) {
        double preValueD = Double.parseDouble(preValue.toString());
        double currentValueD = Double.parseDouble(currentValue.toString());
        if(currentValueD > preValueD) {
            return validateChange(hexVal, preValueD, currentValueD);
        }
        return preValueD > currentValueD;
    }
    /**
     * 判断随时间递减
     *
     * @param preValue     上一值
     * @param currentValue 当前值
     * @return true-状态正常 false-状态异常
     */
    public static Boolean validateChange(String hexVal,double preValue, double currentValue) {
        String binStr = Long.toBinaryString(Long.decode(hexVal.toUpperCase())).replaceAll("0", "");
        double halfValue =(Long.parseLong(binStr,2)+1)/2;
        return Math.abs(preValue - currentValue ) >= halfValue;
    }
    
    /**
     * 判断随时间递增
     *
     * @param preValue     上一值
     * @param currentValue 当前值 ,如当前值为0，直接按true
     * @return true-状态正常 false-状态异常
     */
    public static Boolean validateIncrease(String hexVal,Number preValue, Number currentValue) {
        double preValueD = Double.parseDouble(preValue.toString());
        double currentValueD = Double.parseDouble(currentValue.toString());
        if(preValueD > currentValueD) {
            return validateChange(hexVal, preValueD, currentValueD);
        }
        return preValueD < currentValueD;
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

    /**
     * 判断公式计算结果
     *
     * @param targetValue 公式计算目标值
     * @param algorithm   计算公式
     * @param range       计算结果可偏差范围，小数
     * @return true-状态正常 false-状态异常
     */
    public static Boolean validateAlgorithmicCalculation(Number targetValue, String algorithm, Double range) {
        double targetValueD = Double.parseDouble(targetValue.toString());
        ScriptEngineManager manager = new ScriptEngineManager();
        ScriptEngine se = manager.getEngineByName("js");
        Number result;
        try {
            result = (Number) se.eval(algorithm);
        } catch (ScriptException e) {
            log.error("eval函数调用异常！", e);
            return false;
        }
        double resultD = Double.parseDouble(result.toString());
        double targetValueMax = targetValueD * (1 + range);
        double targetValueMin = targetValueD * (1 - range);
        return (resultD <= targetValueMax && resultD >= targetValueMin);
    }
    
    
    @SuppressWarnings("unchecked")
    public static  <T> T executeJsScript(String algorithm,  Class<T> resultType) {
        ScriptEngineManager manager = new ScriptEngineManager();
        ScriptEngine se = manager.getEngineByName("js");
        try {
           T evalRest = (T) se.eval(algorithm);
           if(!resultType.getName().equals(evalRest.getClass().getName())) {
              return null; 
           } 
           return evalRest;
        } catch (ScriptException e) {
            log.error("eval函数调用异常！", e);
            return null;
        }
    }
    
    public static void main(String[] args) {
        System.out.println(executeJsScript("1==1",Boolean.class));
    }
}
