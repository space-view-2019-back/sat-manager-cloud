package com.ht.cloud.factory;

import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.bo.param.ProtocolParam;
import com.ht.cloud.entity.BCustomizedParam;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.enums.CustomizedParamHandleTypeEnum;
import com.ht.cloud.utils.AviatorUtil;
import com.ht.cloud.utils.StrUtil;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;

import java.lang.reflect.InvocationTargetException;
import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * @program: sat-manager-cloud
 * @description: 自定义遥测参数工厂
 * @author: JiachengLai
 * @create: 2022-06-20
 **/

@Data
@Slf4j
public class CustomizedParamDataFactory {
    private BSatellite satellite;
    private BCustomizedParam param;
    private ProtocolParam.ParamDataConfig paramDataConfig;

    /**
     * @param satellite       卫星
     * @param param           自定义参数
     * @param paramDataConfig 遥测数据生成配置
     */
    protected CustomizedParamDataFactory(BSatellite satellite, BCustomizedParam param, ProtocolParam.ParamDataConfig paramDataConfig) {
        this.satellite = satellite;
        this.param = param;
        this.paramDataConfig = paramDataConfig;
    }

    /**
     * 通过反射创建自定义参数解析工厂
     */
    public static CustomizedParamDataFactory make(BSatellite satellite, BCustomizedParam param, ProtocolParam.ParamDataConfig paramDataConfig) {
        final Long satelliteId = satellite.getId();

        CustomizedParamHandleTypeEnum handleType = param.getHandleType();
        switch (handleType) {
            case FORMULA:
                try {
                    return (CustomizedParamDataFactory)
                            Class.forName("com.ht.cloud.factory.CustomizedParamDataFactory")
                                    .getConstructor(BSatellite.class, BCustomizedParam.class, ProtocolParam.ParamDataConfig.class)
                                    .newInstance(satellite, param, paramDataConfig);
                } catch (Exception e) {
                    log.error("CustomizedParamDataFactory创建子类失败！", e);
                }
            case FUNCTION:
                final String enName = satellite.getEnName();
                try {
                    return (CustomizedParamDataFactory)
                            Class.forName(String.format("com.ht.cloud.factory.%sParamDataFactory", enName))
                                    .getConstructor(BSatellite.class, BCustomizedParam.class, ProtocolParam.ParamDataConfig.class)
                                    .newInstance(satellite, param, paramDataConfig);
                } catch (Exception e) {
                    log.error("CustomizedParamDataFactory创建子类失败！", e);
                }
            default:
                break;
        }

        return null;
    }

    /**
     * 生产遥测自定义遥测参数数据
     */
    public static BParamData produce(BSatellite satellite, BCustomizedParam param, ProtocolParam.ParamDataConfig paramDataConfig) {
        CustomizedParamDataFactory paramDataFactory = CustomizedParamDataFactory.make(satellite, param, paramDataConfig);
        if (ObjectUtil.isNull(paramDataFactory)) {
            return null;
        }
        return paramDataFactory.produce(param.getHandleType(), param);
    }

    /**
     * 生产自定义遥测参数数据（自动区分类型）
     */
    public BParamData produce(CustomizedParamHandleTypeEnum handleTypeEnum, BCustomizedParam customizedParam) {
        Double paramValue;
        switch (handleTypeEnum) {
            case FORMULA: {
                String handleDesc = StrUtil.deleteWhitespace(customizedParam.getHandleDesc());
                paramValue = this.produceByFormula(handleDesc);
            }
            break;
            case FUNCTION: {
                String handleDesc = StrUtil.deleteWhitespace(customizedParam.getHandleDesc());
                paramValue = this.produceByFunction(handleDesc);
            }
            break;
            case PROTOCOL: {
                return null;
            }
            default:
                throw new RuntimeException(
                        String.format("自定义参数：[%s]%s配置了不存在的处理方式[%s]",
                                customizedParam.getParaCode(),
                                customizedParam.getParaName(),
                                handleTypeEnum.getType())
                );
        }

        /* 如果自定义参数工程值生产失败了，直接返回null */
        if (ObjectUtil.isNull(paramValue)) {
            return null;
        }

        /* 格式化返回结果 */
        String paramValueDetail = new BigDecimal(paramValue)
                .setScale(4, RoundingMode.HALF_DOWN)
                .toString(); // 保留到4位小数点
        /* 若值无小数，则去掉.0  */
        if (paramValueDetail.endsWith(".0000")) {
            paramValueDetail = paramValueDetail.substring(0, paramValueDetail.length() - 5);
        }
        /* 非描述类型直接加个单位 */
        paramValueDetail = StrUtil.concat(true, paramValueDetail, customizedParam.getParaUnit());

        /* BCustomized转BParam */
        BParam param = BParam.convertBCustomizedParam(customizedParam);

        /* 生产BParamData */
        BParamData paramData = new BParamData();
        paramData.setRawValue(paramValueDetail);
        paramData.setParamValue(paramValue);
        paramData.setParamValueDetail(paramValueDetail);
        paramData.setDelayFlag(false);
        paramData.setSatelliteTime(this.paramDataConfig.getSatelliteTime());
        paramData.setInsertTime(this.paramDataConfig.getInsertTime());
        paramData.setParamId(this.param.getId());
        paramData.setSatelliteId(this.satellite.getId());
        paramData.setTelemetryPlanId(this.paramDataConfig.getTelemetryPlanId());
        paramData.setNeedCorrectTime(this.paramDataConfig.getNeedCorrectTime());
        paramData.setNeedHealthCheck(this.paramDataConfig.getNeedHealthCheck());
        paramData.setNeedPushByWebSocket(this.paramDataConfig.getNeedPushByWebSocket());
        paramData.setSaveDataSource(ObjectUtil.isNull(this.param.getUserId()) ? BParamData.SaveDataSource.TD_ENGINE : BParamData.SaveDataSource.POSTGRE_SQL);
        paramData.setParam(param);
        paramData.setFrameDataInsertTime(this.paramDataConfig.getFrameDataInsertTime());
        paramData.setParaName(this.param.getParaName());
        paramData.setParaCode(this.param.getParaCode());
        paramData.setDeleteFlag(false);
        return paramData;
    }

    /**
     * 根据计算公式生产
     *
     * @param formula 计算公式
     */
    public Double produceByFormula(String formula) {
        return AviatorUtil.executeDouble(this.satellite.getId(), StrUtil.deleteWhitespace(formula));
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
