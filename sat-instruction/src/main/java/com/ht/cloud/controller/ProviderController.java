package com.ht.cloud.controller;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.InstructionDataMessage;
import com.ht.cloud.bo.instruction.QueueCacheInfo;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.*;
import com.ht.cloud.enums.*;
import com.ht.cloud.sender.InstructionSendCenter;
import com.ht.cloud.sender.InstructionSendThread;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceLogUtil;
import com.ht.cloud.utils.ServiceUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/provider")
public class ProviderController {

    private static final LocalDateTime DATE_2000_01_01 = LocalDateTimeUtil.parse("20000101", "yyyyMMdd");
    private static Map<Integer, String> insTypeMap = new HashMap<>();
    @Autowired
    public IRedisService redisService;
    @Autowired
    private IBSatelliteService satelliteService;
    @Autowired
    private IBTelemetryPlanService telemetryPlanService;
    @Autowired
    private IRTelemetryPlanInstructionService telemetryPlanInstructionService;
    @Autowired
    private ISTelemetryPlanInstructionLogService instructionLogService;
    @Autowired
    private RocketMQService rocketMQService;

    {
        insTypeMap.put(0, "数据");
        insTypeMap.put(1, "直接");
        insTypeMap.put(2, "间接");
    }

    /**
     * 3.2.5 遥控操作记录接口
     *
     * @param paramsMap satelliteCatlogNum 卫星两行根数代号
     *                  sendDate           发令日期，相对于2000年1月1日的积日，量化单位1天
     *                  sendTime           相应与当日零时的积秒，单位s
     *                  type               发令类型，0-数据 1-直接指令 2-间接指令
     *                  content            指令内容
     *                  status             执行结果，true-成功 false-失败
     */
    @RequestMapping(value = "/instruction/list", method = {RequestMethod.POST, RequestMethod.GET})
    public CommonResponse<Boolean> instructionList(@RequestParam Map<String, Object> paramsMap) {
        log.info("收到来自寰宇的遥控操作记录接口 {} ", JacksonUtil.toJsonString(paramsMap));
        String satelliteCatlogNum = paramsMap.get("satelliteCatlogNum").toString(),
                content = paramsMap.get("content").toString(),
                name = paramsMap.get("name").toString();
        Long sendDate = Long.valueOf(paramsMap.get("sendDate").toString()),
                sendTime = Long.valueOf(paramsMap.get("sendTime").toString());
        Integer type = Integer.valueOf(paramsMap.get("type").toString());
        Boolean status = Boolean.valueOf(paramsMap.get("status").toString());

        SServiceLog logInfo = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.INSTRUCTION_HY_API,
                JacksonUtil.toJsonString(paramsMap), null, Long.valueOf(satelliteCatlogNum));
        rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, logInfo);
        BSatellite satellite = satelliteService.lambdaQuery().eq(BSatellite::getStationCatalogNumber, satelliteCatlogNum).one();
        if (null == satellite) {
            log.error("{} satelliteCatlogNum 不存在", satelliteCatlogNum);
            return CommonResponse.error("satelliteCatlogNum 不存在");
        }
        LocalDateTime reqTime = DATE_2000_01_01.plusDays(sendDate).plusSeconds(sendTime);
        log.info("时间换算为{}", reqTime);

        List<BTelemetryPlan> plans = telemetryPlanService.lambdaQuery()
                .eq(BTelemetryPlan::getSatelliteId, satellite.getId())
                .between(BTelemetryPlan::getScheduledStartTime, reqTime.minusMinutes(30), reqTime.plusMinutes(30))
                .isNotNull(BTelemetryPlan::getActualStartTime)
                .isNull(BTelemetryPlan::getActualEndTime)
                .eq(BTelemetryPlan::getStatus, TaskStatusEnum.NORMAL.getStatus())
                .orderByAsc(BTelemetryPlan::getScheduledStartTime).list();
        if (CollectionUtil.isEmpty(plans)) {
            log.error("未匹配到圈次");
            return CommonResponse.success();
        }
        //先做指令圈次记录
        String desc = "寰宇指令_" + name;
        BTelemetryPlan telemetryPlan = plans.get(0);
        RTelemetryPlanInstruction ins = new RTelemetryPlanInstruction();
        InstructionTypeEnum instructionTypeEnum = InstructionTypeEnum.getEnum(type);
        if(ObjectUtil.isEmpty(instructionTypeEnum)){
            log.info("type 错误，默认【程控指令块】");
            instructionTypeEnum = InstructionTypeEnum.PROGRAM_CONTROL_INSTRUCTION_BLOCK;
        }
        ins.setInstructionType(instructionTypeEnum);
        ins.setContent(content);
        ins.setSort(0);
        ins.setDescription(desc);
        InstructionHandleResultEnum insStatusEnum = status ? InstructionHandleResultEnum.SUCCESS : InstructionHandleResultEnum.FAIL;
        ins.setSendStatus(status ? InstructionStatusEnum.SEND_SUCCESS : InstructionStatusEnum.SEND_ERROR);
        ins.setSendDesc(insStatusEnum.getDesc());
        ins.setInsertTime(reqTime);
        ins.setUpdateTime(LocalDateTime.now());
        ins.setTelemetryPlanId(telemetryPlan.getId());
        ins.setTaskType(telemetryPlan.getTaskType());
        ins.setTaskId(telemetryPlan.getId());
        ins.setSendType(InsSendTypeEnum.UN_SEND.getType());
        ins.setInstructionSendType(InsSendTypeEnum.UN_SEND);
        ins.setResendCount(1);
        ins.setHyCodeType(name);
        telemetryPlanInstructionService.save(ins);
        Long telemetryPlanId = telemetryPlan.getId();
        //保存指令日志记录
        Long instructionId = ins.getId();
        Object currentSatelliteTime = ServiceUtil.util.redisService.hGet(
                String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_CACHE_SATELLITEID, satellite.getId()),
                "satelliteTime");
        /* 插入指令变更日志 */
        STelemetryPlanInstructionLog instructionLog = new STelemetryPlanInstructionLog();
        instructionLog.setNewValue(ins.getSendStatus().getStatus());
        instructionLog.setNewDesc(desc + ins.getSendDesc());
        try {
            instructionLog.setSatelliteTime(ObjectUtils.isEmpty(currentSatelliteTime) ? LocalDateTime.now() :
                    DateUtil.toLocalDateTime(currentSatelliteTime.toString(), "yyyy-MM-dd HH:mm:ss.SSS"));
        } catch (Exception e) {
            log.error(e.getMessage(), e);
            instructionLog.setInsertTime(LocalDateTime.now());
        }
        instructionLog.setOldValue(0);
        instructionLog.setInsertTime(LocalDateTime.now());
        instructionLog.setInstructionId(instructionId);
        instructionLog.setSatelliteId(satellite.getId());
        instructionLogService.save(instructionLog);

        QueueCacheInfo queueCacheInfo = InstructionSendCenter.getQueueCache(telemetryPlanId);
        InstructionSendThread thread = null;
        if (ObjectUtil.isEmpty(queueCacheInfo)
                || ObjectUtil.isEmpty(queueCacheInfo.getQueue(QueueTypeEnum.RECORD))) {
            InstructionDataMessage data = new InstructionDataMessage();
            data.setTelemetryPlanId(telemetryPlanId);
            data.setSatelliteId(telemetryPlan.getSatelliteId());
            thread = new InstructionSendThread(data);
            thread.init(false);
        }
        if (ObjectUtils.isEmpty(thread)) {
            log.error("圈次{}未匹配到线程队列", telemetryPlan.getId());
            return CommonResponse.success();
        }
        thread.addHuanYuInsLogs(ins, desc, insStatusEnum);
        return CommonResponse.success();
    }
}
