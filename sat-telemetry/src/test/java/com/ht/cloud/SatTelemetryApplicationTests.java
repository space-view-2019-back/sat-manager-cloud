package com.ht.cloud;

import cn.hutool.core.date.DatePattern;
import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.date.TimeInterval;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.FramePlayBackConfig;
import com.ht.cloud.bo.HealthCheckMessageBO;
import com.ht.cloud.bo.TcpDataMessage;
import com.ht.cloud.bo.orbit.GPSData;
import com.ht.cloud.bo.orbit.OrbitElement;
import com.ht.cloud.bo.orbit.OrbitParam;
import com.ht.cloud.bo.orekit.TLE;
import com.ht.cloud.bo.param.ProtocolParam;
import com.ht.cloud.bo.pkg.AlnesTypeTelemetryPackage;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.controller.ParamDataController;
import com.ht.cloud.controller.TelemetryFrameController;
import com.ht.cloud.entity.*;
import com.ht.cloud.enums.SaveDataSource;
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

    @Autowired
    private IBTleService tleService;

    @Test
    public void getLatestTLE() {
        BTle latest = tleService.getLatest(19L, DateUtil.toLocalDateTime("2023-01-09 13:20:27"));
    }

    @Test
    public void calcA() throws Exception {
        OrekitUtil.configureOrekit();
        Long satelliteId = 18L;
        TLE tle = new TLE(
                "1 55137U 23003E   23028.54861297  .00022004  00000+0  97039-3 0  9994",
                "2 55137  97.2709 117.9787 0013050 224.5824 265.4639 15.21721219  2933"
        );
        double zd063 = 6864281;
        // Float zd063 = CacheUtil.getParamValueStrictly(satelliteId, "ZD063").floatValue();
        double revsPerDay = tle.getRevsPerDay();
        Double a = Math.abs((zd063 / 1000) - (42241.097730 / Math.pow(revsPerDay, 2.0 / 3.0)));
        System.out.println(a);
    }

    @Test
    public void calcU() throws Exception {
        Long satelliteId = 18L;
        TLE tle = new TLE(
                "1 55137U 23003E   23028.54861297  .00022004  00000+0  97039-3 0  9994",
                "2 55137  97.2709 117.9787 0013050 224.5824 265.4639 15.21721219  2933"
        );

        double epoch = tle.getEpoch();
        double perigeeArgumentDeg = tle.getPerigeeArgumentDeg();
        double meanAnomalyDeg = tle.getMeanAnomalyDeg();
        double revsPerDay = tle.getRevsPerDay();

        double zd062 = 287.5290;
        double yy001 = 191696450;
        double yy002 = 469.0f;
        Double u = Math.abs(zd062 - (perigeeArgumentDeg + meanAnomalyDeg + (revsPerDay / 240.0) * (yy001 + (yy002 / 1000) - 86400 * (2190 + epoch))) % 360);
    }

    @Test
    public void calcΩ() throws Exception {
        Long satelliteId = 18L;
        TLE tle = new TLE(
                "1 55137U 23003E   23028.54861297  .00022004  00000+0  97039-3 0  9994",
                "2 55137  97.2709 117.9787 0013050 224.5824 265.4639 15.21721219  2933"
        );

        double zd059 = 117.8540;
        double yy001 = 191684386;
        double yy002 = 469;

        double epoch = tle.getEpoch();
        double iDeg = tle.getIDeg();
        double raanDeg = tle.getRaanDeg();
        Double revsPerDay = tle.getRevsPerDay();
        Double Ω = Math.abs(zd059 - raanDeg + 0.013336763 * Math.pow(revsPerDay, 7.0 / 3) * ((yy001 + yy002 / 1000) / 86400 - 2190 - epoch) * Math.cos(Math.PI * iDeg / 180));
    }

    @Test
    public void testUnpackParam() throws Exception {
        Long satelliteId = 15L;
        BSatellite satellite = satelliteService.getById(satelliteId);
        BParam param = paramService.lambdaQuery()
                .eq(BParam::getSatelliteId, satelliteId)
                .eq(BParam::getParaCode, "AD052")
                .one();

        TelemetryParseConfig telemetryParseConfig = new TelemetryParseConfig(1L, LocalDateTime.now(), false, false, true, false);
        ProtocolParam.ParamDataConfig paramDataConfig = new ProtocolParam.ParamDataConfig(
                false, LocalDateTime.now(), telemetryParseConfig,
                SaveDataSource.POSTGRE_SQL
        );

//        ProtocolParam protocolParam = ProtocolParam.make(satellite, param, "B5", paramDataConfig);
//        BParamData paramData = protocolParam.unpack();
//        System.out.println();

    }

    @Test
    public void testUnpackFrame() {
        while (true) {
            Long satelliteId = 19L;
            String frame = "1ACFFC1D77090B73E1D101401000C2000701130AF2000002ED1009D709470779F96D19D709D709D7296709C7E33A09ECE4738C975097C59409DE8856F6D7F628E9F7E977E9F789572957895789578957894E6FB108234DE502A5445249D50948964896489648967709D709D709C4DCA2099900DC00C20CF308E609A1014509DB0170017A0FA70FBD016409DD0BE809DD09DD09DD09280AD109DA09DA009D0091009C09C601D3018E018B01B50E5C0EDC0F570F5009DA098E09DAEA073ED709D909D72A027CD71AD702D0FBD609D709D709D709D709D709D709D709D74A225ED759D635D8FFD62ED8FFDF50DF57DF56D174D177DF1DD1FCD081DF51DF55DF6BD174D176DF1CD008D08FD8A3D8ABD895D8A9D8AAD8ACD8C0F706D709D709D709D709F748D43BC3098709870987098709D709D709D3DCA109E50CD70928F6A8DF28F0D70B28F1C35ED8F5039C07F462DC0EDA86E1D708D76E28F77DE7D709D708D709D70E28F728F1D70ABD0DD7963DE4D71E7174DC28D914D5A8DDC7DC7A36D8D69207F462DC0EDA86E1D7103DA0D706D709D719D912D709FF09D709D709F7B9D7113DA0D706D709D799D9A627B3C709D709D709F7B9D33D1DE9D757D70E1D7006381D95B5141EF22F37947134DE922159E812E8F35BDC7A1B95A97BC3E767DF24CBB9DAB05260D725CBB9DA88526409D409B009D6456BD2E7E84082AB9AEFEFDE";
            TcpDataMessage message = new TcpDataMessage(satelliteId, frame, new TelemetryParseConfig(1L, LocalDateTime.now()));
            try {
                message.getParseConfig().setHealthCheck(false);
                TelemetryFrameFactory.makeTelemetryFrame(message).unpack();
            } catch (Exception e) {
                e.printStackTrace();
            }

            Scanner scanner = new Scanner(System.in);
            scanner.nextLine();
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
            paramDataListJsonToSave.add(JacksonUtil.toJsonString(paramData));
        }
        redisService.lPushAll(RedisGlobalConstant.LIST_SMC_MIGRATE_TDENGINE_PARAMDATA, paramDataListJsonToSave.toArray());
        // System.out.println(paramDataListJsonToSave);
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
        TelemetryParseConfig parseConfig = new TelemetryParseConfig(1514840777177522177L, LocalDateTimeUtil.parse("2023-04-22 03:35:57.912", DatePattern.NORM_DATETIME_MS_PATTERN),
                true, false, true, false);
        config.setSatelliteId(19L);
        parseConfig.setParseParam(true);
//        config.setFilePath("E:\\test_data\\YT(1)\\" +"YT-A.dat");
        String path = "E:\\test_data\\frame\\02\\" +"planFrameData_寰宇_寰宇卫星鸡西12米_天目星座(02)_2023年04月22日20时47分36秒";
        config.setFilePath(path+".dat");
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
    public void testQueryFrame() {
        LocalDateTime start = DateUtil.toLocalDateTime("2021-10-14 19:03:53", "yyyy-MM-dd HH:mm:ss");
        LocalDateTime end = DateUtil.toLocalDateTime("2021-10-15 19:03:53", "yyyy-MM-dd HH:mm:ss");
        List<BFrameData> query = tdFrameDataService.query(8L,null, 2, start, end);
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
