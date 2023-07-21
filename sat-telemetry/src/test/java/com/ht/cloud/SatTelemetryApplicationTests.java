package com.ht.cloud;

import cn.hutool.core.util.ObjectUtil;
import com.github.liaochong.myexcel.core.SaxExcelReader;
import com.ht.cloud.bo.FramePlaybackConfig;
import com.ht.cloud.bo.TelemetryFrameDataMessage;
import com.ht.cloud.bo.frame.BaseTelemetryFrame;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.controller.FrameDataController;
import com.ht.cloud.controller.ParamDataController;
import com.ht.cloud.controller.TelemetryFrameController;
import com.ht.cloud.dto.AnalyzeDTO;
import com.ht.cloud.entity.*;
import com.ht.cloud.enums.AnalyzeTypeEnum;
import com.ht.cloud.enums.DelayFlagEnum;
import com.ht.cloud.enums.TimeTypeEnum;
import com.ht.cloud.factory.TelemetryFrameFactory;
import com.ht.cloud.service.*;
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

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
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
    public void analyseParam() {
        CacheService.checkReady();
        paramDataController.analyze(
                AnalyzeDTO.builder()
                        .satelliteId(18L)
                        .mainParam(ParamStatistics.ConditionalParam.builder().paramId(1608343082039820297L).build())
                        .relatedParams(null)
                        .startTime(DateUtil.toLocalDateTime("2023-03-01 00:00:00"))
                        .endTime(DateUtil.toLocalDateTime("2023-03-31 00:00:00"))
                        .interval(24 * 3600)
                        .analyzeType(AnalyzeTypeEnum.VALUE)
                        .build());
    }

    @Test
    public void fixTelemetryParseConfig() {
        this.satelliteService.lambdaQuery()
                .eq(BSatellite::getFrameType, BSatellite.FrameTypeEnum.REGULAR)
                .list()
                .forEach(satellite -> {
                    String telemetryParseConfig = satellite.getTelemetryParseConfig();
                    Map map = JacksonUtil.parseObject(telemetryParseConfig, Map.class);
                    BSatellite.RegularFrameParseConfig parseConfig = new BSatellite.RegularFrameParseConfig();
                    /* 生成frameRegex */
                    String frameRegex = map.get("遥测帧正则").toString();
                    String pattern = "\\(([^)]+)\\)";
                    Pattern regex = Pattern.compile(pattern);
                    Matcher matcher = regex.matcher(frameRegex);
                    int count = 0;
                    StringBuilder regexBuilder = new StringBuilder("");
                    while (matcher.find()) {
                        String field = matcher.group(1);
                        field = field.replaceAll("[.{()}]", "");  // 移除 . { } ( )
                        if (count == 0 || count == 1) {
                            regexBuilder.append("(" + HexUtil.bin2Hex(field) + ")");
                        } else {
                            regexBuilder.append("(.{" + Integer.parseInt(field) / 4 + "})");
                        }
                        count++;
                    }
                    parseConfig.setFrameRegex(regexBuilder.toString());
                    /* 生成checkSumDataType */
                    String checkSumDataType = map.get("校验码数据类型").toString();
                    if ("加扰数据".equals(checkSumDataType)) {
                        parseConfig.setCheckSumDataType("encryptedData");
                    } else {
                        parseConfig.setCheckSumDataType("decryptedData");
                    }
                    /* 生成satelliteTimeBaseTime */
                    String satelliteTimeBaseTime = map.get("星时基准时间").toString();
                    parseConfig.setSatelliteTimeBaseTime(DateUtil.toLocalDateTime(satelliteTimeBaseTime));
                    this.satelliteService.lambdaUpdate()
                            .eq(BSatellite::getId, satellite.getId())
                            .set(BSatellite::getFrameParseConfig, JacksonUtil.toJsonString(parseConfig))
                            .update();
                });
    }

    @Test
    public void parseFrameToPackage() {
        CacheService.checkReady();

        Long satelliteId = 16L;
        List<BFrameData> frameDataList = tdFrameDataService.query(
                satelliteId, null,
                TimeTypeEnum.SATELLITE_TIME,
                DateUtil.toLocalDateTime("2022-11-01 00:00:00"),
                DateUtil.toLocalDateTime("2024-01-01 00:00:00"));

        AtomicInteger counter = new AtomicInteger(1);
        int total = frameDataList.size();
        Iterator<BFrameData> iterator = frameDataList.iterator();
        while (iterator.hasNext()) {
            BFrameData frameData = iterator.next();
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
            iterator.remove();
        }
    }

    @Test
    public void parseAllFrameToPackage() {
        CacheService.checkReady();
        List<BSatellite> satellites = this.satelliteService.lambdaQuery()
                .in(BSatellite::getId, new ArrayList<Long>() {{
                    add(1669529471370756097L);
                    add(1669533018032275457L);
                    add(1669533265940807681L);
                    add(1669533294965391361L);
                }})
                .isNotNull(BSatellite::getFrameType)
                .orderByAsc(BSatellite::getId)
                .list();

        satellites.forEach(satellite -> {
            LocalDateTime startTime = DateUtil.toLocalDateTime("2019-01-01 00:00:00");
            LocalDateTime endTime = DateUtil.toLocalDateTime("2024-01-01 00:00:00");
            List<LocalDateTime[]> splitByDay = DateUtil.splitByDay(startTime, endTime, 60);
            for (LocalDateTime[] timeRanges : splitByDay) {
                Long satelliteId = satellite.getId();
                log.info("开始解析{}-->{}/{}", satelliteId, timeRanges[0], timeRanges[1]);
                List<BFrameData> frameDataList = tdFrameDataService.query(
                        satelliteId, null,
                        TimeTypeEnum.SATELLITE_TIME,
                        timeRanges[0],
                        timeRanges[1]);

                // AtomicInteger counter = new AtomicInteger(1);
                // int total = frameDataList.size();
                Iterator<BFrameData> iterator = frameDataList.iterator();
                while (iterator.hasNext()) {
                    BFrameData frameData = iterator.next();
                    TelemetryParseConfig config = new TelemetryParseConfig(frameData.getTaskId(), frameData.getInsertTime(), TelemetryParseConfig.DataTypeEnum.ONLY_UNPACK_PACKAGE);
                    BaseTelemetryFrame telemetryFrame = TelemetryFrameFactory.makeTelemetryFrame(new TelemetryFrameDataMessage(satelliteId, frameData.getFrameData(), config));
                    try {
                        FrameUnpackResult frameUnpackResult = telemetryFrame.unpack();
                        redisService.lPushAll(RedisGlobalConstant.LIST_SMC_MIGRATE_TDENGINE_PACKAGEDATA, frameUnpackResult.getAllDataList()
                                .stream()
                                .map(JacksonUtil::toJsonString)
                                .toArray());
                        // log.info("当前解析进度{}/{}", counter.getAndIncrement(), total);
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                    iterator.remove();
                }
            }
            FileUtil.appendString("卫星-->" + satellite.getId() + "已完成!", cn.hutool.core.io.FileUtil.newFile("D:\\新建文本文档.txt"), StandardCharsets.UTF_8);
        });
    }

    /**
     * 导入常规类型帧数据
     */
    @Test
    public void importTdRegularFrameDataCSV() {
        File file = new File("E:\\分享\\hn02.csv");
        AtomicInteger counter = new AtomicInteger(0);

        SaxExcelReader.of(Map.class)
                .sheet(0) // 0代表第一个，如果为0，可省略该操作，也可sheet("名称")读取，.csv文件无效
                .rowFilter(row -> row.getRowNum() > 0) // 如无需过滤，可省略该操作，0代表第一行
                .csvCharset("GBK") // 仅.csv文件有效，设置当前文件的编码，可选，默认为UTF-8
                .ignoreBlankRow() // 是否忽略空行，可选，默认不忽略
                .stopReadingOnBlankRow() // 是否遇到空行则停止读取，可选，默认为否
                .readThen(file, row -> {
                    List<String> rawList = ((LinkedHashMap<String, String>) row)
                            .values()
                            .stream()
                            .map(Object::toString)
                            .collect(Collectors.toList());

                    BFrameData frameData = new BFrameData();
                    frameData.setSatelliteTime(DateUtil.toLocalDateTime(rawList.get(0).replaceAll("'", ""), "yyyy-MM-dd HH:mm:ss.SSS"));
                    frameData.setFrameData(rawList.get(1).replaceAll("'", ""));
                    frameData.setFrameCount(Integer.parseInt(rawList.get(2)));
                    frameData.setDelayFlag(Integer.parseInt(rawList.get(3)));
                    frameData.setValidFlag("1".equals(rawList.get(4)));
                    frameData.setInsertTime(DateUtil.toLocalDateTime(rawList.get(5).replaceAll("'", ""), "yyyy-MM-dd HH:mm:ss.SSS"));
                    frameData.setTaskId(Long.parseLong(rawList.get(6)));
                    frameData.setSatelliteId(Long.parseLong(rawList.get(7)));
                    log.info("正则推送数据到redis->{}", counter.incrementAndGet());
                    redisService.lPush(RedisGlobalConstant.LIST_SMC_MIGRATE_TDENGINE_FRAMEDATA, JacksonUtil.toJsonString(frameData));
                });
    }

    /**
     * 导入微厘类型帧数据
     */
    @Test
    public void importTdALNESFrameDataCSV() {
        File file = new File("D:\\共享\\alnes15.csv");
        AtomicInteger counter = new AtomicInteger(0);

        SaxExcelReader.of(Map.class)
                .sheet(0) // 0代表第一个，如果为0，可省略该操作，也可sheet("名称")读取，.csv文件无效
                .rowFilter(row -> row.getRowNum() > 0) // 如无需过滤，可省略该操作，0代表第一行
                .csvCharset("GBK") // 仅.csv文件有效，设置当前文件的编码，可选，默认为UTF-8
                .ignoreBlankRow() // 是否忽略空行，可选，默认不忽略
                .stopReadingOnBlankRow() // 是否遇到空行则停止读取，可选，默认为否
                .readThen(file, row -> {
                    List<String> rawList = ((LinkedHashMap<String, String>) row)
                            .values()
                            .stream()
                            .map(Object::toString)
                            .collect(Collectors.toList());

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
                            log.info("正则推送数据到redis->{}", counter.incrementAndGet());
                            redisService.lPush(RedisGlobalConstant.LIST_SMC_MIGRATE_TDENGINE_FRAMEDATA, JacksonUtil.toJsonString(frameData));
                        }
                    }
                });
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
            String frame = "1ACFFC1DB42E14B5DFA402F955C207004FC10700D50A571B3D5509D76CC709D709C7F9020992DCB69A4BBC28CA41BBD7FFC349D709D7099D89B1155709D309D709D7093F0AB5092F99DD78C309EE569709D4660809D709D709D709D709D709984698161842C84627F6D682D709D3D1BD09562D4E810ECA0A232F63D77F2C2ED6EA282075EBBFAD24B2CEE6971829C62847D724BF1725CBCE6B97F8357F2E6A17CABFBAFE3E1E467554E63928DED61C2854D082C502C30176CC9A3BDD4DE397DA81DB9809641A4CC7943C061B051D53B6BB9D863B5A9D5C1B2692563B28120A52AF92C3B95FC3BC08ACA0EEFC6E1FE76E1C220B490947DFF009A01D61A27503F2A37D1D61A27B4FD76F7D1D61A2790FC7A37D1D61A2660FDAA37D1D61A26104D4A37D1D61A6ED04D3A37D1D61A6EB0FD8A37D1D61A6EA04D6A37D1D61A6E90FC6A37D1D61A6E84FD7A34E1D61A69703F1A37D1D61A69644D5A37D1D61A6930383A37D1D61A6990384A37D1D61A68444D6A37D0DE7E1F709DA1D62DF380B325DD509D744D609D70DC7E1F7099229B39048BF285A4141D782DA49D709D7099D89D7155709D309D709D7093F0ADB092F99DD78C309EC565709D4660809D709D709D709D709D781184698161842C84627F6D682D70DDAC43709F709D5C17C02A318915C395FD4F9D709D7F983E71109F509FE09CA09F40BC719C719D3393F89D7D93E";
            FramePlaybackConfig config = FramePlaybackConfig.makeStringConfig(13L, frame, 0, parseConfig);
            telemetryFrameController.playBackByString(config);
            frame = "1ACFFC1DB42E14B5DFA502F955C207004FC10700D60F04C3BC0046D5EF830BD7099908D709D71927DFD74C0168449661F6149F63092F1D9709D709D743576FCB89D70DD709D709D7E1D46BD7F14703A61DD730B789D70AB8D6D709D709D709D709D709D7469846C8C69C1698F928085C09D7030F62D769D709D78AD72E4509D709D709D709D709D709D7D1D752F2ACD409DD09F809BE2670B10F153F0920D7C0B720A920B3E0BFD0D4AAD3070AD7814E2FF840C33F9202DC03DE6F9A099D3B5319F0C3C75D831A528C81825B85B06EB08CB209D78D528D5309DADBED09F709D5F0591010167A69D169C3F9D709D7F98D711576287628085608580BC719C719D71D0F62D782F3908ED013D4DBF04C09FFF232084A47D7B9D76228CE2CE02A85D63CBF2922E3CE54968929CB2836D733C7052A097E85BD23D430D5DAD1E9D709D709D709D709A17FA129D709D709F309D709D7BC50B18983931DC1009DDB9D0FFDAB4953F0227B55DF1511F62C0EAA1CF602CAE3DB01F81C3D187D04B3E01408298B9483C5E2FC6189C5E38BD709B219D709D7990121D77EC3BF7851DA0C7DA3C3BF675BDA0B7DA3C3BE2A2BDD2C7DA3C3BE2A259109B1A3C3BE2A27D1197DA3C3BE2A38D1047DA3C3BE2A3FDA0A7DA3C3B1D7B3DA0D7DA3C3B1D7B5D1067DA3C3B1D7B4DA087DA3C3B1D7B7D1187DA3C3B1D7B691097D90C3B1D7C9DD2F7DBFEB";
            config = FramePlaybackConfig.makeStringConfig(13L, frame, 0, parseConfig);
            telemetryFrameController.playBackByString(config);
            frame = "1ACFFC1DB42E14B5DFA602F955C207004FC10700D711A3C3B1D7C89A0B7DA3C3B1D7CDDD5D7DA3D71927DED74C006A449562F6149F61092D1D9709D709D743576FCB89D70DD709D709D7E1D48BD7F14703A61DD7308849D70AB8D6D709D709D709D709D709D7469846C8C69C1698F928085C09D7432F43D742CF09D91CD103A609D70E300ED21486FAA70D2AD6F4A4D5C72E9ED511AFB0D73F1DA328D665FBD76B6159D637D709D78C28F628F77F7D5F994F09D709D709D709D709D709D709D709D709D709D70D0F62D788F390E5D013D524F31BF626F57B08B6F6FEAB356155FA5110174986F6F4F6AC09C361C8FB18108D4923EBE9F0B3C95561AB2124C0DAAB8638D0F639091FF6500E914FE91132A980567E03873D120495058AD781C5211964E375C5E7C38EF86C4358C25243819F674CB764E0CCD347DB4C1D204D1D62D6707E3022B0D939B0C2FCD5AFD7990120D77EC3B1D7C7DD5A7DA3C3B1D7DA9A087DA3C3B1D7D1DA0C7DA3C3B1D6DBDA0B7DA3C3B099ABDD2C7DA3C3B099A59109B1A3C3B099A7D1197DA3C3B099B8D1047DA3C3B099BFDA0A7DA3C3B08533DA0D7DA3C3B08535D1067DA3C3B08534DA087DA3C3B08537D1187DA3C3B0853691097D90C3B08549DD2F7DA3D3193F89D74C576D4F9660F6849FDF099C049709D709D7435709CB89D70DD709D709D7E1D409D7F14703A61DD7328889D70AB80AB8";
            config = FramePlaybackConfig.makeStringConfig(13L, frame, 0, parseConfig);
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
                .dataTypeEnum(TelemetryParseConfig.DataTypeEnum.CAN)
                .build();
        FramePlaybackConfig config = FramePlaybackConfig.makeDatConfig(1669533294965391361L,
                "E:\\planFrameData_寰宇_寰宇喀什7.3米站_天目星座(10)_2023年07月20日12时56分01秒.dat", false,
                0, parseConfig);
        for (int i = 0; i < 1; i++) {
            telemetryFrameController.playbackByDat(config);
        }
    }

    @Test
    public void testQueryPackage() {
        for (int i = 0; i < 10; i++) {
            Long[] packageIds = {1626439459410870281L, 1626439459410870317L, 1626439459410870285L};
            LocalDateTime start = DateUtil.toLocalDateTime("2023-01-01 00:00:00", "yyyy-MM-dd HH:mm:ss");
            LocalDateTime end = DateUtil.toLocalDateTime("2023-05-31 00:00:00", "yyyy-MM-dd HH:mm:ss");
            tdBPackageDataService.fastQueryForUnpacking(
                    packageIds,
                    TimeTypeEnum.SATELLITE_TIME, DelayFlagEnum.ALL,
                    start, end);
        }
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
