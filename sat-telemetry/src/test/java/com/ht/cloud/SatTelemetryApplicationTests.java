package com.ht.cloud;

import cn.hutool.core.date.TimeInterval;
import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.FramePlayBackConfig;
import com.ht.cloud.bo.HealthCheckMessageBO;
import com.ht.cloud.bo.TcpDataMessage;
import com.ht.cloud.bo.pkg.AlnesTypeTelemetryPackage;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.controller.ParamDataController;
import com.ht.cloud.controller.TelemetryFrameController;
import com.ht.cloud.entity.*;
import com.ht.cloud.enums.DelayFlagEnum;
import com.ht.cloud.enums.TimeTypeEnum;
import com.ht.cloud.factory.TelemetryFrameFactory;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.*;
import com.ht.cloud.vo.TelemetryParseConfig;
import lombok.extern.slf4j.Slf4j;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit4.SpringRunner;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-03-15
 **/

@Slf4j
@ActiveProfiles("testMode")
@RunWith(SpringRunner.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class SatTelemetryApplicationTests {
    @Autowired
    private IRedisService redisService;

    @Autowired
    private TelemetryFrameController telemetryFrameController;

    @Autowired
    private ParamDataController paramDataController;

    @Autowired
    private IBParamService paramService;

    @Autowired
    private IBCustomizedParamService customizedParamService;

    @Autowired
    private IBParamDataService paramDataService;

    @Autowired
    private ITDBParamDataService tdBParamDataService;

    @Autowired
    private ITDBPackageDataService tdBPackageDataService;

    @Autowired
    private ITDBFrameDataService tdFrameDataService;

    @Autowired
    private IBSatelliteService satelliteService;

    public static void main(String[] args) {
        int count = 0;
        for (int i = 0; i < 10000; i++) {
            Random random = new Random();
            String bin = Long.toBinaryString(random.nextLong());
            // String bin = "0101";
            // String bin = "01";
            String v1 = HexUtil.hex2Bin(bin);
            String v2 = HexUtil.hex2Bin(bin);


            // byte[] bytes1 = HexUtil.binToBytes(bin);
            // byte[] bytes2 = HexUtil.binToBytes(bin);


            // if (compareBytes(bytes1, bytes2)) {
            if (v1.equals(v2)) {
                count++;
                System.out.println("ok");
            } else {
                System.out.println("not OK");
            }
        }


        System.out.println(count);
    }

    @Test
    public void fixBParam() throws InterruptedException {
        ExecutorService executorService = Executors.newFixedThreadPool(20);
        List<BParam> params = paramService.lambdaQuery().list();

        AtomicLong count = new AtomicLong(1);
        int paramNum = params.size();
        CountDownLatch countDownLatch = new CountDownLatch(paramNum);
        params.forEach(param -> {
            executorService.execute(() -> {
                Integer paraOffset = param.getParaOffset();
                Integer paraLen = param.getParaLen();
                log.info("====当前进度{}/{}", count.getAndIncrement(), paramNum);
                if (ObjectUtil.isNull(param.getParaMask())) {
                    countDownLatch.countDown();
                    return;
                }

                String paraMask = param.getParaMask().replace("0x", "");
                if (paraOffset < 0 || paraLen <= 0 || StrUtil.isEmpty(paraMask)) {
                    countDownLatch.countDown();
                    return;
                }

                /* 校验paraMask长度 */
                boolean errorMask = false;
                int rawValueHexLen = param.getParaLen() << 1;
                if (paraMask.length() != rawValueHexLen) {
                    log.info("{}", param.getParaCode());
                    errorMask = true;
                    paraMask = StrUtil.padPre(paraMask, rawValueHexLen, '0');
                }

                /* 计算位起始与结束地址 */
                int bitStart = paraOffset << 3;
                int bitEnd = paraOffset << 3;

                String markBin = HexUtil.hex2Bin(paraMask);
                bitStart += markBin.indexOf("1");
                bitEnd += (markBin.lastIndexOf("1") + 1);

                String paraUnit = param.getParaUnit();
                if (ObjectUtil.isNotNull(paraUnit)) {
                    paraUnit = StrUtil.deleteWhitespace(paraUnit);
                    if (StrUtil.isBlank(paraUnit.replaceAll("-", ""))) {
                        paraUnit = null;
                    }
                }

                paramService.lambdaUpdate()
                        .eq(BParam::getId, param.getId())
                        .set(BParam::getRawValueHexLen, rawValueHexLen)
                        .set(BParam::getBitStart, bitStart)
                        .set(BParam::getBitEnd, bitEnd)
                        .set(errorMask, BParam::getParaMask, "0x" + paraMask)
                        .set(BParam::getProcDesc, StrUtil.deleteWhitespace(param.getProcDesc()))
                        .set(BParam::getParaUnit, paraUnit)
                        .update();
                countDownLatch.countDown();
            });
        });
        countDownLatch.await();
    }

    @Test
    public void produceData() throws Exception {
        AtomicLong count = new AtomicLong();
        while (true) {
            String frame = "1ACFFC1D76980735B4C703551202F20006001300C2000600C72508D30DD608D57E9409D709D709D70DD609637BCF09D608C009D608D61CD608D608D608D609D71917CED73210A1D749D7491B3B6509D7092809D709F72977A97729D709F789578957895789576FD709D709D709D709D709D7E89B9648964896489648A9D709D709D72917CED71B280ED14FD609D709D728D709D709D7D8DE00BB09C4C9B4099900E500F509EF09CF0994015C09DB0170017E0FB00FB8016709DD0BF309DD09DD09DD0AD6092909DA09DA00B609DC09DC09DC01DE018A018A01B60E5F0EDD0F560F5109DA09CF09DAEA4728D709F909D72A176AD71AD702D0FFD609D709D709D709D709D709D709D709D7A41738D732FF2ABFAF74AB75944996D709D70975AB7909F701D20CD008A83CEC58D7087909D701D20CD73E8B2FD709CE17D609C209D608D61DD608D608EA57BF2ED70D176AD73BD609D709D709D709D709D709D709D707D791E609D709D709D777D50BB108ABF540096609D709D709D7004C0C25FB8B09D409D709CEC91109D809D709C709DA09D709D709D709D729E709CFC91109D809D709C709DB09D709D709D709D729E70DCEF0D709D809D709D71A5704C21DD70E8309D729670DE7F0F709C60EE2E4F70A8213D5FBD709D712D7CBCF04D70DC7F0F709EC2970AC971997E5F509D709D7F6D709D789D7895789D709D709D7FAB2";
            FramePlayBackConfig config = new FramePlayBackConfig();
            TelemetryParseConfig parseConfig = TelemetryParseConfig.builder()
                    .telemetryPlanId(1514840777177522177L)
                    .healthCheck(false)
                    .pushByWebsocket(false)
                    .correctSatelliteTime(false)
                    .skipDelayedPackage(false)
                    .parseParam(true)
                    .build();
            config.setSatelliteId(18L);
            config.setHexData(frame);
            config.setParseConfig(parseConfig);
            telemetryFrameController.playBackByString(config);
            log.info("===============================解析到第{}帧===============================", count.incrementAndGet());
        }
    }

    @Test
    public void repackageToAlnesFrame() {
        telemetryFrameController.repackageToAlnesFrame(14L, new String[]{"50120015012C81CDF0E6363E0105008100B7000E80"});
    }

    @Test
    public void testAlnesFrameParse1() {
        while (true) {
            Scanner scanner = new Scanner(System.in);
            String pkgBin = scanner.nextLine();
            Long satelliteId = 14L;
            String frame = AlnesTypeTelemetryPackage.repackageToFrame(satelliteId, false, Arrays.asList(HexUtil.bin2Hex(pkgBin)));
            TcpDataMessage message = new TcpDataMessage(satelliteId, frame, new TelemetryParseConfig(1L, LocalDateTime.now()));
            try {
                TelemetryFrameFactory.makeTelemetryFrame(message).unpack();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    @Test
    public void testSend() {
        String frameMessage = FileUtil.readString("E:\\test.json", StandardCharsets.UTF_8);
        HealthCheckMessageBO healthCheckMessageBO = JacksonUtil.parseObject(frameMessage, HealthCheckMessageBO.class);
        // healthCheckMessageBO.getParamDataList().forEach(paramData -> paramData.setParam(null));
        // healthCheckMessageBO.getDelayedParamDataList().forEach(paramData -> paramData.setParam(null));
        // String s = JacksonUtil.toJsonString(healthCheckMessageBO);
        while (true) {
            String satelliteId = "7";
            ServiceUtil.serviceUtil.rocketMQService.syncSendOrderly(RocketMQGlobalConstant.TOPIC_PARAM_DATA_HEALTH_MSG.concat(satelliteId), healthCheckMessageBO);
            ThreadUtil.safeSleep(10);
        }
    }

    @Test
    public void testA() throws IllegalAccessException, NoSuchMethodException {
        // Double aDouble = AviatorUtil.executeDouble(1L, "$.param('xs012')");
        Double aDouble = AviatorUtil.executeDouble(1L, "$.isIn('xs012',seq.array(java.lang.Long,2,3,4,5))");
        System.out.println();
    }

    @Test
    public void playBackSingleFrame() {
//        while (true) {
//            String frame = "1ACFFC1D86D50735B405035417E0C200000019E0C200000005000010C005003B05A700400040EC2100000000FF0000002020A0A0A0200000200000000000000000660000000000000000000000E0209F9F9F9F9F9F9F9FA0000000000020C0050012000807410100000000211000000000D109096C0013C002004E09030930029600250029088A000C08A608B00660066608AA000A0228000A000A000A010400F400030003049F000E000B000B02CF000300030003000007050019002400030003000300900600002E000023C0020013000B07FE010000000000000000000000000000000004C00200320000000000000000000000000000000E000B200000000000007E020000000000000006000000000000000000000000007800000019C004000F000000000000000000000000000020000018C004000F00001000000000000000000000002000AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA064";
//            FramePlayBackConfig config = new FramePlayBackConfig();
//            TelemetryParseConfig parseConfig = new TelemetryParseConfig(16L, LocalDateTime.now());
//            config.setSatelliteId(16L);
//            config.setHexData(frame);
//            config.setParseConfig(parseConfig);
//            telemetryFrameController.playBackByString(config);
//            Scanner scanner = new Scanner(System.in);
//            scanner.nextLine();
//        }
        String frame = "1ACFFC1D86D50735B405035417E0C200000019E0C200000005000010C005003B05A700400040EC2100000000FF0000002020A0A0A0200000200000000000000000660000000000000000000000E0209F9F9F9F9F9F9F9FA0000000000020C0050012000807410100000000211000000000D109096C0013C002004E09030930029600250029088A000C08A608B00660066608AA000A0228000A000A000A010400F400030003049F000E000B000B02CF000300030003000007050019002400030003000300900600002E000023C0020013000B07FE010000000000000000000000000000000004C00200320000000000000000000000000000000E000B200000000000007E020000000000000006000000000000000000000000007800000019C004000F000000000000000000000000000020000018C004000F00001000000000000000000000002000AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA064";
        FramePlayBackConfig config = new FramePlayBackConfig();
        TelemetryParseConfig parseConfig = new TelemetryParseConfig(16L, LocalDateTime.now());
        config.setSatelliteId(16L);
        config.setHexData(frame);
        config.setParseConfig(parseConfig);
        telemetryFrameController.playBackByString(config);
    }

    @Test
    public void playBackPlanFrame() {
        telemetryFrameController.playBackByPlanId(1497924392976928769L, 0);
    }

    @Test
    public void playBackObsDat() {
        FramePlayBackConfig config = new FramePlayBackConfig();
        TelemetryParseConfig parseConfig = new TelemetryParseConfig(1514840777177522177L, LocalDateTime.now(),
                false, false, false, false);
        config.setSatelliteId(8L);
        config.setBucketName("data-transmission-output-data");
        config.setObsFilePath("QX1/CAN数据/telemetry_frame/canTelemetryFrame_1512352303003205632_20220415083450_01.dat");
        config.setParseConfig(parseConfig);
        config.setInterval(0);
        JacksonUtil.toJsonString(config);
    }

    @Test
    public void playBackDat() {
        FramePlayBackConfig config = new FramePlayBackConfig();
        TelemetryParseConfig parseConfig = new TelemetryParseConfig(1645697210588700673L, LocalDateTime.now(),
                false, false, false, false);
        config.setSatelliteId(18L);
        config.setFilePath("E:\\canTelemetryFrame_1612657622295646208_20230110110700_01.dat");
        config.setParseConfig(parseConfig);
        config.setInterval(0);
        for (int i = 0; i < 20; i++) {
            telemetryFrameController.playBackByDat(config);
        }
        JacksonUtil.toJsonString(config);
    }

    @Test
    public void testQuery() {
        for (int i = 0; i < 100; i++) {
            TimeInterval timer = DateUtil.timer(true);
            Long[] paramIds = {1608343082174038034L};
            LocalDateTime start = DateUtil.toLocalDateTime("2023-05-01 00:00:00", "yyyy-MM-dd HH:mm:ss");
            LocalDateTime end = DateUtil.toLocalDateTime("2023-05-31 00:00:00", "yyyy-MM-dd HH:mm:ss");
            List<BParamData> dataList = tdBParamDataService.queryFromPackage(
                    18L, paramIds,
                    TimeTypeEnum.SATELLITE_TIME, DelayFlagEnum.ALL,
                    start, end, 1);
            log.info("参数查询耗时:{}ms", DateUtil.nano2ms(timer.interval()));
        }
    }

    @Test
    public void testQueryPackage() {
        TimeInterval timer = DateUtil.timer(true);
        Long[] packageIds = {1626439459410870281L};
        LocalDateTime start = DateUtil.toLocalDateTime("2023-05-01 00:00:00", "yyyy-MM-dd HH:mm:ss");
        LocalDateTime end = DateUtil.toLocalDateTime("2023-05-31 00:00:00", "yyyy-MM-dd HH:mm:ss");
        List<BPackageData> dataList = tdBPackageDataService.fastQuery(
                18L, packageIds,
                TimeTypeEnum.SATELLITE_TIME, DelayFlagEnum.ALL,
                start, end, 24);
        log.info("遥测包查询耗时:{}ms", DateUtil.nano2ms(timer.interval()));
    }

    @Test
    public void testQueryFrame() {
        LocalDateTime start = DateUtil.toLocalDateTime("2021-10-14 19:03:53", "yyyy-MM-dd HH:mm:ss");
        LocalDateTime end = DateUtil.toLocalDateTime("2021-10-15 19:03:53", "yyyy-MM-dd HH:mm:ss");
        List<BFrameData> query = tdFrameDataService.query(8L, null, TimeTypeEnum.INSERT_TIME, start, end);
        log.info(query.toString());
    }

    @Test
    public void testMigratePlanData() {
        CommonResponse<?> commonResponse = paramDataController.migrateParamData(1L, 1402206295516868610L);
    }

    @Test
    public void testQueryFrameQualityData() {
        telemetryFrameController.queryFrameQualityData(8L, 1533630304870952962L);
        System.out.println();
    }

    @Test
    public void convert() {
        List<BCustomizedParam> customizedParams = new ArrayList<>();

        AtomicInteger count = new AtomicInteger(1);
        this.paramService.lambdaQuery()
                .eq(BParam::getSatelliteId, 12)
                .likeRight(BParam::getParaCode, "ZZ")
                .orderByAsc(BParam::getParaCode)
                .list()
                .stream()
                .filter(e -> {
                    int num = Integer.parseInt(e.getParaCode().substring(2));
                    return num >= 60 && num <= 88;
                })
                .collect(Collectors.toList())
                .forEach((e) -> {
                    BCustomizedParam customizedParam = BCustomizedParam.convertBParam(e);
                    customizedParam.setParaCode("SE" + StrUtil.padPre(count.getAndIncrement() + "", 3, '0'));
                    customizedParams.add(customizedParam);
                });

        // this.customizedParamService.saveBatch(customizedParams);
        System.out.println();
    }
}
