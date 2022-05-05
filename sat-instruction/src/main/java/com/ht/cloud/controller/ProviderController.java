package com.ht.cloud.controller;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.commons.lang3.ObjectUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.entity.RTelemetryPlanInstruction;
import com.ht.cloud.entity.SServiceLog;
import com.ht.cloud.entity.STelemetryPlanInstructionLog;
import com.ht.cloud.enums.InsJudgeStatusEnum;
import com.ht.cloud.enums.InsSendTypeEnum;
import com.ht.cloud.enums.InstructionStatusEnum;
import com.ht.cloud.enums.ServiceLogTypeEnum;
import com.ht.cloud.enums.TaskStatusEnum;
import com.ht.cloud.sender.InstructionSendCenter;
import com.ht.cloud.sender.InstructionSendThread;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IBTelemetryPlanService;
import com.ht.cloud.service.IRTelemetryPlanInstructionService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.ISTelemetryPlanInstructionLogService;
import com.ht.cloud.service.RocketMQService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceLogUtil;
import com.ht.cloud.utils.ServiceUtil;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.date.LocalDateTimeUtil;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestController
@RequestMapping("/provider")
public class ProviderController {
    
    @Autowired
    private IBSatelliteService satelliteService;
    @Autowired
    public IRedisService redisService;
    @Autowired
    private IBTelemetryPlanService telemetryPlanService;
    @Autowired
    private IRTelemetryPlanInstructionService telemetryPlanInstructionService;
    @Autowired
    private ISTelemetryPlanInstructionLogService instructionLogService;
    
    @Autowired
    private RocketMQService rocketMQService;
    
    private static final LocalDateTime DATE_2000_01_01 = LocalDateTimeUtil.parse("20000101", "yyyyMMdd");
    
    private static Map<Integer,String> insTypeMap = new HashMap<>();
    {
        insTypeMap.put(0, "数据");
        insTypeMap.put(1, "直接");
        insTypeMap.put(2, "间接");
    }
    
    /**
     * 3.2.5 遥控操作记录接口
     * 
     * @param satelliteCatlogNum 卫星两行根数代号
     * @param sendDate           发令日期，相对于2000年1月1日的积日，量化单位1天
     * @param sendTime           相应与当日零时的积秒，单位s
     * @param type               发令类型，0-数据 1-直接指令 2-间接指令
     * @param content            指令内容
     * @param status             执行结果，true-成功 false-失败
     * @return
     */
    @RequestMapping(value = "/instruction/list", method = {RequestMethod.POST,RequestMethod.GET})
    public CommonResponse<Boolean> instructionList(@RequestParam Map<String,Object> paramsMap) {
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
        if(null == satellite) {
            log.error("{} satelliteCatlogNum 不存在",satelliteCatlogNum);
            return CommonResponse.error("satelliteCatlogNum 不存在");
        }
        String telemetryKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SATELLITE_ID_TELEMETRY_PLAN, satellite.getId());
        Object objData = redisService.get(telemetryKey);
        if (ObjectUtils.isEmpty(objData)) {
            log.error("圈次未过境");
            return CommonResponse.success();
        }
        LocalDateTime reqTime =  DATE_2000_01_01.plusDays(sendDate).plusSeconds(sendTime);
        log.info("时间换算为{}",reqTime);
        
        List<BTelemetryPlan> plans = telemetryPlanService.lambdaQuery()
            .eq(BTelemetryPlan::getSatelliteId, satellite.getId())
            .between(BTelemetryPlan::getScheduledStartTime, reqTime.minusMinutes(30), reqTime.plusMinutes(30))
            .isNotNull(BTelemetryPlan::getActualStartTime)
            .isNull(BTelemetryPlan::getActualEndTime)
            .eq(BTelemetryPlan::getStatus, TaskStatusEnum.NORMAL.getStatus())
            .orderByAsc(BTelemetryPlan::getScheduledStartTime).list();
        if(CollectionUtil.isEmpty(plans)) {
            log.error("未匹配到圈次");
            return CommonResponse.success();
        }
        //先做指令圈次记录
        String desc="寰宇指令_"+name;
        BTelemetryPlan telemetryPlan = plans.get(0);
        RTelemetryPlanInstruction ins = new RTelemetryPlanInstruction();
        ins.setInstructionType(type);
        ins.setContent(content);
        ins.setSort(0);
        ins.setDescription(desc);
        InsJudgeStatusEnum insStatusEnum = status?InsJudgeStatusEnum.SUCCESS:InsJudgeStatusEnum.FAIL;
        ins.setSendStatus(status?InstructionStatusEnum.SEND_SUCCESS.getStatus():InstructionStatusEnum.SEND_ERROR.getStatus());
        ins.setSendDesc(insStatusEnum.getDesc());
        ins.setInsertTime(reqTime);
        ins.setUpdateTime(LocalDateTime.now());
        ins.setTelemetryPlanId(telemetryPlan.getId());
        ins.setTaskType(telemetryPlan.getTaskType());
        ins.setTaskId(telemetryPlan.getId());
        ins.setSendType(InsSendTypeEnum.UN_SEND.getInsertType());
        ins.setInstructionSendType(InsSendTypeEnum.UN_SEND.getInsertType());
        ins.setResendCount(1);
        ins.setInsCodeType(name);
        telemetryPlanInstructionService.save(ins);
       
        //保存指令日志记录
        Long instructionId = ins.getId();
        Object currentSatelliteTime = ServiceUtil.util.redisService.hGet(
                String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_CACHE_SATELLITEID, satellite.getId()),
                "satelliteTime");
        /* 插入指令变更日志 */
        STelemetryPlanInstructionLog instructionLog = new STelemetryPlanInstructionLog();
        instructionLog.setNewValue(ins.getSendStatus());
        instructionLog.setNewDesc(desc+ins.getSendDesc());
        try {
            instructionLog.setSatelliteTime(ObjectUtils.isEmpty(currentSatelliteTime)?LocalDateTime.now():
                DateUtil.toLocalDateTime(currentSatelliteTime.toString(), "yyyy-MM-dd HH:mm:ss.SSS"));
        }catch (Exception e) {
            log.error(e.getMessage(),e);
            instructionLog.setInsertTime(LocalDateTime.now());
        }
        instructionLog.setOldValue(0);
        instructionLog.setInsertTime(LocalDateTime.now());
        instructionLog.setInstructionId(instructionId);
        instructionLog.setSatelliteId(satellite.getId());
        instructionLogService.save(instructionLog);
        
        InstructionSendThread thread = InstructionSendCenter.satIdSendThreadMap.get( telemetryPlan.getId());
        if(ObjectUtils.isEmpty(thread)) {
            log.error("圈次{}未匹配到线程队列",telemetryPlan.getId());
            return CommonResponse.success();
        }
        thread.addHuanYuInsLogs(ins, desc, insStatusEnum);
        return CommonResponse.success();
    }
}
