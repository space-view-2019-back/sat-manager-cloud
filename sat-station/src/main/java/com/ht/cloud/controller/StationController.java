package com.ht.cloud.controller;

import java.io.File;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.baomidou.mybatisplus.extension.conditions.update.LambdaUpdateChainWrapper;
import com.ht.cloud.bo.ClientData;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.Detail;
import com.ht.cloud.bo.ResponseInfoBO;
import com.ht.cloud.bo.WebSocketMessage;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.BFileHistory;
import com.ht.cloud.entity.BFtpConfig;
import com.ht.cloud.entity.BProvider;
import com.ht.cloud.entity.BProviderTcp;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BSecretkey;
import com.ht.cloud.entity.BStation;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.entity.RSatelliteStation;
import com.ht.cloud.entity.RStationDetail;
import com.ht.cloud.entity.RUserMessage;
import com.ht.cloud.enums.WebSocketPushEnum;
import com.ht.cloud.service.IBFileHistoryService;
import com.ht.cloud.service.IBFtpConfigService;
import com.ht.cloud.service.IBProviderService;
import com.ht.cloud.service.IBProviderTcpService;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IBSecretkeyService;
import com.ht.cloud.service.IBStationService;
import com.ht.cloud.service.IBTelemetryPlanService;
import com.ht.cloud.service.IDEnumerateService;
import com.ht.cloud.service.IRSatelliteStationService;
import com.ht.cloud.service.IRStationDetailService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.RocketMQService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.FileUtil;
import com.ht.cloud.utils.HexUtil;
import com.ht.cloud.utils.HttpClientUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.NumberUtil;
import com.ht.cloud.utils.SecretkeyUtils;
import com.ht.cloud.vo.StationVo;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.crypto.SecureUtil;
import cn.hutool.extra.pinyin.PinyinUtil;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestController
@RequestMapping("/station")
public class StationController {

    @Autowired
    private IBStationService stationService;
    @Autowired
    private IRStationDetailService stationDetailService;
    @Autowired
    private IBSecretkeyService secretkeyService;
    @Autowired
    private IBProviderService providerService;
    @Autowired
    private IDEnumerateService enumerateService;
    @Autowired
    private IBProviderTcpService providerTcpService;
    @Autowired
    private IBSatelliteService satelliteService;
    @Autowired
    private IBFileHistoryService fileHistoryService;
    @Autowired
    private IBFtpConfigService ftpConfigService;
    @Autowired
    private IBTelemetryPlanService telemetryPlanService;
    @Autowired
    private IRedisService redisService;
    @Autowired
    private IRSatelliteStationService satelliteStationService;
    
    @Autowired
    private RocketMQService rocketMQService;

    /**
     * 获取satellite
     */
    @RequestMapping("/listStationsByCondition")
    public CommonResponse<List<BStation>> listStationsByCondition(@RequestParam String queryCondition) {
        BStation station = JacksonUtil.parseObject(queryCondition, BStation.class);
        if (null == station) {
            station = new BStation();
        }
        Boolean status = station.getStatus();
        Long providerId = station.getProviderId();
        String name = station.getName();
        /* 获取地面站信息 */
        List<BStation> stations =
            stationService.lambdaQuery().eq(providerId != null, BStation::getProviderId, providerId)
                .like(null != name, BStation::getName, name).orderByAsc(BStation::getId).list();
        List<BStation> retStaList = new ArrayList<>();
        /* 获取地面站频段和功能信息 */
        stations.forEach(item -> {
            List<RStationDetail> details =
                stationDetailService.lambdaQuery().eq(RStationDetail::getStationId, item.getId())
                    .eq(status != null, RStationDetail::getIsEnabled, status).list();
            if (CollectionUtil.isEmpty(details)) {
                return;
            }
            HashSet<String> frequencyChannels = new HashSet<>();
            HashSet<String> functions = new HashSet<>();
            BProvider provider = providerService.lambdaQuery().eq(BProvider::getId, item.getProviderId()).one();
            if (null != provider) {
                item.setProviderName(provider.getName());
            }
            details.forEach(detail -> {
                String frequencyChannel = detail.getFrequencyChannel();
                String function = detail.getFunction();
                frequencyChannels.addAll(Arrays.asList(frequencyChannel.split("\\|")));
                functions.addAll(Arrays.asList(function.split("\\|")));
            });
            item.setFrequencyChannels(frequencyChannels);
            item.setFunctions(functions);
            item.setStationDetails(details);
            retStaList.add(item);
        });
        return CommonResponse.success(retStaList);
    }

