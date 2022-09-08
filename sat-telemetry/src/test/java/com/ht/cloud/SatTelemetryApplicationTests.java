package com.ht.cloud;

import cn.hutool.core.date.TimeInterval;
import com.googlecode.aviator.AviatorEvaluator;
import com.googlecode.aviator.AviatorEvaluatorInstance;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.FramePlayBackConfig;
import com.ht.cloud.bo.HealthCheckMessageBO;
import com.ht.cloud.bo.TcpDataMessage;
import com.ht.cloud.bo.orbit.GPSData;
import com.ht.cloud.bo.orbit.OrbitElement;
import com.ht.cloud.bo.orbit.OrbitParam;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.controller.ParamDataController;
import com.ht.cloud.controller.TelemetryFrameController;
import com.ht.cloud.entity.BCustomizedParam;
import com.ht.cloud.entity.BFrameData;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BParamData;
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
import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Scanner;
import java.util.concurrent.atomic.AtomicInteger;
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
    private ITDBFrameDataService tdFrameDataService;

    @Autowired
    private IBSatelliteService satelliteService;

    protected AviatorEvaluatorInstance instance = AviatorEvaluator.newInstance();

    @Test
    public void testAlnesFrameParse() {
        while (true) {
            String frame = "1ACFFC1DA0FBCFC7350DC43F8E2C8C2DE6C989AB5B24677432A2BF3E0A10F18894CDBA33FED31D4934EF119E1CC927CA4FCA8D9EA429846C75457E7C1421E311299BD563FD203B026835C2F238B24EB69EDD1B396A5DF730CA8AFCF92842C622C132BF49FA10F404936B4DE487647A6DADBAA77270BBEC70926A0DE050878C44A66F558FF480EC09A0D70BC8E2C93ADA7B746CE5A977DCC32A2BF3E0A10F19894DDEAB8DE414561311BD17A2C55A75410581EE43D9F3B8DF5ADDE750408E32B6ACBF563ED3013050FC5F2F258C248D68EDD1B194A55F7C0CA89DDBD2A73C7F25FB7A598CCF2C614D06B85C471649D6D3DBA3672C4BBE759E014D9F1008B0C4BF956A6001480AC99B0D7EBC8FACC3BCA7A246065A628E6F077EBF3A0F11F18794CD6AE1EE904781FC1A148A16065647CFAE4D0A972EFB9865BD2A4F2701C3B1893BF563FD203B026835C2F238B241B69EDD1A396A5DF730CA8A1DFE375CD93D4C28B5D8E55F691BCF749AFB6E7B6DAD3DBA3672D4BBEE619515F9F050D788449D6F9D8F01636409A0D70BC8E2C93ADA7B746CE5A977D2C3231BF3E0A10F188932DCAB1FE901D8134EF11791C59275B4F6E8D9CB52EFB9865457E7C1421E3112437249BF937D7F438217359A8B24EB69EDD1B396A5DF2318A8CCCF4A84C981AD337AAC7FA407604D06B85E471649D6D3DBA3672D4F4DD052B813168784B9B766EBF4C94B3765C09A0D70BC8E2C93ADA7B746CE5A977DCC32A2BF3E0A10F18894CDEFB4FB901D81341AF02C491003C9066E8D9C3726DB9865452E5C143BE3D9296DD584FD2C30456936E26B92904EB69EDD1B393A69F755CA42FC0DCBCAC6255337AAC7FA407604D06B85E471649D6D3DBA3672D4BBEE619515F9F02ECC84012B6F558FF480EC77A2D70BC8E2C93AA479746CE5A977DCC32A2BF3E0A10F18A94CDCF5C38E4A96064B7883DB1229B423BC3F2FC572647824540763C1681EF9126C4EDE1DDA13B02683765D1C989775C391D1B396A5DE730CB9BECF82843C632523FE822FF507414DCEB8ABB48B4DD5F39D2F77260E3926E6182BBB054C22EEC320803725480EC09A0D70BC8EF266F7FDED1C9400CD279668F8E564504AABD2CE97B0EBA4CA47DB6E40BB2346037D011534D7C6EF74A1C23F1F24264E7BB94B73C18F39A77A6158326F98A862E814ECC48741633007AD6A90D0A6A272199C78096DF09DA01A2C5E8A31DFBE2B3EC73767E06C288EE1B43BCF4FA3AA0ADDD61EFC350FD5AEDAB653FA8D5192B8936080212E36BFF32D86997071A9BAFB5542D31684F145B35B82491BF44DCB9FC82FEEACB2839108B5E3DC0E0DBD9B18446B48C3E70C658859EA7CD9067579D17EB133B78BE9CCFF852956F2F595D8DE66387F6920F625FE5D3A175CE2041D4C138C8981F93D7711E4BC430B05C55F52229E103C4477E60709080C14250F010004";
            TcpDataMessage message = new TcpDataMessage(14L, frame, new TelemetryParseConfig(1L, LocalDateTime.now()));
            try {
                TelemetryFrameFactory.makeTelemetryFrame(message).unpack();
            } catch (Exception e) {
                e.printStackTrace();
            }

            Scanner scanner = new Scanner(System.in);
            scanner.nextLine();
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

    public static void main(String[] args) {
        /* 以下基准时间和参数均为QX-1的 */
        LocalDateTime baseTime = DateUtil.toLocalDateTime("2012-07-01 00:00:00", "yyyy-MM-dd HH:mm:ss");
        LocalDateTime satelliteTime = DateUtil.toLocalDateTime("2022-06-15 10:20:27").minusHours(8); // 星时UTC
        double gpsTime = Duration.between(baseTime, satelliteTime).getSeconds(); // GPS时间
        Float[] Qbi = new Float[]{0.7204f, 0.4361f, -0.3465f, 0.4130f}; // 闭环使用四元数Qbi(ZA031~ZA034)
        Float[] gpsR = new Float[]{-3610633.3000f, 4822004.8000f, 3277614.3000f}; // YS003-YS005
        Float[] gpsV = new Float[]{-915.3090f, 3838.9560f, -6616.0220f}; // YS006-YS008

        /* 计算各种儒略日 */
        final double dT_UTCTAI = 37;
        double JdTDB = OrbitDateUtil.toJDTDB(satelliteTime, dT_UTCTAI);
        final double dT = 0.591162;
        double JdUT1 = OrbitDateUtil.toJDUT1(satelliteTime, dT);
        double JC = OrbitDateUtil.getJC(satelliteTime, dT_UTCTAI);

        /* 计算格林尼治平恒星时(h) */
        Double dGMST = OrbitUtil.GMST(JdUT1, JC);

        /* 计算J2000到ECF的旋转四元数，获取qQEI */
        Float[] qQEI = new Float[4];
        OrbitUtil.J20002ECF(JdTDB, dGMST, qQEI);

        /* GPS数据转换，获取Ri、Vi和OE */
        // 构建GPSData
        GPSData gpsData = new GPSData();
        gpsData.setR(gpsR);
        gpsData.setV(gpsV);
        gpsData.setBFlagValid(true);
        gpsData.setGPSTime(gpsTime);  // YS001的值，绝对定位时间整秒
        // 进行GPS数据转换
        Float[] Ri = new Float[3];
        Float[] Vi = new Float[3];
        OrbitElement OE_GPS = new OrbitElement();
        OrbitParam OrbPram_GPS = new OrbitParam();
        OrbitUtil.GPSConversion(gpsData, true, qQEI, Ri, Vi, null, OE_GPS, OrbPram_GPS);

        /* 计算轨道系相对惯性系的姿态四元素Qoi */
        // 获取Qoi
        Float[] h = new Float[3];
        Float[] Qoi = new Float[4];
        OrbitUtil.OrbFrame(OE_GPS, null, Ri, Vi, h, Qoi, null);

        /* 计算Qoi和闭环使用四元数Qbi(ZA031~ZA034)的误差四元数Qerr */
        Float[] Qerr = new Float[4];
        OrbitMathUtil.QConjProd(Qoi, Qbi, Qerr);

        /* 误差四元数Qerr转三轴欧拉角 */
        Float[][] pMtx = OrbitMathUtil.Q2C(Qerr);
        Float[] EU = new Float[3];
        OrbitMathUtil.C2Eu321(pMtx, EU);

        /* 结果输出 */
        System.out.println("Qbi：" + Arrays.toString(Qbi));
        System.out.println("Rg：" + Arrays.toString(gpsR));
        System.out.println("Vg：" + Arrays.toString(gpsV));
        System.out.println("QOI：" + Arrays.toString(Qoi));
        System.out.println("Qerr：" + Arrays.toString(Qerr));
        System.out.println("EU：" + Arrays.toString(EU));
    }

    @Test
    public void testA() throws IllegalAccessException, NoSuchMethodException {
        // Double aDouble = AviatorUtil.executeDouble(1L, "$.param('xs012')");
        Double aDouble = AviatorUtil.executeDouble(1L, "$.isIn('xs012',seq.array(java.lang.Long,2,3,4,5))");
        System.out.println();
    }

    @Test
    public void overwriteTdData() {
        LocalDateTime startTime = DateUtil.toLocalDateTime("2022-02-14 00:00:00");
        LocalDateTime endTime = LocalDateTime.now().plusHours(8);
        List<BParamData> dataList = tdBParamDataService.query(1L, null, 2, 1, startTime, endTime);
        List<String> paramDataListJsonToSave = new ArrayList<>();
        for (BParamData paramData : dataList) {
            paramData.setDeleteFlag(true);
            paramDataListJsonToSave.add(JacksonUtil.toJsonString(paramData));
        }
        redisService.lPushAll(RedisGlobalConstant.LIST_SMC_MIGRATE_PARAMDATA_TO_TD, paramDataListJsonToSave.toArray());
        // System.out.println(paramDataListJsonToSave);
    }

    @Test
    public void playBackSingleFrame() {
        while (true) {
            String frame = "1ACFFC1DB41C126D3FC801BA5EFA1B0064F91B00362009E16C5709D4620809D709D709D709D709D709184698169816D77928091409D709C7DBE109923FB59850C5287D0067D73E3749D709D7091B8971135701D6E9D709D7093F05A1092F99D628C309E26C5709D4620809D709D709D709D709D709984698169816D77D28091F09D709DDE0CC09B798AF6F5F3DCC9DD709D709D709D709D709D7090E098123720BD700D724D70E592E648E6EF19D7E790100F156FE781E6D09D744EF7DDF39EE45D722772ED709DD03DC01B245D739E58DC1090519835DC28C525F5C855C6EB06F526CB16C518F528DD7042F06D729D70BAA2300B2D9FE92F287742709D7092742BE0FA8F6A8F6DFB1CB63D51BC51BC509C3E0CC095C0D261D24C0CDBCD726D6722AE1D75C5709D709D709D5F629F62CF62E5692E531B62A398BF62A09D4F69609D709D76A737BFBF672F518F4ED09D709D709D709D77CA37DF709D709D709D719D709628E557B5D89C8617F430406CF375694835AFAE2042AF9FF2EF62A0FC618ED163D1DF63FC8E3D7E3D2ED3B06D70955FB121B3452FF0258775B09D769D709D70DDDC51709B709D7095109C89AD709D709D709D709D709D7090E098F23720BD700D727D70E470E658E67F1BC7E7D0184FE6BFE711E3009D734FFFDD130E3298411D709D709DD03DC01B245D738E48DC0090519825DC28C525F5C855C5D31";
            FramePlayBackConfig config = new FramePlayBackConfig();
            TelemetryParseConfig parseConfig = new TelemetryParseConfig(1L, LocalDateTime.now());
            config.setSatelliteId(12L);
            config.setHexData(frame);
            config.setParseConfig(parseConfig);
            telemetryFrameController.playBackByString(config);

            Scanner scanner = new Scanner(System.in);
            scanner.nextLine();
        }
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
        TelemetryParseConfig parseConfig = new TelemetryParseConfig(1514840777177522177L, LocalDateTime.now(),
                false, false, true, false);
        config.setSatelliteId(14L);
        config.setFilePath("D:\\Desktop\\设计文档\\微厘S7S8\\20220905解扰遥测\\S7测控\\2022年9月\\20220901_000000.dat");
        config.setParseConfig(parseConfig);
        config.setInterval(200);
        telemetryFrameController.playBackByDat(config);
        JacksonUtil.toJsonString(config);
    }

    @Test
    public void testQuery() {
        TimeInterval timer = DateUtil.timer();
        Long[] paramIds = {1401213470677925888L, 1401213384988295168L, 1401213411735371776L, 1401213431540875264L, 1401213387643289600L, 1401213496879742976L, 1401213526567026688L, 1401213410552578048L, 1401213459126812672L, 1401213501401202688L};
        LocalDateTime start = DateUtil.toLocalDateTime("2022-02-01 00:00:00", "yyyy-MM-dd HH:mm:ss");
        LocalDateTime end = DateUtil.toLocalDateTime("2022-04-01 00:00:00", "yyyy-MM-dd HH:mm:ss");
        List<BParamData> dataList = tdBParamDataService.query(9L, paramIds, 1, 1, start, end);
        // log.info(dataList.toString());
        log.info("参数查询耗时:{}", timer.intervalMs());

        // paramDataController.queryLatest(1L, new String[]{"ZB209"});
    }

    @Test
    public void testSaveFrame() {
        BFrameData frameData = new BFrameData();
        frameData.setSatelliteTimestamp(new Timestamp(new java.util.Date().getTime()));
        frameData.setInsertTimestamp(new Timestamp(new java.util.Date().getTime()));
        frameData.setId(0L);
        frameData.setFrameData("123456");
        frameData.setDelayFlag(0);
        frameData.setSatelliteTime(LocalDateTime.now());
        frameData.setInsertTime(LocalDateTime.now());
        frameData.setSatelliteId(8L);
        frameData.setIsValid(false);
        frameData.setTelemetryPlanId(0L);
        frameData.setDeleteFlag(false);

        tdFrameDataService.save(frameData);
    }

    @Test
    public void testQueryFrame() {
        LocalDateTime start = DateUtil.toLocalDateTime("2021-10-14 19:03:53", "yyyy-MM-dd HH:mm:ss");
        LocalDateTime end = DateUtil.toLocalDateTime("2021-10-15 19:03:53", "yyyy-MM-dd HH:mm:ss");
        List<BFrameData> query = tdFrameDataService.query(8L, 2, start, end);
        log.info(query.toString());
    }

    @Test
    public void testMigratePlanData() {
        CommonResponse<?> commonResponse = paramDataController.migrateParamData(1L, 1402206295516868610L);
    }

    @Test
    public void testQueryData() {
        LocalDateTime start = DateUtil.toLocalDateTime("2022-04-12 20:55:00", "yyyy-MM-dd HH:mm:ss");
        LocalDateTime end = DateUtil.toLocalDateTime("2022-04-12 21:00:00", "yyyy-MM-dd HH:mm:ss");
        ParamDataController.QueryCondition condition = new ParamDataController.QueryCondition();
        condition.setParamIds(new Long[]{1447495176380530706L, -1L});
        condition.setParamType(2);
        condition.setTimeType(1);
        condition.setSatelliteId(8L);
        condition.setShowInstructionInfo(true);
        condition.setSearchTimeRange(new LocalDateTime[]{start, end});

        CommonResponse<?> commonResponse = this.paramDataController.queryForTable(condition);

        log.info(commonResponse.toString());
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
