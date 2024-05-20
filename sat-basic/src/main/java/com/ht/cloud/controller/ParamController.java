package com.ht.cloud.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ArrayUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ObjectUtil;
import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.exception.ParamDataNullException;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.bo.param.*;
import com.ht.cloud.model.dto.QuerySatelliteDTO;
import com.ht.cloud.model.dto.param.ParamJoinParamDTO;
import com.ht.cloud.model.entity.*;
import com.ht.cloud.model.enums.*;
import com.ht.cloud.model.vo.ParamTotalVo;
import com.ht.cloud.model.vo.SelectVO;
import com.ht.cloud.model.vo.VxeTableVO;
import com.ht.cloud.model.vo.param.ParamJoinParamVO;
import com.ht.cloud.service.*;
import com.ht.cloud.service.feign.SatSpaceDynamicsFeignService;
import com.ht.cloud.utils.*;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("/param")
public class ParamController {

    @Autowired
    private ISUserService userService;

    @Autowired
    private IBParamService paramService;

    @Autowired
    private IBPackageService packageService;

    @Autowired
    private IBSatelliteService satelliteService;

    @Autowired
    private IRRoleParamService roleParamService;

    @Autowired
    private IRUserPermissionService userPermissionService;

    @Autowired
    private SatSpaceDynamicsFeignService satSpaceDynamicsFeignService;

    @Autowired
    private IRedisService redisService;

    @Autowired
    private IBParamReportService paramReportService;

    @Autowired
    private IRParamReportPermissionService paramReportPermissionService;


    @Autowired
    private IBParamConditionService paramConditionService;

    @Autowired
    private IRParamConditionPermissionService paramConditionPermissionService;

