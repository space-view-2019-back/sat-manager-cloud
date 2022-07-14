package com.ht.cloud.factory;

import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.entity.BCustomizedParam;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.enums.CustomizedParamHandleTypeEnum;
import com.ht.cloud.utils.AviatorUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.utils.StrUtil;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;

import java.lang.reflect.InvocationTargetException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/**
 * @program: sat-manager-cloud
 * @description: 自定义遥测参数工厂
 * @author: JiachengLai
 * @create: 2022-06-20
 **/

@Data
@Slf4j
public class CustomizedParamDataFactory {
    private Long satelliteId;
    private Long telemetryId;
    private BCustomizedParam param;
    private LocalDateTime satelliteTime;
    private LocalDateTime insertTime;

    public CustomizedParamDataFactory(Long telemetryId, BCustomizedParam param, LocalDateTime satelliteTime, LocalDateTime insertTime) {
        this.telemetryId = telemetryId;
        this.param = param;
        this.satelliteTime = satelliteTime;
        this.insertTime = insertTime;
        this.satelliteId = param.getSatelliteId();
    }

    /**
     * 通过反射创建自定义参数解析工厂
     */
    public static CustomizedParamDataFactory make(Long telemetryId, BCustomizedParam param, LocalDateTime satelliteTime, LocalDateTime insertTime) {
        final Long satelliteId = param.getSatelliteId();
        BSatellite satellite = ServiceUtil.serviceUtil.customRedisService.getSatellite(satelliteId);

        final String enName = satellite.getEnName();
        try {
            return (CustomizedParamDataFactory)
                    Class.forName(String.format("com.ht.cloud.factory.%sParamDataFactory", enName))
                            .getConstructor(Long.class, BCustomizedParam.class, LocalDateTime.class, LocalDateTime.class)
                            .newInstance(telemetryId, param, satelliteTime, insertTime);
        } catch (Exception e) {
            log.error("CustomizedParamDataFactory创建子类失败！", e);
        }
        return null;
    }

    /**
     * 生产遥测自定义遥测参数数据
     */
    public static BParamData produce(Long telemetryId, BCustomizedParam param, LocalDateTime satelliteTime, LocalDateTime insertTime) {
        CustomizedParamDataFactory paramDataFactory = CustomizedParamDataFactory.make(telemetryId, param, satelliteTime, insertTime);
        if (ObjectUtil.isNull(paramDataFactory)) {
            return null;
        }
        return paramDataFactory.produce(param.getHandleType(), StrUtil.deleteWhitespace(param.getHandleDesc()));
    }

    /**
     * 生产自定义遥测参数数据（自动区分类型）
     */
    public BParamData produce(CustomizedParamHandleTypeEnum handleTypeEnum, String detail) {
        Double paramValue;
        switch (handleTypeEnum) {
            case FORMULA:
                paramValue = this.produceByFormula(detail);
                break;
            case FUNCTION:
                paramValue = this.produceByFunction(detail);
                break;
            default:
                BCustomizedParam param = this.param;
                throw new RuntimeException(
                        String.format("自定义参数：[%s]%s配置了不存在的处理方式[%s]",
                                param.getParaCode(),
                                param.getParaName(),
                                handleTypeEnum.getType())
                );
        }

        /* 如果自定义参数工程值生产失败了，直接返回null */
        if (ObjectUtil.isNull(paramValue)) {
            return null;
        }

        /* 格式化返回结果 */
        String paramValueStr = new BigDecimal(paramValue)
                .setScale(4, RoundingMode.HALF_DOWN)
                .toString(); // 保留到4位小数点
        /* 若值无小数，则去掉.0  */
        if (paramValueStr.endsWith(".0000")) {
            paramValueStr = paramValueStr.substring(0, paramValueStr.length() - 5);
        }
        /* 非描述类型直接加个单位 */
        paramValueStr = StrUtil.concat(true, paramValueStr, param.getParaUnit());

        /* 生产BParamData */
        BParamData paramData = new BParamData();
        paramData.setRawValue(paramValueStr);
        paramData.setParamValue(paramValue);
        paramData.setParamValueDetail(paramValueStr);
        paramData.setDelayFlag(false);
        paramData.setSatelliteTime(satelliteTime);
        paramData.setInsertTime(insertTime);
        paramData.setParamId(this.getParam().getId());
        paramData.setSatelliteId(this.getSatelliteId());
        paramData.setTelemetryPlanId(this.getTelemetryId());
        return paramData;
    }

    /**
     * 根据计算公式生产
     *
     * @param formula 计算公式
     */
    public Double produceByFormula(String formula) {
        return AviatorUtil.executeDouble(this.satelliteId, StrUtil.deleteWhitespace(formula));
    }

    /**
     * 根据函数生产
     */
    public Double produceByFunction(String funName) {
        Double value = null;
        try {
            value = (Double) this.getClass().getDeclaredMethod(funName).invoke(this);
        } catch (NoSuchMethodException e) {
            BCustomizedParam param = this.param;
            log.error(String.format("自定义参数：[%s]%s找不到函数处理方法[%s]！", param.getParaCode(), param.getParaName(), funName), e);
        } catch (IllegalAccessException | InvocationTargetException e) {
            BCustomizedParam param = this.param;
            log.error(String.format("自定义参数：[%s]%s函数处理方法[%s]调用失败！", param.getParaCode(), param.getParaName(), funName), e);
        }
        return value;
    }
}
