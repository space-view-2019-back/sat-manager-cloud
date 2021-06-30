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
    
    
    public static Boolean validateThreshold(boolean showErrorMsg,String value, String min, String max) {
        if(showErrorMsg) {
            return false;
        }
        return validateThreshold(value, min, max);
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
    
    
    public static Boolean validateNormalStatus(boolean showErrorMsg,Number value, String[] normalValues) {
        if(showErrorMsg) {
            return false;
        }
        return validateNormalStatus(value, normalValues);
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
    
    public static Boolean validateAbnormalStatus(boolean showErrorMsg,Number value, String[] abnormalStatus) {
        if(showErrorMsg) {
            return false;
        }
        return validateAbnormalStatus(value, abnormalStatus);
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
    public static Boolean validateUnchanged(boolean showErrorMsg,Number preValue, Number currentValue) {
        if(showErrorMsg) {
            return false;
        }
        return validateUnchanged(preValue, currentValue);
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
    
    public static Boolean validateIncrease(boolean showErrorMsg, Number preValue, Number currentValue) {
        if(showErrorMsg) {
            return false;
        }
        return validateIncrease(preValue, currentValue);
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
    
    public static Boolean validateDecrease(boolean showErrorMsg,Number preValue, Number currentValue) {
        if(showErrorMsg) {
            return false;
        }
        return validateDecrease(preValue, currentValue);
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

    public static void main(String[] args) {
        Long[] arr = new Long[]{1L, 2L, 3L, 4L};
        String[] split = "1,2,3,4".split(",");
        List<Long> longs = Arrays.asList(arr);
        Boolean aBoolean = ParamValidateUtil.validateAlgorithmicCalculation(3, "1+2", 0.2);
        System.out.println(aBoolean);
    }
}