    /**
     * 获取用户参数分配信息
     */
    @SaCheckPermission(value = {"userManagement:display", "roleManagement:display"}, mode = SaMode.OR)
    @PostMapping(value = "/getParamAssignInfo")
    public CommonResponse<?> getParamAssignInfo(@RequestParam(name = "userId", required = false) Long userId,
                                                @RequestParam(name = "roleIds", required = false) List<Long> roleIds,
                                                @RequestParam(name = "satelliteIds", required = true) List<Long> satelliteIds) {
        Set<String> userRoleParamSet = new HashSet<>();
        Map<Long, Integer> userCustomSatMap = new HashMap<>();
        Set<String> userAddParamSet = new HashSet<>();
        Set<String> userRemoveParamSet = new HashSet<>();
        Map<String, Object> retMap = new HashMap<>();
        boolean queryUser = false, queryRole = false;
        if (ObjectUtil.isNotEmpty(userId) && ObjectUtil.isNotEmpty(userService.getById(userId))) {
            queryUser = true;
            // 用户角色参数
            userRoleParamSet = roleParamService.getAssignInfoByUserId(userId, satelliteIds).stream().filter(item -> SystemGlobalConstant.SELECT_ID_START.equals(item.substring(0, 1))).collect(Collectors.toSet());
            List<RUserPermission> userPerList = userPermissionService.getAssignInfoByUserId(Arrays.asList(userId), Arrays.asList(UserPermissionTypeEnum.PARAM, UserPermissionTypeEnum.CUSTOMIZED_PARAM), satelliteIds);
            // 拿自定义的角色参数
            userPerList.stream().collect(Collectors.groupingBy(RUserPermission::getModifyType))
                    .forEach((modifyType, perList) -> {
                        if (UserPermissionModifyTypeEnum.ADD.equals(modifyType)) {
                            perList.forEach(perInfo -> {
                                userAddParamSet.add(String.format(SystemGlobalConstant.SELECT_PARAM_ID_FMT, perInfo.getSatelliteId(), perInfo.getTypeDesc(), UserPermissionTypeEnum.CUSTOMIZED_PARAM.equals(perInfo.getType())));
                            });
                        }
                        if (UserPermissionModifyTypeEnum.REMOVE.equals(modifyType)) {
                            perList.forEach(perInfo -> {
                                userRemoveParamSet.add(String.format(SystemGlobalConstant.SELECT_PARAM_ID_FMT, perInfo.getSatelliteId(), perInfo.getTypeDesc(), UserPermissionTypeEnum.CUSTOMIZED_PARAM.equals(perInfo.getType())));
                            });
                        }
                    });
            userCustomSatMap.putAll(userPermissionService
                    .lambdaQuery()
                    .eq(RUserPermission::getUserId, userId)
                    .eq(RUserPermission::getType, UserPermissionTypeEnum.SATELLITE)
                    .list()
                    .stream()
                    .collect(Collectors.toMap(RUserPermission::getSatelliteId, e -> e.getModifyType().getType())));
        }
        if (CollectionUtil.isNotEmpty(roleIds)) {
            queryRole = true;
        }
        List<VxeTableVO> selectList = new ArrayList<>();
        final List<BParam> allParamList = paramService.lambdaQuery()
                .select(BParam::getId, BParam::getParaCode, BParam::getParaName, BParam::getSatelliteId)
                .in(ArrayUtil.isNotEmpty(satelliteIds), BParam::getSatelliteId, satelliteIds)
                .orderByAsc(BParam::getParaCode).list();
        List<BSatellite> satList = satelliteService.lambdaQuery().in(ArrayUtil.isNotEmpty(satelliteIds), BSatellite::getId, satelliteIds).eq(BSatellite::getStatus, true).orderByAsc(BSatellite::getId).list();
        List<Long> satIdList = satList.stream().map(BSatellite::getId).collect(Collectors.toList());
        Map<Long, List<BPackage>> satIdPkgsMap = packageService.lambdaQuery()
                .in(BPackage::getSatelliteId, satIdList)
                .list()
                .stream()
                .collect(Collectors.groupingBy(BPackage::getSatelliteId));
        /* 根据卫星ID对param进行分组 */
        Map<Long, List<BParam>> satelliteIdBParamsMap = allParamList.stream().collect(Collectors.groupingBy(BParam::getSatelliteId));
        satList.forEach(satEty -> {
            Long satId = satEty.getId();
            String satKey = SystemGlobalConstant.SAT.concat(satId.toString());
            List<BPackage> pckList = satIdPkgsMap.get(satEty.getId());
            if (CollectionUtil.isEmpty(pckList)) {
                return;
            }
            Map<String, VxeTableVO> pckSelectMap = new HashMap<>();
            VxeTableVO satVo = new VxeTableVO(satEty.getCnName(), satKey);
            Integer satStatus = 0;
            if (userCustomSatMap.containsKey(satId)) {
                satStatus = userCustomSatMap.get(satId);
            }
            satVo.setStatus(satStatus);
            selectList.add(satVo);
            Map<String, String> packNameMaps = new HashMap<>();
            pckList.forEach(pckEty -> {
                boolean customized = TelemetryCategoryTypeEnum.CUSTOM == pckEty.getCategoryType();
                String changeId = String.format("%03d", pckSelectMap.size());
                String mark = customized ? "_" : "";
                String sort = customized ? "1_" : "0_";
                String pckName = pckEty.getPkgCode() + mark + pckEty.getPkgDesc();
                VxeTableVO packVo = new VxeTableVO(satVo.getId() + changeId, satVo.getId(), pckName);
                packVo.setCustomized(customized);
                pckSelectMap.put(pckEty.getPkgCode(), packVo);
                packNameMaps.put(sort + pckName, pckEty.getPkgCode());
            });
            List<BParam> paramList = satelliteIdBParamsMap.get(satEty.getId());
            if (CollectionUtil.isEmpty(paramList)) {
                return;
            }
            Map<String, List<BParam>> pkgNameBParamsMap = paramList.stream()
                    .collect(Collectors.groupingBy(e -> {
                        // 自定义包
                        if (TelemetryCategoryTypeEnum.CUSTOM == e.getCategoryType()) {
                            return e.getPkgId().toString();
                        } else {
                            String pkgCode = e.getParaCode().substring(0, 2);
                            VxeTableVO bPackage = pckSelectMap.get(pkgCode);
                            if (bPackage == null) {
                                String label = pkgCode + "_未知包";
                                String changeId = String.format("%03d", pckSelectMap.size());
                                VxeTableVO unPackVo = new VxeTableVO(satVo.getId() + changeId, satVo.getId(), label);
                                pckSelectMap.put(pkgCode, unPackVo);
                                packNameMaps.put("0_" + label, pkgCode);
                            }
                            return pkgCode;
                        }
                    }));
            packNameMaps.keySet().stream().sorted((a, b) -> {
                String aSort = a.substring(0, 1), bSort = b.substring(0, 1);
                if (aSort.equals(bSort)) {
                    return a.substring(2).compareTo(b.substring(2));
                }
                return aSort.compareTo(bSort);
            }).forEach(curPck -> {
                selectList.add(pckSelectMap.get(packNameMaps.get(curPck)));
            });
            pkgNameBParamsMap.forEach((pckKey, params) -> {
                if (CollectionUtil.isNotEmpty(params)) {
                    selectList.addAll(params.stream().map(
                            param -> {
                                VxeTableVO pckVo = pckSelectMap.get(pckKey);
                                String paramKey = String.format(SystemGlobalConstant.SELECT_PARAM_ID_FMT, satId, param.getId(), pckVo.isCustomized());
                                Integer status = 0;
                                if (userAddParamSet.contains(paramKey)) {
                                    status = 1;
                                } else if (userRemoveParamSet.contains(paramKey)) {
                                    status = 2;
                                }
                                VxeTableVO paramVo = new VxeTableVO(paramKey, pckVo.getId(), param.getParaCode() + "_" + param.getParaName(), status);
//                                paramVo.setCustomized(pckVo.isCustomized());
                                paramVo.setCustomized(false);
                                return paramVo;
                            }).collect(Collectors.toList()));
                }
            });
        });
        if (queryRole) {
            userRoleParamSet.addAll(roleParamService.getAssignInfoByRoleIds(roleIds));
        }
        if (queryUser) {
            userRoleParamSet.removeAll(userRemoveParamSet);
            userRoleParamSet.addAll(userAddParamSet);
            retMap.put("assignParams", new ArrayList<>(userRoleParamSet));
        }
        retMap.put("assignParams", new ArrayList<>(userRoleParamSet));
        retMap.put("allParams", selectList);
        return CommonResponse.success(retMap);
    }

