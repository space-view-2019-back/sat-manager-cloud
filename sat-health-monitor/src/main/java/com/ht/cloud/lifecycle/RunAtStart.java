package com.ht.cloud.lifecycle;

import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.bo.BParamRuleBO;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.*;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.JacksonUtil;
import lombok.extern.log4j.Log4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;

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

    @Override
    public void run(ApplicationArguments args) {
        this.partitionBParamDataTable();
        //  this.partitionBPrameDataParamIdTable();
        //       this.cacheBTelemetryFormats();
        //      this.cacheParamDataFormats();
        //this.getParamRuleBySatelliteCache();
        this.cacheLatestparamData();
        //  this.getAllParamValueCache();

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
            ibParamDataService.createSatelliteIdParamIdListPartitionTable( sat.getSatelliteId(),sat.getParamId());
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
                paramRule.stream().collect(Collectors.groupingBy(e -> e.getSatelliteId().toString())).forEach((key, value) -> paramValueMap.put(String.valueOf(key), JacksonUtil.toJsonString(value)));
                redisService.hSetAll(String.format(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMRULE_SATELLITEID, satelliteId), paramValueMap);
            });
        }
    }

    //缓存所有的paramvalue  仅存paramValue 和 satelliteTime
    public void getAllParamValueCache() {
        Map<Long, List<BParamData>> listMap = paramDataService.lambdaQuery().list().stream().limit(1L).collect(Collectors.groupingBy(BParamData::getSatelliteId));
        listMap.forEach((satelliteId, paramDataList) -> {
            Map<String, String> dataMap = new HashMap<>();
            paramDataList.stream().collect(Collectors.groupingBy(BParamData::getId))
                    .forEach((satId, data) -> dataMap.put(String.valueOf(satId), JacksonUtil.toJsonString(data)));
            redisService.hSetAll(String.format(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMVALUE_SATELLITEID, satelliteId), dataMap);
        });
    }

    /**
     * 缓存每颗星所有参数最新的paramData
     * key paramId
     */
    public void cacheLatestparamData() {
        Long paramId = null;
        List<BParam> allParam = paramService.list();
        for (BParam bParam : allParam) {
            paramId = bParam.getId();
            List<BParamData> paramDataList = paramDataService.lambdaQuery().eq(BParamData::getParamId, paramId)
                    .orderByDesc(BParamData::getInsertTime).last("limit 1 offset 0").list();
            Map<Long, List<BParamData>> paramDataMap = paramDataList.stream().collect(Collectors.groupingBy(BParamData::getParamId));
            paramDataMap.forEach((paraId, paraDataList) -> {
                redisService.hSet(RedisGlobalConstant.HASH_SMC_PARAM_PARAMID, paraId.toString(), JacksonUtil.toJsonString(paraDataList));
            });
        }
    }


//        /* 优先缓存中获取 */
//        BTle tle = (BTle) redisService.get(Long.toString(satelliteId));
//        /* 缓存中没有数据则从数据库中获取 */
//        if (tle == null) {
//            tle = this.lambdaQuery().eq(BTle::getSatelliteId, satelliteId)
//                    .orderByDesc(BTle::getInsertTime).last("limit 1 offset 0").one();
//        }
//        return tle;
}


//    //缓存用户所拥有的菜单信息到Redis
//    public void getEntityByCache() {
//        //获取所有userId
//        Long userId = null;
//        List<SUser> allUser = userService.list();
//        for (SUser user : allUser) {
//            userId = user.getId();
//            List<MenuBO> allMenu = isMenuService.getMenuByUserId(userId);
//            Map<Long, List<MenuBO>> userIdMenuMap = allMenu.stream().collect(Collectors.groupingBy(MenuBO::getUserId));
//            userIdMenuMap.forEach((uId, menuList) -> {
//                redisService.hSet(RedisGlobalConstant.HASH_SMC_USER_MENU,uId.toString(),JacksonUtil.toJsonString(menuList));
//            });
//        }
//    }
//}



