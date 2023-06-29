package com.ht.cloud.bo.param.factory;

import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.entity.BCustomizedParam;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.enums.CustomizedParamHandleTypeEnum;
import com.ht.cloud.enums.SaveDataSource;
import com.ht.cloud.utils.AviatorUtil;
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
    protected Long satelliteId;
    protected BSatellite satellite;
    protected BCustomizedParam param;
    protected LocalDateTime satelliteTime;
    protected LocalDateTime insertTime;
    protected Long taskId;

    /**
     * 不对外提供，使用make函数创建对象
     *
     * @param satellite 卫星
     * @param param     自定义参数
     */
    public CustomizedParamDataFactory(BSatellite satellite, BCustomizedParam param) {
        this.satellite = satellite;
        this.satelliteId = satellite.getId();
        this.param = param;
    }

    /**
     * 通过反射创建自定义参数解析工厂
     */
    public static CustomizedParamDataFactory make(BSatellite satellite, BCustomizedParam param) {
        CustomizedParamHandleTypeEnum handleType = param.getHandleType();
        switch (handleType) {
            case FORMULA:
                try {
                    return (CustomizedParamDataFactory)
                            Class.forName("com.ht.cloud.bo.param.factory.CustomizedParamDataFactory")
                                    .getConstructor(BSatellite.class, BCustomizedParam.class)
                                    .newInstance(satellite, param);
                } catch (Exception e) {
                    log.error("CustomizedParamDataFactory创建子类失败！", e);
                }
            case FUNCTION:
                try {
                    return (CustomizedParamDataFactory)
                            Class.forName(String.format("com.ht.cloud.bo.param.factory.%sParamDataFactory", param.getParser()))
                                    .getConstructor(BSatellite.class, BCustomizedParam.class)
                                    .newInstance(satellite, param);
                } catch (Exception e) {
                    log.error("CustomizedParamDataFactory创建子类失败！", e);
                }
            default:
                break;
        }

        return null;
    }

    /**
     * 生产自定义遥测参数数据（自动区分类型）
     */
    public BParamData produce(CustomizedParamHandleTypeEnum handleType,
                              LocalDateTime satelliteTime, LocalDateTime insertTime,
                              Long taskId) {
        Double paramValue;
        switch (handleType) {
            case FORMULA: {
                paramValue = this.produceByFormula(this.param.getHandleDesc());
            }
            break;
            case FUNCTION: {
                paramValue = this.produceByFunction(this.param.getHandleDesc());
            }
            break;
            case PROTOCOL: {
                // TODO:待完善，实时遥测解析一般走FORMULA/FUNCTION，解析CAN中数据才存在PROTOCOL类型参数
                return null;
            }
            default:
                throw new RuntimeException(
                        String.format("自定义参数：[%s]%s配置了不存在的处理方式[%s]",
                                this.param.getParaCode(), this.param.getParaName(), handleType.getType())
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
        paramValueDetail = StrUtil.concat(true, paramValueDetail, this.param.getParaUnit());

        /* BCustomized转BParam */
        BParam param = BParam.convertBCustomizedParam(this.param);

        /* 生产BParamData */
        BParamData paramData = new BParamData();
        paramData.setRawValue(paramValueDetail);
        paramData.setParamValue(paramValue);
        paramData.setParamValueDetail(paramValueDetail);
        paramData.setDelayFlag(false);
        paramData.setSatelliteTime(satelliteTime);
        paramData.setInsertTime(insertTime);
        paramData.setParamId(this.param.getId());
        paramData.setPackageId(this.param.getCustomizedPackageId());
        paramData.setSatelliteId(this.satellite.getId());
        paramData.setTaskId(taskId);
        paramData.setSaveDataSource(SaveDataSource.TD_ENGINE);
        paramData.setParam(param);
        paramData.setParaName(this.param.getParaName());
        paramData.setParaCode(this.param.getParaCode());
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