    /**
     * 参数统计
     */
    @RequestMapping("/getParamTotal")
    @SaCheckPermission(value = "screen:screen")
    public CommonResponse<ParamTotalVo> getParamTotal(Long satelliteId) {
        List<BSatellite> satelliteList = satelliteService.lambdaQuery()
                .select(BSatellite::getStatus, BSatellite::isError, BSatellite::getConstellationId, BSatellite::getCnName, BSatellite::getLabelName, BSatellite::getLaunchTime, BSatellite::getAvatar, BSatellite::getRetireTime)
                .eq(ObjectUtil.isNotNull(satelliteId), BSatellite::getId, satelliteId)
                .isNotNull(BSatellite::getLaunchTime).list();
        Long errorCount = satelliteList.stream().filter(item -> item.isError()).count();
        Long normalCount = satelliteList.size() - errorCount;
        return CommonResponse.success(ParamTotalVo.builder().errorCount(errorCount.intValue()).exceptionCount(0).normalCount(normalCount.intValue()).warningCount(0).build());
    }


    /**
     * 获取周期统计下拉框
     */
    @PostMapping("/getCycleTotalSelect")
    @SaCheckPermission(value = "healthMonitor:display")
    public CommonResponse<List<SelectVO>> getCycleTotalSelect(@RequestParam("satelliteId") Long satelliteId,
                                                              @RequestParam("startTime") @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime startTime,
                                                              @RequestParam("endTime") @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime endTime) {
        List<SelectVO> retList = new ArrayList<>();
        ReportCycleTypeEnum[] enums = ReportCycleTypeEnum.values();
        for (ReportCycleTypeEnum temp : enums) {
            if (!temp.equals(ReportCycleTypeEnum.ORBIT)) {
                retList.add(new SelectVO(temp.getDesc(), temp.getType().toString()));
            }
        }
        CommonResponse<Integer> response = satSpaceDynamicsFeignService.getOrbitalPeriod(satelliteId, DateUtil.formatByDefault(startTime), DateUtil.formatByDefault(endTime));
        log.info("返回数据==》》》{}", JacksonUtil.toJsonString(response));
        if (response.isStatus()) {
            retList.add(new SelectVO(String.format(ReportCycleTypeEnum.ORBIT.getDesc(), response.getInfo()), ReportCycleTypeEnum.ORBIT.getType().toString()));
        }
        return CommonResponse.success(retList);
    }