    /**
     * 新建或修改站点
     */
    @RequestMapping("/saveOrUpdateStation")
    public CommonResponse<Object> saveOrUpdateStation(@RequestParam String condition) {
        BStation station = JacksonUtil.parseObject(condition, BStation.class);
        if (null == station) {
            return CommonResponse.error("地面站信息不能为空");
        }
        /* 若为新建站点，默认设置站点启用 */
        boolean isSave = false;
        if (station.getId() == null) {
            station.setStatus(true);
            isSave = true;
        }
        if (null == station.getName()) {
            return CommonResponse.error("请输入地面站名称");
        }
        if (null == station.getEnName()) {
            String pin = PinyinUtil.getPinyin(station.getName());
            String[] pings = pin.split(" ");
            StringBuilder sb = new StringBuilder();
            for (String s : pings) {
                sb.append(s.substring(0, 1).toUpperCase());
            }
            station.setEnName(sb.toString());
        }
        /* 保存站点信息 */
        stationService.saveOrUpdate(station);
        /* 保存站点详情信息 */
        List<RStationDetail> stationDetails = station.getStationDetails();
        // 如果是新建站点，将站点ID赋到站点详情中
        Long stationId = station.getId();
        if (isSave) {
            stationDetails.forEach(item -> {
                item.setStationId(stationId);
            });
        }
        stationDetailService.lambdaUpdate().eq(RStationDetail::getStationId, stationId).remove();
        stationDetailService.saveBatch(stationDetails);
        return CommonResponse.success();
    }

    /**
     * @param ids
     *            ID集合
     * @param status
     *            状态
     * @param description
     *            描述
     * @return
     */
    @RequestMapping("/changeStatus")
    public CommonResponse<Object> changeStatus(@RequestParam("ids") String ids, @RequestParam("status") boolean status,
        @RequestParam("description") String description) {
        LambdaUpdateChainWrapper<BStation> update = stationService.lambdaUpdate().set(BStation::getStatus, status);
        if (!StringUtils.isEmpty(description)) {
            update.set(BStation::getDescription, description);
        }
        update.in(BStation::getId, Stream.of(ids.split(",")).map(Long::valueOf).collect(Collectors.toList())).update();
        LambdaUpdateChainWrapper<RSatelliteStation> update1 = satelliteStationService.lambdaUpdate().set(RSatelliteStation::getStatus, status);
        update1.in(RSatelliteStation::getStationId, Stream.of(ids.split(",")).map(Long::valueOf).collect(Collectors.toList())).update();
        return CommonResponse.success();
    }

    /**
     * @param ids
     *            ID集合
     * @param isEnabled
     *            状态(true/false)
     * @return
     */
    @RequestMapping("/changeDetailStatus")
    public CommonResponse<Object> changeDetailStatus(@RequestParam("ids") String ids,
        @RequestParam("isEnabled") boolean isEnabled) {
        List<Long> staIds = Stream.of(ids.split(",")).map(Long::valueOf).collect(Collectors.toList());
        LambdaUpdateChainWrapper<RStationDetail> update =
            stationDetailService.lambdaUpdate().set(RStationDetail::getIsEnabled, isEnabled);
        update.in(RStationDetail::getId, staIds).update();
        List<RStationDetail> curStaList = stationDetailService.lambdaQuery().in(RStationDetail::getId, staIds).list();
        if (CollectionUtil.isNotEmpty(curStaList)) {
            RStationDetail firstSta = curStaList.get(0);
            List<RStationDetail> allStaList =
                stationDetailService.lambdaQuery().in(RStationDetail::getStationId, firstSta.getStationId()).list();
            boolean staHdrStatus = false;
            for (RStationDetail satDtl : allStaList) {
                if (satDtl.getIsEnabled()) {
                    staHdrStatus = satDtl.getIsEnabled();
                }
            }
            stationService.lambdaUpdate().eq(BStation::getId, firstSta.getStationId())
                .set(BStation::getStatus, staHdrStatus).update();
        }
        return CommonResponse.success();
    }

