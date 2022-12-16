package com.ht.cloud.controller;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.collection.ListUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ObjectUtil;
import com.alibaba.nacos.client.naming.utils.CollectionUtils;
import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.bo.*;
import com.ht.cloud.bo.instruction.QueueCacheInfo;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.dto.BlindInstructionInfoDTO;
import com.ht.cloud.entity.*;
import com.ht.cloud.enums.*;
import com.ht.cloud.sender.InstructionSendCenter;
import com.ht.cloud.sender.InstructionSendThread;
import com.ht.cloud.service.*;
import com.ht.cloud.service.feign.SatBasicFeignService;
import com.ht.cloud.service.feign.SatHealthMonitorFeignService;
import com.ht.cloud.utils.*;
import com.ht.cloud.vo.InsertInsCustomBlockVo;
import com.ht.cloud.vo.InsertInstructionVo;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-04-25
 **/

@RestController
@Slf4j
@RequestMapping("/instructionQueue")
public class InstructionQueueController {
    @Autowired
    public ISTelemetryPlanQueueLogService telemetryPlanQueueLogService;
    @Autowired
    public IRedisService redisService;
    @Autowired
    public SatHealthMonitorFeignService healthMonitorFeignService;
    @Autowired
    private SatBasicFeignService satBasicFeignService;
    @Autowired
    private IBSatelliteService satelliteService;
    @Autowired
    private IBInstructionService instructionService;
    @Autowired
    private IBStationService stationService;
    @Autowired
    private IBTelemetryPlanService telemetryPlanService;
    @Autowired
    private ISUserService userService;
    @Autowired
    private IRTelemetryPlanInstructionService telemetryPlanInstructionService;
    @Autowired
    private IBErrorService errorService;
    @Autowired
    private IBErrorInstructionService errorInstructionService;
    @Autowired
    private IBWatchRuleService watchRuleService;