    /**
     * 查询报表
     *
     * @param queryBO
     * @return
     */
    @PostMapping("/queryReportDetail")
    @SaCheckPermission(value = "healthMonitor:display")
    public CommonResponse<List<List<ReportTotalDetailBO>>> queryReportDetail(@Valid @RequestBody ReportQueryBO queryBO) {
        String queryMd5 = MD5Utils.toMD5(JacksonUtil.toJsonString(queryBO.toString()));
        if (redisService.hasKey(queryMd5)) {
            return CommonResponse.error("请勿重复查询");
        }
        redisService.set(queryMd5, "true", 60);
        try {
            if (ReportCycleTypeEnum.ORBIT.equals(queryBO.getCycleType())) {
                /* 确认周期没问题 */
                CommonResponse<Integer> response = satSpaceDynamicsFeignService.getOrbitalPeriod(queryBO.getSatelliteId(), DateUtil.formatByDefault(queryBO.getStartTime()), DateUtil.formatByDefault(queryBO.getEndTime()));
                if (!response.isStatus()) {
                    log.error("{} 未查询到当前轨道数据", queryBO.getSatelliteId());
                    return CommonResponse.success();
                }
                queryBO.setOrbitCycle(response.getInfo() * queryBO.getOrbitCycle());
            }
            for (ReportParamQueryBO paramQueryBO : queryBO.getParamList()) {
                String errorMsg = ValidateUtil.valid(paramQueryBO.getJoinParamList());
                /* 参数校验 */
                if (StrUtil.isNotEmpty(errorMsg)) {
                    return CommonResponse.error(errorMsg);
                }
            }
            try {
                return CommonResponse.success(paramReportService.calcReport(queryBO));
            } catch (ParamDataNullException e) {
                return CommonResponse.error(e.getMessage());
            }
        } catch (Exception e) {
            log.error("查询错误》》", e);
        } finally {
            redisService.del(queryMd5);
        }
        return CommonResponse.success();
    }


    /**
     * 获取报表详情
     *
     * @param reportId
     * @return
     */
    @PostMapping("/showReportDetail")
    @SaCheckPermission(value = "healthMonitor:display")
    public CommonResponse<List<List<ReportTotalDetailBO>>> showReportDetail(@RequestParam Long reportId) {
        BParamReport bParamReport = paramReportService.lambdaQuery().select(BParamReport::getReportContent).eq(BParamReport::getId, reportId).last(SystemGlobalConstant.LAST_ONE).one();
        if (ObjectUtil.isNull(bParamReport)) {
            return CommonResponse.error("报表不存在");
        }
        return CommonResponse.success(JacksonUtil.parseObject(bParamReport.getReportContent(), new TypeReference<List<List<ReportTotalDetailBO>>>() {
        }));
    }

