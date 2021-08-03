package com.ht.cloud.lifecycle;

import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;

import javax.annotation.Resource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BProvider;
import com.ht.cloud.service.IBProviderService;
import com.ht.cloud.service.IBProviderServiceNotifyService;
import com.ht.cloud.service.IBStationService;
import com.ht.cloud.service.IQuartzService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.JacksonUtil;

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
        stationService.lambdaQuery().list().stream().forEach(station->{
            if(null != station.getProviderId()) {
                staProMap.put(station.getId().toString(),JacksonUtil.toJsonString(proMap.get(station.getProviderId()))); 
            }
        });
        redisService.hSetAll(RedisGlobalConstant.HASH_SMC_TASK_STATION_PROVIDER, staProMap);
    }
    
    
    /**
     * 定时抓取设备工作计划接口
     */
/*    @Scheduled(cron = "* 0/2 * * * ?")
    public void getWorkPlan() {
        BProvider provider = providerService.lambdaQuery().eq(BProvider::getEnName, "HuanYu").one();
        BProviderServiceNotify service =
            providerServiceNotifyService.lambdaQuery().eq(BProviderServiceNotify::getProviderId, provider.getId())
                .eq(BProviderServiceNotify::getFunCode, HuanYuApiEnum.WORK_PLAN.getFunCode()).one();
        ReqWorkPlanVo planVo = new ReqWorkPlanVo();
        List<BSatellite> satList = satelliteService.lambdaQuery().eq(BSatellite::getStatus, true).list();
        planVo.setEndTime(LocalDateTime.now());
        planVo.setStartTime(planVo.getEndTime().minusMinutes(10));
        for (BSatellite sat : satList) {
            planVo.setSatelliteCatlogNum(sat.getStationCatalogNumber());
            ResultWorkPlanVo result = SatHttpUtil.execute(service, planVo, ResultWorkPlanVo.class);
            if (null != result && result.getNumber() > 0) {
                List<BWorkPlans> savePlan = new ArrayList<>();
                List<BWorkPlans> taskData = result.getTaskData();
                for (BWorkPlans plan : taskData) {
                    int count = workPlansService.lambdaQuery().eq(BWorkPlans::getTaskId, plan.getTaskId()).count();
                    if (count < 1) {
                        savePlan.add(plan);
                    }
                }
                if (CollectionUtil.isNotEmpty(savePlan)) {
                    workPlansService.saveBatch(savePlan);
                }
            }
        }
    }*/

    /**
     * 启动定时任务
     */
    private void runQuartzTask() {
        taskService.timingTask();
        log.info("=============Quartz Task Start Success!===============");
    }
}