    /**
     * 删除站点
     */
    @RequestMapping("/removeStation")
    public CommonResponse<Object> removeStation(Long[] id) {
        /* 删除站点 */
        stationService.lambdaUpdate().in(BStation::getId, id);
        /* 删除站点详情 */
        stationDetailService.lambdaUpdate().in(RStationDetail::getStationId, id).remove();
        satelliteStationService.lambdaUpdate().in(RSatelliteStation::getStationId,id).remove();
        return CommonResponse.success();
    }

    /**
     * 秘钥文件生成,每月25日之前生成下个月所需的秘钥,用户指定月份;
     * <p>
     * * @param time 指定生成秘钥的日期
     *
     * @return
     * @throws Exception
     */
    @RequestMapping("/generateSecretKey")
    public CommonResponse generateSecretKey(String time) throws Exception {
        Long providerId = 3L;
        BFtpConfig ftpConfig = ftpConfigService.lambdaQuery().eq(BFtpConfig::getType, "key_push")
            .eq(BFtpConfig::getProviderId, providerId).one();
        if (null == ftpConfig) {
            log.info("ftp配置缺失");
            return CommonResponse.error("");
        }
        String path = ftpConfig.getDownloadPath();
        DateTimeFormatter df = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        LocalDateTime time1 = LocalDateTime.parse(time, df);
        Integer isTest = Integer.valueOf(enumerateService.getById(1).getValue());
        List<BProviderTcp> providerTcps = new ArrayList<>();
        if (0 == isTest) {
            // 获取tcp is_test = enum 的所有供应商
            List<BProviderTcp> providerTcp = providerTcpService.queryTestFalse(providerId);
            providerTcps.addAll(providerTcp);
        } else {
            List<BProviderTcp> providerTcp = providerTcpService.queryTestTrue(providerId);
            providerTcps.addAll(providerTcp);
        }
        if (providerTcps.size() == 0) {
            log.info("providerTcp为空");
            return CommonResponse.error("");
        }
        for (BProviderTcp providerTcp : providerTcps) {
            int year = time1.getYear();
            List<String> fullDay = SecretkeyUtils.getMonthFullDay(year, time1.getMonthValue());
            List<BSecretkey> secretkeys = new ArrayList<>();
            for (int i = 0; i < fullDay.size(); i++) {
                String a = SecretkeyUtils.genRandomNum(10);
                String b = HexUtil.toFixedLengthHexString(Long.valueOf(a), 8);
                BSecretkey secretkey = new BSecretkey();
                secretkey.setProviderId(providerTcp.getProviderId());
                secretkey.setSecretkey(b);
                secretkey.setIsEffect(true);
                secretkey.setEffectiveTime(LocalDateTime.parse(fullDay.get(i), df));
                secretkeys.add(secretkey);
            }
            if (secretkeys.size() != fullDay.size()) {
                log.info("秘钥生成异常");
                return CommonResponse.error("");
            }
            // 生成秘钥文件
            File file = new File(path);
            if (!file.exists()) {
                boolean mkdir = file.mkdirs();
                log.info("创建文件夹结果为: " + mkdir);
                if (!mkdir) {
                    log.info("文件创建异常");
                    return CommonResponse.error("");
                }
            }
            if (file.isDirectory()) {
                String fileName = "QX0101_" + "00000001_" + "MY_"
                    + DateUtil.format(LocalDateTime.now(), "yyyyMMdd_HHmmss") + "_" + "00000" + "_" + "0001" + ".txt";
                String filepath = path + "/" + fileName;
                FileUtil.writeFileContext(secretkeys, filepath);
                // 入库fileHistory
                BFileHistory fileHistory = new BFileHistory();
                // 获取文件的MD5
                String MD5 = SecureUtil.md5(new File(filepath));
                fileHistory.setMd5(MD5);
                // 获取文件大小
                Integer fileSize = FileUtil.getFileSize(new File(filepath));
                fileHistory.setFileSize(fileSize.longValue());
                fileHistory.setFileName(fileName);
                fileHistory.setSrcFilePath(filepath);
                BSatellite satellite = satelliteService.getById(providerTcp.getSatelliteId());
                fileHistory.setSatelliteCatlogNum(satellite.getStationCatalogNumber());
                fileHistory.setFtpId(1L);
                fileHistory.setStatus(1);
                fileHistory.setType("key_push");
                fileHistoryService.save(fileHistory);
                for (BSecretkey secretkey : secretkeys) {
                    secretkey.setFileHistoryId(fileHistory.getId());
                }
            }
            LocalDateTime start = DateUtil.parseLocalDateTime(fullDay.get(0));
            LocalDateTime end = DateUtil.parseLocalDateTime(fullDay.get(fullDay.size() - 1));
            secretkeyService.lambdaUpdate().between(BSecretkey::getEffectiveTime, start, end)
                .set(BSecretkey::getIsEffect, false).update();
            /* save new secretKeys */
            secretkeyService.saveBatch(secretkeys);
        }
        return CommonResponse.success("");
    }

