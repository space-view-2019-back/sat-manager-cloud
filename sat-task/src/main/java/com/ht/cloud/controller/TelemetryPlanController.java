package com.ht.cloud.controller;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.apache.commons.lang3.ObjectUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.constant.GlobalConstant;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.entity.SCaretakerPlanManaage;
import com.ht.cloud.entity.SScheduleJob;
import com.ht.cloud.entity.SUser;
import com.ht.cloud.enums.PlanTypeEnum;
import com.ht.cloud.enums.UpdateFlagEnum;
import com.ht.cloud.service.IBFrameDataService;
import com.ht.cloud.service.IBTelemetryPlanService;
import com.ht.cloud.service.IRTelemetryPlanInstructionService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.ISCaretakerLogService;
import com.ht.cloud.service.ISCaretakerPlanManaageService;
import com.ht.cloud.service.ISDingTalkLogService;
import com.ht.cloud.service.ISScheduleJobService;
import com.ht.cloud.service.ISUserService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.vo.TelemetryPlanVo;

/**
 * 测控计划Controller
 */

@Controller
@RequestMapping("/telemetryPlan")
public class TelemetryPlanController {
    @Autowired
    private IBTelemetryPlanService telemetryPlanService;

    @Autowired
    private ISScheduleJobService scheduleJobService;

    @Autowired
    private IRTelemetryPlanInstructionService planInstructionService;

    @Autowired
    private ISUserService userService;

    @Autowired
    private ISDingTalkLogService dingTalkLogService;

    @Autowired
    private IBFrameDataService frameDataService;
    
    @Autowired
    private ISCaretakerPlanManaageService caretakerPlanManaageService;
    

    @Autowired
    private ISCaretakerLogService caretakerLogService;
    
    @Autowired
    private IRedisService redisService;
    
    /**
     * 获取最新的遥测计划
     * @param vo  查询条件
     * 	{</br>
		    "satelliteId": 1, 	//卫星ID</br>
		    "timeRange": [		//圈次计划结束时间范围</br>
		        "2021-05-06 09:36:03", </br>
		        "2021-05-06 11:55:30"</br>
		    ],</br>
		    "page": {</br>
			    "size": 50, 		//每页显示条数</br>
			    "total": 1, 		//总数</br>
			    "current": 1		//当前页</br>
			}</br>
		}</br>
     * @return 遥测计划列表
     */
    @ResponseBody
    @RequestMapping("/getTelemetryPlans")
    public CommonResponse<Object> getTelemetryPlans(@RequestBody TelemetryPlanVo vo) {
        Page<BTelemetryPlan> page = vo.getPage();
        Long satelliteId = vo.getSatelliteId();
        LocalDateTime[] timeRange = vo.getTimeRange();

        LambdaQueryWrapper<BTelemetryPlan> query = Wrappers.lambdaQuery();
        /* 筛选卫星 */
        query.eq(ObjectUtils.isNotEmpty(satelliteId), BTelemetryPlan::getSatelliteId, satelliteId);
        
        // 未过境圈次
        query.ge(BTelemetryPlan::getScheduledEndTime, LocalDateTime.now());
        
        // 根据圈次计划结束时间筛选
        query.between(BTelemetryPlan::getScheduledEndTime, timeRange[0], timeRange[1]);
		
        /* 按开始时间排序 */
        query.orderByAsc(BTelemetryPlan::getScheduledStartTime);

        IPage<BTelemetryPlan> telemetryPlanIPage = telemetryPlanService.listWithSatellitePaging(page, query);

        /* 获取值班人员名称 */
        Map<Long, SUser> idUserMap =  userService.getUserByRoleId(GlobalConstant.MAINTAIN_ROLE_ID)
                .stream().collect(Collectors.toMap(SUser::getId, e -> e));
        /* 获取圈次详情 */
        List<BTelemetryPlan> telemetryPlanList = telemetryPlanIPage.getRecords();
        telemetryPlanList.forEach(telemetryPlan->{
        	/* 设置值班人员信息 */
            if (ObjectUtils.isNotEmpty(telemetryPlan.getCaretakerUserId())) {
                telemetryPlan.setCaretakerUser(idUserMap.get(telemetryPlan.getCaretakerUserId()));
            }
        });
        telemetryPlanIPage.setRecords(telemetryPlanList);
        return CommonResponse.success(telemetryPlanIPage);
    }