    /**
     * 获取参数查询详情
     *
     * @param conditionId
     * @param satelliteId
     * @return
     */
    @PostMapping("/showConditionDetail")
    @SaCheckPermission(value = "healthMonitor:display")
    public CommonResponse<ReportQueryBO> showConditionDetail(@RequestParam Long conditionId, @RequestParam Long satelliteId) {
        BParamCondition paramCondition = paramConditionService.lambdaQuery()
                .select(BParamCondition::getConditionContent, BParamCondition::getConditionType, BParamCondition::getSatelliteId).eq(BParamCondition::getId, conditionId)
                .last(SystemGlobalConstant.LAST_ONE)
                .one();
        if (ObjectUtil.isNull(paramCondition)) {
            return CommonResponse.error("报表不存在");
        }
        BSatellite satellite = satelliteService.getSatellite(satelliteId);
        if (ObjectUtil.isNull(satellite)) {
            return CommonResponse.error("卫星不存在");
        }
        ReportQueryBO queryBO = JacksonUtil.parseObject(paramCondition.getConditionContent(), ReportQueryBO.class);
        /* 星座转换，需要转换查询 */
        if (ReportConditionTypeEnum.CONSTELLATION.equals(paramCondition.getConditionType())
                && !satellite.getId().equals(paramCondition.getSatelliteId())) {
            Set<Long> paramIdSet = new HashSet<>();
            queryBO.getParamList().forEach(param -> {
                paramIdSet.add(param.getParamId());
                if (CollectionUtil.isNotEmpty(param.getJoinParamList())) {
                    param.getJoinParamList().forEach(joinParam -> {
                        paramIdSet.add(joinParam.getParamId());
                    });
                }
            });
            if (CollectionUtil.isNotEmpty(paramIdSet)) {
                List<BParam> srcParamList = paramService.lambdaQuery()
                        .select(BParam::getId, BParam::getParaCode)
                        .in(BParam::getId, paramIdSet)
                        .list();

                List<BParam> tarParamList = paramService.lambdaQuery()
                        .select(BParam::getId, BParam::getParaCode)
                        .eq(BParam::getSatelliteId, satellite.getId())
                        .in(BParam::getParaCode, srcParamList.stream().map(BParam::getParaCode)
                                .collect(Collectors.toSet()))
                        .list();
                if (srcParamList.size() != tarParamList.size()) {
                    return CommonResponse.error("当前星座存在参数代号不一致的情况，请检查参数！！！");
                }
                Map<String, Long> tarParamMap = new HashMap<>(tarParamList.stream().collect(Collectors.toMap(BParam::getParaCode, BParam::getId)));
                Map<Long, Long> transParamMap = new HashMap<>(srcParamList.stream().collect(Collectors.toMap(BParam::getId, e -> tarParamMap.get(e.getParaCode()))));

                /*   ID 映射 */
                queryBO.getParamList().forEach(param -> {
                    param.setParamId(transParamMap.get(param.getParamId()));
                    if (CollectionUtil.isNotEmpty(param.getJoinParamList())) {
                        param.getJoinParamList().forEach(joinParam -> {
                            joinParam.setParamId(transParamMap.get(joinParam.getParamId()));
                        });
                    }
                });
            }
        }
        return CommonResponse.success(queryBO);
    }

    /**
     * 校验内容查询条件是否切换
     */
    @PostMapping("/checkUpdateReport")
    @SaCheckPermission(value = "healthMonitor:display")
    public CommonResponse<Boolean> checkSaveReport(@Valid @RequestBody ValidReportTotalBO totalBO) {
        String queryJson = JacksonUtil.toJsonString(totalBO.getQueryInfo().toString()), jsonMd5 = MD5Utils.toMD5(queryJson);
        /* 避免参数修改 */
        BParamReport paramReport = paramReportService.lambdaQuery().eq(BParamReport::getId, totalBO.getId()).last(SystemGlobalConstant.LAST_ONE).one();
        if (ObjectUtil.isNotNull(paramReport)) {
            boolean haveReport = paramReport.getReportMd5().equals(jsonMd5);
            return CommonResponse.success(haveReport);
        }
        return CommonResponse.success(false);
    }

