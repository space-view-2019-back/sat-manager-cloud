package com.ht.cloud.lifecycle;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import javax.annotation.Resource;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.ht.cloud.bo.BWorkPlans;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BDataTransmissionTask;
import com.ht.cloud.entity.BProvider;
import com.ht.cloud.entity.BProviderServiceNotify;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BStation;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.enums.hy.HuanYuApiEnum;
import com.ht.cloud.service.IBDataTransmissionTaskService;
import com.ht.cloud.service.IBProviderService;
import com.ht.cloud.service.IBProviderServiceNotifyService;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IBStationService;
import com.ht.cloud.service.IBTelemetryPlanService;
import com.ht.cloud.service.IQuartzService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.SatHttpUtil;
import com.ht.cloud.vo.hy.ReqWorkPlanVo;
import com.ht.cloud.vo.hy.ResultWorkPlanVo;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import lombok.extern.slf4j.Slf4j;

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
    private IQuartzService taskService;
    
    @Autowired
    private IRedisService redisService;
    
    @Autowired
    private IBProviderService providerService;
    
    @Autowired
    private IBStationService stationService;
    
    @Autowired
    private IBSatelliteService satelliteService;
    
    @Autowired
    private IBTelemetryPlanService telemetryPlanService;
    
    @Autowired
    private IBDataTransmissionTaskService dataTransmissionTaskService;
    
    @Resource
    private IBProviderServiceNotifyService providerServiceNotifyService;

    @Override
    public void run(ApplicationArguments args) {
        this.runQuartzTask();
        initStationProvider();
    }
    
    
    private void initStationProvider() {
        Map<Long,BProvider> proMap =  providerService.lambdaQuery().list().stream().collect(Collectors.toMap(BProvider::getId, e -> e));
        Map<String,String> staProMap = new HashMap<>();
        Map<String,String> staBitMap = new HashMap<>();
        stationService.lambdaQuery().list().stream().forEach(station->{
            if(null != station.getProviderId()) {
                staProMap.put(station.getId().toString(),JacksonUtil.toJsonString(proMap.get(station.getProviderId()))); 
            }
            if(StringUtils.isNotBlank(station.getBitMark())) {
                staBitMap.put(station.getBitMark(),JacksonUtil.toJsonString(station));
            }
        });
        redisService.hSetAll(RedisGlobalConstant.HASH_SMC_TASK_STATION_PROVIDER, staProMap);
        redisService.hSetAll(RedisGlobalConstant.HASH_SMC_COMMON_STATION,staBitMap);
    }
    
    
    private  Long toSecond( LocalDateTime startTime, LocalDateTime endTime) {
        Duration dur= Duration.between(startTime, endTime );
        return dur.getSeconds();
    }
    
    /**
     * 定时抓取设备工作计划接口
     */
   @Scheduled(cron = "0 0/10 * * * ?")
    public void getWorkPlan() {
        BProvider provider = providerService.lambdaQuery().eq(BProvider::getEnName, "HuanYu").one();
        BProviderServiceNotify service =
            providerServiceNotifyService.lambdaQuery().eq(BProviderServiceNotify::getProviderId, provider.getId())
                .eq(BProviderServiceNotify::getFunCode, HuanYuApiEnum.WORK_PLAN.getFunCode()).one();
        ReqWorkPlanVo planVo = new ReqWorkPlanVo();
        List<BSatellite> satList = satelliteService.lambdaQuery().eq(BSatellite::getStatus, true).list();
        planVo.setEndTime(LocalDateTime.now().plusDays(1));
        planVo.setStartTime(planVo.getEndTime().minusDays(7));
        for (BSatellite sat : satList) {
            planVo.setSatelliteCatlogNum(sat.getStationCatalogNumber());
            ResultWorkPlanVo result = SatHttpUtil.execute(service, planVo, ResultWorkPlanVo.class);
            if(ObjectUtil.isNotEmpty(result)
                && CollectionUtil.isNotEmpty(result.getTaskData())) {
                List<BTelemetryPlan> planList = new ArrayList<>();
                List<BDataTransmissionTask> dataList = new ArrayList<>();
                for (BWorkPlans planInfo:result.getTaskData()) {
                    String bitMakr = Long.toHexString(Long.valueOf(planInfo.getDeviceName())).toUpperCase();
                    planInfo.setDeviceName(bitMakr);
                    if("TTC".equals(planInfo.getWorkType())) {
                        planList.add(getPlanData(planInfo,sat.getId()));
                    }else if("HDT".equals(planInfo.getWorkType())) {
                        dataList.add(getTaskData(planInfo,sat.getId()));
                    }else {
                        BTelemetryPlan plan = getPlanData(planInfo,sat.getId());
                        telemetryPlanService.save(plan);
                        BDataTransmissionTask task =  getTaskData(planInfo,sat.getId());
                        task.setTelemetryPlanId(plan.getId());
                        dataList.add(task);
                    }
                }
                if(CollectionUtil.isNotEmpty(planList)) {
                    telemetryPlanService.batchInsert(planList);
                }
                if(CollectionUtil.isNotEmpty(dataList)) {
                    dataTransmissionTaskService.batchInsert(dataList);
                }
            }
        }
    }
   
   
   private BTelemetryPlan getPlanData(BWorkPlans planInfo,Long satId) {
       BTelemetryPlan plan = new BTelemetryPlan();
       plan.setId(planInfo.getTaskId());
       plan.setCode(planInfo.getCodeName()+"_"+planInfo.getTaskId());
       plan.setActualStartTime(planInfo.getStartTime());
       plan.setActualEndTime(planInfo.getEndTime());
       plan.setScheduledStartTime(planInfo.getStartTime());
       plan.setScheduledEndTime(planInfo.getEndTime());
       plan.setStatus(planInfo.getStatus());
       plan.setPlanType(planInfo.getTaskType());
       plan.setMaxElevation(planInfo.getMaxAngle());
       plan.setMinElevation("0");
       plan.setSatelliteId(satId);
       plan.setPlanType(1);
       plan.setUpdateTime(LocalDateTime.now());
       Object staObj = redisService.hGet(RedisGlobalConstant.HASH_SMC_COMMON_STATION,planInfo.getDeviceName());
       if(null != staObj) {
           BStation sta = JacksonUtil.parseObject(String.valueOf(staObj), BStation.class);
           if(null != sta) {
               plan.setReceiveStationId(sta.getId());
               plan.setSendStationId(sta.getId());
           }
       }
       return plan;
   }
   
   private BDataTransmissionTask getTaskData(BWorkPlans planInfo,Long satId) {
       BDataTransmissionTask plan = new BDataTransmissionTask();
       plan.setId(planInfo.getTaskId());
       plan.setActualStartTime(planInfo.getStartTime());
       plan.setActualEndTime(planInfo.getEndTime());
       plan.setScheduledStartTime(planInfo.getStartTime());
       plan.setScheduledEndTime(planInfo.getEndTime());
       plan.setMaxElevation(Float.valueOf(planInfo.getMaxAngle()));
       plan.setMinElevation(Float.valueOf(0));
       plan.setSatelliteId(satId);
       String desc = planInfo.getCodeName().concat(" 计划类型 ：").concat(Integer.valueOf(0).equals(planInfo.getTaskType())?"应急" :"普通");
       plan.setDescription(desc);
       plan.setScheduledDuration(toSecond(planInfo.getStartTime(), planInfo.getEndTime()).intValue());
       plan.setCreateTime(LocalDateTime.now());
       Object staObj = redisService.hGet(RedisGlobalConstant.HASH_SMC_COMMON_STATION,planInfo.getDeviceName());
       if(null != staObj) {
           BStation sta = JacksonUtil.parseObject(String.valueOf(staObj), BStation.class);
           if(null != sta) {
               plan.setStationId(sta.getId());
           }
       }
       return plan;
   }
   
    /**
     * 启动定时任务
     */
    private void runQuartzTask() {
        taskService.timingTask();
        log.info("=============Quartz Task Start Success!===============");
    }
}
