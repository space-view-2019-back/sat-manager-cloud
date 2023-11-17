package com.ht.cloud.lifecycle;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ObjectUtil;
import com.dingtalk.api.response.OapiV2DepartmentListsubResponse;
import com.dingtalk.api.response.OapiV2UserListResponse;
import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.controller.WeatherController;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.model.bo.BWorkPlansBO;
import com.ht.cloud.model.bo.DingTalkMessage;
import com.ht.cloud.model.dto.user.FixResourceCodeDto;
import com.ht.cloud.model.entity.*;
import com.ht.cloud.model.enums.DingTalkLogEnum;
import com.ht.cloud.model.enums.hy.HuanYuApiEnum;
import com.ht.cloud.model.vo.hy.ReqWorkPlanVO;
import com.ht.cloud.model.vo.hy.ResultWorkPlanVO;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.*;
import com.taobao.api.ApiException;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * @program: sat_manager
 * @description:
 * @author: JiachengLai
 * @create: 2020-07-03
 **/
@Profile("!test")
@Slf4j
@Component
public class RunAtStart implements ApplicationRunner {

    @Autowired
    private IQuartzService taskService;

    @Autowired
    private IRedisService redisService;

    @Autowired
    private IBProviderService providerService;

    @Autowired
    private IDEnumerateService enumerateService;

    @Autowired
    private IBStationService stationService;

    @Autowired
    private IBSatelliteService satelliteService;

    @Autowired
    private IBTelemetryPlanService telemetryPlanService;

    @Autowired
    private IBDataTransmissionTaskService dataTransmissionTaskService;

    @Resource
    private IBProviderServiceNotifyService providerServiceNotifyService;

    @Resource
    private IBParamService paramService;

    @Autowired
    private IBCustomizedParamService customizedParamService;

    @Autowired
    private WeatherController weatherController;

    @Autowired
    private IBInstructionService instructionService;

    @Autowired
    private IBInstructionGroupService instructionGroupService;

    @Resource
    private ISMenuResourceService menuResourceService;

    @Resource
    private ISUserService userService;

    @Override
    public void run(ApplicationArguments args) {
//        this.runQuartzTask();
//        initStationProvider();
//        /*对应缓存写入内存*/
//        initReportParamIdMap();
//        initParamCodeMap();
//        refreshWeather();
//        fixResourceCode();
//
//        fixInsGroup();
    }

    private void fixResourceCode() {
        log.info("修复资源代号=》》》");
        List<FixResourceCodeDto> resourceCodeDtoList = menuResourceService.getFixResourceCodeList();
        if (CollectionUtil.isNotEmpty(resourceCodeDtoList)) {
            menuResourceService.updateResourceCode(resourceCodeDtoList);
            log.info("修复资源代号=》》》{}条", resourceCodeDtoList.size());
        }
    }

    private void initReportParamIdMap() {
        ServiceUtil.util.setParamDescMap(paramService.lambdaQuery().select(BParam::getId, BParam::getProcDesc).eq(BParam::getProcId, 77).list().stream()
                .filter(item -> StrUtil.isNotEmpty(item.getProcDesc())).collect(Collectors.toMap(BParam::getId, e -> paramInfoMap(e.getProcDesc()))));
    }

    private Map<Integer, String> paramInfoMap(String proDesc) {
        Map<Integer, String> retMap = new HashMap<>();
        StrUtil.split(proDesc.replaceAll(StrUtil.SPACE, StrUtil.EMPTY), "|").forEach(item -> {
            String[] itemInfo = item.split("-");
            if (itemInfo.length == 2) {
                try {
                    retMap.put(Integer.valueOf(itemInfo[0]), itemInfo[1]);
                } catch (Exception e) {
                    log.error("错误描述值{}", item);
                }
            }
        });
        return retMap;
    }