    /**
     * 更新报表内容
     */
    @PostMapping("/updateReport")
    @SaCheckPermission(value = "healthMonitor:display")
    public CommonResponse<?> updateReport(@Valid @RequestBody SaveReportTotalBO totalBO) {
        SUser loginUser = ExtendedStpUtil.getUserInfo(StpUtil.getLoginIdAsLong());
        /* 二次权限判断 */
        List<BParamReport> reportList = paramReportService.getParamReportList(totalBO.getId(), loginUser);
        if (ObjectUtil.isNull(totalBO.getId())) {
            return CommonResponse.error("报表ID不存在");
        }
        LocalDateTime now = LocalDateTime.now();
        /* 避免参数修改 */
        BParamReport paramReport = reportList.get(0);
        if (!paramReport.getCreateUserId().equals(loginUser.getId())) {
            return CommonResponse.error("非创建人，不能修改报表！！！");
        }
        String totalJson = JacksonUtil.toJsonString(totalBO.getTotalDetailList());
        paramReport.setReportContent(totalJson);
        paramReport.setUpdateTime(now);
        paramReport.setUpdateUserId(loginUser.getId());
        paramReportService.updateById(paramReport);
        return CommonResponse.success();
    }

    /**
     * 保存或更新
     *
     * @param totalBO
     * @return
     */
    @PostMapping("/saveOrUpdateReport")
    @SaCheckPermission(value = "healthMonitor:display")
    public CommonResponse<?> saveOrUpdateReport(@Valid @RequestBody ReportTotalBO totalBO) {
        String queryJson = JacksonUtil.toJsonString(totalBO.getQueryInfo()), jsonMd5 = MD5Utils.toMD5(queryJson),
                jsonMd5Key = String.format(RedisGlobalConstant.STRING_SMC_BASIC_PARAM_REPORT, jsonMd5);
        SUser loginUser = ExtendedStpUtil.getUserInfo(StpUtil.getLoginIdAsLong());
        List<RParamReportPermission> reportPermissionList = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();
        /* 避免参数修改 */
        BParamReport paramReport = null;
        if (ObjectUtil.isNotNull(totalBO.getId())) {
            /* 二次权限判断 */
            List<BParamReport> reportList = paramReportService.getParamReportList(totalBO.getId(), loginUser);
            if (CollectionUtil.isEmpty(reportList)) {
                return CommonResponse.error("无权限修改");
            }
            paramReport = reportList.get(0);
        } else {
            if (CollectionUtil.isEmpty(totalBO.getTotalDetailList())) {
                return CommonResponse.error("统计数据必填");
            }
            paramReport = new BParamReport();
            paramReport.setId(IdUtil.getSnowflakeNextId());
            paramReport.setCreateTime(now);
            paramReport.setCreateUserId(loginUser.getId());
            String totalJson = JacksonUtil.toJsonString(totalBO.getTotalDetailList());
            paramReport.setReportContent(totalJson);
            redisService.set(jsonMd5Key, totalJson);
        }
        BeanUtil.copyProperties(totalBO, paramReport, "id");
        paramReport.setReportMd5(jsonMd5);
        paramReport.setReportCondition(queryJson);
        Long reportId = paramReport.getId();
        paramReport.setPermissionInfo(StrUtil.EMPTY);
        if (!ReportPermissionTypeEnum.PUBLIC.equals(totalBO.getPermissionType())) {
            if (StrUtil.isNotEmpty(totalBO.getPermissionInfo())) {
                Arrays.stream(totalBO.getPermissionInfo().split(",")).forEach(item -> {
                    reportPermissionList.add(new RParamReportPermission(reportId, Long.valueOf(item)));
                });
                paramReport.setPermissionInfo(totalBO.getPermissionInfo());
            }
            /* 默认添加自己 */
            reportPermissionList.add(new RParamReportPermission(reportId, Long.valueOf(loginUser.getId())));
        }

        paramReport.setUpdateTime(now);
        paramReport.setUpdateUserId(loginUser.getId());
        paramReportService.saveOrUpdate(paramReport);
        paramReportPermissionService.lambdaUpdate().eq(RParamReportPermission::getParamReportId, reportId).remove();
        if (CollectionUtil.isNotEmpty(reportPermissionList)) {
            paramReportPermissionService.saveBatch(reportPermissionList);
        }
        return CommonResponse.success(paramReport.getId());
    }


