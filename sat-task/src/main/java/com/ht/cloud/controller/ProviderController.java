package com.ht.cloud.controller;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Resource;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.HttpMessage;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.BProviderServiceNotify;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BStation;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.enums.ServiceLogTypeEnum;
import com.ht.cloud.enums.TaskStatusEnum;
import com.ht.cloud.enums.hy.HuanYuApiEnum;
import com.ht.cloud.service.IBDataTransmissionTaskService;
import com.ht.cloud.service.IBProviderServiceNotifyService;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IBStationService;
import com.ht.cloud.service.IBTelemetryPlanService;
import com.ht.cloud.service.RocketMQService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.SatHttpUtil;
import com.ht.cloud.utils.ServiceLogUtil;
import com.ht.cloud.vo.hy.ReqWorkPlanVo;
import com.ht.cloud.vo.hy.RespEmergencyApplyDetailVo;
import com.ht.cloud.vo.hy.RespEmergencyApplyHeaderVo;
import com.ht.cloud.vo.hy.RespEmergencyApplyPlanVo;
import com.ht.cloud.vo.hy.RespEmergencyApplyVo;
import com.ht.cloud.vo.hy.ResultWorkPlanVo;

import cn.hutool.core.collection.CollectionUtil;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestController
@RequestMapping("/provider")
public class ProviderController {
    

    @Autowired
    private IBTelemetryPlanService telemetryPlanService;
    
    @Autowired
    private IBDataTransmissionTaskService dataTransmissionTaskService;
    
    @Autowired
    private IBStationService stationService;
    
    @Autowired
    private IBSatelliteService satelliteService;
    
    @Autowired
    private RocketMQService rocketMQService;
    
    @Resource
    private IBProviderServiceNotifyService providerServiceNotifyService;
    
    /**
     * 设备工作计划更动通知接口
     * @param satelliteCatlogNum    卫星两行根数代号
     * @param stationId             地面站ID
     * @param startTime             设备原预定的使用开始时间
     * @param endTime               设备原预定的使用结束时间
     * @return
     */
    @RequestMapping(value = "/workPlanChange/notify", method = {RequestMethod.POST,RequestMethod.GET})
    public CommonResponse<Boolean> workPlanChange(@RequestParam String satelliteCatlogNum,
        @RequestParam String stationId,@RequestParam String startTime,@RequestParam String endTime) {
        log.info("satelliteCatlogNum#{},stationId#{},startTime#{},endTime#{}",satelliteCatlogNum,stationId,startTime,endTime);
        BSatellite sat  = satelliteService.lambdaQuery().eq(BSatellite::getStationCatalogNumber, satelliteCatlogNum).one();
        if(null == sat) {
            return CommonResponse.error("satelliteCatlogNum 不存在");
        }
        BStation station  = stationService.lambdaQuery().eq(BStation::getBitMark, stationId).one();
        if(null == station) {
            return CommonResponse.error("stationId 不存在");
        }
        //取消
        List<BTelemetryPlan> planList =  telemetryPlanService.lambdaQuery().eq(BTelemetryPlan::getSatelliteId, sat.getId()).eq(BTelemetryPlan::getReceiveStationId, station.getId())
            .eq(BTelemetryPlan::getScheduledStartTime,DateUtil.toLocalDateTime(startTime))
            .eq(BTelemetryPlan::getScheduledEndTime,DateUtil.toLocalDateTime(endTime)).list();
        if (CollectionUtil.isNotEmpty(planList)) {
//            Long[] telemetryPlanId = planList.stream().map(e -> e.getId()).toArray(Long[]::new);
            for (BTelemetryPlan plan : planList) {
                plan.setStatus(TaskStatusEnum.CANCEL.getStatus());
                String desc = "无可以设备，取消计划";
                plan.setDescription(
                    StringUtils.isEmpty(plan.getDescription()) ? desc : plan.getDescription().concat(desc));
            }
        }
        
        return CommonResponse.success();
    }

    /**
     * 3.2.2 设备应急使用申请响应接口
     * @param applyVo 应急使用申请响应数组
     * @return
     */
    @RequestMapping(value = "/emergencyApply/notify", method = {RequestMethod.POST,RequestMethod.GET})
    public CommonResponse<Boolean> sendInstruction(@RequestBody RespEmergencyApplyHeaderVo applyVo) {
        log.info("ReqEmergencyApplyVo#",JacksonUtil.toJsonString(applyVo));
        List<RespEmergencyApplyVo> appList =  applyVo.getResponses();
        for (RespEmergencyApplyVo appVo : appList) {
            if(null != appVo.getPlans().getTtc()) {
                BTelemetryPlan dbPlan =   telemetryPlanService.lambdaQuery().eq(BTelemetryPlan::getId, Long.valueOf(appVo.getToken())).one();
                if(null != dbPlan) {
                    if(StringUtils.isNotEmpty(appVo.getDescription())) {
                        String desc = appVo.getDescription();
                        dbPlan.setDescription(StringUtils.isEmpty(dbPlan.getDescription())?desc:dbPlan.getDescription().concat(desc));
                    }
                    if(appVo.getStatus()) {
                        dbPlan.setPlanType(0);
                    }
                    telemetryPlanService.updateById(dbPlan);
                }
            }
        }
        return CommonResponse.success();
    }
    
    @RequestMapping(value = "/workPlan/List", method = {RequestMethod.POST,RequestMethod.GET})
    public CommonResponse<Object> workPlanList(@RequestBody ReqWorkPlanVo planVo ) {
        BSatellite sat = satelliteService.lambdaQuery().eq(BSatellite::getId, planVo.getSatelliteId()).one();
        planVo.setSatelliteCatlogNum(sat.getStationCatalogNumber());
        BProviderServiceNotify service =
            providerServiceNotifyService.lambdaQuery().eq(BProviderServiceNotify::getProviderId, 3L)
                .eq(BProviderServiceNotify::getFunCode, HuanYuApiEnum.WORK_PLAN.getFunCode()).one();
        ResultWorkPlanVo result = SatHttpUtil.execute(service, planVo, ResultWorkPlanVo.class);
        rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.INFORMATION_API_PUSH, new HttpMessage(service, planVo, result), 0L,planVo.getSatelliteId()));
        return  CommonResponse.success(result);
    }
    
    
    public static void main(String[] args) {
        RespEmergencyApplyHeaderVo applyVo  = new RespEmergencyApplyHeaderVo();
        List<RespEmergencyApplyVo>  list = new ArrayList<>();
        RespEmergencyApplyVo vo = new RespEmergencyApplyVo();
        RespEmergencyApplyPlanVo plans = new RespEmergencyApplyPlanVo();
        RespEmergencyApplyDetailVo ttc  = new RespEmergencyApplyDetailVo();
        RespEmergencyApplyDetailVo hdt  = new RespEmergencyApplyDetailVo();
        plans.setHdt(hdt);
        plans.setTtc(ttc);
        vo.setPlans(plans);
        list.add(vo);
        applyVo.setResponses(list);
        System.out.println(JacksonUtil.toJsonString(applyVo));
    }
}