    public void fixInsGroup() {
        Map<Long, List<BInstruction>> satInsGroupMap = instructionService.lambdaQuery().isNull(BInstruction::getGroupId).list().stream().collect(Collectors.groupingBy(BInstruction::getSatelliteId));
        List<BInstructionGroup> addGroups = new ArrayList<>();
        satInsGroupMap.forEach((satId, satIns) -> {
            Map<String, List<BInstruction>> insGroupMap = satIns.stream().collect(Collectors.groupingBy(BInstruction::getCategory));
            insGroupMap.forEach((category, groupIns) -> {
                BInstructionGroup instructionGroup = new BInstructionGroup();
                String[] catInfos = category.split("_");
                instructionGroup.setCode(catInfos[0]);
                if (catInfos.length > 1) {
                    instructionGroup.setName(catInfos[1]);
                }
                instructionGroup.setSatelliteId(satId);
                instructionGroup.setDescription("系统根据老数据，自动添加");
                instructionGroup.setCreateUserId(0L);
                instructionGroup.setCreateTime(LocalDateTime.now());
                instructionGroup.setId(IdUtil.getSnowflakeNextId());
                groupIns.forEach(instruction -> {
                    instruction.setGroupId(instructionGroup.getId());
                });
                instructionService.updateBatchById(groupIns);
                addGroups.add(instructionGroup);
            });
        });
        instructionGroupService.saveBatch(addGroups);
    }

    private void initParamCodeMap() {
        List<BSatellite> satelliteList = satelliteService.lambdaQuery().eq(BSatellite::getStatus, true).list();
        satelliteList.forEach(satellite -> {
            Map<String, String> writeMap = new HashMap<>();
            String redisKey = RedisGlobalConstant.HASH_SMC_INSTRUCTION_PARAM;
            paramService.lambdaQuery().select(BParam::getId, BParam::getParaCode, BParam::getParaName, BParam::getSatelliteId, BParam::getProcDesc).eq(BParam::getSatelliteId, satellite.getId()).list()
                    .forEach(item -> {
                        writeMap.put(item.getId().toString(), JacksonUtil.toJsonString(item));
                        writeMap.put(item.getParaCode() + "_" + satellite.getId(), JacksonUtil.toJsonString(item));
                    });
            customizedParamService.lambdaQuery().select(BCustomizedParam::getId, BCustomizedParam::getParaCode, BCustomizedParam::getParaName, BCustomizedParam::getSatelliteId).eq(BCustomizedParam::getSatelliteId, satellite.getId()).list()
                    .forEach(item -> {
                        writeMap.put(item.getId().toString(), JacksonUtil.toJsonString(item));
                        writeMap.put(item.getParaCode() + "_" + satellite.getId(), JacksonUtil.toJsonString(item));
                    });
            redisService.hSetAll(redisKey, writeMap);
            log.info("初始化参数到Reids =={}", satellite.getCnName());
        });
    }

    private void initStationProvider() {
        Map<Long, BProvider> proMap = providerService.lambdaQuery().list().stream().collect(Collectors.toMap(BProvider::getId, e -> e));
        Map<String, String> staProMap = new HashMap<>();
        Map<String, String> staBitMap = new HashMap<>();
        stationService.lambdaQuery().list().stream().forEach(station -> {
            if (null != station.getProviderId()) {
                staProMap.put(station.getId().toString(), JacksonUtil.toJsonString(proMap.get(station.getProviderId())));
            }
            if (StringUtils.isNotBlank(station.getBitMark())) {
                staBitMap.put(station.getBitMark(), JacksonUtil.toJsonString(station));
            }
        });
        redisService.hSetAll(RedisGlobalConstant.HASH_SMC_TASK_STATION_PROVIDER, staProMap);
        redisService.hSetAll(RedisGlobalConstant.HASH_SMC_COMMON_STATION, staBitMap);
    }


    private Long toSecond(LocalDateTime startTime, LocalDateTime endTime) {
        Duration dur = Duration.between(startTime, endTime);
        return dur.getSeconds();
    }