    /**
     * 保存或更新查询条件
     *
     * @param totalBO
     * @return
     */
    @PostMapping("/saveOrUpdateCondition")
    @SaCheckPermission(value = "healthMonitor:display")
    public CommonResponse<?> saveOrUpdatCondition(@Valid @RequestBody ReportConditionBO totalBO) {
        totalBO.getQueryInfo().setSatelliteId(totalBO.getSatelliteId());
        String queryJson = JacksonUtil.toJsonString(totalBO.getQueryInfo());
        SUser loginUser = ExtendedStpUtil.getUserInfo(StpUtil.getLoginIdAsLong());
        List<RParamConditionPermission> permissionList = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();
        /* 避免参数修改 */
        BParamCondition paramCondition = null;
        if (ObjectUtil.isNotNull(totalBO.getId())) {
            /* 二次权限判断 */
            List<BParamCondition> reportList = paramConditionService.getParamConditionList(totalBO.getId(), loginUser);
            if (CollectionUtil.isEmpty(reportList)) {
                return CommonResponse.error("无权限修改");
            }
            paramCondition = reportList.get(0);
        } else {
            paramCondition = new BParamCondition();
            paramCondition.setId(IdUtil.getSnowflakeNextId());
            paramCondition.setCreateTime(now);
            paramCondition.setCreateUserId(loginUser.getId());
        }
        BeanUtil.copyProperties(totalBO, paramCondition, "id");
        Long paramConditionId = paramCondition.getId();
        paramCondition.setPermissionInfo(StrUtil.EMPTY);
        if (!ReportPermissionTypeEnum.PUBLIC.equals(totalBO.getPermissionType())) {
            if (StrUtil.isNotEmpty(totalBO.getPermissionInfo())) {
                Arrays.stream(totalBO.getPermissionInfo().split(",")).forEach(item -> {
                    permissionList.add(new RParamConditionPermission(paramConditionId, Long.valueOf(item)));
                });
                paramCondition.setPermissionInfo(totalBO.getPermissionInfo());
            }
            /* 默认添加自己 */
            permissionList.add(new RParamConditionPermission(paramConditionId, Long.valueOf(loginUser.getId())));
        }
        paramCondition.setConditionContent(queryJson);
        paramCondition.setUpdateTime(now);
        paramCondition.setUpdateUserId(loginUser.getId());
        paramConditionService.saveOrUpdate(paramCondition);
        paramConditionPermissionService.lambdaUpdate().eq(RParamConditionPermission::getParamConditionId, paramConditionId).remove();
        if (CollectionUtil.isNotEmpty(permissionList)) {
            paramConditionPermissionService.saveBatch(permissionList);
        }
        return CommonResponse.success();
    }

    @GetMapping("/getConditionList")
    @SaCheckPermission(value = "healthMonitor:display")
    public CommonResponse<List<BParamCondition>> getConditionList(@RequestParam Long satelliteId) {
        SUser loginUser = ExtendedStpUtil.getUserInfo(StpUtil.getLoginIdAsLong());
        return CommonResponse.success(paramConditionService.getParamConditionList(null, satelliteId, loginUser));
    }

    @GetMapping("/getReportList")
    @SaCheckPermission(value = "healthMonitor:display")
    public CommonResponse<List<BParamReport>> getReportList(@RequestParam Long satelliteId) {
        SUser loginUser = ExtendedStpUtil.getUserInfo(StpUtil.getLoginIdAsLong());
        return CommonResponse.success(paramReportService.getParamReportList(null, satelliteId, loginUser));
    }

