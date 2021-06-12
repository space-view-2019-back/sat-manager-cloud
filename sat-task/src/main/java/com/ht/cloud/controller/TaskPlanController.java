package com.ht.cloud.controller;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;

import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;

import com.alibaba.nacos.client.naming.utils.CollectionUtils;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.entity.BDataTransmissionTask;
import com.ht.cloud.entity.BInstruction;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.entity.RTelemetryPlanInstruction;
import com.ht.cloud.entity.SScheduleJob;
import com.ht.cloud.enums.DataTransmissionTypeEnum;
import com.ht.cloud.enums.InstructionStatusEnum;
import com.ht.cloud.enums.InstructionTypeEnum;
import com.ht.cloud.enums.TaskInsTypeEnum;
import com.ht.cloud.enums.TaskStatusEnum;
import com.ht.cloud.enums.TaskTypeEnum;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.service.IBDataTransmissionTaskService;
import com.ht.cloud.service.IBInstructionService;
import com.ht.cloud.service.IBStationService;
import com.ht.cloud.service.IBTelemetryPlanService;
import com.ht.cloud.service.IRTelemetryPlanInstructionService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.ISScheduleJobService;
import com.ht.cloud.service.feign.SatInstructionFeignService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.vo.QueryTelemetryPlanVo;
import com.ht.cloud.vo.StationDetailInfoVo;
import com.ht.cloud.vo.TaskPlanCustomBlockVo;
import com.ht.cloud.vo.TaskPlanDetailVo;
import com.ht.cloud.vo.TaskPlanVo;

import cn.hutool.core.util.ArrayUtil;
import lombok.extern.slf4j.Slf4j;

/**
 * @program: sat_manager
 * @description:
 * @author: JiachengLai
 * @create: 2020-06-29
 **/

@Slf4j
@RestController
@RequestMapping("/taskPlan")
public class TaskPlanController {
    @Autowired
    private IBTelemetryPlanService telemetryPlanService;
    @Autowired
    private IBDataTransmissionTaskService dataTransmissionTaskService;
    @Autowired
    private IBStationService stationService;
    @Autowired
    private IRTelemetryPlanInstructionService telemetryPlanInstructionService;
    @Resource
    private IRedisService redisService;
    @Autowired
    private IBInstructionService instructionService;
    @Autowired
    private SatInstructionFeignService satInstructionFeignService;
    @Autowired
    private ISScheduleJobService scheduleJobService;

    /**
     * 添加数传,测控任务
     *
     * @param taskPlanList 信息体
     * @return 返回是否添加成功
     */
    @ResponseBody
    @RequestMapping(value = "/saveBatch", method = RequestMethod.POST)
    public CommonResponse<Object> saveBatch(HttpServletRequest request, @RequestBody LinkedList<TaskPlanVo> taskPlanList) {

        if (CollectionUtils.isEmpty(taskPlanList)) {
            return CommonResponse.error("任务规划列表不能为空！！");
        }
        Map<Integer, TaskPlanVo> checkTaskPlanMap = new HashMap<>();
        // 从缓存中拿取所有的卫星缓存
        Map<Object, Object> satelliteMap = redisService.hGetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_BSATELLITE);
        StringBuffer info = new StringBuffer();
        //当前登录用户
        for (int index = 0; index < taskPlanList.size(); index++) {
            TaskPlanVo taskPlan = taskPlanList.get(index);
            if (ObjectUtils.isNotEmpty(taskPlan.getTelemetryPlanInfo())
                    && ObjectUtils.isNotEmpty(taskPlan.getTelemetryPlanInfo().getRandom())) {
                TaskPlanVo check = checkTaskPlanMap.put(taskPlan.getTelemetryPlanInfo().getRandom(), taskPlan);
                taskPlan.setTelemetryPlanInfo(check);
                taskPlanList.remove(check);
            } else {
                checkTaskPlanMap.put(taskPlan.getRandom(), taskPlan);
            }
        }

