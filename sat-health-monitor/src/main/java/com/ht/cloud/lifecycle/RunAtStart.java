package com.ht.cloud.lifecycle;

import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.JacksonUtil;
import lombok.extern.log4j.Log4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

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

    @Override
    public void run(ApplicationArguments args) {
        this.partitionBParamDataTable();
        //this.partitionBFrameDataParamIdTable();
        this.cacheBTelemetryFormats();
        this.cacheParamDataFormats();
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
    public void partitionBFrameDataParamIdTable(){
        ibParamDataService.list().forEach(sat ->{
            ibParamDataService.createSatelliteIdParamIdListPartitionTable(sat.getParamId(),sat.getSatelliteId());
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

}
