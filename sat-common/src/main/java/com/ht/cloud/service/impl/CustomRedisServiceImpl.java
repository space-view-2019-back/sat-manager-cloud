package com.ht.cloud.service.impl;

import cn.hutool.core.util.ObjectUtil;
import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BCustomizedParam;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.exception.ParamDataNullException;
import com.ht.cloud.service.ICustomRedisService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * @program: sat-manager-cloud
 * @description: redis操作实现类
 * @author: JiachengLai
 * @create: 2022-06-20
 **/
@Service
public class CustomRedisServiceImpl extends RedisServiceImpl implements ICustomRedisService {

    @Override
    public BSatellite getSatellite(Long satelliteId) {
        Object satelliteJson = hGet(RedisGlobalConstant.HASH_SMC_TELEMETRY_BSATELLITE, satelliteId.toString());
        return JacksonUtil.parseObject(satelliteJson, BSatellite.class);
    }

    @Override
    public List<BCustomizedParam> getBCustomizedParams(Long satelliteId) {
        Object paramsJson = hGet(RedisGlobalConstant.HASH_SMC_TELEMETRY_CUSTOMIZEDPARAMS, satelliteId.toString());
        return JacksonUtil.jsonToList(paramsJson, BCustomizedParam.class);
    }

    @Override
    public Map<Long, BParam> getIdBParamMap() {
        Map<Long, BParam> idBParamMap = new HashMap<>();
        hGetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAM_PARAMID).forEach((paramId, paramJson) -> {
            idBParamMap.put(Long.valueOf(paramId.toString()), JacksonUtil.parseObject(paramJson, BParam.class));
        });
        return idBParamMap;
    }

    @Override
    public BParam getBParam(Long paramId) {
        Object paramJson = hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAM_PARAMID, paramId.toString());
        return JacksonUtil.parseObject(paramJson, BParam.class);
    }

    @Override
    public BParam getBParam(Long satelliteId, String paramCode) {
        Object paramJson = hGet(
                String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_BPARAM_SATELLITEID_PARACODE_BPARAM, satelliteId)
                , paramCode);
        return JacksonUtil.parseObject(paramJson, BParam.class);
    }

    @Override
    public BParamData getBParamData(Long satelliteId, String paramCode) {
        BParam param = getBParam(satelliteId, paramCode.toUpperCase());
        return getBParamData(param.getId());
    }

    @Override
    public BParamData getBParamData(BParam param) {
        return getBParamData(param.getId());
    }

    @Override
    public BParamData getBParamData(Long paramId) {
        Object paramDataObj = hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID, String.valueOf(paramId));
        return JacksonUtil.parseObject(paramDataObj, BParamData.class);
    }

    @Override
    public BParamData getDelayedBParamData(BParam param) {
        return getDelayedBParamData(param.getId());
    }

    @Override
    public BParamData getDelayedBParamData(Long paramId) {
        Object paramDataObj = hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID_DELAYED, String.valueOf(paramId));
        return JacksonUtil.parseObject(paramDataObj, BParamData.class);
    }

    @Override
    public Double getParamValue(Long satelliteId, String paramCode) {
        BParamData paramData = getBParamData(satelliteId, paramCode);
        if (ObjectUtil.isNull(paramData)) {
            return null;
        }
        return paramData.getParamValue();
    }

    @Override
    public Double getParamValueStrictly(Long satelliteId, String paramCode) throws ParamDataNullException {
        Double paramValue = getParamValue(satelliteId, paramCode);
        if (ObjectUtil.isNull(paramValue)) {
            throw new ParamDataNullException(satelliteId, paramCode);
        }
        return paramValue;
    }

    @Override
    public List<BParam> getPkgParams(Long satelliteId, String pkgCode) {
        Object pkgParams = hGet(String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_BPARAM_SATELLITEID_PKGCODE_BPARAMS, satelliteId), pkgCode);
        if (ObjectUtil.isNull(pkgParams)) {
            return null;
        }
        return JacksonUtil.parseObject(pkgParams.toString(), new TypeReference<List<BParam>>() {
        });
    }

    @Override
    public LocalDateTime getSatelliteTime(Long satelliteId) {
        Object satelliteTimeObj = hGet(String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_CACHE_SATELLITEID, satelliteId), "satelliteTime");
        if (ObjectUtil.isNull(satelliteTimeObj)) {
            return null;
        }
        return DateUtil.toLocalDateTime(satelliteTimeObj.toString(), "yyyy-MM-dd HH:mm:ss.SSS");
    }

    @Override
    public LocalDateTime getDelayedSatelliteTime(Long satelliteId) {
        Object satelliteTimeObj = hGet(String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_CACHE_SATELLITEID, satelliteId), "delayedSatelliteTime");
        if (ObjectUtil.isNull(satelliteTimeObj)) {
            return null;
        }
        return DateUtil.toLocalDateTime(satelliteTimeObj.toString(), "yyyy-MM-dd HH:mm:ss.SSS");
    }
}
