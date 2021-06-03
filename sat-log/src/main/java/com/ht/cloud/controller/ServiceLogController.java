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
import com.ht.cloud.service.*;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.vo.QueryServiceLogVo;
import com.ht.cloud.vo.ServiceLogVo;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import java.time.LocalDateTime;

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
    @Autowired
    private IBSatelliteService satelliteService;
    @Autowired
    private IBTelemetryPlanService telemetryPlanService;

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
     * @param queryCondition 查询条件封装
     * @return
     */
    @ResponseBody
    @RequestMapping("/queryLog")
    public CommonResponse<Object> queryLogs(@RequestParam String queryCondition) {
        QueryServiceLogVo query = JacksonUtil.parseObject(queryCondition, QueryServiceLogVo.class);
        /*查询不同类型的日志*/
        if (query.getType().equals(ServiceLogTypeEnum.INSTRUCTION_JUDGE.getType())) {
            Page<TelemetryInstructionBO> page = query.getTelemeInsLogPage();
            //查询指令类型日志
            IPage<TelemetryInstructionBO> telemetryInstructionList = telemetryPlanInstructionLogService.queryTelInsLog(page, query);
            return CommonResponse.success(telemetryInstructionList);
        } else if (query.getType().equals(ServiceLogTypeEnum.INFORMATION_DING_TALK_PUSH.getType())) {
            //查询钉钉发发送日志
            Page<SDingTalkLog> page = query.getDingTalkLogPage();
            IPage<SDingTalkLog> dingTalkLogList = dingTalkLogService.queryDingTalkLog(page, query);
            return CommonResponse.success(dingTalkLogList);
        } else if (query.getType().equals(ServiceLogTypeEnum.TASK_CARETAKER.getType())) {
            Page<SCaretakerLogBO> page = query.getCaretakerLogPage();
            //查询值班日志
            IPage<SCaretakerLogBO> caretakerLogList = caretakerLogService.queryCareTakerLog(page, query);
            return CommonResponse.success(caretakerLogList);
        } else {
            //查询普通日志
            Page<SServiceLogBO> page = query.getServiceLogPage();
            IPage<SServiceLogBO> serviceLogList = serviceLogService.queryLogByCondition(page, query);
            return CommonResponse.success(serviceLogList);
        }
    }

    public static void main(String[] args) {
        QueryServiceLogVo q = new QueryServiceLogVo();
        Page<TelemetryInstructionBO> page = new Page<>();
        q.setType(901);
        q.setSatelliteId(2L);
        q.setInstructionId(1386145809573085184L);
        page.setCurrent(1);
        page.setSize(10);
        q.setTelemeInsLogPage(page);
        System.out.println(JacksonUtil.toJsonString(q));


    }
}
