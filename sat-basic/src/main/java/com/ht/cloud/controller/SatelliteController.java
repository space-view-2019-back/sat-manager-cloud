package com.ht.cloud.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.bo.SatelliteLogInfoBO;
import com.ht.cloud.model.entity.*;
import com.ht.cloud.model.enums.ServiceLogTypeEnum;
import com.ht.cloud.model.vo.SatelliteTotalVo;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.*;
import jakarta.servlet.http.HttpServletRequest;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/satellite")
public class SatelliteController {

    @Autowired
    IRedisService redisService;

    @Autowired
    private IBConstellationService constellationService;

    @Autowired
    private IBSatelliteService satelliteService;

    @Autowired
    private IBTelemetryPlanService telemetryPlanService;

    @Autowired
    private IBParamService paramService;

    @Autowired
    private IBPackageService packageService;

    @Autowired
    private IBDingTalkRobotService dingTalkRobotService;

    @Autowired
    private IRSatelliteStationService satelliteStationService;

    @Autowired
    private IRSatelliteDingRobotService satelliteDingRobotService;

    @Autowired
    private UserController userController;

    /**
     * 删除指定的卫星信息
     *
     * @param bSatelliteIds 卫星信息
     * @return 日志消息, 返回操作成功信息
     */
    @SaCheckPermission(value = "satelliteManagement:display")
    @RequestMapping(value = "/deleteInfo")
    public CommonResponse delete(Long[] bSatelliteIds, HttpServletRequest request) {
        Long userId = userController.getUserInfo(ExtendedStpUtil.getToken(request)).getId();
        for (Long id : bSatelliteIds) {
            BSatellite satellite = satelliteService.getById(id);
            satelliteService.removeById(id);
            // 记录日志
            SatelliteLogInfoBO satelliteLogInfoBO = new SatelliteLogInfoBO(id, "删除卫星: " + satellite.getCnName() + "信息");
            SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.SATELLITE_MANAGE, satelliteLogInfoBO, id, id, userId);
            ServiceUtil.util.rocketMQTemplate.syncSend(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, log);
        }
        return CommonResponse.success("");
    }

    @SaCheckPermission(value = "satelliteManagement:display")
    @RequestMapping(value = "/list")
    public CommonResponse<Object> list(String condition) {
        BSatellite query = JacksonUtil.parseObject(condition, BSatellite.class);
        if (null == query) {
            query = new BSatellite();
        }
        List<BSatellite> listData = satelliteService.lambdaQuery()
                .eq(null != query.getConstellationId(), BSatellite::getConstellationId, query.getConstellationId())
                .eq(StringUtils.isNotBlank(query.getCnName()), BSatellite::getCnName, query.getCnName()).list();
        for (BSatellite satellite : listData) {
            List<Long> stationIds = satelliteStationService.getStationIds(satellite.getId());
            List<RSatelliteDingRobot> satelliteDingRobots = satelliteDingRobotService.lambdaQuery().eq(RSatelliteDingRobot::getSatelliteId, satellite.getId()).list();
            if (satelliteDingRobots.size() > 0) {
                List<BDingTalkRobot> dingTalkRobots = new ArrayList<>();
                for (RSatelliteDingRobot satelliteDingRobot : satelliteDingRobots) {
                    BDingTalkRobot dingTalkRobot = dingTalkRobotService.lambdaQuery().eq(BDingTalkRobot::getId, satelliteDingRobot.getDingRobotId()).one();
                    dingTalkRobots.add(dingTalkRobot);
                }
                satellite.setRobotCount((long) dingTalkRobots.size());
            }
            satellite.setStationCount((long) stationIds.size());
            satellite.setStationIdList(stationIds);
        }
        return CommonResponse.success(listData);
    }

    /**
     * 获取卫星对应的包信息和参数信息
     *
     * @param satelliteId 卫星id,可不传
     * @return key-卫星id value-key为包名称，value-为包中包含的所有遥测参数 的Map
     */
    @PostMapping(value = "/queryParamGroup")
    public CommonResponse<Map<Long, Map<String, List<BParam>>>> queryParamGroup(Long satelliteId) {
        /* 根据卫星ID对param进行分组 */
        Map<Long, List<BParam>> satelliteIdBParamsMap = paramService.lambdaQuery()
                .select(BParam::getId, BParam::getMaxValue, BParam::getMinValue, BParam::getParaCode, BParam::getParaName, BParam::getSatelliteId)
                .eq(satelliteId != null, BParam::getSatelliteId, satelliteId).orderByAsc(BParam::getParaCode)
                .list().stream().collect(Collectors.groupingBy(BParam::getSatelliteId));

        Map<Long, List<BPackage>> satIdBPkgsMap = packageService.list().stream().collect(Collectors.groupingBy(BPackage::getSatelliteId));

        /* 生成 key-卫星id value-key为包名称，value-为包中包含的所有遥测参数 的Map */
        Map<Long, Map<String, List<BParam>>> result = new HashMap<>();
        satelliteIdBParamsMap.forEach((satId, bParams) -> {
            List<BPackage> packages = satIdBPkgsMap.get(satId);
            Map<String, BPackage> pkgCodeBPkgMap = packages.stream().collect(Collectors.toMap(BPackage::getPkgCode, e -> e));

            Map<String, List<BParam>> pkgNameBParamsMap = bParams.stream().collect(Collectors.groupingBy(e -> {
                String pkgCode = e.getParaCode().substring(0, 2);
                BPackage bPackage = pkgCodeBPkgMap.get(pkgCode);
                if (bPackage == null) {
                    return pkgCode + "_未知包";
                }
                return pkgCode + bPackage.getPkgDesc();
            }));

            /* Map根据遥测包名排序 */
            Map<String, List<BParam>> sortedPkgNameBParamsMap = new LinkedHashMap<>();
            pkgNameBParamsMap.entrySet().stream().sorted(
                            Map.Entry.comparingByKey())
                    .forEachOrdered(e -> sortedPkgNameBParamsMap.put(e.getKey(), e.getValue()));

            result.put(satId, sortedPkgNameBParamsMap);
        });

        return CommonResponse.success(result);
    }

    /**
     * 获取星座、卫星对应的包信息和参数信息
     */
    @PostMapping(value = "/queryConstellationParamGroup")
    public CommonResponse<?> queryConstellationParamGroup() {
        /* 根据卫星ID对param进行分组 */
        Map<Long, List<BParam>> satelliteIdBParamsMap = paramService.lambdaQuery()
                .select(BParam::getId, BParam::getParaCode, BParam::getParaName, BParam::getSatelliteId)
                .orderByAsc(BParam::getParaCode).list()
                .stream().collect(Collectors.groupingBy(BParam::getSatelliteId));

        Map<Long, List<BPackage>> satIdBPkgsMap = packageService.list().stream().collect(Collectors.groupingBy(BPackage::getSatelliteId));
        Map<Long, BSatellite> idBSatelliteMap = satelliteService.list().stream().collect(Collectors.toMap(BSatellite::getId, e -> e));
        Map<Long, BConstellation> idBConstellationMap = constellationService.list().stream().collect(Collectors.toMap(BConstellation::getId, e -> e));

        Map<String, Map<String, Map<String, List<BParam>>>> constellationNameSatelliteInfoMap = new HashMap<>();
        satelliteIdBParamsMap.forEach((satId, bParams) -> {
            List<BPackage> packages = satIdBPkgsMap.get(satId);
            Map<String, BPackage> pkgCodeBPkgMap = packages.stream().collect(Collectors.toMap(BPackage::getPkgCode, e -> e));

            Map<String, List<BParam>> pkgNameBParamsMap = bParams.stream().collect(Collectors.groupingBy(e -> {
                String pkgCode = e.getParaCode().substring(0, 2);
                BPackage bPackage = pkgCodeBPkgMap.get(pkgCode);
                if (bPackage == null) {
                    return pkgCode + "_未知包";
                }
                return pkgCode + bPackage.getPkgDesc();
            }));

            /* Map根据遥测包名排序 */
            Map<String, List<BParam>> sortedPkgNameBParamsMap = new LinkedHashMap<>();
            pkgNameBParamsMap.entrySet().stream().sorted(
                            Map.Entry.comparingByKey())
                    .forEachOrdered(e -> sortedPkgNameBParamsMap.put(e.getKey(), e.getValue()));

            BSatellite currentSat = idBSatelliteMap.get(satId);


            String constellationName = idBConstellationMap.get(currentSat.getConstellationId()).getConstellationName();
            Map<String, Map<String, List<BParam>>> satNamePkgInfoMap = constellationNameSatelliteInfoMap.get(constellationName);
            if (CollectionUtil.isEmpty(satNamePkgInfoMap)) {
                /* 生成 key-卫星名称 value-key为包名称，value-为包中包含的所有遥测参数 的Map */
                Map<String, Map<String, List<BParam>>> satNamePackageInfoMap = new HashMap<>();
                satNamePackageInfoMap.put(currentSat.getCnName(), sortedPkgNameBParamsMap);
                constellationNameSatelliteInfoMap.put(constellationName, satNamePackageInfoMap);
            } else {
                satNamePkgInfoMap.put(currentSat.getCnName(), sortedPkgNameBParamsMap);
            }
        });

        return CommonResponse.success(constellationNameSatelliteInfoMap);
    }

    @PostMapping(value = "/queryConstellationGroup")
    public CommonResponse<?> queryConstellationGroup() {

        /* 根据卫星ID对param进行分组 */
        Map<Long, List<BParam>> satelliteIdBParamsMap = paramService.lambdaQuery()
                .select(BParam::getId, BParam::getParaCode, BParam::getParaName, BParam::getSatelliteId)
                .orderByAsc(BParam::getParaCode).list()
                .stream().collect(Collectors.groupingBy(BParam::getSatelliteId));

        Map<Long, List<BPackage>> satIdBPkgsMap = packageService.list().stream().collect(Collectors.groupingBy(BPackage::getSatelliteId));
        Map<Long, BSatellite> idBSatelliteMap = satelliteService.list().stream().collect(Collectors.toMap(BSatellite::getId, e -> e));
        Map<Long, BConstellation> idBConstellationMap = constellationService.list().stream().collect(Collectors.toMap(BConstellation::getId, e -> e));

        Map<String, Map<String, Map<String, List<BParam>>>> constellationNameSatelliteInfoMap = new HashMap<>();
        satelliteIdBParamsMap.forEach((satId, bParams) -> {
            List<BPackage> packages = satIdBPkgsMap.get(satId);
            Map<String, BPackage> pkgCodeBPkgMap = packages.stream().collect(Collectors.toMap(BPackage::getPkgCode, e -> e));

            Map<String, List<BParam>> pkgNameBParamsMap = bParams.stream().collect(Collectors.groupingBy(e -> {
                String pkgCode = e.getParaCode().substring(0, 2);
                BPackage bPackage = pkgCodeBPkgMap.get(pkgCode);
                if (bPackage == null) {
                    return pkgCode + "_未知包";
                }
                return pkgCode + bPackage.getPkgDesc();
            }));

            /* Map根据遥测包名排序 */
            Map<String, List<BParam>> sortedPkgNameBParamsMap = new LinkedHashMap<>();
            pkgNameBParamsMap.entrySet().stream().sorted(
                            Map.Entry.comparingByKey())
                    .forEachOrdered(e -> sortedPkgNameBParamsMap.put(e.getKey(), e.getValue()));

            BSatellite currentSat = idBSatelliteMap.get(satId);


            String constellationName = idBConstellationMap.get(currentSat.getConstellationId()).getConstellationName();
            Map<String, Map<String, List<BParam>>> satNamePkgInfoMap = constellationNameSatelliteInfoMap.get(constellationName);
            if (CollectionUtil.isEmpty(satNamePkgInfoMap)) {
                /* 生成 key-卫星名称 value-key为包名称，value-为包中包含的所有遥测参数 的Map */
                Map<String, Map<String, List<BParam>>> satNamePackageInfoMap = new HashMap<>();
                satNamePackageInfoMap.put(currentSat.getCnName(), sortedPkgNameBParamsMap);
                constellationNameSatelliteInfoMap.put(constellationName, satNamePackageInfoMap);
            } else {
                satNamePkgInfoMap.put(currentSat.getCnName(), sortedPkgNameBParamsMap);
            }
        });

        return CommonResponse.success(constellationNameSatelliteInfoMap);
    }

    /**
     * 启用/禁用卫星
     *
     * @param id 卫星id
     * @return
     */
    @SaCheckPermission(value = "satelliteManagement:display")
    @ResponseBody
    @RequestMapping(value = "/toggleSatelliteStatus", method = {RequestMethod.POST})
    public CommonResponse toggleSatelliteStatus(Long id) {
        BSatellite satellite = satelliteService.getById(id);
        Boolean status = satellite.getStatus();
        satelliteService.lambdaUpdate().set(BSatellite::getStatus, !status)
                .eq(BSatellite::getId, id).update();
        // 记录日志
        SatelliteLogInfoBO logInfo = new SatelliteLogInfoBO(id, "修改可用状态");
        SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.SATELLITE_MANAGE, logInfo, id, id);
        ServiceUtil.util.rocketMQTemplate.syncSend(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, log);
        return CommonResponse.success("");
    }

    /**
     * 批量启用/禁用卫星
     */
    @SaCheckPermission(value = "satelliteManagement:display")
    @RequestMapping("/toggleSatelliteStatusBatch")
    public CommonResponse toggleSatelliteStatusBatch(Long[] satelliteIds, Boolean status) {
        for (Long satelliteId : satelliteIds) {
            BSatellite satellite = satelliteService.getById(satelliteId);
            satellite.setStatus(status);
            satelliteService.saveOrUpdate(satellite);
        }
        return CommonResponse.success("");
    }

    /**
     * 返回当前卫星过境时的圈次信息
     *
     * @param satelliteId 卫星ID
     * @return　圈次信息
     */
    @ResponseBody
    @RequestMapping(value = "/telemetryPlan", method = {RequestMethod.POST})
    public CommonResponse<Object> telemetryPlan(@RequestParam Long satelliteId) {
        List<BTelemetryPlan> telemetryPlan = telemetryPlanService.lambdaQuery().select(BTelemetryPlan::getId,
                        BTelemetryPlan::getScheduledStartTime,
                        BTelemetryPlan::getScheduledEndTime,
                        BTelemetryPlan::getActualStartTime,
                        BTelemetryPlan::getActualEndTime)
                .eq(BTelemetryPlan::getSatelliteId, satelliteId)
                .isNotNull(BTelemetryPlan::getActualStartTime)
                .isNull(BTelemetryPlan::getActualEndTime)
                .le(BTelemetryPlan::getScheduledStartTime, LocalDateTime.now())
                .orderByDesc(BTelemetryPlan::getScheduledStartTime)
                .last("limit 1 offset 0")
                .list();
        return CommonResponse.success(telemetryPlan.isEmpty() ? null : telemetryPlan.get(0));
    }

    /**
     * 返回当前卫星过境时或上一圈的圈次信息
     *
     * @param satelliteId 卫星ID
     * @return 圈次信息
     */
    @ResponseBody
    @RequestMapping(value = "/preTelemetryPlan", method = {RequestMethod.POST})
    public CommonResponse<Object> preTelemetryPlan(@RequestParam Long satelliteId) {
        List<BTelemetryPlan> telemetryPlan = telemetryPlanService.lambdaQuery()
                .eq(BTelemetryPlan::getSatelliteId, satelliteId)
                .isNotNull(BTelemetryPlan::getActualStartTime)
                .orderByDesc(BTelemetryPlan::getActualStartTime)
                .last("limit 1 offset 0")
                .list();
        return CommonResponse.success(telemetryPlan.isEmpty() ? null : telemetryPlan.get(0));
    }

    /**
     * 修改或新增卫星信息
     *
     * @param satellite
     * @return
     */
    @ResponseBody
    @SaCheckPermission(value = "satelliteManagement:display")
    @RequestMapping(value = "/saveOrUpdateSatellite")
    public CommonResponse<Long> saveOrUpdateSatellite(String satellite) {
        BSatellite bSatellite = JacksonUtil.parseObject(satellite, BSatellite.class);
        /*若为新增卫星,则默认设置卫星可用,默认卫星健康状态为健康*/
        Long id = bSatellite.getId();
        if (null == id) {
            bSatellite.setHealthDesc("健康");
            bSatellite.setStatus(true);
            satelliteService.save(bSatellite);
        } else {
            satelliteService.saveOrUpdate(bSatellite);
        }
        List<Long> stationIdList = bSatellite.getStationIdList();
        List<RSatelliteStation> satelliteStations = new ArrayList<>();
        if (null != stationIdList && stationIdList.size() > 0) {
            stationIdList.forEach(stationId -> {
                RSatelliteStation satelliteStation = new RSatelliteStation();
                satelliteStation.setSatelliteId(bSatellite.getId());
                satelliteStation.setStationId(stationId);
                satelliteStation.setStatus(true);
                satelliteStations.add(satelliteStation);
            });
            satelliteStationService.lambdaUpdate().eq(RSatelliteStation::getSatelliteId, bSatellite.getId()).remove();
            satelliteStationService.saveBatch(satelliteStations);
        } else {
            satelliteStationService.lambdaUpdate().eq(RSatelliteStation::getSatelliteId, bSatellite.getId()).remove();
        }
        redisService.hSet(RedisGlobalConstant.HASH_SMC_COMMON_BSATELLITE, bSatellite.getId().toString(), JacksonUtil.toJsonString(bSatellite));
        // 记录日志
        Long satelliteId = bSatellite.getId();
        SatelliteLogInfoBO logInfo = new SatelliteLogInfoBO(satelliteId, bSatellite.getCnName(), "卫星信息变更", LocalDateTime.now());
        SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.SATELLITE_MANAGE, logInfo, satelliteId, satelliteId);
        ServiceUtil.util.rocketMQTemplate.syncSend(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, log);
        return CommonResponse.success(bSatellite.getId());
    }

    /**
     * 查询星座在轨时间
     */
    @RequestMapping("/queryConstellationLifeTime")
    public CommonResponse<BSatellite> queryConstellationLifeTime(Long constellationId, String constellationName) {
        BConstellation ety = constellationService.lambdaQuery().eq(null != constellationId, BConstellation::getId, constellationId)
                .eq(!StringUtils.isEmpty(constellationName), BConstellation::getConstellationName, constellationName)
                .one();
        if (null == ety) {
            return CommonResponse.error("星座不存在");
        }
        BSatellite satellite = satelliteService.lambdaQuery().eq(BSatellite::getConstellationId, constellationId).
                orderByAsc(BSatellite::getLaunchTime).last("limit 1 offset 0").one();
        Duration duration = Duration.between(satellite.getLaunchTime(), LocalDateTime.now());
        satellite.setRunTime(String.valueOf(duration.toMillis() / 1000));
        return CommonResponse.success(satellite);
    }

    /**
     * 查询卫星在轨时长
     */
    @RequestMapping("/querySatelliteLifeTime")
    public CommonResponse<Object> querySatelliteLifeTime(Long satelliteId, String satelliteCatalogNumber) {
        BSatellite satellite = satelliteService.lambdaQuery().eq(null != satelliteId, BSatellite::getId, satelliteId)
                .eq(!StringUtils.isEmpty(satelliteCatalogNumber), BSatellite::getCatalogNumber, satelliteCatalogNumber)
                .one();
        if (null == satellite) {
            return CommonResponse.error("卫星不存在");
        }
        Duration duration = Duration.between(satellite.getLaunchTime(), LocalDateTime.now());
        satellite.setRunTime(String.valueOf(duration.toMillis() / 1000));
        return CommonResponse.success(satellite);
    }

    /**
     * 获取卫星指令发送虚拟信道识别字
     */
    @RequestMapping("/getInstructionVirtualChannel")
    public CommonResponse<Object> getInstructionVirtualChannel(Long satelliteId) {
        BSatellite satellite = this.satelliteService.getById(satelliteId);
        String instructionVirtualChannel = satellite.getInstructionVirtualChannel();
        Map<String, String> channelMap = JacksonUtil.parseObject(instructionVirtualChannel, Map.class);
        return CommonResponse.success(channelMap);
    }

    /**
     * 查询卫星分组信息
     *
     * @return
     */
    @RequestMapping(value = "/querySatelliteGroup")
    public CommonResponse<Map<String, List<BSatellite>>> querySatelliteGroup() {
        Map<Long, String> constellationIdConstellationNameMap = constellationService.list()
                .stream()
                .collect(Collectors.toMap(BConstellation::getId, BConstellation::getConstellationName));

        List<BSatellite> satellites = satelliteService.lambdaQuery()
                .select(BSatellite::getLabelName, BSatellite::getConstellationId, BSatellite::getCnName, BSatellite::getId)
                .orderByAsc(BSatellite::getConstellationId).orderByAsc(BSatellite::getId)
                .list();

        satellites.forEach(satellite -> {
            satellite.setConstellation(constellationIdConstellationNameMap.get(satellite.getConstellationId()));
        });

        Map<String, List<BSatellite>> constellationSatellitesMap = satellites.stream()
                .collect(Collectors.groupingBy(BSatellite::getConstellation));
        return CommonResponse.success(constellationSatellitesMap);
    }

    /**
     * 卫星上行状态
     *
     * @return
     */
    @SaCheckPermission(value = {"transitInformation:display"}, mode = SaMode.OR)
    @RequestMapping(value = "/getUpStatus")
    public CommonResponse<Boolean> getUpStatus(@RequestParam Long satelliteId) {
        String redisKey = String.format(RedisGlobalConstant.STRING_SMC_SATELLITE_UP_STATUS, satelliteId);
        return CommonResponse.success(Boolean.TRUE.toString().equals(redisService.get(redisKey)));
    }

    /**
     * 授权卫星ID
     *
     * @return
     */
    @RequestMapping(value = "/getAuthSatelliteId")
    public CommonResponse<Set<Long>> getAuthSatelliteId(@RequestParam String code) {
        SUser user = ExtendedStpUtil.getUserInfo(StpUtil.getLoginIdAsLong());
        return CommonResponse.success(user.getMenuResources()
                .stream()
                .filter(e -> code.equals(e.getCode()))
                .map(SMenuResource::getSatelliteId)
                .collect(Collectors.toSet()));
    }

    /**
     * 大屏卫星分组信息
     *
     * @return
     */
    @RequestMapping(value = "/getAuthSatelliteGroup")
    public CommonResponse<?> getAuthSatelliteId() {
        Set<Long> satelliteIds = getAuthSatelliteId("screen").getInfo();
        List<BSatellite> satellites = this.satelliteService
                .lambdaQuery()
                .select(BSatellite::getId, BSatellite::getConstellationId, BSatellite::getExpInfo)
                .in(BSatellite::getId, satelliteIds)
                .orderByAsc(BSatellite::getConstellationId, BSatellite::getId)
                .list();
        Set<Long> conIds = satellites.stream().map(item -> item.getConstellationId()).collect(Collectors.toSet());
        Map<Long, List<BSatellite>> groupMap = satellites.stream().collect(Collectors.groupingBy(BSatellite::getConstellationId));
        List<BConstellation> constellationList = constellationService.lambdaQuery()
                .in(BConstellation::getId, conIds)
                .orderByAsc(BConstellation::getId)
                .list();
        constellationList.forEach(item -> {
            item.setSatelliteList(groupMap.get(item.getId()));
        });
        return CommonResponse.success(constellationList);
    }


    @RequestMapping(value = "/getAuthSatelliteList")
    public CommonResponse<Set<Long>> getAuthSatelliteList() {
        SUser user = ExtendedStpUtil.getUserInfo(StpUtil.getLoginIdAsLong());
        Set<Long> satelliteIdSet = user.getMenuResources()
                .stream()
                .filter(e -> "screen".equals(e.getCode()))
                .map(SMenuResource::getSatelliteId)
                .collect(Collectors.toSet());
        if (CollectionUtil.isNotEmpty(satelliteIdSet)) {
            CommonResponse.success(satelliteService.lambdaQuery().select(BSatellite::getCnName, BSatellite::getId).in(BSatellite::getId, satelliteIdSet).list());
        }
        return CommonResponse.success();
    }

    /**
     * 卫星统计
     *
     * @return
     */
    @RequestMapping(value = "/totalInfo")
    @SaCheckPermission(value = "screen:screen")
    public CommonResponse<SatelliteTotalVo> totalInfo() {
//        SUser user = StpUtil.getUserInfo(StpUtil.getLoginIdAsLong());
//        Set<Long> satelliteIdSet =  StrUtil.split(user.getSatellites(),",").stream().map(item->Long.valueOf(item)).collect(Collectors.toSet());

        List<BSatellite> satelliteList = satelliteService.lambdaQuery()
                .select(BSatellite::getId, BSatellite::getStatus, BSatellite::getConstellationId, BSatellite::getCnName, BSatellite::getLabelName, BSatellite::getLaunchTime, BSatellite::getAvatar, BSatellite::getRetireTime)
                .isNotNull(BSatellite::getLaunchTime).list();
        Map<Long, BConstellation> conMap = constellationService.lambdaQuery().in(BConstellation::getId, satelliteList.stream().map(item -> item.getConstellationId()).collect(Collectors.toSet())).list().stream().collect(Collectors.toMap(item -> item.getId(), e -> e));

        List<BSatellite> runSatelliteList = satelliteList.stream().filter(item -> /*satelliteIdSet.contains(item.getId()) &&*/ item.getStatus()).collect(Collectors.toList());
        AtomicLong runTime = new AtomicLong(0),
                totalTime = new AtomicLong(0);
        LocalDateTime now = LocalDateTime.now();
        satelliteList.forEach(satellite -> {
            satellite.setConstellation(conMap.get(satellite.getConstellationId()).getConstellationName());
            if (!satellite.getStatus() && ObjectUtil.isNotEmpty(satellite.getRetireTime())) {
                totalTime.getAndAdd(LocalDateTimeUtil.between(satellite.getLaunchTime(), satellite.getRetireTime(), ChronoUnit.MINUTES));
            } else {
                totalTime.getAndAdd(LocalDateTimeUtil.between(satellite.getLaunchTime(), now, ChronoUnit.MINUTES));
                runTime.getAndAdd(LocalDateTimeUtil.between(satellite.getLaunchTime(), now, ChronoUnit.MINUTES));
            }
        });
        return CommonResponse.success(SatelliteTotalVo.builder()
                .satelliteList(runSatelliteList.stream().filter(item -> StrUtil.isNotEmpty(item.getAvatar())).collect(Collectors.toList()))
                .runCount(runSatelliteList.size())
                .runTime(runTime.get())
                .totalTime(totalTime.get())
                .totalCount(satelliteList.size()).build());
    }

}
