package com.ht.cloud.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.SCaretakerLogBO;
import com.ht.cloud.bo.SServiceLogBO;
import com.ht.cloud.bo.TelemetryInstructionBO;
import com.ht.cloud.entity.SDingTalkLog;
import com.ht.cloud.entity.SServiceLog;
import com.ht.cloud.enums.ServiceLogTypeEnum;
import com.ht.cloud.service.ISCaretakerLogService;
import com.ht.cloud.service.ISDingTalkLogService;
import com.ht.cloud.service.ISTelemetryPlanInstructionLogService;
import com.ht.cloud.service.IServiceLogService;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.vo.ServiceLogVo;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/serviceLog")
public class ServiceLogController {

    @Resource
    private IServiceLogService serviceLogService;
    @Autowired
    private ISTelemetryPlanInstructionLogService telemetryPlanInstructionLogService;
    @Autowired
    private ISDingTalkLogService dingTalkLogService;
    @Autowired
    private ISCaretakerLogService caretakerLogService;

    @RequestMapping(value = "/list", method = {RequestMethod.POST, RequestMethod.GET})
    public CommonResponse<Object> list(String condition, String page) {
        Page<SServiceLog> pageInfo = JacksonUtil.parseObject(page, Page.class);
        LambdaQueryWrapper<SServiceLog> queryWrapper = Wrappers.lambdaQuery();
        if (StringUtils.isNotEmpty(condition)) {
            ServiceLogVo query = JacksonUtil.parseObject(condition, ServiceLogVo.class);
            ServiceLogTypeEnum enums = null;
            //判断师傅需要必填code
            try {
                enums = ServiceLogTypeEnum.getEtyByType(query.getType());
            } catch (Exception e) {
                return CommonResponse.validateError("type不能为空!");
            }
            //这种类型需要关联其他表来查询，必填code
            if (enums.isNeedId()
                    && StringUtils.isEmpty(query.getCode())) {
                return CommonResponse.validateError("code不能为空!");
            }
            //默认查一天
            if (ObjectUtils.isEmpty(query.getStartTime())) {
                query.setEndTime(LocalDateTime.now());
                query.setStartTime(query.getEndTime().minusDays(1));
            }
            //#### 还需要关联表取查询
            queryWrapper.eq(ObjectUtils.isNotEmpty(query.getType()), SServiceLog::getType, query.getType())
                    .between(SServiceLog::getInsertTime, query.getStartTime(), query.getEndTime());
            queryWrapper.orderByDesc(SServiceLog::getId);
            IPage<SServiceLog> queryList = serviceLogService.listWithDetailPaging(pageInfo, queryWrapper);
            return CommonResponse.success(queryList);
        }
        return CommonResponse.validateError("必须含有查询条件！");
    }

    /**
     * 查询日志
     *
     * @param type          日志类型
     * @param typeInfo      日志类型关联ID
     * @param startTime     开始时间
     * @param endTime       结束时间
     * @param dingTalkType  钉钉日志类型
     * @param satelliteId   卫星ID
     * @param instructionId 指令ID
     * @param userId        用户ID
     * @return CommonResponse
     */
    @RequestMapping("/queryLog")
    public CommonResponse<Object> queryLogs(Integer type, Long typeInfo, LocalDateTime startTime,
                                            LocalDateTime endTime, Integer dingTalkType,
                                            Long satelliteId, Long instructionId, Long userId) {
        /*查询不同类型的日志*/
        if (type.equals(ServiceLogTypeEnum.INSTRUCTION_JUDGE.getType())) {
            //查询指令类型日志
            List<TelemetryInstructionBO> list = telemetryPlanInstructionLogService.queryTelInsLog(type, startTime, endTime, instructionId, satelliteId);
            return CommonResponse.success(list);
        } else if (type.equals(ServiceLogTypeEnum.INFORMATION_DING_TALK_PUSH.getType())) {
            //查询钉钉发发送日志
            List<SDingTalkLog> dingTalkLogs = dingTalkLogService.lambdaQuery().
                    eq(SDingTalkLog::getType, dingTalkType).
                    eq(SDingTalkLog::getSatelliteId, satelliteId).
                    between(SDingTalkLog::getInsertTime, startTime, endTime).
                    last("limit 500 offset 0").list();
            return CommonResponse.success(dingTalkLogs);
        } else if (type.equals(ServiceLogTypeEnum.TASK_CARETAKER.getType())) {
            //查询值班日志
            List<SCaretakerLogBO> caretakerLog = caretakerLogService.queryCareTakerLog(satelliteId, startTime, endTime);
            return CommonResponse.success(caretakerLog);
        } else {
            //查询普通日志
            List<SServiceLogBO> queryList = serviceLogService.queryLogByCondition(type, typeInfo, startTime, endTime, satelliteId, userId);
            return CommonResponse.success(queryList);
        }
    }
}