    /**
     * 移除参数查询条件
     *
     * @param conditionId
     * @return
     */
    @PostMapping("/removeParamCondition")
    @SaCheckPermission(value = "healthMonitor:display")
    public CommonResponse<?> removeParamCondition(@RequestParam Long conditionId) {
        paramConditionService.removeById(conditionId);
        paramConditionPermissionService.lambdaUpdate().eq(RParamConditionPermission::getParamConditionId, conditionId).remove();
        return CommonResponse.success();
    }

    /**
     * 移除报表
     *
     * @param reportId
     * @return
     */
    @PostMapping("/removeParamReport")
    @SaCheckPermission(value = "healthMonitor:display")
    public CommonResponse<?> removeParamReport(@RequestParam Long reportId) {
        paramReportService.removeById(reportId);
        paramReportPermissionService.lambdaUpdate().eq(RParamReportPermission::getParamReportId, reportId).remove();
        return CommonResponse.success();
    }


    @RequestMapping("/joinParam")
    @SaCheckPermission(value = "healthMonitor:display")
    public CommonResponse<ParamJoinParamVO> joinParam(@Valid @RequestBody ParamJoinParamDTO query) {
        if (ObjectUtil.isNull(query.getEndTime())) {
            query.setEndTime(LocalDateTime.now());
        }
        if (ObjectUtil.isNull(query.getEndTime())) {
            query.setEndTime(query.getEndTime().minusDays(7));
        }
        return paramService.joinParam(query);
    }

    /* 参数下拉列表 */
    @PostMapping("/getSelectList")//#AIT(getParamsList)
    public CommonResponse<List<SelectVO>> getSelectList(@Valid @RequestBody QuerySatelliteDTO query) {
        /**
         * 考虑到后面权限结构重设计，这里先不做判断
         */
        Map<Long, List<BParam>> groupMap = paramService.lambdaQuery().select(BParam::getId, BParam::getParaName, BParam::getParaCode, BParam::getPkgId).eq(BParam::getSatelliteId, query.getSatelliteId()).isNotNull(BParam::getPkgId).list().stream().collect(Collectors.groupingBy(BParam::getPkgId));
        if (CollectionUtil.isEmpty(groupMap)) {
            return CommonResponse.success();
        }
        List<SelectVO> selectVOS = new ArrayList<>();
        packageService.lambdaQuery().select(BPackage::getId, BPackage::getPkgCode, BPackage::getPkgDesc).eq(BPackage::getSatelliteId, query.getSatelliteId()).orderByAsc(BPackage::getPkgCode).list().forEach(groupItem -> {
            SelectVO colSelect = new SelectVO(groupItem.showCode());
            selectVOS.add(colSelect);
            groupMap.getOrDefault(groupItem.getId(), new ArrayList<>()).stream().sorted(Comparator.comparing(BParam::getParaCode)).forEach(insItem -> {
                colSelect.getChildren().add(new SelectVO(insItem.getParaCode() + "_" + insItem.getParaName(), insItem.getId()));
            });

        });
        return CommonResponse.success(selectVOS);
    }

    @RequestMapping("/refreshParamCache")
    public CommonResponse<?> refreshParamCache(@RequestParam("data") String aesData) {
        String data = Sm4Util.decrypt(aesData);
        if (StrUtil.isEmpty(data)) {
            return CommonResponse.error("数据错误");
        }
        BSatellite satellite = satelliteService.lambdaQuery().select(BSatellite::getId).eq(BSatellite::getCnName, data).one();
        if (ObjectUtil.isNull(satellite)) {
            return CommonResponse.error("卫星标识不存在");
        }
        CachedThreadPoolSingleton.getInstance().execute(() -> {
            log.info("参数同步#{}", data);
            CacheService.initParamCodeMap(satellite.getId());
        });
        return CommonResponse.success();
    }

}