    @RequestMapping("/receiveInfo")
    public CommonResponse<StationVo> receiveInfo(Long satelliteId,Long telemetryPlanId) {
        StationVo ret = new StationVo();
        if (null == satelliteId
                || null == telemetryPlanId) {
            return CommonResponse.success(ret);
        }
        BTelemetryPlan planInfo =  telemetryPlanService.getById(telemetryPlanId);
        if(null != planInfo) {
            ret.setPlanned(planInfo.getReceiveStationId());
            //最新地面站标识
            String statcionKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_RECEIVE_SATELLITE_STATION, satelliteId);
            Object ingStaId = redisService.get(statcionKey);
            if (null != ingStaId) {
                ret.setReceive(stationService.getStationByCache(ingStaId.toString()).getId());
            }
            ingStaId = redisService.get(statcionKey.concat("send"));
            if (null != ingStaId) {
                ret.setSend(stationService.getStationByCache(ingStaId.toString()).getId());
            }
        }
        return CommonResponse.success(ret);
    }
    
    @RequestMapping("/change")
    public CommonResponse<Object> change(Long telemetryPlanId,Long stationId) {
        if (null == telemetryPlanId
            || null ==  stationId) {
            return CommonResponse.error("参数错误！！");
        }else {
            
        }
//        if(telemetryPlanId >1L) {
//            return CommonResponse.error("参数错误！！");
//        }
        BTelemetryPlan planInfo =  telemetryPlanService.getById(telemetryPlanId);
        if(ObjectUtil.isEmpty(planInfo)) {
          return CommonResponse.error("圈次ID错误！！");
        }
        if (ObjectUtil.isNotEmpty(planInfo.getActualEndTime())) {
            return CommonResponse.error("圈次已结束，禁止切换..");
        }
        BStation staInfo =  stationService.getById(stationId);
        if(ObjectUtil.isEmpty(staInfo)) {
          return CommonResponse.error("站点ID错误！！");
        }
        /*查询当前圈次*/
        String telemetryKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_SATELLITE_ID_TELEMETRY_PLAN, planInfo.getSatelliteId());
        Object telemetryInfo =  redisService.get(telemetryKey);
        planInfo.setSendStationId(staInfo.getId());
        telemetryPlanService.saveOrUpdate(planInfo);
        LocalDateTime checkTime = LocalDateTime.now().minusMinutes(20);
        //当前圈次和过境圈次匹配
        if (null != telemetryInfo && planInfo.getId().equals(Long.valueOf(telemetryInfo.toString()))) {
            // 目标地址
            String statcionKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_RECEIVE_SATELLITE_STATION, planInfo.getSatelliteId());
            redisService.set(statcionKey.concat("lock"), staInfo.getProviderId());
            redisService.set(statcionKey.concat("send"), staInfo.getBitMark());
            log.info("圈次#{},更新Redis信息为【{}】",telemetryPlanId,staInfo.getBitMark());
            pushStationMsg(planInfo, staInfo);
        }else {
            //不配，找最近的未过境圈次
            List<BTelemetryPlan> planList =  telemetryPlanService.lambdaQuery().eq(BTelemetryPlan::getSatelliteId, planInfo.getSatelliteId())
                .isNull(BTelemetryPlan::getActualStartTime)
                .ge(BTelemetryPlan::getScheduledStartTime, checkTime).orderByAsc(BTelemetryPlan::getScheduledStartTime).list();
            if(CollectionUtil.isNotEmpty(planList)) {
                planInfo = planList.get(0);
                staInfo =  stationService.getById(planInfo.getSendStationId());
                if(ObjectUtil.isEmpty(staInfo)) {
                    return CommonResponse.error("站点ID错误！！");
                }
                //打算过境的ID相匹配
                if(planInfo.getId().equals(telemetryPlanId)) {
                    String statcionKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_RECEIVE_SATELLITE_STATION, planInfo.getSatelliteId());
                    redisService.set(statcionKey.concat("lock"), staInfo.getProviderId());
                    redisService.set(statcionKey.concat("send"), staInfo.getBitMark());
                    log.info("圈次#{},更新即将过境Redis信息为【{}】",telemetryPlanId,staInfo.getBitMark());
                    pushStationMsg(planInfo, staInfo);
                }else {
                    return CommonResponse.error("与即将过境圈次不一致，切换失败"); 
                }
            }else {
                return CommonResponse.error("即将过境圈为空，切换失败"); 
            }
        }
        log.info("圈次#{},切换至【{}】",telemetryPlanId,staInfo.getName());
        return CommonResponse.success();
    }
    
    private String  STATION_PORP_MSG="圈次：%s, 遥控站点已切站至【%s】";
    private void pushStationMsg(BTelemetryPlan planInfo,BStation staInfo) {
        String msg = String.format(STATION_PORP_MSG, planInfo.getCode(), staInfo.getName());
        log.info("提示信息==== >>>>>>>>>>>>>>" + msg);
        RUserMessage userMsg = new RUserMessage();
        userMsg.setId(1L);
        userMsg.setMsgType(1);
        userMsg.setLabel("站点切换");
        userMsg.setMessage(msg);
        userMsg.setTitle(userMsg.getLabel());
        //推送给发令权限相关人员
        WebSocketMessage msgInfo =
            new WebSocketMessage(WebSocketPushEnum.USER, stationService.getSendDirectlyUser(), JacksonUtil.toJsonString(userMsg));
        rocketMQService.asyncSendOrderly(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG, msgInfo);
    }

    /*@RequestMapping("/receiveInfo")
    public CommonResponse<StationVo> receiveInfo(Long satelliteId,Long stationId, Long telemetryPlanId) {
        StationVo ret = new StationVo();
        if (null == satelliteId
            || null == stationId) {
            return CommonResponse.error("参数不全");
        }
        List<BProvider> pList  =   providerService.lambdaQuery().eq(BProvider::getIsDisable, false).list();
        String telemetryKey = null;
        boolean isIng = false;
        for (BProvider pro : pList) {
            telemetryKey =
                String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_PROVIDER_SATELLITE_ID_TELEMETRY_PLAN,
                    pro.getId(), satelliteId);
            isIng = ObjectUtils.isNotEmpty(redisService.get(telemetryKey));
        }
        if (!isIng) {
            // 没有过境 ，查询前后30分钟的数据
            LocalDateTime now = DateUtil.nowWithoutMillisecond();
            List<BTelemetryPlan> planList =
                telemetryPlanService.lambdaQuery().eq(BTelemetryPlan::getSatelliteId, satelliteId)
                    .eq(BTelemetryPlan::getStatus, TaskStatusEnum.NORMAL.getStatus())
                    .between(BTelemetryPlan::getScheduledStartTime, now.minusMinutes(30), now.plusMinutes(30))
                    .orderByAsc(BTelemetryPlan::getScheduledStartTime).list();
            if (CollectionUtils.isEmpty(planList)) {
                BSatellite satellite = satelliteService.lambdaQuery().eq(BSatellite::getId, satelliteId)
                    .isNotNull(BSatellite::getStationCatalogNumber).one();
                BStation station =
                    stationService.lambdaQuery().eq(BStation::getId, stationId).isNotNull(BStation::getBitMark).one();
                if (null == station) {
                    return CommonResponse.error("地面站不存在或标识配置错误，请检查");
                }
                 自主发送，创建圈次
                BTelemetryPlan telemetryPlan = new BTelemetryPlan();
                telemetryPlan.setScheduledStartTime(now);
                telemetryPlan.setScheduledEndTime(now.plusMinutes(30));
                telemetryPlan.setActualStartTime(now);
                telemetryPlan.setIsAutoAdd(true);
                telemetryPlan.setSatelliteId(satelliteId);
                telemetryPlan.setCode(satellite.getEnName().toUpperCase() + "_" + DateUtil.format(now, "yyMMddHHmm"));
                telemetryPlan.setUpdateTime(now);
                telemetryPlan.setStatus(TaskStatusEnum.NORMAL.getStatus());
                telemetryPlan.setIsAutoAdd(true);
                telemetryPlan.setStation(station.getName().concat("_盲发"));
                telemetryPlan.setStationId(stationId);
                telemetryPlanService.save(telemetryPlan);
                log.info("自动添加圈次", telemetryPlan.getId());
                ret.setPlanInfo(telemetryPlan);
            } else {
                ret.setPlanInfo(planList.get(0));
            }
        }else {
            //返回过境圈次信息
            BTelemetryPlan planInfo =  telemetryPlanService.getById(Long.valueOf(telemetryKey));
            ret.setPlanInfo(planInfo);
            //最新地面站标识
            String statcionKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_RECEIVE_SATELLITE_STATION, satelliteId);
            Object ingStaId = redisService.get(statcionKey);
            if (null != ingStaId) {
                Long staId = stationService.getStationId(ingStaId.toString());
                ret.setReceive(staId);
            }
            ingStaId = redisService.get(statcionKey.concat("send"));
            if (null != ingStaId) {
                Long staId = stationService.getStationId(ingStaId.toString());
                ret.setSend(staId);
            }
        }
        ret.setPlanned(ret.getPlanInfo().getStationId());
        return CommonResponse.success(ret);
    }*/

    /**
     * 删除秘钥
     *
     * @param historyId
     *            file_historyId
     * @return
     */
    @RequestMapping("/deleteSecretkey")
    public CommonResponse deleteSecretkey(Long historyId) {
        fileHistoryService.lambdaUpdate().eq(BFileHistory::getId, historyId).remove();
        secretkeyService.lambdaUpdate().eq(BSecretkey::getFileHistoryId, historyId).remove();
        return CommonResponse.success("");
    }

    /**
     * 站点实时信息接口
     */