    /**
     * 根据遥测计划ID获取遥测计划
     */
    @ResponseBody
    @RequestMapping("/getTelemetryPlanById")
    public CommonResponse<BTelemetryPlan> getTelemetryPlanById(Long planId) {
        BTelemetryPlan plan = telemetryPlanService.getById(planId);
        return CommonResponse.success(plan);
    }

    /**
     * 创建或更新测控圈次
     */
    @ResponseBody
    @RequestMapping("/saveOrUpdatePlan")
    public CommonResponse<Object> saveOrUpdatePlan(@RequestParam("telemetryPlan") String telemetryPlanJson) {
        BTelemetryPlan plan = JSON.parseObject(telemetryPlanJson, BTelemetryPlan.class);
        Long satelliteId = plan.getSatelliteId();
        BSatellite satellite = JacksonUtil.parseObject(redisService.hGet(RedisGlobalConstant.HASH_SMC_TELEMETRY_BSATELLITE, satelliteId.toString()).toString(),
                BSatellite.class);
        // 设置圈次名称
        String enName = satellite.getEnName().toUpperCase();
        plan.setCode(enName + "_" + DateUtil.format(plan.getScheduledStartTime(), "yyMMddHHmm"));
        // 设置更新时间（例如：SUSAT1_2010156777）
        plan.setUpdateTime(DateUtil.nowWithoutMillisecond());
        
        // 若为更新圈次则删除其原有quartz任务
        Long id = plan.getId();
        if (id != null) {
            this.removeScheduleJobByPlanId(id);
        }
        Boolean isAutoAdd = plan.getIsAutoAdd();
        if (isAutoAdd == null) {
            plan.setIsAutoAdd(false);
        }

        if(ObjectUtils.isNotEmpty(plan.getCaretakerUserId())) {
        	//先找出所有运管人员
      		List<SUser> userList = userService.getUserByRoleId(GlobalConstant.MAINTAIN_ROLE_ID);
      		List<Long> idList = userList.stream().map(SUser::getId).collect(Collectors.toList());
      	    //错误运管人员ID
      		if(!idList.contains(plan.getCaretakerUserId())) {
      	    	return CommonResponse.validateError(String.format("运管人员[%]不存在！",plan.getCaretakerUserId()));
      	    }
        }
      		
        // 更新或新建圈次
        telemetryPlanService.saveOrUpdate(plan);
        // 新建对应圈次quartz任务
        SScheduleJob tempScheduleJob = new SScheduleJob();
        LocalDateTime startTime = plan.getScheduledStartTime();
        startTime = startTime.minusMinutes(GlobalConstant.MIN_AHEAD_OF_SCHEDULE);
        tempScheduleJob.setJobName(satellite.getCnName() + "入境提示消息" + startTime);
        tempScheduleJob.setCronExpression(DateUtil.toCorn(startTime));
        tempScheduleJob.setBeanName("quartzJob");
        tempScheduleJob.setMethodName("sendTelemetryPlanToDingTalk");
        tempScheduleJob.setStatus(1);
        tempScheduleJob.setDeleteFlag(0);
        tempScheduleJob.setInvokeParam("{\"id\":" + plan.getId() + "}");
        scheduleJobService.add(tempScheduleJob);
        
        //手动指定运管人员
        if(ObjectUtils.isNotEmpty(plan.getCaretakerUserId())
        		&& UpdateFlagEnum.UPDATE.getCode().equals(plan.getFlag())) {
        	SCaretakerPlanManaage ety = new SCaretakerPlanManaage();
        	ety.setCaretakerUserId(plan.getCaretakerUserId());
        	ety.setPlanType(PlanTypeEnum.TELEMETRY_PLAN.getType());
        	ety.setPlanId(plan.getId());
        	ety.setSatelliteId(plan.getSatelliteId());
        	caretakerPlanManaageService.manuallyAssignToCaretakerUser(ety);
        }
        return CommonResponse.success();
    }

