package com.ht.cloud.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.collection.CollectionUtil;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.bo.HttpMessage;
import com.ht.cloud.model.entity.*;
import com.ht.cloud.model.enums.ServiceLogTypeEnum;
import com.ht.cloud.model.enums.TaskStatusEnum;
import com.ht.cloud.model.enums.hy.HuanYuApiEnum;
import com.ht.cloud.model.vo.hy.ReqWorkPlanVO;
import com.ht.cloud.model.vo.hy.RespEmergencyApplyHeaderVO;
import com.ht.cloud.model.vo.hy.RespEmergencyApplyVO;
import com.ht.cloud.model.vo.hy.ResultWorkPlanVO;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.*;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("/provider")
public class ProviderController {
    @Autowired
    private IBTelemetryPlanService telemetryPlanService;

    @Autowired
    private IBStationService stationService;

    @Autowired
    private IBSatelliteService satelliteService;

    @Autowired
    private RocketMQService rocketMQService;

    @Resource
    private IBProviderServiceNotifyService providerServiceNotifyService;

    @Autowired
    private IBProviderService providerService;

    /**
     * 获取satellite
     */
    @RequestMapping("/list")
    @SaCheckPermission(value = {"stationManagement:display", "screen:screen"}, mode = SaMode.OR)
    public CommonResponse<List<BProvider>> listStationsByCondition() {
        SUser user = ExtendedStpUtil.getUserInfo(StpUtil.getLoginIdAsLong());
        Set<Long> satelliteIdSet = StrUtil.split(user.getSatellites(), ",").stream().map(item -> Long.valueOf(item)).collect(Collectors.toSet());
        return CommonResponse.success(providerService.getAuthProvider(satelliteIdSet));
    }

    /**
     * 设备工作计划更动通知接口
     *
     * @param satelliteCatlogNum 卫星两行根数代号
     * @param stationId          地面站ID
     * @param startTime          设备原预定的使用开始时间
     * @param endTime            设备原预定的使用结束时间
     * @return
     */
    @RequestMapping(value = "/workPlanChange/notify", method = {RequestMethod.POST, RequestMethod.GET})
    public CommonResponse<Boolean> workPlanChange(@RequestParam String satelliteCatlogNum,
                                                  @RequestParam String stationId, @RequestParam String startTime, @RequestParam String endTime) {
        log.info("satelliteCatlogNum#{},stationId#{},startTime#{},endTime#{}", satelliteCatlogNum, stationId, startTime, endTime);
        BSatellite sat = satelliteService.lambdaQuery().eq(BSatellite::getStationCatalogNumber, satelliteCatlogNum).one();
        if (null == sat) {
            return CommonResponse.error("satelliteCatlogNum 不存在");
        }
        BStation station = stationService.lambdaQuery().eq(BStation::getBitMark, stationId).one();
        if (null == station) {
            return CommonResponse.error("stationId 不存在");
        }
        // 取消
        List<BTelemetryPlan> planList = telemetryPlanService.lambdaQuery().eq(BTelemetryPlan::getSatelliteId, sat.getId()).eq(BTelemetryPlan::getReceiveStationId, station.getId())
                .eq(BTelemetryPlan::getScheduledStartTime, DateUtil.toLocalDateTime(startTime))
                .eq(BTelemetryPlan::getScheduledEndTime, DateUtil.toLocalDateTime(endTime)).list();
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
     *
     * @param applyVo 应急使用申请响应数组
     * @return
     */
    @RequestMapping(value = "/emergencyApply/notify", method = {RequestMethod.POST, RequestMethod.GET})
    public CommonResponse<Boolean> sendInstruction(@RequestBody RespEmergencyApplyHeaderVO applyVo) {
        log.info("ReqEmergencyApplyVO#", JacksonUtil.toJsonString(applyVo));
        List<RespEmergencyApplyVO> appList = applyVo.getResponses();
        for (RespEmergencyApplyVO appVo : appList) {
            if (null != appVo.getPlans().getTtc()) {
                BTelemetryPlan dbPlan = telemetryPlanService.lambdaQuery().eq(BTelemetryPlan::getId, Long.valueOf(appVo.getToken())).one();
                if (null != dbPlan) {
                    if (StringUtils.isNotEmpty(appVo.getDescription())) {
                        String desc = appVo.getDescription();
                        dbPlan.setDescription(StringUtils.isEmpty(dbPlan.getDescription()) ? desc : dbPlan.getDescription().concat(desc));
                    }
                    if (appVo.getStatus()) {
                        dbPlan.setPlanType(0);
                    }
                    telemetryPlanService.updateById(dbPlan);
                }
            }
        }
        return CommonResponse.success();
    }

    @RequestMapping(value = "/workPlan/List", method = {RequestMethod.POST, RequestMethod.GET})
    public CommonResponse<Object> workPlanList(@RequestBody ReqWorkPlanVO planVo) {
        BSatellite sat = satelliteService.lambdaQuery().eq(BSatellite::getId, planVo.getSatelliteId()).one();
        planVo.setSatelliteCatlogNum(sat.getStationCatalogNumber());
        BProviderServiceNotify service =
                providerServiceNotifyService.lambdaQuery().eq(BProviderServiceNotify::getProviderId, 3L)
                        .eq(BProviderServiceNotify::getFunCode, HuanYuApiEnum.WORK_PLAN.getFunCode()).one();
        ResultWorkPlanVO result = SatHttpUtil.execute(service, planVo, ResultWorkPlanVO.class);
        rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.INFORMATION_API_PUSH, new HttpMessage(service, planVo, result), 0L, planVo.getSatelliteId()));
        return CommonResponse.success(result);
    }
}