    /**
     * 定时抓取设备工作计划接口
     */
    @Scheduled(cron = "0 0/30 * * * ?")
    public void getWorkPlan() {
        DEnumerate enumConfig = enumerateService.lambdaQuery().eq(DEnumerate::getLabel, "AutoGetWorkPlanInfo").one();
        boolean autoGetWorkPlan = false;
        int interval = 30;
        if (null != enumConfig) {
            try {
                Map<String, String> configInfo = JacksonUtil.parseObject(enumConfig.getValue(), new TypeReference<Map<String, String>>() {
                });
                autoGetWorkPlan = Boolean.valueOf(configInfo.get("auto"));
                interval = Integer.valueOf(configInfo.get("interval"));
            } catch (Exception e) {
                log.info("AutoGetWorkPlanInfo 配置错误！！！！");
            }
        }
        if (!autoGetWorkPlan) {
            log.info("时抓取设备工作计划接口【关闭】");
            return;
        }
        log.info("时抓取设备工作计划接口【正常】，开始爬取数据");
        BProvider provider = providerService.lambdaQuery().eq(BProvider::getEnName, "HuanYu").one();
        BProviderServiceNotify service =
                providerServiceNotifyService.lambdaQuery().eq(BProviderServiceNotify::getProviderId, provider.getId())
                        .eq(BProviderServiceNotify::getFunCode, HuanYuApiEnum.WORK_PLAN.getFunCode()).one();
        ReqWorkPlanVO planVo = new ReqWorkPlanVO();
        List<BSatellite> satList = satelliteService.lambdaQuery().eq(BSatellite::getStatus, true).list();
        planVo.setEndTime(LocalDateTime.now().plusDays(7));
        planVo.setStartTime(LocalDateTime.now().minusDays(7));
        for (BSatellite sat : satList) {
            planVo.setSatelliteCatlogNum(sat.getStationCatalogNumber());
            ResultWorkPlanVO result = SatHttpUtil.execute(service, planVo, ResultWorkPlanVO.class);
            if (ObjectUtil.isNotEmpty(result)
                    && CollectionUtil.isNotEmpty(result.getTaskData())) {
                List<BTelemetryPlan> planList = new ArrayList<>();
                List<BDataTransmissionTask> dataList = new ArrayList<>();
                for (BWorkPlansBO planInfo : result.getTaskData()) {
                    String bitMakr = Long.toHexString(Long.valueOf(planInfo.getDeviceName())).toUpperCase();
                    planInfo.setDeviceName(bitMakr);
                    if ("TTC".equals(planInfo.getWorkType())) {
                        getPlanData(planList, planInfo, sat.getId(), false, interval);
                    } else if ("HDT".equals(planInfo.getWorkType())) {
                        getTaskData(dataList, planInfo, sat.getId(), interval);
                    } else {
                        BTelemetryPlan plan = getPlanData(planList, planInfo, sat.getId(), true, interval);
                        if (null != plan) {
                            BDataTransmissionTask task = getTaskData(dataList, planInfo, sat.getId(), interval);
                            if (null != task) {
                                task.setTelemetryPlanId(plan.getId());
                            }
                        }
                    }
                }
                if (CollectionUtil.isNotEmpty(planList)) {
                    telemetryPlanService.batchInsert(planList);
                }
                if (CollectionUtil.isNotEmpty(dataList)) {
                    dataTransmissionTaskService.batchInsert(dataList);
                }
            }
        }
    }


