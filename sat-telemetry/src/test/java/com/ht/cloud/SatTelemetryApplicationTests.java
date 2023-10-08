package com.ht.cloud;

import cn.hutool.core.util.ObjectUtil;
import com.github.liaochong.myexcel.core.SaxExcelReader;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.controller.TelemetryFrameController;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.factory.TelemetryFrameFactory;
import com.ht.cloud.model.bo.FramePlaybackConfig;
import com.ht.cloud.model.bo.TelemetryFrameDataMessage;
import com.ht.cloud.model.entity.*;
import com.ht.cloud.model.enums.TelemetryTypeEnum;
import com.ht.cloud.model.enums.TimeTypeEnum;
import com.ht.cloud.model.vo.FrameUnpackResult;
import com.ht.cloud.model.vo.TelemetryParseConfig;
import com.ht.cloud.service.*;
import com.ht.cloud.telemetry.frame.BaseTelemetryFrame;
import com.ht.cloud.utils.*;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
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
@ExtendWith(SpringExtension.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class SatTelemetryApplicationTests {
    @Autowired
    private IRedisService redisService;

    @Autowired
    private TelemetryFrameController telemetryFrameController;

    @Autowired
    private IBParamService paramService;

    @Autowired
    private ITDBPackageDataService tdBPackageDataService;

    @Autowired
    private ITDBFrameDataService tdFrameDataService;

    @Autowired
    private IBSatelliteService satelliteService;

    @Autowired
    private IBDataTransmissionTaskService dataTransmissionTaskService;

    @Test
    public void mockAlnesRealtimeFrameReceive() {
        File file = new File("E:\\分享\\sat140330.csv");
        AtomicInteger counter = new AtomicInteger(0);

        SaxExcelReader.of(Map.class)
                .sheet(0) // 0代表第一个，如果为0，可省略该操作，也可sheet("名称")读取，.csv文件无效
                .rowFilter(row -> row.getRowNum() > 0) // 如无需过滤，可省略该操作，0代表第一行
                .csvCharset("GBK") // 仅.csv文件有效，设置当前文件的编码，可选，默认为UTF-8
                .ignoreBlankRow() // 是否忽略空行，可选，默认不忽略
                .stopReadingOnBlankRow() // 是否遇到空行则停止读取，可选，默认为否
                .readThen(file, row -> {
                    // Scanner scanner = new Scanner(System.in);
                    // scanner.nextLine();
                    List<String> rawList = ((LinkedHashMap<String, String>) row)
                            .values()
                            .stream()
                            .map(Object::toString)
                            .collect(Collectors.toList());

                    String frame = rawList.get(1).replaceAll("'", "");
                    Long satelliteId = Long.parseLong(rawList.get(7));
                    /* 数据提取 */
                    String pkgCode = frame.substring(0, 4);
                    String pkgLen = frame.substring(4, 8);
                    BPackage pkg = CacheService.getBPackage(satelliteId, pkgCode);
                    if (pkg != null) {
                        int len = HexUtil.hexToInt(pkgLen); // 信息类型+信息长度+信息时间=80b
                        Integer rightPkgLen = pkg.getPkgLen();
                        if (len == rightPkgLen) {
                            TelemetryFrameDataMessage message = new TelemetryFrameDataMessage();
                            message.setSatelliteId(satelliteId);
                            message.setData(HexUtil.hexToBytes(frame.substring(0, len << 1)));
                            TelemetryParseConfig parseConfig = new TelemetryParseConfig(Long.parseLong(rawList.get(6)), DateUtil.toTimestamp(rawList.get(5).replaceAll("'", ""), "yyyy-MM-dd HH:mm:ss.SSS"), TelemetryParseConfig.DataTypeEnum.REALTIME, false);
                            message.setParseConfig(parseConfig);
                            ServiceUtil.getRocketMQService().syncSendOrderly(RocketMQGlobalConstant.TOPIC_TELEMETRY_FRAME_DATA_MSG, message);
                        }
                    }
                });
    }

    @Test
    public void sendMsgToTelemetryFrameDataTopic() {
        while (true) {
            log.info("请输入需要发送到topic_telemetry_frame_data_msg的消息：");
            Scanner scanner = new Scanner(System.in);
            String content = scanner.nextLine();
            TelemetryFrameDataMessage frameDataMessage = JacksonUtil.parseObject(content, TelemetryFrameDataMessage.class);
            ServiceUtil.getRocketMQService().syncSendOrderly(RocketMQGlobalConstant.TOPIC_TELEMETRY_FRAME_DATA_MSG, frameDataMessage);
        }
    }

    @Test
    public void moveFrameDataToPg() {
        this.satelliteService.lambdaQuery()
                .isNotNull(BSatellite::getFrameType)
                .orderByAsc(BSatellite::getId)
                .list()
                .forEach(satellite -> {
                    List<BFrameData> frameDataList = tdFrameDataService.query(
                            satellite.getId(), null,
                            TimeTypeEnum.SATELLITE_TIME,
                            true,
                            DateUtil.toLocalDateTime("2018-01-01 00:00:00"),
                            DateUtil.toLocalDateTime("2024-01-01 00:00:00"));
                    redisService.lPushAll(RedisGlobalConstant.LIST_SMC_MIGRATE_POSTGRE_FRAMEDATA, frameDataList
                            .stream()
                            .map(JacksonUtil::toJsonString)
                            .toArray());
                });

    }

    @Test
    public void parseFrameToPackage() {
        AtomicInteger processedCount = new AtomicInteger(0);
        ScheduledExecutorService scheduledThreadPool = Executors.newScheduledThreadPool(1);
        scheduledThreadPool.scheduleAtFixedRate(() -> {
            int processRate = processedCount.getAndSet(0);
            log.info("每秒解析{}帧", processRate);
        }, 1, 1, TimeUnit.SECONDS);

        Long satelliteId = 21L;
        List<BFrameData> frameDataList = tdFrameDataService.query(
                satelliteId, null,
                TimeTypeEnum.SATELLITE_TIME,
                true,
                DateUtil.toLocalDateTime("2022-01-01 00:00:00"),
                DateUtil.toLocalDateTime("2024-01-01 00:00:00"));

        AtomicInteger counter = new AtomicInteger(1);
        int total = frameDataList.size();
        frameDataList.forEach(frameData -> {
            boolean canFlag = frameData.getTypeEnum() == TelemetryTypeEnum.CAN_MIXED;
            TelemetryParseConfig config = new TelemetryParseConfig(frameData.getTaskId(), frameData.getInsertTime(), TelemetryParseConfig.DataTypeEnum.ONLY_UNPACK_PACKAGE, canFlag);
            BaseTelemetryFrame telemetryFrame = TelemetryFrameFactory.makeTelemetryFrame(new TelemetryFrameDataMessage(satelliteId, frameData.getData(), config));
            try {
                FrameUnpackResult frameUnpackResult = telemetryFrame.unpack();
                CachedThreadPoolSingleton.getInstance().execute(() -> {
                    redisService.lPushAll(RedisGlobalConstant.LIST_SMC_MIGRATE_TDENGINE_PACKAGEDATA, frameUnpackResult.getPackageDataList()
                            .stream()
                            .map(JacksonUtil::toJsonString)
                            .toArray());
                });
                processedCount.getAndIncrement();
                log.info("当前解析进度{}/{}", counter.getAndIncrement(), total);
            } catch (Exception e) {
                e.printStackTrace();
            }
        });
    }

    @Test
    public void parseAllFrameToPackage() {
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
                        true,
                        timeRanges[0],
                        timeRanges[1]);

                // AtomicInteger counter = new AtomicInteger(1);
                // int total = frameDataList.size();
                Iterator<BFrameData> iterator = frameDataList.iterator();
                while (iterator.hasNext()) {
                    BFrameData frameData = iterator.next();
                    TelemetryParseConfig config = new TelemetryParseConfig(frameData.getTaskId(), frameData.getInsertTime(), TelemetryParseConfig.DataTypeEnum.ONLY_UNPACK_PACKAGE, false);
                    BaseTelemetryFrame telemetryFrame = TelemetryFrameFactory.makeTelemetryFrame(new TelemetryFrameDataMessage(satelliteId, frameData.getData(), config));
                    try {
                        FrameUnpackResult frameUnpackResult = telemetryFrame.unpack();
                        redisService.lPushAll(RedisGlobalConstant.LIST_SMC_MIGRATE_TDENGINE_PACKAGEDATA, frameUnpackResult.getPackageDataList()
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
        File file = new File("E:\\sat21.csv");
        AtomicInteger counter = new AtomicInteger(0);
        Set<Long> dataTransmissionTaskIds = dataTransmissionTaskService
                .list()
                .stream()
                .map(BDataTransmissionTask::getId)
                .collect(Collectors.toSet());

        SaxExcelReader.of(Map.class)
                .sheet(0)
                .rowFilter(row -> row.getRowNum() > 0)
                .csvCharset("GBK")
                .ignoreBlankRow()
                .stopReadingOnBlankRow()
                .readThen(file, row -> {
                    List<String> rawList = ((LinkedHashMap<String, String>) row)
                            .values()
                            .stream()
                            .map(Object::toString)
                            .collect(Collectors.toList());

                    // TODO：这是导旧b_frame_data表数据的方式
                    byte[] data = HexUtil.hexToBytes(rawList.get(1).replaceAll("'", ""));
                    if (data.length != 512) {
                        return;
                    }

                    BFrameData frameData = new BFrameData();
                    frameData.setSatelliteTime(DateUtil.toTimestamp(rawList.get(0).replaceAll("'", ""), "yyyy-MM-dd HH:mm:ss.SSS"));
                    // frameData.setBase64Data(rawList.get(1).replaceAll("'", "").getBytes());
                    frameData.setData(data);
                    frameData.setSeq(Integer.parseInt(rawList.get(2)));
                    frameData.setValid("1".equals(rawList.get(4)));
                    frameData.setInsertTime(DateUtil.toTimestamp(rawList.get(5).replaceAll("'", ""), "yyyy-MM-dd HH:mm:ss.SSS"));
                    frameData.setSatelliteId(Long.parseLong(rawList.get(7)));
                    long taskId = Long.parseLong(rawList.get(6));
                    frameData.setTaskId(taskId);
                    frameData.setTypeEnum(dataTransmissionTaskIds.contains(taskId) ? TelemetryTypeEnum.CAN_MIXED : TelemetryTypeEnum.MIXED);

                    CachedThreadPoolSingleton.getInstance().execute(() -> {
                        redisService.lPush(RedisGlobalConstant.LIST_SMC_MIGRATE_TDENGINE_FRAMEDATA, JacksonUtil.toJsonString(frameData));
                        log.info("推送数据到redis->{}", counter.incrementAndGet());
                    });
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
                            frameData.setSatelliteTime(DateUtil.toTimestamp(rawList.get(0).replaceAll("'", ""), "yyyy-MM-dd HH:mm:ss.SSS"));
                            frameData.setBase64Data(frame.getBytes());
                            frameData.setSeq(Integer.parseInt(rawList.get(2)));
                            frameData.setValid("1".equals(rawList.get(4)));
                            frameData.setInsertTime(DateUtil.toTimestamp(rawList.get(5).replaceAll("'", ""), "yyyy-MM-dd HH:mm:ss.SSS"));
                            frameData.setTaskId(Long.parseLong(rawList.get(6)));
                            frameData.setSatelliteId(satelliteId);
                            frameData.setTypeEnum(TelemetryTypeEnum.MIXED);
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
                .frameInsertTime(Timestamp.valueOf(LocalDateTime.now()))
                .skipDelayedPackage(false)
                .parseParam(true)
                .parseCustomizedParam(false)
                .sendToHealthCheckQueue(true)
                .correctSatelliteTime(false)
                .healthCheck(false)
                .pushByWebsocket(true)
                .dataTypeEnum(TelemetryParseConfig.DataTypeEnum.PLAYBACK)
                .build();

        Long satelliteId = 8L;
        List<String> frames = new ArrayList<>() {{
            add("1ACFFC1DB5130C8FF6D401142F03F000000A022D00F010020C01000017C25709C522D609D709D509D709D709D709D708D709D689D7191B09D73DD7AF8E47D1C9179BD70F579B2809D70977A937A977E65789D789578957895789576FD709D6FDDBAADB86B99247E8DF96489648964809C3EFD7098F2911570BE524EA9009D50988F622F639F673F62DF42344B5C64AF012063D45B3F910F2FA5F7609D709D709D709D71EF40809FE0A09D709D709D709D709D709D709A37DA3F5C8F6D7A39309D709D709D709D709D709D709D709D73D21A2D7552B0E1D5B118B9EE5FDA29DA29098128F2D5B929ABADE128CF88CDB8621C4A970E53BA7BF3756C0140211A3B72E56C914381152F62EF67309D700B8BE34FB7961A93FE33BD9B0E0045D96CF516B430670C4979DD84FDDBDDB9A3B170DD209B3FFB709E612CE11CC2FF415D716D71ABCB29652D709D713D709D709D709D709D709D709D709D709D709D709D709D7497779957CD709D70953DA7909C42BD57B57EAD010A736C43A58088B09D709D709D70963D6D009944139D50709D709D7360D0DD3367A208B3D8B5676337B937609D709D7B314C0C109D709D7BCE96C8449DDC3DC09D709D709D709D7BC167528487E163A93D709D7449E09D409CBFDA709DDE4D70BD70AD7D1D7BCD737D710176CD71969E922EDDD3B99C2DF12921EC6F9B0F9B009CFF9E309C70837ED088C");
            add("1ACFFC1DB5130C8FF6D501142F03F000000A022D00F010020C0101000EE9D7675829D701A809D7FBBCF9D709C7C5D609E3087050990F17C94509D18945F6D709D7A977E977A9388957095789578957895789B161A30823050705589150993601489648964896D71A32F6D72128805B29D608D680D786DF84D01A459A469B9518A87DAA61B08F518FB00FD608D50977C9D309D73BC309D3EFD709E70C28F628F5D70A28E528F828F3B49CF9FC339761E0881CCAEFCF8D28F2289C28F69D7528F628F5D70A28E528F828F3D72AD72D219DD749EFD5EE511F8F9835D806CCA8E0E2BB7BD55FE051D48F191AC859D802D61AED168403DD158705DC08C833C85ADD03D709D709D709D709D709D709D7C9D709C709B709CBFDA609DD64D70BD709D7D1D7BCD737D706128DD728DB8621DCD7092AE20710D625227BD45AFE5528F0AF25D70EFA6828F0BEB9BF7DD507D710176FD71969E922EDDD3B99C2DF12921EF4F9B0F9B009CFF9E209C70837ED3709B986F709DF76D70925622709D741211AD719B828D709D709D709D708D309D709D70C4A0DCBF65709DD64D70BD708D7D1D7BC9733D3101C89D71949E2DEEDDD290AC2DF11C41DECF9B0F9B00DCFF4D709C70837ED3709B986F709DF76D70925622709D3390089D71ADB86155DD7A0C70B2709D70CD519D7F9C70BDC08D3190089D73D57AF8E47D8C9179BD706579028095635");
            add("1ACFFC1DB5130C8FF6D601142FC3F000000A022D30F010020C0102002709D7A977E977A9388957095789578957895789B109D708230D740558674C993601489648964896D7191B0BD73DD5AE8E47D1C9179BD70F579B2809D70977A937A977E65789D789578957895789576FD709D6FDDB46DB863B1847E8DF96489648964809C3EFD6098FC0A35628FADFEAF709D70989F626F626F672F62CF7D44456C621F02319CD45F6F9BCF2A55F8A09D709D709D709D71EC10816FE0A09D709D709D709D709D709D709A37DA3F5C8F6D7A39309D709D709D709D709D709D709D709D73D21A5D7552B0E1D5D08FF9EF913529DA3EC70128C6803929B2A8C128F30A7DB8621DCA970E53BAFBF3F56C7143D1158B6D456C017D21148F62AF67209D700B9BE35FB7D61AA3EE373D9C7E0045D96CF510443067094979DD84E12BDC19A0C170DD20993FFB709AC09D709D709D709D709D709D709D709D709D709D709D709D709D709D709D709D709D709D709D709D709D709D709D709D709D709D709D709D709D709D709D709D709D709D709D709D709D709D709D709D709D709D709D709D709D709D709D709D709D709D709D709D709D709D709D709D709D709D709D709D709D709D70953DA7809C42BD57B57EAD010A736C43A58088B09D709D709D709CBFDA509DD64D70BD708D7D1D7BCD736D710176ED71969E922EDDD3B98C2DF128504");
            add("1ACFFC1DB5130C8FF6D701142FF3F000000A022EC0F010020C010300074CC03F276E276ED711273FD719D6E933E9D7675829D701A809D7FBBCF9D709C7C5D409E30A7150990F17C94509D18945F6D709D7A977E977A9388957095789578957895789B109D7082305980558E6ED993621489648964896D71A3109D72128805B29D608D680D786DF84D01A459A469B9518A87DAA61B08F518FB00FD608D50977C9D309D73BC3097AFAD709E527F46170AA73AD4A944A09D71095A17FA7CC29DF0BDF008D528622B42B80A7CE29D81BDE53B521BE20E320C309AD67880C3067D70D3108D739D2F628F62A09D4F62909D109D66A402722ED49BF2556D9142C114909D7F64D09D743A9F628F62A09D4F62909D109D609F409F3FF420997312030B6C14046F906FA125E3E2665A60B813E8D0A51C7C2168706DC08C533CA5ADD03CB59DB02D616ED148403DD09D709D709D709D709D709D7091709D719D769D715237AD703BA09D509D5090F096209E809C8EB1609E81CD7095F815F81D70957895F815F015F815709D70985BCE53CE209D709658D5F0CD109B709D709B709B709D109D73DF709E409CDF1B7094F91F79845090F0BCD09CEC9BF09C7B737FC3303E5461C01CC4CC040276E276ED711273ED719D6E933E9D7675829D701A809D7FBBCF9D70D9BC1D709FD2DD7790A09D7A9D790D709D749D609D709D709D709D709ACEA");
        }};

        while (true) {
            for (String frame : frames) {
                FramePlaybackConfig config = FramePlaybackConfig.makeStringConfig(satelliteId, frame, 0, parseConfig);
                telemetryFrameController.playBackByString(config);
            }
            Scanner scanner = new Scanner(System.in);
            scanner.nextLine();
        }
    }

    @Test
    public void playbackOBSDat() {
        TelemetryParseConfig parseConfig = TelemetryParseConfig.builder()
                .telemetryPlanId(1514840777177522177L)
                .frameInsertTime(Timestamp.valueOf(LocalDateTime.now()))
                .skipDelayedPackage(false)
                .parseParam(true)
                .parseCustomizedParam(false)
                .sendToHealthCheckQueue(false)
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
                .frameInsertTime(Timestamp.valueOf(LocalDateTime.now()))
                .skipDelayedPackage(false)
                .parseParam(true)
                .parseCustomizedParam(false)
                .sendToHealthCheckQueue(true)
                .correctSatelliteTime(false)
                .healthCheck(true)
                .pushByWebsocket(false)
                .canFlag(false)
                .dataTypeEnum(TelemetryParseConfig.DataTypeEnum.REALTIME)
                .build();
        FramePlaybackConfig config = FramePlaybackConfig.makeDatConfig(13L,
                "E:\\planFrameData_驭星_七台河站-7.5_海南一号02星_2023年09月15日10时32分52秒.dat", false,
                0, parseConfig);
        while (true) {
            telemetryFrameController.playbackByDat(config);
            log.info("数据回放成功！");
            Scanner scanner = new Scanner(System.in);
            scanner.nextLine();
        }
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
