package com.ht.cloud.lifecycle;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.entity.BParamRule;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.service.IBParamDataService;
import com.ht.cloud.service.IBParamRuleService;
import com.ht.cloud.service.IBParamService;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.JacksonUtil;

import lombok.extern.log4j.Log4j;

/**
 * @program: sat_manager
 * @description:
 * @author: JiachengLai
 * @create: 2020-07-03
 **/

@Profile("!test")
@Log4j
@Component
public class RunAtStart implements ApplicationRunner {
    @Autowired
    IBParamDataService paramDataService;
    @Autowired
    IRedisService redisService;
    @Autowired
    private IBParamDataService ibParamDataService;
    @Autowired
    private IBSatelliteService satelliteService;
    @Autowired
    private IBParamRuleService ibParamRuleService;
    @Autowired
    IBParamService paramService;

    public final static long TEN_MINUTES = 10 * 60 * 1000;
    public final static long ONE_DAY = 24 * 60 * 60 * 1000;

    @Override
    public void run(ApplicationArguments args) {
        this.partitionBParamDataTable();
        this.cacheLatestparamData();
        this.cacheParamRule();
        this.cacheParam();
    }

    /**
     * 为pg库b_param_data表创建分区
     */
    public void partitionBParamDataTable() {
        satelliteService.list().forEach(sat -> {
            ibParamDataService.createSatelliteIdListPartitionTable(sat.getId());
        });
    }

    /**
     * 为pg库b_param_data表创建satellite_paramid分区
     */
    public void partitionBPrameDataParamIdTable() {
        ibParamDataService.list().forEach(sat -> {
            ibParamDataService.createSatelliteIdParamIdListPartitionTable(sat.getSatelliteId(), sat.getParamId());
        });
    }

    /**
     * 创建b_param_data表和b_param_data表的satellite_id List分区
     */
    private void partitionTable() {
        /*从Redis里获取数据,判断数据,进行表分区*/
        String paramList = (String) redisService.get(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_BPARAMRULEFORMAT);
        List<BParam> bParamList = JacksonUtil.parseObject(paramList, new TypeReference<List<BParam>>() {
        });

        List<BSatellite> satellites = new ArrayList<>();
        BSatellite ety = new BSatellite();
        ety.setId(1L);
        satellites.add(ety);
        satellites.forEach(item -> {
            Long satelliteId = item.getId();
            paramDataService.createSatelliteIdListPartitionTable(satelliteId.longValue());
        });
        satellites.forEach(item -> {
            Long satelliteId = item.getId();
            paramDataService.createInsertTimeRangePartitionTable(satelliteId.longValue());
        });
    }

    /**
     * 缓存b_telemetry_format表中的所有数据,key为paramId
     */
    public void cacheBTelemetryFormats() {
        Map<String, String> paramRuleFormatMap = new HashMap<>();
        ibParamRuleService.list().forEach(paramRuleFormat -> {
            paramRuleFormatMap.put(String.valueOf(paramRuleFormat.getParamId()), JacksonUtil.toJsonString(paramRuleFormat));
        });
        redisService.hSetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_BPARAMRULEFORMAT, paramRuleFormatMap);
    }

    /**
     * 缓存b_telemetry_format表中的所有数据,key为卫星id
     */
    public void cacheParamDataFormats() {
        Map<String, String> satelliteIdParamDataFormatMap = new HashMap<>();
        paramDataService.list().forEach(bParamData -> {
            satelliteIdParamDataFormatMap.put(String.valueOf(bParamData.getSatelliteId()), JacksonUtil.toJsonString(bParamData));
        });
        redisService.hSetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMFORMAT_SATELLITE_ID, satelliteIdParamDataFormatMap);
    }

    /**
     * 缓存所有参数最新的paramData
     * key paramId
     */

    public void cacheLatestparamData() {
        Long paramId = null;
        List<BParam> allParam = paramService.list();
        for (BParam bParam : allParam) {
            paramId = bParam.getId();
            BParamData paramData = paramDataService.lambdaQuery().eq(BParamData::getParamId, paramId)
                    .orderByDesc(BParamData::getInsertTime).last("limit 1 offset 0").one();
            if (paramData != null) {
                redisService.hSet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID, paramId.toString(), JacksonUtil.toJsonString(paramData));
            }
        }
    }

    /**
     * 缓存所有参数的rule
     * key paramId
     */

    public void cacheParamRule() {
        Long paramId = null;
        List<BParam> allParam = paramService.list();
        for (BParam bParam : allParam) {
            paramId = bParam.getId();
            BParamRule paramRule = ibParamRuleService.lambdaQuery().eq(BParamRule::getParamId, paramId).one();
            if (paramRule != null) {
                redisService.hSet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMRULE_PARAMID, paramId.toString(), JacksonUtil.toJsonString(paramRule));
            }
        }
    }

    /**
     * 缓存所有参数信息
     */

    public void cacheParam() {
        Long paramId = null;
        List<BParam> allParam = paramService.list();
        for (BParam bParam : allParam) {
            paramId = bParam.getId();
            BParam param = paramService.lambdaQuery().eq(BParam::getId, paramId).one();
            if (param != null) {
                redisService.hSet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAM_PARAMID, paramId.toString(), JacksonUtil.toJsonString(param));
            }
        }
    }
}



