package com.ht.cloud.aviator;

import com.googlecode.aviator.annotation.Function;
import com.googlecode.aviator.annotation.Import;
import com.googlecode.aviator.annotation.ImportScope;
import com.ht.cloud.service.ICustomRedisService;
import com.ht.cloud.utils.BaseServiceUtil;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;

/**
 * @program: sat-manager-cloud
 * @description: Aviator工具类
 * @author: JiachengLai
 * @create: 2022-06-23
 **/

@Component
@Import(scopes = {ImportScope.Static}, ns = "$")
public class FormulaParser {

    /**
     * 获取某星遥测参数当前值
     * 表达式示例：$.param(8,XS012)
     */
    @Function(rename = "param")
    public static Double getParamDataValue(Long satelliteId, String paramCode) {
        ICustomRedisService customRedisService = BaseServiceUtil.getCustomRedisService();
        return customRedisService.getTelemetryParamValue(satelliteId, paramCode);
    }

    /**
     * 判断值是否在给定值中
     * 表达式示例：$.isIn(8,XS012,seq.array(java.lang.Long,2,3,4,5))
     */
    public static Boolean isIn(Long satelliteId, String paramCode, Long... value) {
        List<Long> values = Arrays.asList(value);
        /* 取当前值 */
        Long currentValue = null;
        return values.contains(currentValue);
    }

    /**
     * 判断值是否不在给定值中
     * 表达式示例：$.isNotIn(8,XS012,seq.array(java.lang.Long,2,3,4,5))
     */
    public static Boolean isNotIn(Long satelliteId, String paramCode, Long... value) {
        return isIn(satelliteId, paramCode, value);
    }

    /**
     * 判断遥测参数值是否不变
     * 表达式示例：$.isUnchanged(8,XS012)
     */
    public static Boolean isUnchanged(Long satelliteId, String paramCode) {
        return null;
    }

    /**
     * 判断遥测参数值是否递增
     * 表达式示例：$.isIncrease(8,XS012)
     */
    public static Boolean isIncrease(Long satelliteId, String paramCode) {
        return null;
    }

    /**
     * 判断遥测参数值是否递减
     * 表达式示例：$.isDecrease(8,XS012)
     */
    public static Boolean isDecrease(Long satelliteId, String paramCode) {
        return null;
    }

    /**
     * 判断遥测参数值是否模加
     * 表达式示例：$.isMA(8,XS012,255)
     */
    @Function(rename = "isMA")
    public static Boolean checkModularAddition(Long satelliteId, String paramCode, Long maxValue) {
        /* 取上一帧的值 */

        /* 判断上一帧值是否为空 */

        /* 判断是否模加 */
        return null;
    }

}
