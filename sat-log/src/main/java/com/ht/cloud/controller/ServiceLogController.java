package com.ht.cloud.controller;

import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.entity.*;
import com.ht.cloud.enums.ServiceLogTypeEnum;
import com.ht.cloud.service.*;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/serviceLog")
public class ServiceLogController {

    @Resource
    private IServiceLogService serviceLogService;
    @Autowired
    private ISDingTalkLogService dingTalkLogService;
    @Autowired
    private ISCaretakerLogService caretakerLogService;
    @Autowired
    private IBSatelliteService satelliteService;
    @Autowired
    private IBTelemetryPlanService telemetryPlanService;
    @Autowired
    private ISServiceLogTypeService logTypeService;
    @Autowired
    private ISUserService userService;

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
     * 查询日志记录
     *
     * @param queryCondition 查询条件封装
     * @return 查询日志结果
     */
    @RequestMapping("/queryLog")
    public CommonResponse<List<SServiceLog>> queryLog(String queryCondition) {
        ServiceLogVo query = JacksonUtil.parseObject(queryCondition, ServiceLogVo.class);
        if (null == query) {
            return CommonResponse.error("请提供查询参数");
        }
        //默认查一天
        if (ObjectUtils.isEmpty(query.getStartTime())) {
            query.setEndTime(LocalDateTime.now());
            query.setStartTime(query.getEndTime().minusDays(1));
        }
        List<SServiceLog> logs = serviceLogService.lambdaQuery().eq(SServiceLog::getType, query.getType()).between(SServiceLog::getInsertTime, query.getStartTime(), query.getEndTime()).list();
        List<SServiceLogType> userList = logTypeService.list();
        Map<String, SServiceLogType> logTypes = new HashMap<>();
        userList.forEach(logType -> {
            logTypes.put(String.valueOf(logType.getType()), logType);
        });
        for (SServiceLog log : logs) {
            if (null != log.getTypeInfo()) {
                /*获取typeInfo*/
                SServiceLogType logType = logTypes.get(String.valueOf(query.getType()));
                String tableName = logType.getBusinessTableName();
                Long id = log.getTypeInfo();
                JSONObject object = serviceLogService.queryObject(tableName, id);
                log.setTypeInfoObject(object);
            }
            /*获取卫星信息*/
            if (null != log.getSatelliteId()) {
                BSatellite satellite = satelliteService.lambdaQuery().eq(BSatellite::getId, log.getSatelliteId()).one();
                log.setSatellite(satellite);
            }
            /*获取操作人员信息*/
            if (null != log.getOperateUserId()) {
                SUser user = userService.lambdaQuery().eq(SUser::getId, log.getOperateUserId()).one();
                log.setUser(user);
            }
            /*获取圈次信息*/
            if (null != log.getTelemetryPlanId()) {
                BTelemetryPlan telemetryPlan = telemetryPlanService.lambdaQuery().eq(BTelemetryPlan::getId, log.getTelemetryPlanId()).one();
                log.setTelemetryPlan(telemetryPlan);
            }
        }
        return CommonResponse.success(logs);
    }
}
