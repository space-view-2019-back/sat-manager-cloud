package com.ht.cloud.config.function.base;

import cn.hutool.core.date.DatePattern;
import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.util.ObjectUtil;
import com.googlecode.aviator.runtime.function.AbstractVariadicFunction;
import com.googlecode.aviator.runtime.type.AviatorBoolean;
import com.googlecode.aviator.runtime.type.AviatorObject;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.bo.ParamVerifyInfo;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.enums.ParamJudgeTypeEnum;
import com.ht.cloud.utils.ArrayUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.utils.StrUtil;
import lombok.extern.slf4j.Slf4j;

import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Slf4j
public abstract class BaseFunction extends AbstractVariadicFunction {

    protected ParamVerifyInfo getVerifyInfo(Map<String, Object> env, AviatorObject... args){
        ParamVerifyInfo dto = ParamVerifyInfo.builder()
                .paramId(args[1].numberValue(env).longValue())
                .verifyNumber(args[0].numberValue(env).intValue())
                .build();
        dto.setParam(JacksonUtil.parseObject(ServiceUtil.util.getRedisService().hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAM_PARAMID,dto.getParamId().toString())
                , BParam.class));
        dto.setParamData(JacksonUtil.parseObject(ServiceUtil.util.getRedisService().hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID,dto.getParamId().toString())
                , BParamData.class));
        dto.setValueList(Stream.of(ArrayUtil.sub(args,2,args.length-2)).map(item->item.getValue(env)).collect(Collectors.toList()));
        return dto;
    }

    protected BParamData getHistoryParamData(ParamVerifyInfo verifyDTO){
        String paramId = verifyDTO.getParamId().toString();
        Object preParamDataJson = ServiceUtil.util.getRedisService().hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID_PRE, paramId);
        if (ObjectUtil.isNull(preParamDataJson)) {
            return null;
        }
        BParamData preParamData = JacksonUtil.parseObject(preParamDataJson.toString(), BParamData.class);
        if (ObjectUtil.isNull(preParamData)) {
            return null;
        }
        /* 当前圈次ID*/
        Long  telemetryPlanId = verifyDTO.getParamData().getTelemetryPlanId();
        /*不需要与上一圈进行比较，历史圈次和当前圈次不一致，直接返回空*/
        if (!verifyDTO.getParam().getIsCompareWithPrevious() && !preParamData.getTelemetryPlanId().equals(telemetryPlanId)) {
            return null;
        }
        return preParamData;
    }

    @Override
    public AviatorObject variadicCall(Map<String, Object> env,AviatorObject... args) {
        ParamVerifyInfo verifyDTO = getVerifyInfo(env, args);
        String formulaKey = String.format(RedisGlobalConstant.SMC_HEALTH_MONITOR_FORMULA,getName(),verifyDTO.getParamId(),verifyDTO.getVerifyNumber(), StrUtil.join(",",verifyDTO.getValueList()));
        try{
            boolean verifyResult = verify(verifyDTO);
            /*  1.判读错误,清除错误的判断次数  */
            if(!verifyResult){
                ServiceUtil.util.getRedisService().del(formulaKey);
                return AviatorBoolean.FALSE;
            }
        }catch (Exception e){
            log.error("校验错误",e.getMessage());
            return AviatorBoolean.FALSE;
        }
        String satelliteTime =  LocalDateTimeUtil.format(verifyDTO.getParamData().getSatelliteTime(), DatePattern.PURE_DATETIME_MS_PATTERN);
        /* 2.判读正确,判断是否已经达到累计的正确次数 */
        long incrVal =  ServiceUtil.util.getRedisService().sAdd(formulaKey,satelliteTime);
        boolean isSuccess = incrVal >= verifyDTO.getVerifyNumber();
        if(isSuccess){
            /* 重新计数 */
            ServiceUtil.util.getRedisService().del(formulaKey);
        }
        return AviatorBoolean.valueOf(isSuccess);
    }

    abstract protected  boolean verify(ParamVerifyInfo verifyDTO);

    abstract protected  ParamJudgeTypeEnum judgeType();

    public String getName() {
        return judgeType().getCode();
    }
}