    private BTelemetryPlan getPlanData(List<BTelemetryPlan> planList, BWorkPlansBO planInfo, Long satId, boolean isSave, int interval) {
        BTelemetryPlan plan = new BTelemetryPlan();
        plan.setId(planInfo.getTaskId());
        plan.setCode(planInfo.getCodeName() + "_" + planInfo.getTaskId());
        plan.setScheduledStartTime(planInfo.getStartTime());
        plan.setScheduledEndTime(planInfo.getEndTime());
        plan.setStatus(planInfo.getStatus());
        plan.setPlanType(planInfo.getTaskType());
        plan.setMaxElevation(planInfo.getMaxAngle());
        plan.setMinElevation("0");
        plan.setSatelliteId(satId);
        plan.setPlanType(1);
        plan.setUpdateTime(LocalDateTime.now());
        Object staObj = redisService.hGet(RedisGlobalConstant.HASH_SMC_COMMON_STATION, planInfo.getDeviceName());
        if (null == staObj) {
            log.info("从Redis获取地面站信息错误");
            return null;
        }
        BStation sta = JacksonUtil.parseObject(String.valueOf(staObj), BStation.class);
        if (null == sta) {
            log.info("地面站信息解析错误");
            return null;
        }
        plan.setReceiveStationId(sta.getId());
        plan.setSendStationId(sta.getId());
        // 卫星ID+地面站ID+时间mm
        String dateKeyFmt = "SMC:TASK:CHECK:PLAN_TASK:%s@%s@%s@%s";
        if (!checkData(satId, dateKeyFmt, planInfo, interval)) {
            return null;
        }
        List<BTelemetryPlan> planCheckList = telemetryPlanService.lambdaQuery()
                .eq(BTelemetryPlan::getReceiveStationId, plan.getReceiveStationId())
                .between(BTelemetryPlan::getScheduledStartTime, plan.getScheduledStartTime().minusSeconds(interval), plan.getScheduledStartTime().plusSeconds(interval))
                .or().between(BTelemetryPlan::getScheduledEndTime, plan.getScheduledEndTime().minusSeconds(interval), plan.getScheduledEndTime().plusSeconds(interval)).list();
        if (CollectionUtil.isNotEmpty(planCheckList)) {
            // 时间重复，放入缓存，直接跳过
            log.info("数据库在时间重复数据,跳过 {}", planInfo.getTaskId());
            return null;
        }
        if (isSave) {
            telemetryPlanService.save(plan);
        }
        planList.add(plan);
        return plan;
    }

    private BDataTransmissionTask getTaskData(List<BDataTransmissionTask> dataList, BWorkPlansBO planInfo, Long satId, int interval) {
        BDataTransmissionTask plan = new BDataTransmissionTask();
        plan.setId(planInfo.getTaskId());
        plan.setScheduledStartTime(planInfo.getStartTime());
        plan.setScheduledEndTime(planInfo.getEndTime());
        plan.setMaxElevation(Float.valueOf(planInfo.getMaxAngle()));
        plan.setMinElevation(Float.valueOf(0));
        plan.setSatelliteId(satId);
        String desc = planInfo.getCodeName().concat(" 计划类型 ：").concat(Integer.valueOf(0).equals(planInfo.getTaskType()) ? "应急" : "普通");
        plan.setDescription(desc);
        plan.setScheduledDuration(toSecond(planInfo.getStartTime(), planInfo.getEndTime()).intValue());
        plan.setCreateTime(LocalDateTime.now());
        Object staObj = redisService.hGet(RedisGlobalConstant.HASH_SMC_COMMON_STATION, planInfo.getDeviceName());
        if (null == staObj) {
            log.info("从Redis获取地面站信息错误");
            return null;
        }
        BStation sta = JacksonUtil.parseObject(String.valueOf(staObj), BStation.class);
        if (null == sta) {
            log.info("地面站信息解析错误");
            return null;
        }
        plan.setStationId(sta.getId());
        // 卫星ID+地面站ID+时间mm
        String dateKeyFmt = "SMC:TASK:CHECK:DATA_TASK:%s@%s@%s@%s";
        if (!checkData(satId, dateKeyFmt, planInfo, interval)) {
            return null;
        }
        List<BDataTransmissionTask> planCheckList = dataTransmissionTaskService.lambdaQuery()
                .eq(BDataTransmissionTask::getStationId, plan.getStationId())
                .between(BDataTransmissionTask::getScheduledStartTime, plan.getScheduledStartTime().minusSeconds(interval), plan.getScheduledStartTime().plusSeconds(interval))
                .or().between(BDataTransmissionTask::getScheduledEndTime, plan.getScheduledEndTime().minusSeconds(interval), plan.getScheduledEndTime().plusSeconds(interval)).list();
        if (CollectionUtil.isNotEmpty(planCheckList)) {
            // 时间重复，放入缓存，直接跳过
            return null;
        }
        dataList.add(plan);
        return plan;
    }