        Long curUserId = 1L;
        CountDownLatch latch = new CountDownLatch(taskPlanList.size());
        /*校验参数准确性*/
        for (int index = 0; index < taskPlanList.size(); index++) {
            TaskPlanVo taskPlan = taskPlanList.get(index);
            final int fIndex = index + 1;
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                try {
                    Object satelliteObj = satelliteMap.get(String.valueOf(taskPlan.getSatelliteId()));
                    if (null == satelliteObj) {
                        info.append(String.format("序号：%s , 卫星ID错误【%s】\r\n", fIndex, taskPlan.getSatelliteId()));
                        return;
                    }
                    TaskTypeEnum taskTypeEnum = TaskTypeEnum.getEnumByType(taskPlan.getTaskType());
                    if (null == taskTypeEnum) {
                        info.append(String.format("序号：%s , 任务类型不匹配【%s】\r\n", fIndex, taskPlan.getTaskType()));
                        return;
                    }
                    List<StationDetailInfoVo> stationDetailList = stationService.getStationDetailInfo(taskPlan.getStationId());
                    HashSet<String> functions = new HashSet<>();
                    stationDetailList.forEach(detail -> {
                        functions.addAll(Arrays.asList(detail.getFunction().split("\\|")));
                    });
                    if (!functions.contains(taskTypeEnum.getDesc())) {
                        info.append(String.format("序号：%s , 当前地面不支持【%s】\r\n", fIndex, taskTypeEnum.getDesc()));
                        return;
                    }
                    BSatellite satellite = JacksonUtil.parseObject(satelliteObj.toString(), BSatellite.class);
                    switch (taskTypeEnum) {
                        case DATA_TRANSMISSION_TASK:
                            if (null == taskPlan.getTemplateId()) {
                                info.append(String.format("序号：%s , 模板指令ID不能为空\n", fIndex, taskTypeEnum.getDesc()));
                                return;
                            }
                            String msg = saveDataTransmission(taskPlan, satellite, stationDetailList.get(0), curUserId);
                            if (StringUtils.isNotBlank(msg)) {
                                info.append(String.format("序号：%s , %s", fIndex, msg));
                            }
                            break;
                        case TELEMETRY_PLAN:
                            saveTelemetryPlan(taskPlan, satellite, stationDetailList.get(0), curUserId);
                            break;
                        default:
                            break;
                    }
                } catch (Exception e) {
                    log.error(e.getMessage(), e);
                } finally {
                    latch.countDown();
                }
            });
        }
        try {
            latch.await();
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
        if (info.length() == 0) {
            return CommonResponse.success();
        }
        return CommonResponse.error(info.toString());
    }


    /**
     * 查询数传,测控任务列表
     *
     * @param queryCondition 信息体
     * @return 返回是否添加成功
     */
    @ResponseBody
    @RequestMapping(value = "/list", method = RequestMethod.POST)
    public CommonResponse<Object> list(@RequestParam String queryCondition) {
        QueryTelemetryPlanVo query = JacksonUtil.parseObject(queryCondition, QueryTelemetryPlanVo.class);
        List<Object> dataList = new ArrayList<>();
        CountDownLatch countDownLatch = new CountDownLatch(null == query.getMissionType() ? 2 : 1);
        if (null == query.getMissionType() || TaskTypeEnum.DATA_TRANSMISSION_TASK.getType().equals(query.getMissionType())) {
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                LambdaQueryWrapper<BDataTransmissionTask> queryWrapper = Wrappers.lambdaQuery();
                queryWrapper
                    .between(null != query.getEndTime(), BDataTransmissionTask::getScheduledStartTime,
                        query.getStartTime(), query.getEndTime())
                    .eq(null != query.getSatelliteId(), BDataTransmissionTask::getSatelliteId, query.getSatelliteId())
                    .in(ArrayUtil.isNotEmpty(query.getSatIds()), BDataTransmissionTask::getSatelliteId, query.getSatIds())
                    .eq(null != query.getStationId(), BDataTransmissionTask::getStationId, query.getStationId());
                if(null == query.getIsPass()) {
                    dataTransmissionTaskService.queryDataTelemetryPlanPass(queryWrapper).forEach(item -> {
                        dataList.add(item);
                    });
                    dataTransmissionTaskService.queryDataTelemetryPlan(queryWrapper).forEach(item -> {
                        dataList.add(item);
                    });
                }else {
                    if (query.getIsPass()) {
                        dataTransmissionTaskService.queryDataTelemetryPlanPass(queryWrapper).forEach(item -> {
                            dataList.add(item);
                        });
                    } else {
                        dataTransmissionTaskService.queryDataTelemetryPlan(queryWrapper).forEach(item -> {
                            dataList.add(item);
                        });
                    }
                }
                countDownLatch.countDown();
            });
        }
        if (null == query.getMissionType() || TaskTypeEnum.TELEMETRY_PLAN.getType().equals(query.getMissionType())) {
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                LambdaQueryWrapper<BTelemetryPlan> queryWrapper = Wrappers.lambdaQuery();
                queryWrapper
                    .between(null != query.getEndTime(), BTelemetryPlan::getScheduledStartTime, query.getStartTime(),
                        query.getEndTime())
                    .eq(null != query.getSatelliteId(), BTelemetryPlan::getSatelliteId, query.getSatelliteId())
                    .eq(null != query.getStationId(), BTelemetryPlan::getStationId, query.getStationId())
                    .in(ArrayUtil.isNotEmpty(query.getSatIds()), BTelemetryPlan::getSatelliteId, query.getSatIds());
                if(null != query.getIsPass()) {
                    if (query.getIsPass()) {
                        queryWrapper.isNotNull(BTelemetryPlan::getActualEndTime);
                    } else {
                        queryWrapper.isNull(BTelemetryPlan::getActualStartTime);
                    }
                }
                queryWrapper.orderByDesc(BTelemetryPlan::getScheduledStartTime);
                telemetryPlanService.queryTelemetryPlan(queryWrapper).forEach(item -> {
                    dataList.add(item);
                });
                countDownLatch.countDown();
            });
        }
        try {
            countDownLatch.await();
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
        return CommonResponse.success(dataList);
    }
    
    
    /**
     * 查询数传,测控任务列表
     *
     * @param queryCondition 信息体
     * @return 返回是否添加成功
     */
    @ResponseBody
    @RequestMapping(value = "/listPage", method = RequestMethod.POST)
    public CommonResponse<Object> listPage(@RequestParam String queryCondition) {
        QueryTelemetryPlanVo query = JacksonUtil.parseObject(queryCondition, QueryTelemetryPlanVo.class);
        List<Object> dataList = new ArrayList<>();
        if (TaskTypeEnum.DATA_TRANSMISSION_TASK.getType().equals(query.getMissionType())) {
            Page<BTelemetryPlan> page = query.getPage();
            if (null == page) {
                page = new Page<>();
            }
            Page<BDataTransmissionTask> queryPage = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
            LambdaQueryWrapper<BDataTransmissionTask> queryWrapper = Wrappers.lambdaQuery();
            queryWrapper
                .between(null != query.getEndTime(), BDataTransmissionTask::getScheduledStartTime, query.getStartTime(),
                    query.getEndTime())
                .eq(null != query.getSatelliteId(), BDataTransmissionTask::getSatelliteId, query.getSatelliteId())
                .eq(null != query.getStationId(), BDataTransmissionTask::getStationId, query.getStationId())
                .orderByDesc(BDataTransmissionTask::getScheduledStartTime);
            return CommonResponse
                .success(dataTransmissionTaskService.queryDataTelemetryPlanPaging(queryPage, queryWrapper));
        }
        if (TaskTypeEnum.TELEMETRY_PLAN.getType().equals(query.getMissionType())) {
            Page<BTelemetryPlan> page = query.getPage();
            if(null == page) {
                page = new Page<>();
            }
            LambdaQueryWrapper<BTelemetryPlan> queryWrapper = Wrappers.lambdaQuery();
            queryWrapper
                .between(null != query.getEndTime(), BTelemetryPlan::getScheduledStartTime, query.getStartTime(),
                    query.getEndTime())
                .eq(null != query.getSatelliteId(), BTelemetryPlan::getSatelliteId, query.getSatelliteId())
                .eq(null != query.getStationId(), BTelemetryPlan::getStationId, query.getStationId())
                .orderByDesc(BTelemetryPlan::getScheduledStartTime);
            return CommonResponse.success(telemetryPlanService.listWithSatellitePaging(page, queryWrapper));
        }
        return CommonResponse.success(dataList);
    }

    /**
     * 取消数传,测控任务
     *
     * @param taskPlanList 信息体
     * @return 返回是否添加成功
     */
    @ResponseBody
    @RequestMapping("/cancel")
    public CommonResponse<Object> cancel(HttpServletRequest request, @RequestBody LinkedList<TaskPlanVo> taskPlanList) {
        if (CollectionUtils.isEmpty(taskPlanList)) {
            return CommonResponse.error("取消任务列表不能为空！！");
        }
        /*校验参数准确性*/
        for (int index = 0; index < taskPlanList.size(); index++) {
            TaskPlanVo taskPlan = taskPlanList.get(index);
            try {
                TaskTypeEnum taskTypeEnum = TaskTypeEnum.getEnumByType(taskPlan.getTaskType());
                switch (taskTypeEnum) {
                    case DATA_TRANSMISSION_TASK:
                        cancelDataTransmission(taskPlan);
                        break;
                    case TELEMETRY_PLAN:
                        cancelTelemetryPlan(taskPlan);
                        break;
                    default:
                        break;
                }
            } catch (Exception e) {
                log.error(e.getMessage(), e);
            }
        }
        return CommonResponse.success();
    }

    private void cancelTelemetryPlan(TaskPlanVo taskPlan) {
        BTelemetryPlan telemetryPlan = telemetryPlanService.lambdaQuery().eq(BTelemetryPlan::getId, taskPlan).one();
        if (null != telemetryPlan) {
            telemetryPlanService.lambdaUpdate().eq(BTelemetryPlan::getId, taskPlan).set(BTelemetryPlan::getStatus, TaskStatusEnum.CANCEL.getStatus()).update();
            /* 取消对应的quartz任务 */
            this.removeScheduleJobByPlanId(taskPlan.getId());
            /* 取消对应的数传任务 */
            dataTransmissionTaskService.lambdaUpdate().eq(BDataTransmissionTask::getScheduledPlanId, taskPlan.getId())
                    .set(BDataTransmissionTask::getStatus, TaskStatusEnum.CANCEL.getStatus()).update();
        }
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
    private void saveScheduleJob(BTelemetryPlan ety,BSatellite satellite) {
        // 新建对应圈次quartz任务
           SScheduleJob tempScheduleJob = new SScheduleJob();
           LocalDateTime startTime = ety.getScheduledStartTime();
           startTime = startTime.minusMinutes(SystemGlobalConstant.MIN_AHEAD_OF_SCHEDULE);
           tempScheduleJob.setJobName(satellite.getCnName() + "入境提示消息" + startTime);
           tempScheduleJob.setCronExpression(DateUtil.toCorn(startTime));
           tempScheduleJob.setBeanName("quartzJob");
           tempScheduleJob.setMethodName("sendTelemetryPlanToDingTalk");
           tempScheduleJob.setStatus(1);
           tempScheduleJob.setDeleteFlag(0);
           tempScheduleJob.setInvokeParam("{\"id\":" + ety.getId() + "}");
           scheduleJobService.add(tempScheduleJob);
       
    }

    /**
     * 通过telemetryPlanId获取对应的ScheduleJob
     */
    private SScheduleJob getScheduleJobByPlanId(Long telemetryPlanId) {
        return scheduleJobService.lambdaQuery()
                .eq(SScheduleJob::getMethodName, "sendTelemetryPlanToDingTalk")
                .eq(SScheduleJob::getInvokeParam, "{\"id\":" + telemetryPlanId + "}").one();
    }

    /**
     * 取消数传任务
     *
     * @param taskPlan 任务对象
     */
    private void cancelDataTransmission(TaskPlanVo taskPlan) {
        dataTransmissionTaskService.lambdaUpdate().eq(BDataTransmissionTask::getId, taskPlan.getId())
                .set(BDataTransmissionTask::getStatus, TaskStatusEnum.CANCEL.getStatus()).update();
    }

    private String saveDataTransmission(TaskPlanVo taskPlan, BSatellite satellite, StationDetailInfoVo stationDetailInfoVo, Long curUserId) {
        BDataTransmissionTask ety = new BDataTransmissionTask();
        BeanUtils.copyProperties(taskPlan, ety);
        ety.setStationId(stationDetailInfoVo.getId());
        ety.setCode(getCode(satellite.getEnName(), ety.getScheduledStartTime()));
        ety.setSatelliteId(satellite.getId());
        String startTime = DateUtil.formatByDefault(ety.getScheduledStartTime()),
                endTime = DateUtil.formatByDefault(ety.getScheduledEndTime());
        //指令数据库获取
        Map<String, Object> paramMap = new HashMap<>();
        paramMap.put("satelliteId", satellite.getId());
        paramMap.put("templateId", taskPlan.getTemplateId());
        paramMap.put("configMap", taskPlan.getTemplateConfig());
        paramMap.put("startTime", startTime);
        paramMap.put("endTime", endTime);
        ety.setTemplateConfig(JacksonUtil.toJsonString(taskPlan.getTemplateConfig()));
        
		 try {
			 CommonResponse<String> generateRet= satInstructionFeignService.generateInstructionBlock(paramMap);
				if(!generateRet.isStatus()) {
					return generateRet.getMsg();
				}
				ety.setDataBlock(generateRet.getInfo());
		 }catch (Exception e) {
			log.error(e.getMessage(),e);
			return "指令模板错误！！！";
		}
        ety.setReceiveStatus(1); // 默认为未接收
        //校验圈次ID
        BTelemetryPlan checkPlan = null;
        if (null != taskPlan.getTelemetryPlanInfo().getId()) {
            checkPlan = telemetryPlanService.lambdaQuery().eq(BTelemetryPlan::getId, taskPlan.getTelemetryPlanInfo().getId()).one();
        } else {
            //关联圈次，入库
            checkPlan = saveTelemetryPlan(taskPlan.getTelemetryPlanInfo(), satellite, stationDetailInfoVo, curUserId);
        }
        if (null == checkPlan) {
            return "圈次ID错误";
        }
        ety.setScheduledPlanId(checkPlan.getId());
        dataTransmissionTaskService.saveOrUpdate(ety);
        
        DataTransmissionTypeEnum typeEnum = DataTransmissionTypeEnum.getEnumByType(taskPlan.getMode());

        RTelemetryPlanInstruction planInstruction = new RTelemetryPlanInstruction();
        planInstruction.setInstructionType(InstructionTypeEnum.PROGRAM_CONTROL_INSTRUCTION_BLOCK.getType());
        String descFormat = "程控指令块(%s数传-%s,起始时间：%s)";

        String description = String.format(descFormat, typeEnum.getDescription(), stationDetailInfoVo.getName(), startTime);
        telemetryPlanInstructionService.lambdaUpdate()
        .eq(RTelemetryPlanInstruction::getTaskType, TaskTypeEnum.DATA_TRANSMISSION_TASK.getType())
        .eq(RTelemetryPlanInstruction::getTelemetryPlanId, ety.getScheduledPlanId()).remove();

        /* 读取出圈次所有指令并排序 */
        Integer insCount = telemetryPlanInstructionService.lambdaQuery()
                .eq(RTelemetryPlanInstruction::getTelemetryPlanId, ety.getScheduledPlanId()).count();
        //数传的数据快放在后面
        planInstruction =  generateTelemetryPlanInstruction(description, ety.getDataBlock(),
            4,TaskTypeEnum.DATA_TRANSMISSION_TASK,insCount + 1,null, ety.getScheduledPlanId(), ety.getId(), curUserId, satellite.getId());
        /* 删除原指令并插入新指令 */
        telemetryPlanInstructionService.save(planInstruction);
        return StringUtils.EMPTY;
    }


    /**
     * 获取圈次名称
     *
     * @param enName 卫星英文名
     * @param time   时间
     * @return
     */
    private String getCode(String enName, LocalDateTime time) {
        return enName.toUpperCase() + "_" + DateUtil.format(time, "yyMMddHHmm");
    }

    private BTelemetryPlan saveTelemetryPlan(TaskPlanVo taskPlan, BSatellite satellite, StationDetailInfoVo stationDetailInfoVo, Long curUserId) {
        // 设置圈次名称
        BTelemetryPlan ety = new BTelemetryPlan();
        BeanUtils.copyProperties(taskPlan, ety);
        ety.setUpdateTime(DateUtil.nowWithoutMillisecond());
        ety.setIsAutoAdd(false);
        // 设置圈次名称
        ety.setCode(getCode(satellite.getEnName(), taskPlan.getScheduledStartTime()));
        ety.setStation(stationDetailInfoVo.getName());
        telemetryPlanService.saveOrUpdate(ety);
        
        removeScheduleJobByPlanId(ety.getId());
        saveScheduleJob(ety, satellite);
        
        telemetryPlanInstructionService.lambdaUpdate()
            .eq(RTelemetryPlanInstruction::getTaskType, TaskTypeEnum.TELEMETRY_PLAN.getType())
            .eq(RTelemetryPlanInstruction::getTelemetryPlanId, ety.getId()).remove();
        Integer sortIndex = 1;
        List<RTelemetryPlanInstruction> telInsList = new ArrayList<>();
        for(TaskPlanDetailVo detail : taskPlan.getDetailList()) {
           TaskInsTypeEnum typeEnum =  TaskInsTypeEnum.getEnum(detail.getInsType());
            switch (typeEnum) {
                case INS_FORMAT:
                    saveInsFormatRTelemetryPlanInfo(telInsList, detail, ety, curUserId, taskPlan.getSatelliteId(), sortIndex);
                    break;
                case CUSTOM:
                    saveCustomRTelemetryPlanInfo(telInsList, detail, ety, curUserId, taskPlan.getSatelliteId(), sortIndex);
                    break;
                default:
                    break;
            }
            sortIndex += 1;
        }
        telemetryPlanInstructionService.saveBatch(telInsList);
        return ety;
    }
    
    private void saveCustomRTelemetryPlanInfo(List<RTelemetryPlanInstruction> telInsList, TaskPlanDetailVo detail,
        BTelemetryPlan ety, Long curUserId, Long satelliteId,Integer sortIndex) {
      //如果包含指令
        if (null !=  detail.getDataBlock()) {
            TaskPlanCustomBlockVo customBlock = detail.getDataBlock();
            telInsList.add(generateTelemetryPlanInstruction(customBlock.getContent(), customBlock.getDescription(),
                3,TaskTypeEnum.TELEMETRY_PLAN,sortIndex + 1,null, ety.getId(), ety.getId(), curUserId, satelliteId));
        }
    }
    
    private RTelemetryPlanInstruction generateTelemetryPlanInstruction(String content,String description, Integer insType,
        TaskTypeEnum taskTypeEnum, Integer sort, Long insId, Long taskId, Long telemetryPlanId,Long curUserId,Long satelliteId) {
        RTelemetryPlanInstruction addTelPlanIns = new RTelemetryPlanInstruction();
        addTelPlanIns.setDescription(description);
        addTelPlanIns.setInstructionType(insType);
        addTelPlanIns.setInstructionId(insId);
        addTelPlanIns.setSendStatus(InstructionStatusEnum.HANDLE_WAITING.getStatus());
        addTelPlanIns.setTaskType(taskTypeEnum.getType());
        addTelPlanIns.setSendType(1);//1-自动上注
        addTelPlanIns.setSort(sort);
        addTelPlanIns.setTaskId(taskId);
        addTelPlanIns.setTelemetryPlanId(telemetryPlanId);
        addTelPlanIns.setInsertUserId(curUserId);
        addTelPlanIns.setInsertTime(LocalDateTime.now());
        //指令包装
        CommonResponse<String> generateRet = satInstructionFeignService.generateInstruction(satelliteId, content, addTelPlanIns.getInstructionType());
        if (generateRet.isStatus()) {
            addTelPlanIns.setContent(generateRet.getInfo());
        }
        return addTelPlanIns;
    }
    
    private void saveInsFormatRTelemetryPlanInfo(List<RTelemetryPlanInstruction> telInsList, TaskPlanDetailVo detail,
        BTelemetryPlan ety, Long curUserId, Long satelliteId,Integer sortIndex) {
        //如果包含指令
        if (null != detail.getInsId()) {
            BInstruction ins =  instructionService.lambdaQuery()
                .eq(BInstruction::getSatelliteId, satelliteId)
                .eq(BInstruction::getIsDisable, false)
                .eq(BInstruction::getId, detail.getInsId()).one();
            telInsList.add(generateTelemetryPlanInstruction(ins.getContent() ,ins.getName(),
                ins.getType(),TaskTypeEnum.TELEMETRY_PLAN,sortIndex + 1,ins.getId(), ety.getId(), ety.getId(), curUserId, satelliteId));
        }
    }
}
