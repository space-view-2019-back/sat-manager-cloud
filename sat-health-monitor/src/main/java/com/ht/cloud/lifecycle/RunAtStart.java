package com.ht.cloud.lifecycle;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BParamRule;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.service.IBParamDataService;
import com.ht.cloud.service.IBParamRuleService;
import com.ht.cloud.service.IBParamService;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IRUserParamService;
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
    private IRUserParamService userParamService;
    @Autowired
    IBParamService paramService;

    @Override
    public void run(ApplicationArguments args) {
        this.partitionBParamDataTable();
        this.cacheParamRule();
        this.cacheParam();
        this.cacheBSatellites();
        this.initUserParamCache();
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
     * 缓存所有参数的rule
     * key paramId
     */
    public void cacheParamRule() {
        List<BParamRule> paramRuleList = ibParamRuleService.list();
        Map<Long, List<BParamRule>> paramIdRulesMap = paramRuleList.stream().collect(Collectors.groupingBy(BParamRule::getParamId));
        Map<String, String> paramIdRulesJsonMap = new HashMap<>();
        paramIdRulesMap.forEach((key, value) -> {
            paramIdRulesJsonMap.put(String.valueOf(key), JacksonUtil.toJsonString(value));
        });
        redisService.hSetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMRULE_PARAMID, paramIdRulesJsonMap);
    }

    /**
     * 缓存所有参数信息
     */
    public void cacheParam() {
        List<BParam> allParam = paramService.list();
        Map<String, String> idBParamMap = new HashMap<>();
        allParam.forEach(param -> {
            idBParamMap.put(String.valueOf(param.getId()), JacksonUtil.toJsonString(param));
        });
        redisService.hSetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAM_PARAMID, idBParamMap);
    }

    /**
     * 缓存b_satellite表中的所有数据,field-satelliteId value-bSatellite对象Json
     */
    public void cacheBSatellites() {
        Map<String, String> satelliteIdBSatelliteMap = new HashMap<>();
        satelliteService.list().forEach(satellite -> {
            satelliteIdBSatelliteMap.put(String.valueOf(satellite.getId()), JacksonUtil.toJsonString(satellite));
        });
        redisService.hSetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_BSATELLITE, satelliteIdBSatelliteMap);
    }
    
    /**
     * 缓存用户订阅参数及手机号
     */
    public void initUserParamCache() {
    	userParamService.initUserParamCache();
    }
}



