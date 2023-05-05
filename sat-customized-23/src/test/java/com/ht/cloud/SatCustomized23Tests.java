package com.ht.cloud;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.date.DatePattern;
import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.extra.ftp.AbstractFtp;
import cn.hutool.extra.ftp.FtpMode;
import com.ht.cloud.bo.ChannelDatPushInfo;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.FixChannelData;
import com.ht.cloud.bo.FramePlayBackConfig;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.controller.DataTransmissionController;
import com.ht.cloud.dataHandler.DataTransmissionDataHandler;
import com.ht.cloud.entity.*;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.rocketmq.ChannelDataMsgConsumer;
import com.ht.cloud.schedule.systemMonitor.bo.ProcessStatus;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.*;
import com.ht.cloud.vo.TelemetryParseConfig;
import com.obs.services.model.ObsObject;
import lombok.extern.slf4j.Slf4j;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringRunner;

import java.io.*;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Matcher;
import java.util.stream.Collectors;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-07-14
 **/

@Slf4j
@RunWith(SpringRunner.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class SatCustomized23Tests {
    @Autowired
    private IRedisService redisService;

    @Autowired
    private IBFtpConfigService ftpConfigService;

    @Autowired
    private DataTransmissionController dataTransmissionController;

    @Autowired
    IBDataTransmissionTaskService dataTransmissionTaskService;

    @Test
    public void test() {
        FramePlayBackConfig config = new FramePlayBackConfig();
        TelemetryParseConfig parseConfig = new TelemetryParseConfig(8L, LocalDateTime.now(), true, true, true, false);
        config.setSatelliteId(8L);
        config.setHexData("1ACFFC1DB5130A86B7DA036F3AC3F00001080039C0F000010B034F000FDB96E74A43057D0DF2CAE9EF02D305D7191946D73D98AFB74E27C9174AD70957BF2809D70977A977A977F65789D789578957895789576FD709D6F9A1D8DD8C01E647E84296489648964809C4CEF109FFF65E85C908D6085D0958015A00CA9B449B454BC676A374BF6E518F516ED108D60BD7A91714D709E51DD7A4349AD73BF82CBFAE74AD73944A94D709CD547FA17912F700D500DE528C5DE76AFF5C7910F706DA028D30FD48FD33FE1DD773B96FD1E1B109D3CEF009E70CD70A28F7D708D70ED71B28F78EEFD9FC3394F9EE4EF7D821E02ED7082894D7095ACBD70A28F7D708D70ED71B28F7DC0AD72D00B2D7493B3DCC1B4D31954E091380E9D16D847CD7452F90D674582FF517E502D610E9168603DD17C913DC08D837C258DD03D709D709D709D709D709D709D7C9D709C7098709CBF32709DDE6D70BE309D7BFD7BC3737D74500A4D723F309A7D4B709D40D4E09D7C93708D709C6A1D709D709D709D7098009D709D709D709D709D709D709D709D70998D10309E80B704D96A328D7A003DDF1B7094E89F79945090F0BCD0FF731D74B9439E54488A28C77AE0B260FD7C3D709D709D709D709D709D709190351BE0D09E409CF07C709CEC01B09C7B7383239A5F722017BD176D175271D271DD71126ABD719D6E9F7F62849C7F6280957F6E424");
        config.setParseConfig(parseConfig);
        config.setInterval(0);
        CommonResponse<Object> response = ServiceUtil.serviceUtil.gateWayService.playBackString(config);
        if (response.isStatus()) {
            log.info("{}数传帧{}中遥测帧成功发送到遥测解析微服务！！！");
        } else {
            log.error("{}数传帧{}中遥测帧送到遥测解析微服务失败！原因：{}");
        }
    }

    @Test
    public void testFtpUpload() {
        File file = new File("E:\\Download\\新建文本文档.txt");
        BFtpConfig ftpConfig = ftpConfigService.lambdaQuery().eq(BFtpConfig::getName, "气象DCS文件上传").one();
        /* 上传数据到FTP */
        AbstractFtp ftp = FtpUtil.createFtp(ftpConfig, FtpMode.Passive);
        ftp.upload(ftpConfig.getUploadPath(), file);
        FtpUtil.close(ftp);
    }


    @Test
    public void testMQinfo() {
        String message = "{\"pushPathList\":[\"http://116.205.233.38:8802/tianmu/channel/QX03/20230109205424623/CAN数据.dat\",\"http://116.205.233.38:8802/tianmu/channel/QX03/20230109205424623/科学数据.dat\",\"http://116.205.233.38:8802/tianmu/channel/QX03/20230109205424623/定位数据.dat\",\"http://116.205.233.38:8802/tianmu/channel/QX03/20230109205424623/空帧.dat\",\"http://116.205.233.38:8802/tianmu/channel/QX03/20230109205424623/DCS数据.dat\",\"http://116.205.233.38:8802/tianmu/channel/QX03/20230109205424623/实时遥测数据.dat\"],\"satelliteName\":\"QX03\",\"time\":\"2023-01-09 20:00:58\",\"satelliteId\":\"19\",\"taskId\":\"1610887913682239488\"}";
        ChannelDatPushInfo pushInfo = JacksonUtil.parseObject(message, ChannelDatPushInfo.class);

        String outputFolderPath =  String.format( CacheUtil.getEnum23Value("DataTransmissionOutputFolderPath"),pushInfo.getSatelliteName(),DateUtil.format(pushInfo.getTime(), "yyyyMMdd") );
        File outputFolder = new File(outputFolderPath);
        if (!outputFolder.exists()) {
            outputFolder.mkdirs();
        }
        pushInfo.getPushPathList().forEach(url->{
            log.info("开始下载》》》 {}",url);
            HttpUtil.downloadFile(url,new File(outputFolderPath+ FileUtil.getName(url)));
        });
        log.info("下载完成，调用虚拟信道处理服务");
        dataTransmissionController.changeNameAndNotify(pushInfo.getSatelliteId(),pushInfo.getTaskId());
    }

    /**
     * 数传文件处理
     */
    @Test
    public void handleDataTransmissionFile() throws Exception {
        // File scFolder = new File("E:\\Download\\allSCData");
        // String[] scFileNames = scFolder.list();
        // int count = 1;
        // for (String scFileName : scFileNames) {
        //     log.info("当前第{}个文件", count++);
        String path="E:\\文档\\运管\\meiying\\AIS数据A机_2023-02-11_18-47-04-452";
        String sourceFilePath = path+".dat";
        String outputFolderPath = path+"\\";
        // new DataTransmissionDataHandler(11L, null, source, output).handleFile();
        DataTransmissionDataHandler dataHandler = new DataTransmissionDataHandler(17L, 1618141557502771200L, sourceFilePath, outputFolderPath);
        dataHandler.handleFile();
        //
        // }
    }

    @Test
    public void handleDataTransmissionFileTest() throws Exception {
        File scFolder = new File("E:\\Download\\DCS处理");
        String[] scFileNames = scFolder.list();
        int count = 1;
        for (String scFileName : scFileNames) {
            log.info("当前第{}个文件", count++);
            String source = "E:\\Download\\DCS处理\\" + scFileName;
            dataTransmissionController.handleDataTransmissionFile(8L, null, source);
        }
    }

    /**
     * 23所，系统错误状态上报测试
     */
    @Test
    public void errorPushTest() {
        List<ProcessStatus> processStatuses = new ArrayList<>();
        ProcessStatus processStatus = new ProcessStatus();
        processStatus.setWorkFlow("数传解析服务");
        processStatus.setIsOk(false);
        processStatus.setDesc("sftp连接异常！");
        processStatuses.add(processStatus);

        this.redisService.lPush(RedisGlobalConstant.LIST_SMC_ERROR_LOGS, JacksonUtil.toJsonString(processStatuses));
    }

    @Test
    public void playBackObsDat() {
        FramePlayBackConfig config = new FramePlayBackConfig();
        TelemetryParseConfig parseConfig = new TelemetryParseConfig(
                1514840777177522177L,
                DateUtil.toLocalDateTime("2022-04-12 23:32:57", "yyyy-MM-dd HH:mm:ss"),
                true, true, true, false);
        config.setSatelliteId(13L);
        config.setBucketName("qxsjcloud");
        config.setObsFilePath("test/02/M&RR_MZ1_遥测_20220412233238_20220412233629.dat");
        config.setParseConfig(parseConfig);
        config.setInterval(0);
        ServiceUtil.serviceUtil.gateWayService.playBackObsDat(config);

    }

    @Autowired
    private IBParamService paramService;
    @Autowired
    private IBStationService stationService;
    @Autowired
    private IBSatelliteService satelliteService;
    @Autowired
    private IBUrgentTaskService urgentTaskService;

    @Autowired
    private IBDataTransmissionTaskService transmissionTaskService;
    @Autowired
    private IBProviderService providerService;
    @Autowired
    private IBTleService ibTleService;
    @Autowired
    private IDEnumerateService enumerateService;
    @Autowired
    private IDCustomizedEnumerate23Service idCustomizedEnumerate23Service;

    @Autowired
    private IRSatelliteStationService satelliteStationService;


    @Test
    public void fix()
    {
       Long[] satelliteIds  =new Long[]{8L,18L,19L};
        //目前只让查QX
        List<RSatelliteStation> queryStaList = satelliteStationService.lambdaQuery()
                .in(RSatelliteStation::getSatelliteId, satelliteIds).list();
        Map<Long, List<RSatelliteStation>> satStaMap = queryStaList.stream().collect(Collectors.groupingBy(RSatelliteStation::getSatelliteId));
        Map<Long, String> providerMap = providerService.lambdaQuery().select(BProvider::getName, BProvider::getId).list().stream().collect(Collectors.toMap(BProvider::getId, e -> e.getName()));
        Map<Long, BStation> stationMap = stationService.lambdaQuery().in(BStation::getId, queryStaList.stream().map(item -> item.getStationId()).collect(Collectors.toSet())).select(BStation::getId, BStation::getName, BStation::getProviderId, BStation::getLongitude, BStation::getAltitude, BStation::getLatitude, BStation::getStatus).list().stream().collect(Collectors.toMap(BStation::getId, e -> e));
        List<BStation> retStaList = new ArrayList<>();
        satStaMap.values().forEach(staList -> {
            staList.forEach(rSta -> {
                BStation staInfo = stationMap.get(rSta.getStationId());
                BProvider proInfo = new BProvider();
                proInfo.setName(providerMap.get(staInfo.getProviderId()));
                staInfo.setProvider(proInfo);
                String linkKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_LINKSTATUS_PROVIDER_ID, staInfo.getProviderId());
                redisService.hSet(linkKey, rSta.getSatelliteId() + "@RECEIVE_TELEMETRY","1");
            });
        });
    }

    @Test
    public void handleDat(){
        Long[] satelliteIds  =new Long[]{8L,18L,19L};
        //目前只让查QX
        List<RSatelliteStation> queryStaList = satelliteStationService.lambdaQuery()
                .in(RSatelliteStation::getSatelliteId, satelliteIds).list();
        Map<Long, List<RSatelliteStation>> satStaMap = queryStaList.stream().collect(Collectors.groupingBy(RSatelliteStation::getSatelliteId));
        Map<Long, String> providerMap = providerService.lambdaQuery().select(BProvider::getName, BProvider::getId).list().stream().collect(Collectors.toMap(BProvider::getId, e -> e.getName()));
        Map<Long, BStation> stationMap = stationService.lambdaQuery().in(BStation::getId, queryStaList.stream().map(item -> item.getStationId()).collect(Collectors.toSet())).select(BStation::getId, BStation::getName, BStation::getProviderId, BStation::getLongitude, BStation::getAltitude, BStation::getLatitude, BStation::getStatus).list().stream().collect(Collectors.toMap(BStation::getId, e -> e));
        List<BStation> retStaList = new ArrayList<>();
        satStaMap.values().forEach(staList -> {
            staList.forEach(rSta -> {
                BStation staInfo = stationMap.get(rSta.getStationId());
                BProvider proInfo = new BProvider();
                proInfo.setName(providerMap.get(staInfo.getProviderId()));
                staInfo.setProvider(proInfo);
                String linkKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_LINKSTATUS_PROVIDER_ID, staInfo.getProviderId());
                redisService.hSet(linkKey, rSta.getSatelliteId() + "@RECEIVE_TELEMETRY","1");
            });
        });
    }

    @Test
    public void test3333() throws Exception {
        System.out.println("|");
        String regex = "(0802C0220058.{164}FAFAFAFA2222.{4})|(0802C03302A0.{1332}FAFAFAFA3333.{4})|(0802C04401F0.{980}FAFAFAFA4444.{4})|(0802C0550448.{2180}FAFAFAFA5555.{4})|(0802C0661320.{9780}FAFAFAFA6666.{4})";
        /* 每次读取10KB数据 */
        StringBuilder cacheBuf = new StringBuilder();
        log.info("1111111111111111");
        byte[] buffer = new byte[10240];
        BufferedInputStream inputStream = new BufferedInputStream(new FileInputStream("E:\\test_data\\dat\\TM0101_21551805_SC_20230128_100502_00000_0001\\科学数据.dat"));
        int max = 0;
        while (inputStream.read(buffer) != -1) {
            String bufferHex = HexUtil.bytesToHex(buffer);
            Matcher matcher = RegexUtil.getMatcher(regex, cacheBuf.toString());
            if (matcher.find()) {
                String findData = matcher.group();
                int end = matcher.end();
                /* 数据类型识别 */
//                System.out.println(findData);
                if(findData.startsWith("0802C0220058")){

                    }else if(findData.startsWith("0802C03302A0")){

                    }else if(findData.startsWith("0802C04401F0")){

                    }else if(findData.startsWith("0802C0550448")){

                    }else if(findData.startsWith("0802C0661320")){

                }
                /* 数据时间校验 */

                /* 正确数据写入文件 */
                cacheBuf = new StringBuilder(cacheBuf.substring(end));
            }else{
                cacheBuf.append(bufferHex);
            }
            int length = cacheBuf.length();
            if (length > 11216) {
                cacheBuf = new StringBuilder(cacheBuf.substring(length - 11216));
            }
            max = Math.max(max, cacheBuf.length());
            buffer = new byte[10240];
        }
        log.info("22222222222==>>{} ",max);
    }

    @Test
    public void batchPlayBackObsDat() {
        String bucketName = "data-transmission-output-data";
        BSatellite satellite =  ServiceUtil.serviceUtil.satelliteService.getById(19L);
        List<Integer> dateTime = Arrays.asList(23,26,27,28);
        log.info("{} 开始回放",satellite.getEnName());
        String prefix = satellite.getEnName() + "/CAN数据" ;
//        List<String> obsObjList = HWOBSUtil.listByPrefix(bucketName,prefix,9999);
        List<String> obsObjList = Arrays.asList("YT1D/CAN数据/telemetry_frame/canTelemetryFrame_1618144369666162688_20230129112229_01.dat");
        obsObjList.forEach(obsPath->{
            String[] obsObjInfo = obsPath.split("/");
            String[] nameInfo = obsObjInfo[3].split("_");
            Long checkId = Long.valueOf(nameInfo[1]);
            BDataTransmissionTask transmissionTask = ServiceUtil.serviceUtil.dataTransmissionTaskService.getById(checkId);
            if(ObjectUtil.isNotNull(transmissionTask)){
//                Integer day = t0.....
//                ransmissionTask.getScheduledStartTime().getDayOfMonth();
//                if(dateTime.contains(day)){
                    log.info("{} 开始回放CAN数据",obsPath);
                    FramePlayBackConfig config = new FramePlayBackConfig();
                    TelemetryParseConfig parseConfig = new TelemetryParseConfig(transmissionTask.getId(), transmissionTask.getActualStartTime(), true, false, false, true);
                    config.setSatelliteId(transmissionTask.getSatelliteId());
                    config.setBucketName(bucketName);
                    config.setObsFilePath(obsPath);
                    config.setParseConfig(parseConfig);
                    config.setInterval(3);
                    ServiceUtil.serviceUtil.gateWayService.playBackObsDat(config);
                    ThreadUtil.safeSleep(1000 * 60 * 3);
                    log.info("{} CAN数据回放完毕，清除数传文件",obsPath);
                    ServiceUtil.serviceUtil.dataTransmissionTaskService.removeById(checkId);
//                }
            }
        });
        log.info("{} 回放完毕",satellite.getEnName());
    }

    /**
     * 从地面站实时数传帧文件中进行数传帧数据提取
     */
    @Test
    public void dataExtract() {
        String[] fileNameList = new String[]{
                "03_QX0101_9982108_OP_DTZN_1_B20220325_093000_2453_0001.dat"
        };

        CountDownLatch countDownLatch = new CountDownLatch(fileNameList.length);
        for (String fileName : fileNameList) {
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                try {
                    // String fileName = "03_QX0101_9982108_OP_DTZN_1_B20211028_210517_116_0001.dat";
                    String inputPath = "E:\\Download\\" + fileName;
                    String outputPath = "E:\\Download\\" + fileName + "S";
                    BufferedInputStream bis = new BufferedInputStream(new FileInputStream(inputPath));
                    BufferedOutputStream bos = new BufferedOutputStream(new FileOutputStream(outputPath, true));
                    int len;
                    byte[] bytes = new byte[20698];
                    while ((len = bis.read(bytes)) != -1) {
                        String readHex = HexUtil.bytesToHex(bytes);
                        Matcher matcher = RegexUtil.getMatcher("1ACFFC1D44(.{2038})", readHex);
                        while (matcher.find()) {
                            String group = matcher.group();
                            bos.write(HexUtil.hexToBytes(group));
                        }
                    }
                    bos.flush();
                    bis.close();
                    bos.close();
                } catch (Exception e) {
                    log.error("文件" + fileName + "数据提取失败！", e);
                } finally {
                    countDownLatch.countDown();
                }
            });
        }

        try {
            countDownLatch.await();
        } catch (Exception e) {
        }
    }

    @Test
    public void fastExtract() throws Exception {
        String input = "E:\\数据处理\\03_QX0101_9983108_OP_DTZN_1_B20220526_211347_3401_0001.dat";
        String output = "E:\\数据处理\\";
        new DataTransmissionDataHandler(8L, 1441204126280192000L, input, output)
                .fastExtract(8L, input, output + "数传帧.dat");

    }


    public static void main(String[] args) throws Exception {
        String input = "E:\\数据处理\\03_QX0101_9983108_OP_DTZN_1_B20220526_211347_3401_0001.dat";
        String output = "E:\\数据处理\\";
        int start1 = 345012;
        int end1 = 368995;
        int start2 = 382019;
        int end2 = 507830;
        byte[] byteContent = new byte[1024];
        FileInputStream inputStream = new FileInputStream(input);
        int byteIndex;

        FileOutputStream outputStreamA = new FileOutputStream(output + "A.dat");
        FileOutputStream outputStreamB = new FileOutputStream(output + "B.dat");
        int currentLine = 0;
        while ((byteIndex = inputStream.read(byteContent)) != -1) {
            if ((currentLine >= start1 && currentLine <= end1) || (currentLine >= start2 && currentLine <= end2)) {
                outputStreamB.write(byteContent);
            } else {
                outputStreamA.write(byteContent);
            }
            currentLine++;
            byteContent = new byte[1024];
        }
        outputStreamA.flush();
        outputStreamB.flush();
    }

    @Test
    public void fixChannelData(){
        Long satelliteId = 19L;
        String outputPath = "C:\\data\\dat\\TM0102_21551804_SC_20230228_010538_00754_0001\\";
        BDataTransmissionTask dataTransmissionTask = transmissionTaskService.getById(1628566176957202432L);
        /*    判断是否需要修复错误数据  */
        List<FixChannelData> fixChannelList =   JacksonUtil.jsonToList(ServiceUtil.serviceUtil.enumerateService.getValue("FIX_CHANNEL_DATA_LIST"), FixChannelData.class);
        if(CollectionUtil.isNotEmpty(fixChannelList)){
            Map<Long,FixChannelData>  fixChannelDataMap =  fixChannelList.stream().collect(Collectors.toMap(item->item.getSatelliteId(),item->item));
            FixChannelData fixChannelData = fixChannelDataMap.get(satelliteId);
            if(ObjectUtil.isNotNull(fixChannelData)){
                fixChannelData.getFixChannel().forEach((fixChannel,fixInfo)->{
                    File oldFile = new File(outputPath + fixChannel+".dat"),newFile = new File(outputPath+"fix_"+fixChannel+".dat");
                    /* 文件太小不做操作 */
                    if(oldFile.length() > 1){
                        try {
                            if(newFile.exists()){
                                newFile.delete();
                            }
                            newFile.createNewFile();
                            log.info("开始修复【{}}】",fixChannel);
                            BufferedOutputStream bos = new BufferedOutputStream(new FileOutputStream(newFile, true));
                            StringBuilder regexpBuilder = new StringBuilder();
                            Map<String, AtomicLong> successCountMap = new HashMap<>(),errorCountMap = new HashMap<>();
                            fixInfo.getFixConfig().forEach((regexpHeader,fixConfig)->{
                                regexpBuilder.append("(").append(fixConfig.getRegexp()).append(")|");
                                successCountMap.put(fixConfig.getSubChannel(),new AtomicLong(0));
                                errorCountMap.put(fixConfig.getSubChannel(),new AtomicLong(0));
                            });
                            String regexp = regexpBuilder.substring(0,regexpBuilder.length()-1);
                            byte[] buffer = new byte[10240];
                            StringBuilder cacheBuf = new StringBuilder();
                            BufferedInputStream inputStream = new BufferedInputStream(new FileInputStream(oldFile));
                            while (inputStream.read(buffer) != -1) {
                                String bufferHex = HexUtil.bytesToHex(buffer);
                                cacheBuf.append(bufferHex);
                                Matcher matcher = RegexUtil.getMatcher(regexp, cacheBuf.toString());
                                int lastEnd = -1;
                                while (matcher.find()) {
                                    String channelData = matcher.group();
                                    lastEnd = matcher.end();
                                    fixInfo.getFixConfig().forEach((regexpHeader,fixConfig)->{
                                        if(channelData.startsWith(regexpHeader)){
                                            try {
                                                String week = channelData.substring(fixConfig.getTimeWeekStart(),fixConfig.getTimeWeekEnd()),
                                                        second = channelData.substring(fixConfig.getTimeSecondStart(),fixConfig.getTimeSecondEnd());
                                                LocalDateTime  checkTime = DateUtil.getGPSTime(Integer.parseInt(week, 16), Long.parseLong(second, 16));
                                                Long betweenMinutes  = Math.abs(LocalDateTimeUtil.between(checkTime, dataTransmissionTask.getScheduledStartTime(), ChronoUnit.MINUTES));
                                                if(betweenMinutes <= fixChannelData.getTimeInterval()){
                                                    bos.write(HexUtil.hexToBytes(channelData));
                                                    successCountMap .get(fixConfig.getSubChannel()).incrementAndGet();
                                                }else{
                                                    errorCountMap.get(fixConfig.getSubChannel()).incrementAndGet();
//                                                    log.info("{}错误的数据@@{},时间@@{} ",fixChannel,channelData,LocalDateTimeUtil.formatNormal(checkTime));
                                                    log.info("【{}】错误,时间 {},任务时间 {} ",fixConfig.getSubChannel(),LocalDateTimeUtil.formatNormal(checkTime),LocalDateTimeUtil.formatNormal(dataTransmissionTask.getScheduledStartTime()));
                                                }
                                            } catch (Exception e) {
                                                errorCountMap.get(fixConfig.getSubChannel()).incrementAndGet();
                                                log.error( "{} @@ 时间解析错误 ： {}",fixConfig.getSubChannel(),e.getMessage());
                                            }
                                        }
                                    });
                                }
                                if(lastEnd > 0){
                                    cacheBuf.delete(0,lastEnd);
                                }
                                buffer = new byte[10240];
                            }
                            inputStream.close();
                            bos.flush();
                            bos.close();
                            fixInfo.getFixConfig().forEach((regexpHeader,fixConfig)->{
                                regexpBuilder.append(regexpHeader).append("|");
                                log.info("{}统计 正确@@{},丢弃@@{} ",fixConfig.getSubChannel(),successCountMap.get(fixConfig.getSubChannel()).get(),errorCountMap.get(fixConfig.getSubChannel()).get());
                            });
                        }catch (Exception e) {
                            log.info(e.getMessage(),e);
                        }
                        log.info("{} 修复完成，移除修复文件{}",fixChannel,newFile.getName());
//                        oldFile.delete();
//                        newFile.renameTo(oldFile);
                    }
                });
            }
        }
    }

    @Test
    public void getFrameForCan(){
        File canFile = new File("C:\\data\\dat\\TM0101_21551818_SC_20230124_233537_00000_0001\\CAN数据.dat");
        File canFrameDatFile = new File("C:\\data\\canTelemetryFrame_1615595517763387392_20230124143229_01.dat");
        BSatellite srcSatellite= satelliteService.getById(18L);
        BDataTransmissionTask transmissionTask = dataTransmissionTaskService.getById(1615595517763387392L);
//        try {
//            List<String>  frames = this.getTelemetryFramesFromCanData(srcSatellite, canFile);
//            File canFrameDatFile = this.generateCanTelemetryDatFile(srcSatellite, frames, transmissionTask);
//            System.out.println(canFrameDatFile.getPath());
//        } catch (Exception e) {
//            e.printStackTrace();
//        }
        String bucketName = "data-transmission-output-data";
        String bucketFilePath = String.format("%s/CAN数据/telemetry_frame/%s", srcSatellite.getEnName().toUpperCase(), canFrameDatFile.getName());
        /*    判断是否回放CAN数据  */
        List<Long> analysisCanList =   JacksonUtil.jsonToList(ServiceUtil.serviceUtil.enumerateService.getValue("CAN_ANALYSIS_LIST"), Long.class);
        log.info("{} 开始回放CAN数据",transmissionTask.getSatelliteId());
        FramePlayBackConfig config = new FramePlayBackConfig();
        TelemetryParseConfig parseConfig = new TelemetryParseConfig(transmissionTask.getId(), transmissionTask.getActualStartTime(), true, false, false, true);
        config.setSatelliteId(transmissionTask.getSatelliteId());
        config.setBucketName(bucketName);
        config.setObsFilePath(bucketFilePath);
        config.setParseConfig(parseConfig);
        config.setInterval(50);
        ServiceUtil.serviceUtil.gateWayService.playBackObsDat(config);
    }

    /**
     * 从Can数据中获取遥测帧
     */
    private List<String> getTelemetryFramesFromCanData(BSatellite satellite, File canDataFile) throws Exception {
        BufferedInputStream posBIS = new BufferedInputStream(new FileInputStream(canDataFile));
        byte[] buf = new byte[16];
        List<String> frames = new ArrayList<>();
        StringBuilder frameData = new StringBuilder();
        String regex = "1ACFFC1D" + satellite.getSignCode() + "\\w{1012}";
        while (posBIS.read(buf) != -1) {
            String temp = HexUtil.bytesToHex(buf);
            if (temp.startsWith("03C0000000")) {
                frameData = new StringBuilder();
            }
            frameData.append(StrUtil.subWithLength(temp, 10, 14));
            if (temp.startsWith("03C0000049")) {
                Matcher matcher = RegexUtil.getMatcher(regex, frameData.toString());
                if (matcher.find()) {
                    frames.add(matcher.group());
                }
            }
        }
        return frames;
    }

    /**
     * 生成Can中的遥测帧dat
     */
    private File generateCanTelemetryDatFile(BSatellite satellite, List<String> frames, BDataTransmissionTask task) {
        Long taskId = task.getId();
        LocalDateTime actualStartTime = task.getActualStartTime();
        String prefix = String.format("canTelemetryFrame_%s_%s", taskId, DateUtil.format(actualStartTime, "yyyyMMddHHmmss"));
        String pathPrefix = String.format("%s/CAN数据/telemetry_frame/%s", satellite.getEnName().toUpperCase(), prefix);
        int dataSize = HWOBSUtil.listByPrefix("data-transmission-output-data", pathPrefix, 100).size();
        String fileIndex = StrUtil.padPre(String.valueOf((dataSize + 1)), 2, '0');
        File datFile = new File("C:\\data" + File.separator + String.format("%s_%s.dat", prefix, fileIndex));
        try {
            datFile.createNewFile();
            BufferedOutputStream outputStream = new BufferedOutputStream(new FileOutputStream(datFile, true));
            for (String frame : frames) {
                outputStream.write(HexUtil.hexToBytes(frame));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return datFile;
    }
}