//    @RequestMapping("/stationRealTimeInfo")
//    public CommonResponse stationRealTimeInfo(String satelliteCatlogNum) {
//        String url = "http://124.115.219.22:8070/DSI23/SQL/StationRTIs";
//        String response = "";
//        if (null != satelliteCatlogNum && !"".equals(satelliteCatlogNum)) {
//            String url1 = url + "/" + satelliteCatlogNum;
//            response = HttpClientUtil.doGet(url1);
//        } else {
//            response = HttpClientUtil.doGet(url);
//        }
//        ResponseInfoBO responseInfoBO = JacksonUtil.parseObject(response, ResponseInfoBO.class);
//        List<BStation> stations = stationService.lambdaQuery().eq(BStation::getProviderId, 3).list();
//        List<Long> updateIds = new ArrayList<>();
//        if (null != responseInfoBO) {
//            List<ClientData> data = responseInfoBO.getData();
//            List<String> names = new ArrayList<>();
//            for (ClientData clientData : data) {
//                String bitMakr = String.valueOf(Long.toHexString(clientData.getStationId())).toUpperCase();
//                if (!"21550001".equals(bitMakr)) {
//                    BStation station = stationService.lambdaQuery().eq(BStation::getName, clientData.getStationName()).one();
//                    if (null == station) {
//                        station = new BStation();
//                        station.setBitMark(bitMakr);
//                        station.setName(clientData.getStationName());
//                    }
//                    /*如果有英文名直接放入,如果没有则判断是否有同名,如有同名则在同名的基础上后缀数字+1 */
//                    if (null == station.getEnName()) {
//                        String pin = PinyinUtil.getPinyin(clientData.getStationName());
//                        String[] pings = pin.split(" ");
//                        StringBuilder sb = new StringBuilder();
//                        for (String s : pings) {
//                            sb.append(s.substring(0, 1).toUpperCase());
//                        }
//                        BStation bStation = stationService.lambdaQuery().like(BStation::getEnName, sb)
//                            .orderByDesc(BStation::getEnName).last("limit 1 offset 0").one();
//                        if (null == bStation) {
//                            station.setEnName(sb.toString());
//                        } else {
//                            // 判断英文名中是否包含数字
//                            Boolean isContainNumber = true;
//                            String enName = bStation.getEnName();
//                            isContainNumber = NumberUtil.HasDigit(enName);
//                            if (isContainNumber) {
//                                Integer num = Integer.parseInt(NumberUtil.getNumbers(enName)) + 1;
//                                station.setEnName(sb + "_" + num);
//                            } else {
//                                station.setEnName(sb + "_01");
//                            }
//                        }
//                    }
//                    station.setProviderId(3L);
//                    station.setLongitude(clientData.getLongitude());
//                    station.setLatitude(clientData.getLatitude());
//                    station.setAltitude(clientData.getAltitude());
//                    station.setAntennaAperture(clientData.getAntennaAperture());
//                    station.setManager(clientData.getManager());
//                    station.setManagerMobile(clientData.getManagerMobile());
//                    station.setStatus(clientData.getStatus());
//                    station.setDescription(clientData.getDescription());
//                    station.setIsPassing(clientData.getIsPassing());
//                    station.setCurrentElevation(clientData.getCurrentElevation());
//                    station.setBitMark(bitMakr);
//                    names.add(station.getName());
//                    stationService.saveOrUpdate(station);
//                    updateIds.add(station.getId());
//                    List<Detail> details = clientData.getDetails();
//                    stationDetailService.lambdaUpdate().eq(RStationDetail::getStationId, station.getId()).remove();
//                    if (CollectionUtil.isNotEmpty(details)) {
//                        for (Detail detail : details) {
//                            RStationDetail stationDetail = new RStationDetail();
//                            stationDetail.setStationId(station.getId());
//                            stationDetail.setFrequencyChannel(detail.getFrequencyChannel().replaceAll("、", "|"));
//                            stationDetail.setFunction(detail.getFunction().replaceAll("\\+", "|"));
//                            stationDetail.setEirp(detail.getEirp());
//                            stationDetail.setGPerT(detail.getGPerT());
//                            stationDetail.setReceiverSensitivity(detail.getReceiverSensitivity());
//                            stationDetail.setAntennaGain(detail.getAntennaGain());
//                            stationDetail.setMinElevation(detail.getMinElevation());
//                            stationDetail.setMaxElevation(detail.getMaxElevation());
//                            stationDetail.setIsEnabled(station.getStatus());
//                            stationDetailService.saveOrUpdate(stationDetail);
//                        }
//                    }
//                }
//            }
//            // 如果寰宇地面站减少,减少的地面站状态设置为false
//            List<Long> stationIds = new ArrayList<>();
//            for (BStation station : stations) {
//                stationIds.add(station.getId());
//            }
//            List<Long> intersection =
//                stationIds.stream().filter(item -> updateIds.contains(item)).collect(Collectors.toList());
//            stationIds.removeAll(intersection);
//            if (stationIds.size() > 0) {
//                stationService.lambdaUpdate().in(BStation::getId, stationIds).set(BStation::getStatus, false).update();
//                stationDetailService.lambdaUpdate().in(RStationDetail::getStationId, stationIds)
//                    .set(RStationDetail::getIsEnabled, false).update();
//            }
//            return CommonResponse.success("地面站: " + names.toString() + "实时信息更新成功");
//        } else {
//            return CommonResponse.error("无站点实时信息");
//        }
//    }
}
