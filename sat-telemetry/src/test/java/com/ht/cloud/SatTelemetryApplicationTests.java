package com.ht.cloud;

import cn.hutool.core.date.TimeInterval;
import cn.hutool.core.text.csv.CsvData;
import cn.hutool.core.text.csv.CsvReader;
import cn.hutool.core.text.csv.CsvRow;
import cn.hutool.core.text.csv.CsvUtil;
import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.bo.FramePlaybackConfig;
import com.ht.cloud.bo.TelemetryFrameDataMessage;
import com.ht.cloud.bo.frame.BaseTelemetryFrame;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.controller.FrameDataController;
import com.ht.cloud.controller.ParamDataController;
import com.ht.cloud.controller.TelemetryFrameController;
import com.ht.cloud.entity.*;
import com.ht.cloud.enums.DelayFlagEnum;
import com.ht.cloud.enums.TimeTypeEnum;
import com.ht.cloud.factory.TelemetryFrameFactory;
import com.ht.cloud.service.*;
import com.ht.cloud.service.impl.CacheService;
import com.ht.cloud.utils.*;
import com.ht.cloud.vo.FrameUnpackResult;
import com.ht.cloud.vo.TelemetryParseConfig;
import lombok.extern.slf4j.Slf4j;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit4.SpringRunner;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Scanner;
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

    @Autowired
    private FrameDataController frameDataController;

    @Test
    public void parseFrameToPackage() {
        CacheService.waitForInitialization();

        Long satelliteId = 14L;
        List<BFrameData> frameDataList = tdFrameDataService.query(
                satelliteId, null,
                TimeTypeEnum.SATELLITE_TIME,
                DateUtil.toLocalDateTime("2023-06-22 00:00:00"),
                DateUtil.toLocalDateTime("2023-06-30 00:00:00"));

        AtomicInteger counter = new AtomicInteger(1);
        int total = frameDataList.size();
        frameDataList.forEach(frameData -> {
            TelemetryParseConfig config = new TelemetryParseConfig(frameData.getTaskId(), frameData.getInsertTime(), TelemetryParseConfig.DataTypeEnum.ONLY_UNPACK_PACKAGE);
            BaseTelemetryFrame telemetryFrame = TelemetryFrameFactory.makeTelemetryFrame(new TelemetryFrameDataMessage(satelliteId, frameData.getFrameData(), config));
            try {
                FrameUnpackResult frameUnpackResult = telemetryFrame.unpack();
                redisService.lPushAll(RedisGlobalConstant.LIST_SMC_MIGRATE_TDENGINE_PACKAGEDATA, frameUnpackResult.getAllDataList()
                        .stream()
                        .map(JacksonUtil::toJsonString)
                        .toArray());
                log.info("当前解析进度{}/{}", counter.getAndIncrement(), total);
            } catch (Exception e) {
                e.printStackTrace();
            }
        });
    }

    /**
     * 导入常规类型帧数据
     */
    @Test
    public void importTdRegularFrameDataCSV() {
        CsvReader reader = CsvUtil.getReader();
        CsvData data = reader.read(FileUtil.file("C:\\Users\\JiachengLai\\frame.csv"));
        List<CsvRow> rows = data.getRows();
        int rowSize = rows.size();
        AtomicInteger counter = new AtomicInteger(0);
        Iterator<CsvRow> iterator = rows.iterator();
        boolean skipFirstRow = true;
        while (iterator.hasNext()) {
            CsvRow csvRow = iterator.next();
            if (skipFirstRow) {
                skipFirstRow = false;
            } else {
                List<String> rawList = csvRow.getRawList();
                BFrameData frameData = new BFrameData();
                frameData.setSatelliteTime(DateUtil.toLocalDateTime(rawList.get(0).replaceAll("'", ""), "yyyy-MM-dd HH:mm:ss.SSS"));
                frameData.setFrameData(rawList.get(1).replaceAll("'", ""));
                frameData.setFrameCount(Integer.parseInt(rawList.get(2)));
                frameData.setDelayFlag(Integer.parseInt(rawList.get(3)));
                frameData.setValidFlag("1".equals(rawList.get(4)));
                frameData.setInsertTime(DateUtil.toLocalDateTime(rawList.get(5).replaceAll("'", ""), "yyyy-MM-dd HH:mm:ss.SSS"));
                frameData.setTaskId(Long.parseLong(rawList.get(6)));
                frameData.setSatelliteId(Long.parseLong(rawList.get(7)));
                log.info("正则推送数据到redis->{}/{}", counter.incrementAndGet(), rowSize);
                redisService.lPush(RedisGlobalConstant.LIST_SMC_MIGRATE_TDENGINE_FRAMEDATA, JacksonUtil.toJsonString(frameData));
            }
            iterator.remove();
        }
    }

    /**
     * 导入微厘类型帧数据
     */
    @Test
    public void importTdALNESFrameDataCSV() {
        CsvReader reader = CsvUtil.getReader();
        CsvData data = reader.read(FileUtil.file("E:\\分享\\s7.csv"));
        List<CsvRow> rows = data.getRows();
        int rowSize = rows.size();
        AtomicInteger counter = new AtomicInteger(0);
        Iterator<CsvRow> iterator = rows.iterator();
        boolean skipFirstRow = true;
        while (iterator.hasNext()) {
            CsvRow csvRow = iterator.next();
            if (skipFirstRow) {
                skipFirstRow = false;
            } else {
                List<String> rawList = csvRow.getRawList();

                String frame = rawList.get(1).replaceAll("'", "");
                Long satelliteId = Long.parseLong(rawList.get(7));
                /* 去除平台遥测信息前的数据 */
                frame = frame.substring(68);
                /* 数据提取 */
                String pkgCode = frame.substring(0, 4);
                String pkgLen = frame.substring(4, 8);
                BPackage pkg = CacheService.getBPackage(satelliteId, pkgCode);
                if (pkg != null) {
                    int len = HexUtil.hexToInt(pkgLen); // 信息类型+信息长度+信息时间=80b
                    Integer rightPkgLen = pkg.getPkgLen();
                    if (len == rightPkgLen) {
                        frame = frame.substring(0, len << 1);
                        BFrameData frameData = new BFrameData();
                        frameData.setSatelliteTime(DateUtil.toLocalDateTime(rawList.get(0).replaceAll("'", ""), "yyyy-MM-dd HH:mm:ss.SSS"));
                        frameData.setFrameData(frame);
                        frameData.setFrameCount(Integer.parseInt(rawList.get(2)));
                        frameData.setDelayFlag(Integer.parseInt(rawList.get(3)));
                        frameData.setValidFlag("1".equals(rawList.get(4)));
                        frameData.setInsertTime(DateUtil.toLocalDateTime(rawList.get(5).replaceAll("'", ""), "yyyy-MM-dd HH:mm:ss.SSS"));
                        frameData.setTaskId(Long.parseLong(rawList.get(6)));
                        frameData.setSatelliteId(satelliteId);
                        log.info("正则推送数据到redis->{}/{}", counter.incrementAndGet(), rowSize);
                        redisService.lPush(RedisGlobalConstant.LIST_SMC_MIGRATE_TDENGINE_FRAMEDATA, JacksonUtil.toJsonString(frameData));
                    }
                }
            }
            iterator.remove();
        }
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

                String paraUnit = param.getParaUnit();
                if (ObjectUtil.isNotNull(paraUnit)) {
                    paraUnit = StrUtil.deleteWhitespace(paraUnit);
                    if (StrUtil.isBlank(paraUnit.replaceAll("-", ""))) {
                        paraUnit = null;
                    }
                }

                paramService.lambdaUpdate()
                        .eq(BParam::getId, param.getId())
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
    public void playbackSingleFrame() {
        TelemetryParseConfig parseConfig = TelemetryParseConfig.builder()
                .telemetryPlanId(1514840777177522177L)
                .frameInsertTime(LocalDateTime.now())
                .skipDelayedPackage(false)
                .parseParam(true)
                .parseCustomizedParam(false)
                .sendToSatHealthMonitor(false)
                .correctSatelliteTime(false)
                .healthCheck(false)
                .pushByWebsocket(false)
                .dataTypeEnum(TelemetryParseConfig.DataTypeEnum.PLAYBACK)
                .build();

        while (true) {
            String frame = "1ACFFC1D86D50735B405035417E0C200000019E0C200000005000010C005003B05A700400040EC2100000000FF0000002020A0A0A0200000200000000000000000660000000000000000000000E0209F9F9F9F9F9F9F9FA0000000000020C0050012000807410100000000211000000000D109096C0013C002004E09030930029600250029088A000C08A608B00660066608AA000A0228000A000A000A010400F400030003049F000E000B000B02CF000300030003000007050019002400030003000300900600002E000023C0020013000B07FE010000000000000000000000000000000004C00200320000000000000000000000000000000E000B200000000000007E020000000000000006000000000000000000000000007800000019C004000F000000000000000000000000000020000018C004000F00001000000000000000000000002000AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA064";
            FramePlaybackConfig config = FramePlaybackConfig.makeStringConfig(16L, frame, 0, parseConfig);
            telemetryFrameController.playBackByString(config);
            Scanner scanner = new Scanner(System.in);
            scanner.nextLine();
        }
    }

    @Test
    public void playbackOBSDat() {
        TelemetryParseConfig parseConfig = TelemetryParseConfig.builder()
                .telemetryPlanId(1514840777177522177L)
                .frameInsertTime(LocalDateTime.now())
                .skipDelayedPackage(false)
                .parseParam(true)
                .parseCustomizedParam(false)
                .sendToSatHealthMonitor(false)
                .correctSatelliteTime(false)
                .healthCheck(false)
                .pushByWebsocket(false)
                .dataTypeEnum(TelemetryParseConfig.DataTypeEnum.PLAYBACK)
                .build();
        FramePlaybackConfig config = FramePlaybackConfig.makeOBSDatConfig(8L,
                "data-transmission-output-data",
                "QX1/CAN数据/telemetry_frame/canTelemetryFrame_1512352303003205632_20220415083450_01.dat",
                0, parseConfig);
        telemetryFrameController.playbackObsDat(config);
    }

    @Test
    public void playbackDat() {
        TelemetryParseConfig parseConfig = TelemetryParseConfig.builder()
                .telemetryPlanId(1514840777177522177L)
                .frameInsertTime(LocalDateTime.now())
                .skipDelayedPackage(false)
                .parseParam(true)
                .parseCustomizedParam(false)
                .sendToSatHealthMonitor(false)
                .correctSatelliteTime(false)
                .healthCheck(false)
                .pushByWebsocket(false)
                .dataTypeEnum(TelemetryParseConfig.DataTypeEnum.PLAYBACK)
                .build();
        FramePlaybackConfig config = FramePlaybackConfig.makeDatConfig(8L,
                "E:\\canTelemetryFrame_1612657622295646208_20230110110700_01.dat", false,
                0, parseConfig);
        for (int i = 0; i < 10; i++) {
            telemetryFrameController.playbackByDat(config);
        }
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
                    TimeTypeEnum.SATELLITE_TIME, DelayFlagEnum.NORMAL,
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
                packageIds,
                TimeTypeEnum.SATELLITE_TIME, DelayFlagEnum.NORMAL,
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