    /**
     * 获取指令发送队列
     */
    @RequestMapping(value = "/getInsList")
    public CommonResponse<Object> getInsList(@RequestParam Long telemetryPlanId) {
        BTelemetryPlan planInfo = telemetryPlanService.getById(telemetryPlanId);
        if (ObjectUtil.isEmpty(planInfo)) {
            return CommonResponse.error("telemetryPlanId 错误");
        }
        boolean pushRet = InstructionSendCenter.pushThreadMessage(telemetryPlanId);
        /*队列信息推送成功*/
        if (pushRet) {
            return CommonResponse.success();
        }
        /*队列没有启动，看是否有队列日志，如果有队列日志，直接推送队列日志*/
        STelemetryPlanQueueLog queueLog = telemetryPlanQueueLogService.lambdaQuery().eq(STelemetryPlanQueueLog::getTelemetryPlanId, telemetryPlanId).orderByDesc(STelemetryPlanQueueLog::getInsertTime).last(SystemGlobalConstant.LAST_ONE).one();
        if (ObjectUtil.isNotEmpty(queueLog)) {
            //推送当前队列信息
            WebSocketMessage webSocketMsg =
                    new WebSocketMessage(WebSocketPushEnum.INSTRUCTION, telemetryPlanId.toString(), queueLog.getQueueLog());
            ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG, webSocketMsg);
        } else {
            /* 队列没有启动，加载队列日志并推送*/
            InstructionDataMessage data = new InstructionDataMessage();
            data.setSatelliteId(planInfo.getSatelliteId());
            data.setTelemetryPlanId(telemetryPlanId);
            data.setQueueType(QueueTypeEnum.TELEMETRY);
            InstructionSendThread newThread = new InstructionSendThread(data);
            newThread.init(false);
        }
        return CommonResponse.success();
    }


    private CommonResponse<Object> validateQueueStatus(Long telemetryPlanId, Long stationId, boolean checkSta) {
        CommonResponse<Object> ret = CommonResponse.error("圈次未过境");
        BTelemetryPlan telemetryPlan = telemetryPlanService.lambdaQuery().eq(BTelemetryPlan::getId, telemetryPlanId).one();
        if (null == telemetryPlan) {
            return CommonResponse.error("圈次ID错误");
        }
        ret.setInfo(telemetryPlan);
        stationId = checkSta ? stationId : telemetryPlan.getSendStationId();
        BStation station =
                stationService.lambdaQuery().eq(BStation::getId, stationId).isNotNull(BStation::getBitMark).one();
        if (null == station) {
            ret.setMsg("地面站不存在或标识配置错误，请检查");
            return ret;
        }
        telemetryPlan.setSendStation(station);
        String telemetryKey =
                String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SATELLITE_TELEMETRY_PLAN, telemetryPlan.getSatelliteId());
        Object objData = redisService.get(telemetryKey);
        if (ObjectUtils.isEmpty(objData)) {
            return ret;
        }
        return CommonResponse.success(telemetryPlan);
    }

    public CommonResponse<?> operationQueueStatus(SUser user,
                                                  @RequestParam Long telemetryPlanId,
                                                  @RequestParam QueueStatusEnum queueStatus,
                                                  @RequestParam String... queueNames){
        if (ArrayUtil.isEmpty(queueNames)) {
            queueNames = new String[]{QueueTypeEnum.TELEMETRY.getName()};
        }
        BTelemetryPlan telemetryPlan = telemetryPlanService.getById(telemetryPlanId);
        if (ObjectUtil.isEmpty(telemetryPlan)) {
            return CommonResponse.error("圈次ID错误");
        }
        if (ObjectUtil.isEmpty(queueStatus)) {
            return CommonResponse.error("队列状态错误..");
        }
        QueueCacheInfo queueCacheInfo = InstructionSendCenter.getQueueCache(telemetryPlanId);
        if (ObjectUtil.isEmpty(queueCacheInfo)) {
            return CommonResponse.error("队列未启动，操作失败");
        }

        for (String queueName : queueNames) {
            InstructionSendThread thread = queueCacheInfo.getQueue(queueName);
            if (ObjectUtil.isEmpty(thread)) {
                return CommonResponse.error("队列不存在，操作失败");
            }
            /* 操作状态和队列状态一致，直接返回成功,不做处理*/
            if (thread.getQueueStatus().equals(queueStatus)) {
                continue;
            }
            Set<QueueStatusEnum> successStatusSet = new HashSet<>();
            switch (queueStatus) {
                case NORMAL:
                    successStatusSet.add(QueueStatusEnum.SUSPEND);
                    break;
                case SUSPEND:
                    successStatusSet.add(QueueStatusEnum.NORMAL);
                    break;
                case STOP:
                    successStatusSet.add(QueueStatusEnum.NORMAL);
                    successStatusSet.add(QueueStatusEnum.SUSPEND);
                    break;
                default:
                    return CommonResponse.error("队列状态错误..");
            }
            if (!successStatusSet.contains(thread.getQueueStatus())) {
                log.info("{}#【{}】 队列状态异常，操作失败，当前队列状态【{}】", telemetryPlanId, queueName, thread.getQueueStatus().getDesc());
                return CommonResponse.error("队列状态异常，操作失败:" + thread.getQueueStatus());
            }
            String oper = "系统";
            Object loginId = user.getId();
            if (ObjectUtil.isNotEmpty(loginId)) {
                oper = userService.getById(Long.valueOf(loginId.toString())).getUsername();
            }
            String desc = "用户【" + oper + "】改变队列状态 【" + thread.getQueueStatus() + "】==>>>【" + queueStatus + "】";
            thread.operationQueue(queueStatus, desc);
            /* */
            switch (queueStatus) {
                case NORMAL:
                    suspendInsSending(thread, telemetryPlanId);
                    break;
                case SUSPEND:
                    resumeInsSending(thread, telemetryPlanId, desc);
                    break;
                case STOP:

                    break;
            }
        }
        return CommonResponse.success(telemetryPlan);
    }

    @RequestMapping(value = "/operationQueueStatus")
    public CommonResponse<?> operationQueueStatus(HttpServletRequest request,@RequestParam Long telemetryPlanId,
                                                  @RequestParam Integer queueStatus,
                                                  @RequestParam String... queueNames) {
        SUser user = satBasicFeignService.getUserInfo(StpUtil.getToken(request));
       return operationQueueStatus(user,telemetryPlanId,QueueStatusEnum.getEnum(queueStatus),queueNames);
    }

    private void suspendInsSending(InstructionSendThread thread, Long telemetryPlanId) {
        //移除订阅
        if (thread.getIsUploadFlag()) {
            String subscribeKey = String.format(RedisGlobalConstant.STRING_SMC_HEALTHMONITOR_TELEMETRY_SUBSCRIBE, telemetryPlanId);
            Map<Object, Object> subscribeMap = redisService.hGetAll(subscribeKey);
            if (CollectionUtil.isNotEmpty(subscribeMap)) {
                subscribeMap.values().forEach(item -> {
                    healthMonitorFeignService.cancelSubscribe(Long.valueOf(item.toString()));
                });
                redisService.del(subscribeKey);
            }
        }
    }

    private void resumeInsSending(InstructionSendThread thread, Long telemetryPlanId, String desc) {
        //由订阅确定是否继续发送给指令
        if (thread.getIsUploadFlag()) {
            InstructionDataMessage successSendData = new InstructionDataMessage();
            successSendData.setProviderId(thread.getInstructionData().getProviderId());
            successSendData.setSatelliteId(thread.getSatellite().getId());
            successSendData.setTelemetryPlanId(telemetryPlanId);
            BSatellite satellite = thread.getSatellite();
            successSendData.setQueueStatus(QueueStatusEnum.NORMAL);
            String redisKey = String.format(RedisGlobalConstant.STRING_SMC_HEALTHMONITOR_TELEMETRY_SUBSCRIBE, telemetryPlanId);
            //避免重复订阅
            CommonResponse<String> retInfo = satBasicFeignService.getCommonInsWatchRule(satellite.getId());
            InstructionDataMessage errorSendData = new InstructionDataMessage();
            BeanUtil.copyProperties(successSendData,errorSendData);
            errorSendData.setQueueStatus(QueueStatusEnum.SUSPEND);
            if (!redisService.hasKey(redisKey)) {
                CheckSubscribe subscribe = CheckSubscribe.makeSubscribe(satellite.getCnName() + "@指令前判【开始】/【暂停】",
                        retInfo.getInfo(),
                        CheckSubscribe.Callback.builder().type(CheckSubscribe.CallbackTypeEnum.JSON)
                                .url("sat-instruction/instructionQueue/operationQueueIns")
                                .param(JacksonUtil.toJsonString(successSendData)).build(),
                        CheckSubscribe.Callback.builder().type(CheckSubscribe.CallbackTypeEnum.JSON)
                                .url("sat-instruction/instructionQueue/operationQueueIns")
                                .param(JacksonUtil.toJsonString(errorSendData)).build()
                        , null
                );
                CommonResponse<Long> subscribeRet = healthMonitorFeignService.subscribe(subscribe);
                ServiceUtil.util.getRedisService().set(redisKey, subscribeRet.getInfo());
            }
        }
    }

    /**
     * 移除指令队列中的指令
     */
    @RequestMapping(value = "/removeIns")
    public CommonResponse<?> removeIns(HttpServletRequest request,
                                       @RequestParam("telemetryPlanId") Long telemetryPlanId,
                                       @RequestParam("insId") Long insId) {
        SUser user = satBasicFeignService.getUserInfo(StpUtil.getToken(request));
        RTelemetryPlanInstruction dbPlanIns = telemetryPlanInstructionService.lambdaQuery().eq(RTelemetryPlanInstruction::getSendStatus, InstructionStatusEnum.HANDLE_WAITING.getStatus())
                .eq(RTelemetryPlanInstruction::getTelemetryPlanId, telemetryPlanId)
                .eq(RTelemetryPlanInstruction::getId, insId).one();
        if (ObjectUtils.isEmpty(dbPlanIns)) {
            return CommonResponse.error("圈次指令ID错误");
        }
        CommonResponse<?> suspendRet = operationQueueStatus(user, telemetryPlanId, QueueStatusEnum.SUSPEND, QueueTypeEnum.TELEMETRY.getName());
        if (!suspendRet.isStatus()) {
            return suspendRet;
        }
        telemetryPlanInstructionService.lambdaUpdate().set(RTelemetryPlanInstruction::getSendDesc, "手动移除-" + dbPlanIns.getSendDesc())
                .set(RTelemetryPlanInstruction::getSendStatus, InstructionStatusEnum.REMOVE.getStatus())
                .set(RTelemetryPlanInstruction::getUpdateTime, LocalDateTime.now())
                .eq(RTelemetryPlanInstruction::getId, insId).update();
        InstructionSendCenter.getQueueCache(telemetryPlanId).getMainQueue().removeInstruction(dbPlanIns);
        return CommonResponse.success();
    }


    /**
     * 插入指令
     *
     * @param request httpRequest
     */
    @RequestMapping(value = "/insertIns")
    public CommonResponse<?> insertIns(HttpServletRequest request,
                                       @RequestParam("telemetryPlanId") Long telemetryPlanId,
                                       @RequestParam("insertType") Integer insertType,
                                       @RequestParam("insList") String insList,
                                       Long stationId) {
        SUser user = satBasicFeignService.getUserInfo(StpUtil.getToken(request));
        return insertIns(user,telemetryPlanId,insertType,insList,stationId);
    }

    public CommonResponse<?> insertIns(SUser user,
                                       @RequestParam("telemetryPlanId") Long telemetryPlanId,
                                       @RequestParam("insertType") Integer insertType,
                                       @RequestParam("insList") String insList,
                                       Long stationId) {
        InsInsertTypeEnum insertTypeEnum = InsInsertTypeEnum.getEnum(insertType);
        if (ObjectUtils.isEmpty(insertTypeEnum)) {
            return CommonResponse.error("插入类型【insertType】不正确！！！");
        }
        BStation station = null;
        if (ObjectUtil.isNotEmpty(stationId)) {
            station = stationService.getById(stationId);
            if (ObjectUtil.isEmpty(station)) {
                return CommonResponse.error("地面站不存在或标识配置错误，请检查");
            }
        }
        QueueCacheInfo queueCacheInfo = InstructionSendCenter.getQueueCache(telemetryPlanId);
        if (ObjectUtil.isEmpty(queueCacheInfo)) {
            return CommonResponse.error("队列未启动，操作失败");
        }
        CommonResponse<?> suspendRet = operationQueueStatus(user, telemetryPlanId, QueueStatusEnum.SUSPEND, queueCacheInfo.getOtherQueue(QueueTypeEnum.TELEMETRY));
        if (!suspendRet.isStatus()) {
            return suspendRet;
        }
        BTelemetryPlan planInfo = (BTelemetryPlan) suspendRet.getInfo();
        Long satelliteId = planInfo.getSatelliteId();
        /* 当前卫星有过境，可以做插入指令的操作 */
        InstructionSendThread thread = queueCacheInfo.getMainQueue();
        RTelemetryPlanInstruction queueIns = thread.getNodeInstruction(insertTypeEnum);
        int dbSort = 1;
        if (ObjectUtil.isEmpty(queueIns)) {
            dbSort = telemetryPlanInstructionService.lambdaQuery().eq(RTelemetryPlanInstruction::getTelemetryPlanId, telemetryPlanId).count();
        }
        List<InsertInstructionVo> insLists = JacksonUtil.parseObject(insList, new TypeReference<List<InsertInstructionVo>>() {
        });
        /* 插入指令的节点正确，并且含有插入指令 */
        if (ObjectUtils.isNotEmpty(insLists)) {
            /* 生成指令队列 */
            List<RTelemetryPlanInstruction> addList = new ArrayList<>();
            AtomicInteger sort = new AtomicInteger(dbSort);
            for (InsertInstructionVo insVo : insLists) {
                /* 实体生成 */
                RTelemetryPlanInstruction ety = new RTelemetryPlanInstruction();
                String unBlockContent = null, desc = null;
                InstructionTypeEnum insType = null;
                InsertInsCustomBlockVo dataBloc = insVo.getDataBlock();
                if (null != dataBloc) {
                    unBlockContent = dataBloc.getContent();
                    insType = dataBloc.getInsType();
                    desc = dataBloc.getDescription();
                } else {
                    Long insId = insVo.getId();
                    BInstruction dbIns = instructionService.lambdaQuery().eq(BInstruction::getId, insId)
                            .eq(BInstruction::getSatelliteId, satelliteId)
                            .eq(BInstruction::getIsDisable, false).one();
                    /* 校验前台传过来的ID */
                    if (ObjectUtils.isEmpty(dbIns)
                            || null == InsSendTypeEnum.getEnum(insVo.getSendType())) {
                        return CommonResponse.error("指令错误！！请检查指令！！");
                    }
                    unBlockContent = dbIns.getContent();
                    insType = dbIns.getType();
                    desc = dbIns.getName();
                }
                ety.setInstructionType(insType);
                ety.setContent(unBlockContent);
                ety.setInstructionId(insVo.getId());
                ety.setDescription(desc);
                ety.setSendStatus(InstructionStatusEnum.HANDLE_WAITING);
                ety.setInsertTime(LocalDateTime.now());
                ety.setInstructionSendType(InsSendTypeEnum.getEnum(insVo.getSendType()));
                ety.setSort(sort.getAndIncrement());
                ety.setTelemetryPlanId(telemetryPlanId);
                ety.setTaskType(1);
                ety.setTaskId(telemetryPlanId);
                ety.setSendType(2);
                ety.setInsertUserId(StpUtil.getLoginIdAsLong());
                addList.add(ety);
            }
            if (ObjectUtil.isNotEmpty(queueIns)) {
                /* 更新当前插入节点之后的指令排序 */
                telemetryPlanInstructionService.updateTelemetryPlanInstruction(queueIns.getSort() + 1, insLists.size(), telemetryPlanId);
            }
            /* 批量插入 */
            telemetryPlanInstructionService.saveBatch(addList);
            if (ObjectUtil.isNotEmpty(station) && !planInfo.getSendStationId().equals(stationId)) {
                thread.setProId(station.getProviderId());
                //避免接收遥测,影响站点赋值
                // 目标地址
                String statcionKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_RECEIVE_SATELLITE_STATION, planInfo.getSatelliteId());
                log.info("指定地面站：{}", station.getBitMark());
                planInfo.setSendStationId(stationId);
                redisService.set(statcionKey.concat("lock"), station.getProviderId());
                redisService.set(statcionKey.concat("send"), station.getBitMark());
                telemetryPlanService.lambdaUpdate().set(BTelemetryPlan::getSendStationId, station.getId())
                        .set(BTelemetryPlan::getUpdateTime, LocalDateTime.now())
                        .eq(BTelemetryPlan::getId, planInfo.getId()).update();
                planInfo.setSendStation(station);
            }
            /*可执行指令队列为空，或者用户选择插入首节点，都按照插入首节点的方式来处理*/
            if (insertTypeEnum.equals(InsInsertTypeEnum.FIRST_NODE)) {
                thread.addInstructionToFirst(addList);
            } else {
                thread.addInstructionToLast(addList);
            }
            return CommonResponse.success(planInfo);
        }
        return CommonResponse.error("当前卫星已经出境！！");
    }

    /**
     * 插入盲发指令
     */
    @RequestMapping(value = "/insertBlindIns")
    public CommonResponse<?> insertBlindIns(HttpServletRequest request,
                                            @Valid @RequestBody BlindInstructionInfoDTO insDto) {
        SUser user = satBasicFeignService.getUserInfo(StpUtil.getToken(request));
        Long stationId = insDto.getStationId(), satelliteId = insDto.getSatelliteId();
        String redisKey = "blindAddTelemetryPlanIns" + insDto.getSatelliteId();
        if (redisService.hasKey(redisKey)) {
            return CommonResponse.error(insDto.getSatelliteId() + "正在发送指令，请等待处理完成。。");
        }
        BStation station = null;
        if (ObjectUtil.isNotEmpty(insDto.getStationId())) {
            station = stationService.getById(insDto.getStationId());
            if (ObjectUtil.isEmpty(station)) {
                return CommonResponse.error("地面站不存在或标识配置错误，请检查");
            }
        }
        BTelemetryPlan telemetryPlan = null;
        if (ObjectUtil.isNotEmpty(insDto.getTelemetryPlanId())) {
            telemetryPlan = telemetryPlanService.getById(insDto.getTelemetryPlanId());
            if (ObjectUtil.isEmpty(telemetryPlan)) {
                return CommonResponse.error("圈次ID错误，请检查");
            }
        }
        BSatellite satellite = satelliteService.getById(satelliteId);
        if (ObjectUtil.isEmpty(satellite)) {
            return CommonResponse.error("satelliteID错误，请检查");
        }
        Long telemetryPlanId = insDto.getTelemetryPlanId();
        String telemetryKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SATELLITE_TELEMETRY_PLAN, insDto.getSatelliteId());
        Object objData = redisService.get(telemetryKey);
        boolean isReciveTelemetry = ObjectUtils.isNotEmpty(objData), isNew = false, needChangeSta = false;
        if (!isReciveTelemetry) {
            // 没有过境 ，查询前后30分钟的数据
            LocalDateTime now = DateUtil.nowWithoutMillisecond();
            List<BTelemetryPlan> planList =
                    telemetryPlanService.lambdaQuery().eq(BTelemetryPlan::getSatelliteId, satelliteId)
                            .eq(BTelemetryPlan::getStatus, TaskStatusEnum.NORMAL.getStatus())
                            .between(BTelemetryPlan::getScheduledStartTime, now.minusMinutes(30), now.plusMinutes(30))
                            .orderByAsc(BTelemetryPlan::getScheduledStartTime).list();
            if (CollectionUtils.isEmpty(planList)) {
                if (ObjectUtil.isEmpty(station)) {
                    return CommonResponse.error("未有遥测信息，请选择地面站");
                }
                //自主发送，创建圈次
                telemetryPlan = new BTelemetryPlan();
                telemetryPlan.setScheduledStartTime(now);
                telemetryPlan.setScheduledEndTime(now.plusMinutes(30));
                telemetryPlan.setActualStartTime(now);
                telemetryPlan.setIsAutoAdd(true);
                telemetryPlan.setSatelliteId(satelliteId);
                telemetryPlan.setCode(satellite.getEnName().toUpperCase() + "_" + DateUtil.format(now, "yyMMddHHmm"));
                telemetryPlan.setUpdateTime(now);
                telemetryPlan.setStatus(TaskStatusEnum.NORMAL.getStatus());
                telemetryPlan.setIsAutoAdd(true);
                telemetryPlan.setReceiveStationId(stationId);
                telemetryPlan.setSendStationId(stationId);
                telemetryPlanService.save(telemetryPlan);
                log.info("自动添加圈次", telemetryPlan.getId());
                isNew = true;
            } else {
                telemetryPlan = planList.get(0);
            }
            telemetryPlanId = telemetryPlan.getId();
        } else {
            telemetryPlanId = Long.valueOf(telemetryKey);
            /*有过境，需暂停主队列，并判断是否可以发送指令*/
            Duration duration = Duration.between(LocalDateTime.now(), telemetryPlan.getScheduledStartTime());
            if (duration.toMinutes() > 30) {
                return CommonResponse.error("计划开始时间： " + DateUtil.formatLocalDateTime(telemetryPlan.getScheduledStartTime()) + " ， 30分钟内可盲发指令");
            } else if (duration.toMinutes() < 0 && null != telemetryPlan.getScheduledEndTime()) {
                Duration duration2 = Duration.between(telemetryPlan.getScheduledEndTime(), LocalDateTime.now());
                if (duration2.toMinutes() > 30) {
                    return CommonResponse.error("计划结束时间： " + DateUtil.formatLocalDateTime(telemetryPlan.getScheduledEndTime()) + " ，30分钟内可盲发指令");
                }
            }
            CommonResponse<?> suspendRet = operationQueueStatus(user, telemetryPlanId, QueueStatusEnum.SUSPEND, QueueTypeEnum.TELEMETRY.getName());
            if (!suspendRet.isStatus()) {
                return suspendRet;
            }
        }
        if (ObjectUtil.isNotEmpty(station)) {
            needChangeSta = !telemetryPlan.getSendStationId().equals(stationId);
            telemetryPlan.setSendStation(station);
        }
        if (!needChangeSta) {
            station = stationService.lambdaQuery().eq(BStation::getId, telemetryPlan.getSendStationId()).one();
            if (null == station) {
                return CommonResponse.error("原有圈次数据错误，请检查站点" + telemetryPlan.getSendStationId());
            }
            telemetryPlan.setSendStation(station);
        }

        /* 实体生成 */
        RTelemetryPlanInstruction ety = new RTelemetryPlanInstruction();
        if (!insDto.isBlock()) {
            Long insId = Long.valueOf(insDto.getInsInfo());
            InsertInstructionVo insVo = new InsertInstructionVo();
            insVo.setId(insId);
            insVo.setSendType(InsSendTypeEnum.BLIND_SEND.getType());
            BInstruction dbIns = instructionService.lambdaQuery().eq(BInstruction::getId, insId)
                    .eq(BInstruction::getSatelliteId, telemetryPlan.getSatelliteId())
                    .eq(BInstruction::getIsDisable, false).one();
            /* 校验前台传过来的ID */
            if (ObjectUtils.isEmpty(dbIns)) {
                return CommonResponse.error("指令ID错误！！请检查指令！！" + insId);
            }
            ety.setInstructionType(dbIns.getType());
            ety.setContent(dbIns.getContent());
            ety.setInstructionId(dbIns.getId());
            ety.setDescription(dbIns.getName());
        } else {
            InsertInsCustomBlockVo dataBlock = JacksonUtil.parseObject(insDto.getInsInfo(), InsertInsCustomBlockVo.class);
            ety.setInstructionType(dataBlock.getInsType());
            ety.setContent(dataBlock.getContent());
            ety.setInstructionId(null);
            ety.setDescription(dataBlock.getDescription());
        }
        ety.setGroupPlanInsList(ListUtil.empty());
        QueueTypeEnum queueType = QueueTypeEnum.BLIND;
        /*盲发队列没有时间间隔*/
        int sort = telemetryPlanInstructionService.lambdaQuery()
                .eq(RTelemetryPlanInstruction::getTelemetryPlanId, telemetryPlanId)
                .eq(RTelemetryPlanInstruction::getQueueName, queueType.getName()).count() + 1;
        log.info("{} 插入盲发指令顺序为：{}", telemetryPlanId, sort);
        ety.setSendStatus(InstructionStatusEnum.HANDLE_WAITING);
        ety.setInsertTime(LocalDateTime.now());
        ety.setInsertUserId(satBasicFeignService.getUserInfo(StpUtil.getToken(request)).getId());
        ety.setInstructionSendType(InsSendTypeEnum.BLIND_SEND);
        ety.setSort(sort);
        ety.setTelemetryPlanId(telemetryPlanId);
        ety.setTaskType(telemetryPlan.getTaskType());
        ety.setTaskId(telemetryPlanId);
        ety.setSendType(2);
        ety.setQueueName(QueueTypeEnum.BLIND.getName());
        telemetryPlanInstructionService.save(ety);

        // 目标地址
        String statcionKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_RECEIVE_SATELLITE_STATION, telemetryPlan.getSatelliteId());
        /*1.没有遥测，没有指定地面站，使用圈次指定的站
         *2.没有/有遥测，指定地面站，使用指定的站
         *3.有遥测，没有指定地面站，使用供应商遥测来源的站点*/
        if (needChangeSta) {
            //避免接收遥测,影响站点赋值
            if (!isNew) {
                telemetryPlanService.lambdaUpdate().set(BTelemetryPlan::getSendStationId, station.getId())
                        .set(BTelemetryPlan::getUpdateTime, LocalDateTime.now())
                        .eq(BTelemetryPlan::getId, telemetryPlan.getId()).update();
            }
        }
        redisService.set(statcionKey.concat("lock"), station.getProviderId());
        redisService.set(statcionKey.concat("send"), station.getBitMark());
        log.info("插入盲发指令： {},指定地面站：{}", ety.getId(), station.getBitMark());
        QueueCacheInfo queueCacheInfo = InstructionSendCenter.getQueueCache(telemetryPlanId);
        if (ObjectUtil.isEmpty(queueCacheInfo)
                || ObjectUtil.isEmpty(queueCacheInfo.getQueue(QueueTypeEnum.BLIND))) {
            InstructionDataMessage data = new InstructionDataMessage();
            data.setTelemetryPlanId(telemetryPlanId);
            data.setSatelliteId(telemetryPlan.getSatelliteId());
            data.setQueueType(QueueTypeEnum.BLIND);
            data.setProviderId(station.getProviderId());
            InstructionSendThread thread = new InstructionSendThread(data);
            thread.setProId(station.getProviderId());
            thread.init(true);
        }else{
            InstructionSendThread thread =queueCacheInfo.getQueue(QueueTypeEnum.BLIND);
            thread.addInstructionToLast(Arrays.asList(ety));
            thread.operationQueue(QueueStatusEnum.NORMAL,"盲发自动发送下一条");
        }
        return CommonResponse.success(telemetryPlan);
    }


    @RequestMapping(value = "/operationQueueIns")
    public CommonResponse<Object> operationQueueIns(@RequestBody InstructionDataMessage message) {
        InstructionSendCenter.checkThread(message);
        return CommonResponse.success();
    }

    @RequestMapping(value = "/suspendBySatellite")
    public CommonResponse<?> operationQueueIns(@RequestParam Long satelliteId) {
        String telemetryKey =
                String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SATELLITE_TELEMETRY_PLAN, satelliteId);
        Object objData = redisService.get(telemetryKey);
        if(ObjectUtil.isNull(objData)){
            return  CommonResponse.error("卫星暂未过境");
        }
        SUser user = ServiceUtil.util.getSystemUser();
        return operationQueueStatus(user,Long.valueOf(objData.toString()),QueueStatusEnum.SUSPEND,QueueTypeEnum.TELEMETRY.getName());
    }



    @RequestMapping(value = "/initErrorQueue")
    public CommonResponse<?> initErrorQueue(@RequestParam Long errorId) {
        BError dbError = errorService.getById(errorId);
        if (ObjectUtil.isEmpty(dbError)) {
            return CommonResponse.error("ID不存在");
        }
        String queueName = String.format("%s_%s",dbError.getCode(),dbError.getName());
        log.info("{} 唤起故障队列令 【{}】", dbError.getId(),queueName);
        String telemetryKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SATELLITE_TELEMETRY_PLAN, dbError.getSatelliteId());
        Object objData = redisService.get(telemetryKey);
        if (ObjectUtils.isEmpty(objData)) {
            log.error("圈次未过境");
            return CommonResponse.error("圈次未过境");
        }
        Long telemetryPlanId = Long.parseLong(objData.toString()),satelliteId = dbError.getSatelliteId();
        QueueCacheInfo queueCacheInfo = InstructionSendCenter.getQueueCache(telemetryPlanId);
        InstructionSendThread thread =  queueCacheInfo.getQueue(queueName);
        if(ObjectUtil.isNotEmpty(queueCacheInfo)){
            thread =  queueCacheInfo.getQueue(queueName);
        }
        if (ObjectUtil.isEmpty(thread)) {
            // 目标地址
            String stationKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_RECEIVE_SATELLITE_STATION, satelliteId);
            Object lockObj =  redisService.get(stationKey.concat("lock"));
            InstructionDataMessage data = new InstructionDataMessage();
            data.setTelemetryPlanId(telemetryPlanId);
            data.setQueueName(queueName);
            data.setQueueType(QueueTypeEnum.ERROR);
            data.setSatelliteId(satelliteId);
            //故障队列，指约小，优先执行
            data.setPriority(dbError.getLevel()*100+dbError.getPriority());
