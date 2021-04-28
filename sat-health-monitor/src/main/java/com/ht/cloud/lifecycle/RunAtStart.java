package com.ht.cloud.lifecycle;

import com.alibaba.fastjson.JSON;
import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.bo.BParamRuleBO;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.JacksonUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * @program: sat_manager
 * @description:
 * @author: JiachengLai
 * @create: 2020-07-03
 **/

@Profile("!test")
@Slf4j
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

    @Override
    public void run(ApplicationArguments args) {
        this.partitionBParamDataTable();
        //this.partitionBFrameDataParamIdTable();
        this.cacheBTelemetryFormats();
        this.cacheParamDataFormats();
        this.paramvalueSatelliteIdCache();
        this.getParamRuleBySatelliteCache();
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
    public void partitionBFrameDataParamIdTable() {
        ibParamDataService.list().forEach(sat -> {
            ibParamDataService.createSatelliteIdParamIdListPartitionTable(sat.getParamId(), sat.getSatelliteId());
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

    //缓存所有的paramValue,主键为satelliteID
    private void paramvalueSatelliteIdCache() {
        Map<Long, List<BParamData>> allParamData = paramDataService.list().stream().collect(Collectors.groupingBy(BParamData::getSatelliteId));
        allParamData.forEach((satellitId, paramDataList) -> {
            Map<String, String> paramDataMap = new HashMap<>();
            paramDataList.forEach(pkg -> {
                paramDataMap.put(pkg.getSatelliteId().toString(), JSON.toJSONString(pkg));
            });
            redisService.hSetAll(String.format(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMVALUE_SATELLITEID, satellitId), paramDataMap);
        });
    }

    //缓存所有的paramRule,主键为satelliteID
    public void getParamRuleBySatelliteCache() {
        //获取所有satelliteId
        Long satId = null;
        List<BParam> allParam = paramService.list();
        for (BParam bParam : allParam) {
            satId = bParam.getSatelliteId();
            Map<Long, List<BParamRuleBO>> paramRuleMap = ibParamRuleService.getRuleBySatelliteId(satId).stream().collect(Collectors.groupingBy(BParamRuleBO::getSatelliteId));
            paramRuleMap.forEach((satelliteId, paramRule) -> {
                Map<String, String> paramValueMap = new HashMap<>();
                paramRule.stream().collect(Collectors.groupingBy(e -> e.getSatelliteId().toString()))
                        .forEach((key, value) -> paramValueMap.put(String.valueOf(key), JacksonUtil.toJsonString(value)));
                redisService.hSetAll(String.format(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMRULE_SATELLITEID, satelliteId), paramValueMap);
            });
        }
    }

    //   /**
    //    * 缓存所有的两行数
    //    */
    //   public void cacheTleBySatelliteId(){
    //       Map<Long,List<BTle>> listMap = tleService.list().stream().collect(Collectors.groupingBy(BTle::getSatelliteId));
    //       listMap.forEach((satelliteId,tleList)->{
    //           Map<String,String> tleMap = new HashMap<>();
    //           tleList.stream().collect(Collectors.groupingBy(BTle::getId))
    //                   .forEach((tleId,tles) -> tleMap.put(String.valueOf(tleId),JacksonUtil.toJsonString(tles)));
    //           redisService.hSetAll(String.format(RedisGlobalConstant.HASH_SMC_SATELLITE_TLE_SATELLITE, satelliteId), tleMap);
    //       });
    //   }
}