    private boolean checkData(Long satId, String dateKeyFmt, BWorkPlansBO planInfo, int interval) {
        String[] dateKeys = getQueryKey(satId, dateKeyFmt, planInfo, interval);
        for (int index = 0; index < dateKeys.length; index++) {
            // key
            if (index % 2 == 0) {
                Object dateVal = redisService.get(dateKeys[index]);
                if (ObjectUtil.isNotEmpty(dateVal)) {
                    String lastVal = getLastVal(dateVal.toString(), dateKeys[index + 1]);
                    if (StringUtils.isEmpty(lastVal)) {
                        log.info("redis 存在 {}#{},跳过数据", dateKeys[index], dateKeys[index + 1]);
                        // 时间重复，直接跳过
                        return false;
                    } else {
                        redisService.set(dateKeys[index], lastVal, 60 * 60 * 24 * 7);
                    }
                } else {
                    redisService.set(dateKeys[index], dateKeys[index + 1], 60 * 60 * 24 * 7);
                }
            }
        }
        return true;
    }

    private final String DATE_RANGE_FMT = "%s,%s";

    private String[] getQueryKey(Long satId, String dateKeyFmt, BWorkPlansBO planInfo, int interval) {
        String[] keys = new String[8];
        int startSec = planInfo.getStartTime().getSecond(), endSec = planInfo.getEndTime().getSecond();
        keys[0] = String.format(dateKeyFmt, satId, planInfo.getDeviceName(), "START", DateUtil.format(planInfo.getStartTime().plusSeconds(interval), "yyyyMMdd_HHmm"));
        keys[2] = String.format(dateKeyFmt, satId, planInfo.getDeviceName(), "START", DateUtil.format(planInfo.getStartTime().minusSeconds(interval), "yyyyMMdd_HHmm"));
        if (startSec > interval) {
            keys[1] = String.format(DATE_RANGE_FMT, 0, startSec - interval);
            keys[3] = String.format(DATE_RANGE_FMT, startSec - interval, (59));
        } else {
            keys[1] = String.format(DATE_RANGE_FMT, 0, (startSec + interval));
            keys[3] = String.format(DATE_RANGE_FMT, (startSec + interval), (59));
        }
        keys[4] = String.format(dateKeyFmt, satId, planInfo.getDeviceName(), "END", DateUtil.format(planInfo.getEndTime().plusSeconds(interval), "yyyyMMdd_HHmm"));
        keys[6] = String.format(dateKeyFmt, satId, planInfo.getDeviceName(), "END", DateUtil.format(planInfo.getEndTime().minusSeconds(interval), "yyyyMMdd_HHmm"));
        if (endSec > interval) {
            keys[5] = String.format(DATE_RANGE_FMT, 0, endSec - interval);
            keys[7] = String.format(DATE_RANGE_FMT, endSec - interval, (59));
        } else {
            keys[5] = String.format(DATE_RANGE_FMT, 0, (endSec + interval));
            keys[7] = String.format(DATE_RANGE_FMT, (endSec + interval), (59));
        }
        return keys;
    }

    /**
     * @param lastVal 30,35
     * @param curVal  12,40
     * @return
     */
    private String getLastVal(String lastVal, String curVal) {
        if (lastVal.equals(curVal)) {
            return null;
        }
        String[] lastValArry = lastVal.split(","), curValArry = curVal.split(",");
        String first = Integer.parseInt(lastValArry[0]) < Integer.parseInt(curValArry[0]) ? lastValArry[0] : curValArry[0];
        String last = Integer.parseInt(lastValArry[1]) > Integer.parseInt(curValArry[1]) ? lastValArry[1] : curValArry[1];
        String ret = String.format(DATE_RANGE_FMT, first, last);
        if (ret.equals(lastVal)) {
            return null;
        }
        return ret;
    }

    /**
     * 启动定时任务
     */
    private void runQuartzTask() {
        taskService.timingTask();
        log.info("=============Quartz Task Start Success!===============");
    }

    /**
     * 定时更新天气
     */
    @Scheduled(cron = "0 0/5 * * * ?")
    public void refreshWeather() {
        weatherController.refreshWeatherInfo();
    }