    /**
     * 批量创建测控圈次
     */
    @ResponseBody
    @RequestMapping("/saveBatch")
    public CommonResponse<Object> saveBatch(String telemetryPlans) {
    	//先找出所有运管人员
  		List<SUser> userList = userService.getUserByRoleId(GlobalConstant.MAINTAIN_ROLE_ID);
  		List<Long> idList = userList.stream().map(SUser::getId).collect(Collectors.toList());
    	
        /* json转List */
        List<BTelemetryPlan> telemetryPlanList = JSONObject.parseArray(telemetryPlans, BTelemetryPlan.class);
       
        for (BTelemetryPlan item : telemetryPlanList) {
            /* 批量入库 */
            // 1. 清空id
            item.setId(null);
            //错误运管人员ID
            if(ObjectUtils.isNotEmpty(item.getCaretakerUserId())
            		&& !idList.contains(item.getCaretakerUserId())) {
            	continue;
            }
            // 2. 设置当前时间为更新时间
            LocalDateTime now = LocalDateTime.now();
            now = DateUtil.parseLocalDateTime(DateUtil.formatLocalDateTime(now));
            item.setUpdateTime(now);
            // 3. 设置圈次代号 卫星英文名_过境日期
            BSatellite satellite = JacksonUtil.parseObject(redisService.hGet(RedisGlobalConstant.HASH_SMC_TELEMETRY_BSATELLITE, item.getSatelliteId().toString()).toString(),
                    BSatellite.class);
            String enName = satellite.getEnName().toUpperCase();
            LocalDateTime startTime = item.getScheduledStartTime();
            item.setCode(enName + "_" + DateUtil.format(startTime, "yyMMddHHmm"));
            // 4. 设置is_auto_add 为 false
            item.setIsAutoAdd(false);
            telemetryPlanService.save(item);

            /* 新建对应圈次quartz任务 */
            SScheduleJob tempScheduleJob = new SScheduleJob();
            startTime = item.getScheduledStartTime();
            startTime = startTime.minusMinutes(GlobalConstant.MIN_AHEAD_OF_SCHEDULE);
            tempScheduleJob.setJobName(satellite.getCnName() + "入境提示消息" + startTime);
            tempScheduleJob.setCronExpression(DateUtil.toCorn(startTime));
            tempScheduleJob.setBeanName("quartzJob");
            tempScheduleJob.setMethodName("sendTelemetryPlanToDingTalk");
            tempScheduleJob.setStatus(1);
            tempScheduleJob.setDeleteFlag(0);
            tempScheduleJob.setInvokeParam("{\"id\":" + item.getId() + "}");
            scheduleJobService.add(tempScheduleJob);
		}
        return CommonResponse.success();
    }

    /**
     * 删除圈次计划
     */
    @ResponseBody
    @RequestMapping("/remove")
    public CommonResponse<Object> remove(Long id) {
        if (id == null) {
        	return CommonResponse.validateError("传入的测控圈次id不能为空!");
        }
        /* 删除对应plan */
        telemetryPlanService.removeById(id);
        /* 删除对应的quartz任务 */
        this.removeScheduleJobByPlanId(id);
        /* 删除对应圈次值班日志 */
//        planLogService.lambdaUpdate()
//                .eq(SPlanLog::getPlanType, PlanTypeEnum.TELEMETRY_PLAN.getType())
//                .eq(SPlanLog::getPlanId, id)
//                .remove();
        return CommonResponse.success();
    }

    /**
     * 添加或修改圈次描述
     */
    @ResponseBody
    @RequestMapping("/saveOrUpdatePlanDescription")
    public CommonResponse<Object> saveOrUpdatePlanDescription(BTelemetryPlan plan) {
        Long id = plan.getId();
        if (id == null) {
            return CommonResponse.validateError("测控圈次ID不能为空！");
        }
        String description = plan.getDescription();

        telemetryPlanService.lambdaUpdate()
                .set(BTelemetryPlan::getDescription, description)
                .eq(BTelemetryPlan::getId, id).update();

        return CommonResponse.success();
    }

    /**
     * 通过telemetryPlanId获取对应的ScheduleJob
     */
    private void removeScheduleJobByPlanId(Long telemetryPlanId) {
        SScheduleJob scheduleJob = this.getScheduleJobByPlanId(telemetryPlanId);
        if (scheduleJob != null) {
            scheduleJobService.delete(scheduleJob.getId());
        }
    }

    /**
     * 通过telemetryPlanId获取对应的ScheduleJob
     */
    private SScheduleJob getScheduleJobByPlanId(Long telemetryPlanId) {
        return scheduleJobService.lambdaQuery()
                .eq(SScheduleJob::getMethodName, "sendTelemetryPlanToDingTalk")
                .eq(SScheduleJob::getInvokeParam, "{\"id\":" + telemetryPlanId + "}").one();
    }
}
