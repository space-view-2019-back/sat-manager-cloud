package com.ht.cloud.controller;

import java.io.File;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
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
import com.ht.cloud.entity.BFileHistory;
import com.ht.cloud.entity.BFtpConfig;
import com.ht.cloud.entity.BProvider;
import com.ht.cloud.entity.BProviderTcp;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BSecretkey;
import com.ht.cloud.entity.BStation;
import com.ht.cloud.entity.RStationDetail;
import com.ht.cloud.service.IBFileHistoryService;
import com.ht.cloud.service.IBFtpConfigService;
import com.ht.cloud.service.IBProviderService;
import com.ht.cloud.service.IBProviderTcpService;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IBSecretkeyService;
import com.ht.cloud.service.IBStationService;
import com.ht.cloud.service.IDEnumerateService;
import com.ht.cloud.service.IRStationDetailService;
import com.ht.cloud.utils.FileUtil;
import com.ht.cloud.utils.HexUtil;
import com.ht.cloud.utils.HttpClientUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.SecretkeyUtils;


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

    /**
     * 获取satellite
     */
    @RequestMapping("/listStationsByCondition")
    public CommonResponse<List<BStation>> listStationsByCondition(@RequestParam String queryCondition ) {
        BStation station = JacksonUtil.parseObject(queryCondition, BStation.class);
        if(null == station) {
           station = new BStation();
        }
        Boolean status = station.getStatus();
        /* 获取地面站信息 */
        List<BStation> stations = stationService.lambdaQuery()
                .eq(status != null, BStation::getStatus, status)
                .orderByAsc(BStation::getId).list();
        /* 获取地面站频段和功能信息 */
        stations.forEach(item -> {
            List<RStationDetail> details = stationDetailService.lambdaQuery()
                    .eq(RStationDetail::getStationId, item.getId()).list();
            HashSet<String> frequencyChannels = new HashSet<>();
            HashSet<String> functions = new HashSet<>();
            details.forEach(detail -> {
                String frequencyChannel = detail.getFrequencyChannel();
                String function = detail.getFunction();
                frequencyChannels.addAll(Arrays.asList(frequencyChannel.split("\\|")));
                functions.addAll(Arrays.asList(function.split("\\|")));
            });
            item.setFrequencyChannels(frequencyChannels);
            item.setFunctions(functions);
            item.setDetails(details);
        });
        return CommonResponse.success(stations);
    }

    /**
     * 新建或修改站点
     */
    @RequestMapping("/saveOrUpdateStation")
    public CommonResponse<Object> saveOrUpdateStation(@RequestParam String condition ) {
        BStation station = JacksonUtil.parseObject(condition, BStation.class);
        if(null == station) {
            return CommonResponse.error("地面站信息不能为空");
        }
        /* 若为新建站点，默认设置站点启用 */
        boolean isSave = false;
        if (station.getId() == null) {
            station.setStatus(true);
            isSave = true;
        }
        /* 保存站点信息 */
        stationService.save(station);
        /* 保存站点详情信息 */
        List<RStationDetail> stationDetails = station.getDetails();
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
     * 
     * @param ids           ID集合
     * @param status        状态
     * @param description   描述
     * @return
     */
    @RequestMapping("/changeStatus")
    public CommonResponse<Object> changeStatus(@RequestParam("ids") String ids,@RequestParam("status") boolean status,@RequestParam ("description")String description) {
        LambdaUpdateChainWrapper<BStation> update = stationService.lambdaUpdate().set(BStation::getStatus, !status);
        if (!StringUtils.isEmpty(description)) {
            update.set(BStation::getDescription, description);
        }
        update.in(BStation::getId,Stream.of(ids.split(",")).map(Long::valueOf).collect(Collectors.toList())).update();
        return CommonResponse.success();
    }

    /**
     * 删除站点
     */
    @RequestMapping("/removeStation")
    public CommonResponse<Object> removeStation(Long id) {
        /* 删除站点 */
        stationService.lambdaUpdate().eq(BStation::getId, id).remove();
        /* 删除站点详情 */
        stationDetailService.lambdaUpdate().eq(RStationDetail::getStationId, id).remove();
        return CommonResponse.success();
    }
    
    /**
     * 秘钥文件生成,每月25日之前生成下个月所需的秘钥,用户指定月份;
     *
     * @param path 秘钥文件存储路径
     * @param time 指定生成秘钥的日期
     * @return
     * @throws Exception
     */
    @RequestMapping("/generateSecretKey")
    public CommonResponse generateSecretKey(String path, String time) throws Exception {
        DateTimeFormatter df = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        LocalDateTime time1 = LocalDateTime.parse(time, df);
        Integer isTest = Integer.valueOf(enumerateService.getById(1).getValue());
        List<BProviderTcp> providerTcps = new ArrayList<>();
        if (0 == isTest) {
            //获取tcp  is_test = enum 的所有供应商
            List<BProviderTcp> providerTcp = providerTcpService.queryTestFalse();
            providerTcps.addAll(providerTcp);
        } else {
            List<BProviderTcp> providerTcp = providerTcpService.queryTestTrue();
            providerTcps.addAll(providerTcp);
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
            //生成秘钥文件
            BProvider provider = providerService.getById(providerTcp.getProviderId());
            File file = new File(path);
            if (file.isDirectory()) {
                //String fileName = provider.getName() + year + "年" + time1.getMonthValue() + "" + "月份秘钥表" + ".txt";
                Date date = new Date();
                String Yearstr = String.valueOf(date.getYear());
                String MouthStr = String.valueOf(date.getMonth());
                String Daystr = String.valueOf(date.getDay());
                String Hourstr = String.valueOf(date.getHours());
                String Minutestr = String.valueOf(date.getMinutes());
                String Secondstr = String.valueOf(date.getSeconds());
                String fileName = "QX0101" + "00000001" + "MY" + Yearstr + MouthStr + Daystr + Hourstr + Minutestr + Secondstr + "00000" + "0001" + ".txt";
                String filepath = path + "\\" + fileName;
                //校验是否有同名文件
                Boolean isExists = FileUtil.fileExists(filepath);
                if (isExists) {
                    return CommonResponse.error("已有同名文件");
                }
                FileUtil.writeFileContext(secretkeys, filepath);
                //入库fileHistory
                BFileHistory fileHistory = new BFileHistory();
                //获取文件的MD5
                String MD5 = FileUtil.getMD5(filepath);
                fileHistory.setMd5(MD5);
                //获取文件大小
                Integer fileSize = FileUtil.getFileSize(new File(filepath));
                fileHistory.setFileSize(fileSize);
                fileHistory.setFileName(fileName);
                fileHistory.setSrcFilePath(filepath);
                BSatellite satellite = satelliteService.getById(providerTcp.getSatelliteId());
                fileHistory.setSatelliteCatlogNum(satellite.getStationCatalogNumber());
                fileHistory.setFtpId(1L);
                fileHistory.setStatus(1L);
                fileHistory.setType("key_push");
                fileHistoryService.save(fileHistory);
                for (BSecretkey secretkey : secretkeys) {
                    secretkey.setFileHistoryId(fileHistory.getId());
                }
                /* 保存ftpConfig */
                BFtpConfig ftpConfig = new BFtpConfig();
                ftpConfig.setFtpUser("sat");
                ftpConfig.setProviderId(provider.getId());
                ftpConfig.setName(provider.getName() + "秘钥推送");
                ftpConfig.setHost("192.168.10.122");
                ftpConfig.setPort(21L);
                ftpConfig.setType("key_push");
                ftpConfig.setFtpPwd("123123q");
                ftpConfig.setDownloadPath(filepath);
                ftpConfig.setFunction(2);
                ftpConfig.setSatelliteCatlogNum(satellite.getStationCatalogNumber());
                ftpConfigService.save(ftpConfig);
            }
            /* save secretKeys */
            secretkeyService.saveBatch(secretkeys);
        }
        return CommonResponse.success("");
    }

    /**
     * 删除秘钥
     *
     * @param historyId file_historyId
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
    @RequestMapping("/stationRealTimeInfo")
    public CommonResponse stationRealTimeInfo(String satelliteCatlogNum) {
        String url = "http://124.115.219.22:8070/DSI23/SQL/StationRTIs";
        String response = "";
        if (null != satelliteCatlogNum && !"".equals(satelliteCatlogNum)) {
            String url1 = url + "/" + satelliteCatlogNum;
            response = HttpClientUtil.doGet(url1);
        } else {
            response = HttpClientUtil.doGet(url);
        }
        ResponseInfoBO responseInfoBO = JacksonUtil.parseObject(response, ResponseInfoBO.class);
        if (null != responseInfoBO) {
            List<ClientData> data = responseInfoBO.getData();
            for (ClientData clientData : data) {
                BStation station1 = stationService.getById(clientData.getStationId());
                if (null == station1) {
                    return CommonResponse.error("无对应地面站");
                }
                station1.setId(clientData.getStationId());
                station1.setName(clientData.getStationName());
                station1.setProviderId(clientData.getProvider());
                station1.setLongitude(clientData.getLongitude());
                station1.setLatitude(clientData.getLatitude());
                station1.setAltitude(clientData.getAltitude());
                station1.setAntennaAperture(clientData.getAntennaAperture());
                station1.setManager(clientData.getManager());
                station1.setManagerMobile(clientData.getManagerMobile());
                station1.setStatus(clientData.getStatus());
                station1.setDescription(clientData.getDescription());
                station1.setIsPassing(clientData.getIsPassing());
                station1.setCurrentElevation(clientData.getCurrentElevation());
                stationService.saveOrUpdate(station1);
                List<Detail> details = clientData.getDetails();
                for (Detail detail : details) {
                    RStationDetail stationDetail = stationDetailService.lambdaQuery()
                            .eq(RStationDetail::getStationId, station1.getId())
                            .eq(RStationDetail::getFunction, detail.getFunction())
                            .one();
                    if (null == stationDetail) {
                        return CommonResponse.error("无对应地面站详情");
                    }
                    stationDetail.setFrequencyChannel(detail.getFrequencyChannel());
                    stationDetail.setGPerT(detail.getGPerT());
                    stationDetail.setEirp(detail.getEirp());
                    stationDetail.setReceiverSensitivity(detail.getReceiverSensitivity());
                    stationDetail.setAntennaGain(detail.getAntennaGain());
                    stationDetail.setMinElevation(detail.getMinElevation());
                    stationDetail.setMaxElevation(detail.getMaxElevation());
                    stationDetailService.saveOrUpdate(stationDetail);
                }
            }
        }
        return CommonResponse.success("站点实时信息更新成功");
    }
}
