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
import com.ht.cloud.bo.param.ProtocolParam;
import com.ht.cloud.bo.pkg.AlnesTypeTelemetryPackage;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.controller.ParamDataController;
import com.ht.cloud.controller.TelemetryFrameController;
import com.ht.cloud.entity.*;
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

    protected AviatorEvaluatorInstance instance = AviatorEvaluator.newInstance();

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
                BParamData.SaveDataSource.POSTGRE_SQL
        );

        ProtocolParam protocolParam = ProtocolParam.make(satellite, param, "B5", paramDataConfig);
        BParamData paramData = protocolParam.unpack();
        System.out.println();

    }

    @Test
    public void testUnpackFrame() {
        while (true) {
            Long satelliteId = 14L;
            String frame = "1ACFFC1D5FB3C109A600B48300001F80417ECF6501D51DAE000000000000000000005082004300C80134D1160090009100A40002117CCEF410000000000000000000000000000000000000000000000000000000000000000000000000000000B8160000005082004300C80134E1180090009100A40002117CCEF410000000000000000000000000000000000000000000000000000000000000000000000000000000B81E0000005013003300C80134C36437888B1C015A0E8A0091029003A429020101010280777F030006070066010000020200800C000032145013003300C80134D36437888B1C015A0E8A0091029003A434020001010280777F030006070066010000020200800C000032145023001D00C80134D3662B0000000002000000000000000001000092875012001500C80134D0083BFE004A070100040001805012001500C80134D39A3BFE004A070100040001805011001500C80134D00A30DC004A050100040000805011001500C80134D39E30DC004A050100040000805010005A00C80134C30C4C7E938030C0162200000000F85433332020A0A0A02000000000000000000000000F000000010000000000000000001F1F1F1F1F1F1F1F1F1F1F1F1F1F1F1F1F1FF0C0000000000000000000000000000000000000000000AA161F80417ECF65018B1DAF000000000000000000005010005A00C80134D30C4D7C938030C0162200000000F85433332020A0A0A02000000000000000000000000F000000010000000000000000001F1F1F1F1F1F1F1F1F1F1F1F1F1F1F1F1F1FF0C0000000000000000000000000005014006300C80134C380000000000000000000000000000000000000000013C720EDF6A189828CC1732C8D3F91D57D92000000000000000000000000000000000000FFF7000000000000000505050000000000115555492492490000008208200000005080001200C80134D1163C26174F000000005080001200C80134E1183C26174F000000005020001A00C80134D116000A09410118011700220000000000005020001A00C80134E118000A09410118011700210000000000005064005800C80134D38300B5FF000000000010001C40136C800000000000000000000000000000000000000000000000000000000207000000000000000000000000000000000000000000000000000000000000A7A700000000000000000000FCBC5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5A5AD692E6070901000205A2030004";
            TcpDataMessage message = new TcpDataMessage(satelliteId, frame, new TelemetryParseConfig(1L, LocalDateTime.now()));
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
            paramData.setDeleteFlag(true);
            paramDataListJsonToSave.add(JacksonUtil.toJsonString(paramData));
        }
        redisService.lPushAll(RedisGlobalConstant.LIST_SMC_MIGRATE_TDENGINE_PARAMDATA, paramDataListJsonToSave.toArray());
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