    @Scheduled(cron = "0 30 08 * * ?") // 每天早上八点半执行检验
    public void validDepartUser() {
        CachedThreadPoolSingleton.getInstance().execute(() -> {
            log.info("===========监测离职人员=========");
            Map<String, SUser> sysUserMap = userService.lambdaQuery().select(SUser::getNickname, SUser::getMobile).eq(SUser::getSource, "公司内部").list().stream().collect(Collectors.toMap(SUser::getMobile, e -> e));
            log.info("开始同步钉钉用户");
            Set<String> dingUserSet = new HashSet<>();
            try {
                List<OapiV2DepartmentListsubResponse.DeptBaseResponse> deptBaseResponseList = DingDingUtil.dingUtil.departmentListSub();
                deptBaseResponseList.stream().filter(item -> !item.getName().equals("党政工团")).forEach(deptInfo -> {
                    try {
                        log.info("查询{}#{}部门 用户", deptInfo.getName(), deptInfo.getDeptId());
                        List<OapiV2UserListResponse.ListUserResponse> userResponseList = DingDingUtil.dingUtil.getUserList(deptInfo.getDeptId());
                        if (CollectionUtil.isNotEmpty(userResponseList)) {
                            userResponseList.forEach(userInfo -> {
                                dingUserSet.add(userInfo.getMobile());
                            });
                        }
                        initSubDept(deptInfo.getDeptId(), dingUserSet);
                    } catch (ApiException e) {
                        log.error("查询 {} 部门列表失败》》", deptInfo.getName(), e);
                    }
                });
            } catch (Exception e) {
                log.error("查询部门列表失败》》", e);
            }
            Set<String> sysUserSet = new HashSet<>(sysUserMap.keySet());
            // 找出在运管系统，但是不止钉钉里面的用户，这些用户可能就是已经离职了
            Collection<String> hasErrorList = CollectionUtil.subtract(sysUserSet, dingUserSet);
            if (CollectionUtil.isNotEmpty(hasErrorList)) {
                StringBuilder stringBuilder = new StringBuilder("用户【");
                hasErrorList.forEach(userMobile -> {
                    stringBuilder.append(sysUserMap.get(userMobile).getNickname()).append(",");
                });
                stringBuilder.append("】可能已离职，请检查");
                log.error("{}", stringBuilder);
                DingTalkMessage dingTalkMsg = new DingTalkMessage(SystemGlobalConstant.SYS_SATELLITE_ID, DingTalkLogEnum.DEPART_USER.getDesc(), stringBuilder.toString(), DingTalkLogEnum.DEPART_USER.getValue());
                ServiceUtil.util.rocketMQService.asyncSendOrderly(RocketMQGlobalConstant.TOPIC_DING_TALK_MSG.concat(String.valueOf(dingTalkMsg.getSatelliteId())), dingTalkMsg);
            }
        });
    }

    private void initSubDept(Long deptId, Set<String> dingUserSet) throws ApiException {
        List<Long> deptBaseResponseList = DingDingUtil.dingUtil.departmentListSubLevel(deptId);
        log.info("查询 {}子部门 {} ", deptId, deptBaseResponseList);
        if (CollectionUtil.isNotEmpty(deptBaseResponseList)) {
            deptBaseResponseList.forEach(subDeptId -> {
                try {
                    String deptInfo = DingDingUtil.dingUtil.getDeptInfo(subDeptId);
                    log.info("查询 {}#{}子部门下的用户", deptInfo, subDeptId);
                    List<OapiV2UserListResponse.ListUserResponse> userResponseList = DingDingUtil.dingUtil.getUserList(subDeptId);
                    if (CollectionUtil.isNotEmpty(userResponseList)) {
                        userResponseList.forEach(userInfo -> {
                            dingUserSet.add(userInfo.getMobile());
                        });
                    }
                    initSubDept(subDeptId, dingUserSet);
                } catch (ApiException e) {
                    log.error("查询 {} 部门列表失败》》", subDeptId, e);
                }
            });
        }
    }
}
