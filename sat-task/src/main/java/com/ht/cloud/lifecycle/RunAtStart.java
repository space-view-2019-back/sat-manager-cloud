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
import com.ht.cloud.entity.DEnumerate;
import com.ht.cloud.enums.hy.HuanYuApiEnum;
import com.ht.cloud.service.IBDataTransmissionTaskService;
import com.ht.cloud.service.IBProviderService;
import com.ht.cloud.service.IBProviderServiceNotifyService;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IBStationService;
import com.ht.cloud.service.IBTelemetryPlanService;
import com.ht.cloud.service.IDEnumerateService;
import com.ht.cloud.service.IQuartzService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.DateUtil;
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
    private IDEnumerateService enumerateService;
    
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
   @Scheduled(cron = "0 0/30 * * * ?")
    public void getWorkPlan() {
        DEnumerate  enumConfig = enumerateService.lambdaQuery().eq(DEnumerate::getLabel, "AutoGetWorkPlan").one();
        boolean autoGetWorkPlan = false;
        if(null != enumConfig) {
            autoGetWorkPlan = Boolean.valueOf(enumConfig.getValue());
        }
        if(!autoGetWorkPlan) {
            log.info("时抓取设备工作计划接口【关闭】");
            return;
        }
        log.info("时抓取设备工作计划接口【正常】，开始爬取数据");
        BProvider provider = providerService.lambdaQuery().eq(BProvider::getEnName, "HuanYu").one();
        BProviderServiceNotify service =
            providerServiceNotifyService.lambdaQuery().eq(BProviderServiceNotify::getProviderId, provider.getId())
                .eq(BProviderServiceNotify::getFunCode, HuanYuApiEnum.WORK_PLAN.getFunCode()).one();
        ReqWorkPlanVo planVo = new ReqWorkPlanVo();
        List<BSatellite> satList = satelliteService.lambdaQuery().eq(BSatellite::getStatus, true).list();
        planVo.setEndTime(LocalDateTime.now().plusDays(7));
        planVo.setStartTime(LocalDateTime.now());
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
                        getPlanData(planList ,planInfo,sat.getId(),false);
                    }else if("HDT".equals(planInfo.getWorkType())) {
                        getTaskData(dataList,planInfo,sat.getId());
                    }else {
                        BTelemetryPlan plan = getPlanData(planList,planInfo,sat.getId(),true);
                        if(null != plan) {
                            BDataTransmissionTask task =  getTaskData(dataList,planInfo,sat.getId());
                            task.setTelemetryPlanId(plan.getId());
                        }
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
   
   
   private BTelemetryPlan getPlanData(List<BTelemetryPlan> planList,BWorkPlans planInfo,Long satId,boolean isSave) {
       BTelemetryPlan plan = new BTelemetryPlan();
       plan.setId(planInfo.getTaskId());
       plan.setCode(planInfo.getCodeName()+"_"+planInfo.getTaskId());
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
       String dateKeyFmt = "SMC:TASK:CHECK:PLAN_TASK:%s_%s@%s";
       String dateKey = String.format(dateKeyFmt,satId,DateUtil.format(plan.getScheduledStartTime(),"yyyy-MM-dd HH-mm-ss"),DateUtil.format(plan.getScheduledEndTime(),"yyyy-MM-dd HH-mm-ss"));
       if(null != redisService.get(dateKey)) {
           log.info("redis 存在 {},跳过数据",dateKey);
           //时间重复，直接跳过
           return null;
       }
       List<BTelemetryPlan> planCheckList =  telemetryPlanService.lambdaQuery().eq(BTelemetryPlan::getScheduledStartTime, plan.getScheduledStartTime())
           .eq(BTelemetryPlan::getScheduledEndTime, plan.getScheduledEndTime()).list();
       if(CollectionUtil.isNotEmpty(planCheckList)) {
           //时间重复，放入缓存，直接跳过
           log.info("数据库存在 存在 {},跳过数据",dateKey);
           redisService.set(dateKey, "1", 60*60*24*7);
           return null;
       }
       if(isSave) {
           telemetryPlanService.save(plan);
       }
       //避免重复写库
       redisService.set(dateKey, "1", 60*60*24*7);
       planList.add(plan);
       return plan;
   }
   
   private BDataTransmissionTask getTaskData(List<BDataTransmissionTask> dataList,BWorkPlans planInfo,Long satId) {
       BDataTransmissionTask plan = new BDataTransmissionTask();
       plan.setId(planInfo.getTaskId());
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
       String dateKeyFmt = "SMC:TASK:CHECK:DATA_TASK:%s_%s@%s";
       String dateKey = String.format(dateKeyFmt,satId,DateUtil.format(plan.getScheduledStartTime(),"yyyy-MM-dd HH-mm-ss"),DateUtil.format(plan.getScheduledEndTime(),"yyyy-MM-dd HH-mm-ss"));
       if(null != redisService.get(dateKey)) {
           log.info("redis 存在 {},跳过数据",dateKey);
           //时间重复，直接跳过
           return null;
       }
       List<BDataTransmissionTask> planCheckList =  dataTransmissionTaskService.lambdaQuery().eq(BDataTransmissionTask::getScheduledStartTime, plan.getScheduledStartTime())
           .eq(BDataTransmissionTask::getScheduledEndTime, plan.getScheduledEndTime()).list();
       if(CollectionUtil.isNotEmpty(planCheckList)) {
           //时间重复，放入缓存，直接跳过
           log.info("数据库存在 存在 {},跳过数据",dateKey);
           redisService.set(dateKey, "1", 60*60*24*7);
           return null;
       }
       //避免重复写库
       redisService.set(dateKey, "1", 60*60*24*7);
       dataList.add(plan);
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