//            data.setProviderId(Long.valueOf(lockObj.toString()));
            data.setProviderId(Long.valueOf(1));
            thread = new InstructionSendThread(data);
            thread.setProId(data.getProviderId());
            thread.init(true);
        }

        List<BErrorInstruction> errorInstructionList =  errorInstructionService.lambdaQuery().eq(BErrorInstruction::getErrorId,dbError.getId()).orderByAsc(BErrorInstruction::getSort).list();
        List<Long> queryInsIds = errorInstructionList.stream().filter(item->ErrorInsTypeEnum.ERROR_INS.equals(item.getType()) || ErrorInsTypeEnum.GROUP.equals(item.getType())).map(item->item.getInstructionId()).collect(Collectors.toList());

        if(CollectionUtil.isNotEmpty(queryInsIds)){
            List<Long> queryWatchIds = errorInstructionList.stream().filter(item->ErrorInsTypeEnum.BRANCH.equals(item.getType())).map(item->item.getId()).collect(Collectors.toList());
            Map<Long,BWatchRule> watchRuleMap = new HashMap<>();
            if(CollectionUtil.isNotEmpty(queryWatchIds)){
                watchRuleMap.putAll(watchRuleService.lambdaQuery().eq(BWatchRule::getSatelliteId,dbError.getSatelliteId())
                        .in(BWatchRule::getTypeId,queryWatchIds)
                        .in(BWatchRule::getTarget,Arrays.asList(WatchTargetEnum.ERROR_INS_PRI,WatchTargetEnum.ERROR_INS_GROUP_PRI,WatchTargetEnum.ERROR_RULE))
                        .list().stream().collect(Collectors.toMap(item->item.getTypeId(),e->e)));
            }
            List<RTelemetryPlanInstruction> addPlanList = new ArrayList<>();
            /* 指令Map */
            Map<Long,BInstruction> instructionMap =  instructionService.lambdaQuery().in(BInstruction::getId,queryInsIds).list().stream().collect(Collectors.toMap(BInstruction::getId,e->e));
            /* 主条件 */
            List<BErrorInstruction> mainList = errorInstructionList.stream().filter(item->ErrorInsTypeEnum.ERROR_INS.equals(item.getType()) && ObjectUtil.isEmpty(item.getParentId())).collect(Collectors.toList());
            /* 分组map  */
            Map<Long,List<BErrorInstruction>>  groupListMap = errorInstructionList.stream().filter(item->ErrorInsTypeEnum.BRANCH.equals(item.getType())).collect(Collectors.groupingBy(BErrorInstruction::getParentId));
            /* 分组明细map */
            Map<Long,List<BErrorInstruction>> errorInsGroupMap = errorInstructionList.stream().filter(item->ErrorInsTypeEnum.GROUP.equals(item.getType())).collect(Collectors.groupingBy(BErrorInstruction::getParentId));

            RTelemetryPlanInstruction dbPlanIns = telemetryPlanInstructionService.lambdaQuery().eq(RTelemetryPlanInstruction::getTelemetryPlanId,telemetryPlanId).eq(RTelemetryPlanInstruction::getSatelliteId,satelliteId).eq(RTelemetryPlanInstruction::getQueueName,queueName).orderByDesc(RTelemetryPlanInstruction::getSort).last(SystemGlobalConstant.LAST_ONE).one();
            int initCount = 1;
            if(ObjectUtil.isNotNull(dbPlanIns)){
                initCount = dbPlanIns.getSort()+1;
            }
            AtomicInteger sort = new AtomicInteger(initCount);
            mainList.sort(Comparator.comparing(BErrorInstruction::getSort));
            mainList.forEach(mainItem->{
                //主记录
                addPlanList.add(createTelemetryPlanInstruction(telemetryPlanId,null,null, queueName,instructionMap.get(mainItem.getInstructionId()),
                        dbError.getSatelliteId(),sort.getAndIncrement(),getWatchKey(WatchTypeEnum.ERROR_INS_PRI_BEFORE,mainItem),getWatchKey(WatchTypeEnum.ERROR_INS_PRI_AFTER,mainItem)));
                List<BErrorInstruction>  groupList =  groupListMap.get(mainItem.getId());
                if(CollectionUtil.isNotEmpty(groupList)){
                    groupList.sort(Comparator.comparing(BErrorInstruction::getSort));
                    //写入一条假的指令消息，用于指令分支判断
                    RTelemetryPlanInstruction groupIns =  RTelemetryPlanInstruction.builder()
                            .id(IdUtil.getSnowflake(0, 0).nextId())
                            .instructionSendType(InsSendTypeEnum.AUTO)
                            .sendStatus(InstructionStatusEnum.HANDLE_WAITING)
                            .telemetryPlanId(telemetryPlanId)
                            .taskType(1)
                            .sendType(1)
                            .satelliteId(satelliteId)
                            .queueName(queueName)
                            .groupPlanInsList(new ArrayList<>())
                            .sort(sort.getAndIncrement())
                            .build();
                    addPlanList.add(groupIns);
                    groupList.forEach(groupItem->{
                        List<BErrorInstruction> groupInfoList = errorInsGroupMap.get(groupItem.getId());
                        if(CollectionUtil.isNotEmpty(groupInfoList)){
                            groupInfoList.sort(Comparator.comparing(BErrorInstruction::getSort));
                            groupInfoList.forEach(groupInfoItem->{
                                RTelemetryPlanInstruction addIns =   createTelemetryPlanInstruction(telemetryPlanId,mainItem.getId(),watchRuleMap.get(groupInfoItem.getParentId()).getFormula(),
                                        queueName,instructionMap.get(groupInfoItem.getInstructionId()), dbError.getSatelliteId(),sort.getAndIncrement(),getWatchKey(WatchTypeEnum.ERROR_INS_GROUP_PRI_BEFORE,groupItem),getWatchKey(WatchTypeEnum.ERROR_INS_GROUP_PRI_AFTER,groupItem));
                                addPlanList.add(addIns);
                                groupIns.getGroupPlanInsList().add(addIns);
                            });
                        }
                    });
                }
            });
            telemetryPlanInstructionService.saveBatch(addPlanList.stream().filter(item->CollectionUtil.isEmpty(item.getGroupPlanInsList())).collect(Collectors.toList()));
            thread.addInstructionToLast(addPlanList);
            if(!InstructionSendCenter.getQueueCache(telemetryPlanId).haveRunQueue()){
                thread.operationQueue(QueueStatusEnum.NORMAL,"继续");
            }
        }
        return CommonResponse.success();
    }

    private String getWatchKey(WatchTypeEnum watchTypeEnum,BErrorInstruction errorInstruction){
        return String.format(StringUtil.RULE_KEY_FMT,watchTypeEnum.getType(),errorInstruction.getId());
    }

    private RTelemetryPlanInstruction createTelemetryPlanInstruction(Long telemetryPlanId,Long groupId,String groupInfo
            , String queueName, BInstruction dbIns,Long satelliteId,int sort,  String beforeWatchType, String afterWatchType){
        return RTelemetryPlanInstruction.builder()
                .instructionId(dbIns.getId())
                .insertTime(LocalDateTime.now())
                .content(dbIns.getContent())
                .instructionType(dbIns.getType())
                .instructionSendType(InsSendTypeEnum.AUTO)
                .description(dbIns.getName())
                .sendStatus(InstructionStatusEnum.HANDLE_WAITING)
                .telemetryPlanId(telemetryPlanId)
                .taskType(1)
                .sendType(1)
                .satelliteId(satelliteId)
                .queueName(queueName)
                .groupInfo(groupInfo)
                .afterWatchType(afterWatchType)
                .beforeWatchType(beforeWatchType)
                .groupId(groupId)
                .sort(sort)
                .build();
    }

    /**
     * 插入指令-数传
     *
     */
    @RequestMapping(value = "/insertInsByDataTrans")
    public CommonResponse<?> insertInsByDataTrans(@RequestParam("satelliteId") Long satelliteId
            , @RequestParam("insertType") Integer insertType
            , @RequestParam("insList") String insList) {
        SUser user = ServiceUtil.util.getSystemUser();
        BSatellite satellite = satelliteService.getById(satelliteId);
        if (ObjectUtils.isEmpty(satellite)) {
            return CommonResponse.error("卫星ID错误");
        }
        log.info("数传插入指令 {}", satellite.getCnName());
        String telemetryKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SATELLITE_TELEMETRY_PLAN, satelliteId);
        Object objData = redisService.get(telemetryKey);
        if (ObjectUtils.isNotEmpty(objData)) {
            Long telemetryId = Long.parseLong(objData.toString());
            /* 先暂停*/
            CommonResponse<?> susRet = operationQueueStatus(user, telemetryId, QueueStatusEnum.SUSPEND, QueueTypeEnum.TELEMETRY.getName());
            if (!susRet.isStatus()) {
                log.error("{} 暂停队列失败 原因：{}", telemetryId, susRet.getMsg());
                return susRet;
            }
            /* 再插入指令，这里使用默认站点 */
            CommonResponse<?> insertRet = insertIns(user, telemetryId, insertType, insList, null);
            if (!insertRet.isStatus()) {
                log.error("{} 插入指令失败 原因：{}", telemetryId, insertRet.getMsg());
                return insertRet;
            }
            /* 继续发送 */
            CommonResponse<?> resRet = operationQueueStatus(user, telemetryId, QueueStatusEnum.NORMAL, QueueTypeEnum.TELEMETRY.getName());
            if (!resRet.isStatus()) {
                log.error("{} 继续队列失败 原因：{}", telemetryId, resRet.getMsg());
                return resRet;
            }
            return CommonResponse.success();
        }
        return CommonResponse.error("未匹配到过境圈次，数传没有随路遥测");
    }



    @RequestMapping(value = "/subscribeResult")
    public CommonResponse<?> subscribeResult(@Valid @RequestBody FormulaHandleBO formulaHandle) {
        BSatellite satellite = satelliteService.getById(formulaHandle.getSatelliteId());
        if (ObjectUtils.isEmpty(satellite)) {
            return CommonResponse.error("卫星ID错误");
        }
        log.info("回调订阅通知 {}",JacksonUtil.toJsonString(formulaHandle));
        String telemetryKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SATELLITE_TELEMETRY_PLAN, satellite.getId());
        Object objData = redisService.get(telemetryKey);
        if (ObjectUtils.isNotEmpty(objData)) {
            Long telemetryPlanId = Long.parseLong(objData.toString());
            QueueCacheInfo queueCacheInfo = InstructionSendCenter.getQueueCache(telemetryPlanId);
            if (ObjectUtil.isEmpty(queueCacheInfo)) {
                log.info("队列未启动，操作失败");
                return CommonResponse.error("队列未启动，操作失败");
            }
            InstructionSendThread thread = queueCacheInfo.getQueue(formulaHandle.getQueueName());
            if (ObjectUtil.isEmpty(thread)) {
                log.info("未找到对应的发送队列：{}",formulaHandle.getQueueName());
                return CommonResponse.error("未找到对应的发送队列");
            }
            thread.notifySubscribeResult(formulaHandle);
            return CommonResponse.success();
        }
        return CommonResponse.error("未匹配到相关队列");
    }


}