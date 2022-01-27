package com.ht.cloud;

import cn.hutool.core.date.TimeInterval;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.frame.SuSatTypeTelemetryFrame;
import com.ht.cloud.bo.pkg.SuSatTypeTelemetryPackage;
import com.ht.cloud.controller.ParamDataController;
import com.ht.cloud.controller.TelemetryFrameController;
import com.ht.cloud.entity.BFrameData;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.RegexUtil;
import lombok.extern.slf4j.Slf4j;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit4.SpringRunner;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Scanner;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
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
    private IBParamDataService paramDataService;

    @Autowired
    private IBFrameDataService frameDataService;

    @Autowired
    private ITDBParamDataService tdBParamDataService;

    @Autowired
    private ITDBFrameDataService tdFrameDataService;

    @Test
    public void test() {
        while (true) {
            Scanner scanner = new Scanner(System.in);
            String next = scanner.nextLine();
            try {
                String frame = "1ACFFC1D00661435A11300BA17100000301A0000000756000009C7FD8109E5082A5FC9FB3749D709A0FB87A77DA368C9D74997C91FC9D709D709D96E2B091F6DD77CA20928094669C14DCBF62009DE09D709D70D2D22D750F50901243C0BCA09D709D709D70DF68987298F63F640D709D709D709D709D709D7096BAFD4AA2A3DD4922A07D709D709D709D7092A5A8142D709D709D709D709D71FD758260AD4ABD709D709F709D7099830129EE2895608B60AD7032D20D7250B20CC3D0DA780AAE39D4D41E509D70BD7994609D709D761BD61BF09D609D608D608D608D7082D17D108D781D70DC9D2E809C2F5F718D301DB05C013D904D918C500D0F3C129DA06C40DE7EE2809D81DE29D6B096D118709D739CC39D709D00DC7EE2809E50872F6C9E43749D709A0FB87A77DA368C9D74997C91FC9D709D709D9562B091769D709D709280946F9C14DD7092009DE49D709D34D0C36D7363829D78344CDF37038CF32CE6B9D3F9A8DF609F62AF62B9455AD23462DE6D709D709D709D709D709D709D709D709D709F409F44A940EC855DC298318D609D709D3070C36D71C2B16C50DDF05DB1ECD18DA07C61BD0042006CC15D81AD30324F6D7250B20CD3A0DA780AAE39C4D41E509D70BD7865809D709D761BD61BF09D609D608D608D608D7082D17D108D781D70DE7E1E809D81DE29D2B096D118709D739CC39D709D0A37DAA5EF4";
                new SuSatTypeTelemetryFrame(4L, frame, null, true, true, true, 1L)
                        .unpack();
                frame = "1ACFFC1D00661435A11400BA17100000301A0000000757000009C7FD8009E508295EC9FB3749D709A0FB87A77DA368C9D74997C91FC9D709D709D96E2B091769D77FA10928097679C14D76782009DE09D709D71D1B53D76CF5090624310BFC09D709D709D70DF689D709D709D709030928FB28C928DAD73AD75BD6F0FAC8FF66D709D709D709D709D709D709D709D70940EBD705B594C08013CD14509116D2B82B7CD709D709D709D709D709D709D7092986D709D709D709D709D709D709D3193F36D73BD6A9E8173AE99709D77E255979A37DB61709974917C11709D709D70788F5D7C9B709D709D7F6D798271F9309D7FED7005709D70DC3CFA809B22B2DC895A6D4B0D709D709D709DB285709D709D709D7DDD709C8FD37F04709C609F4F7214AB821B809D709D709D709D709D709D709D709D79E3509DDD60A2BDAE68FACCBDF04034B010B09D709D709D709D709D709D709D7F74609D709D709D709D709D709D70DD3FDE8098E2B2D35E29BD5B9D709D709D709DB28572FF624F7BC1409D709D709D709D709D709D7B919F3D509A9F03E099A09D709D709D709D782BD94B109D709D709D709D709D3F4240990F0D809D709D729D709D746EECC403C5788D668D40DE7E1A809D81DE29CEB096D118709D739CC39D709D0A37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DAA14FF";
                new SuSatTypeTelemetryFrame(4L, frame, null, true, true, true, 1L)
                        .unpack();
                frame = "1ACFFC1D00661435A11500BA17100000301A0000000758000009C7FD8F09E5082251C9FB3749D709A0FB87A77DA368C9D74997C91FC9D709D709D96E2B091F6DD709D70928096689C14DD7092009DE09D709D70D2D25D750F5091824890BF309D709D709D70DF68987698F9EF7BDD709D709D709D709D709D7096BA1D49C2A2AD48E2A02D709D709D709D7092A4C8117D709D709D709D709D70228CA28AED764D709D709F709D7099830129EE2895608B60AD7032D23D7250B20CC3D0DA780AAE39D4D41E509D70BD7984609D709D761BD61BF09D609D608D608D608D7082D17D108D781D70DC7E1A809E5084376C9E43749D709A0FB87A77DA368C9D74997C91FC9D709D709D9562B091769D709D709280966F9C14DD7092009DEC9D709D3032336D7250B20CC3A0DA780AAE39C4D4EE509D70BD7984709D709D761BD61BF09D609D608D608D608D7082D17D108D781D70DC5C62809CE4BE3F682E27DA3D709D709D7FFD70E21FFD709D709D30BC3094B0DE7E16809D81DE29CAB096D118709D739CC39D709D00DC7E16809E50875B6C9E43749D709A0FB87A77DA368C9D74997C91FC9D709D709D9562B091769D709D709280946F9C14DD7092009DE49D7097DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DAAE32E";
                new SuSatTypeTelemetryFrame(4L, frame, null, true, true, true, 1L)
                        .unpack();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    @Test
    public void test2() throws IOException {
        TimeInterval timer = DateUtil.timer();
        File file = new File("E:\\Download\\测试帧.txt");
        BufferedReader br = new BufferedReader(new FileReader(file));//构造一个BufferedReader类来读取文件
        String s;
        int count = 0;
        while ((s = br.readLine()) != null) {//使用readLine方法，一次读一行
            log.info("=======当前解析遥测帧计数：" + (++count) + "=========");
            telemetryFrameController.playBackByString(11L, s, 1427990783569518594L, null, 0);

            System.out.println("遥测帧解析入库耗时：" + timer.intervalSecond() + "s");
        }
    }

    @Test
    public void test3() throws IOException {
        List<BFrameData> frameDataList = this.frameDataService.lambdaQuery().eq(BFrameData::getSatelliteId, 8L)
                .eq(BFrameData::getIsValid, true)
                .between(BFrameData::getInsertTime, DateUtil.toLocalDateTime("2021-12-01 00:00:00"), DateUtil.toLocalDateTime("2021-12-02 00:00:00"))
                .orderByAsc(BFrameData::getInsertTime)
                .list();

        AtomicInteger count = new AtomicInteger();
        frameDataList.forEach(frameData -> {
            log.info("=======当前解析遥测帧计数：" + (count.incrementAndGet()) + "=========");
            telemetryFrameController.playBackByString(8L, frameData.getFrameData(), 1427990783569518594L, null, 0);
        });
    }

    @Test
    public void playBackDat() {
        String frameDataFolderPath = "E:\\Download\\allSCFrameData\\right";
        File frameDataFolder = new File(frameDataFolderPath);
        String regex = "tmxxFrameData_(.*?)_(.*?)_.*";
        List<String> frameDataFileNames = Arrays.asList(frameDataFolder.list())
                .stream()
                .sorted(Comparator.comparing(e -> {
                    Matcher matcher = RegexUtil.getMatcher(regex, e);
                    matcher.find();
                    return DateUtil.toLocalDateTime(matcher.group(2), "yyyyMMddHHmmss");
                }))
                .collect(Collectors.toList());
        for (int i = 0, len = frameDataFileNames.size(); i < len; i++) {
            String frameDataFileName = frameDataFileNames.get(i);
            Matcher matcher = RegexUtil.getMatcher(regex, frameDataFileName);
            if (!matcher.find()) {
                continue;
            }
            Long taskId = Long.valueOf(matcher.group(1));
            String startTime = matcher.group(2);
            LocalDateTime taskStartTime = DateUtil.toLocalDateTime(startTime, "yyyyMMddHHmmss");
            telemetryFrameController.playBackByDat(8L, frameDataFolderPath + "\\" + frameDataFileName, taskId, taskStartTime, 50);
            log.info("第{}个文件解析完毕，文件名:{}", (i + 1), frameDataFileName);
        }
    }

    @Test
    public void playBackDat1() {
        String path = "C:\\Users\\JiachengLai\\Desktop\\设计文档\\HN-1_02\\遥测帧数据\\20220112_153500.dat";
        telemetryFrameController.playBackByDat(13L, path, 1111L, null, 0);
    }


    @Test
    public void cleanUp() {
        File frameDataFolder = new File("E:\\Download\\allSCFrameData");
        String[] frameDataFileNames = frameDataFolder.list();
        String regex = "tmxxFrameData_(.*?)_(.*?)_.*";
        List<Long> paramIds = this.paramService.lambdaQuery().eq(BParam::getSatelliteId, 8L).list()
                .stream().map(BParam::getId).collect(Collectors.toList());
        for (int i = 0, frameDataFileNamesLength = frameDataFileNames.length; i < frameDataFileNamesLength; i++) {
            String frameDataFileName = frameDataFileNames[i];
            Matcher matcher = RegexUtil.getMatcher(regex, frameDataFileName);
            if (!matcher.find()) {
                continue;
            }
            Long taskId = Long.valueOf(matcher.group(1));

            frameDataService.lambdaUpdate().eq(BFrameData::getSatelliteId, 8L)
                    .eq(BFrameData::getTelemetryPlanId, taskId)
                    .remove();
            // log.info("第{}个文件,清理完成", (i + 1));
            int finalI = i;
            paramIds.forEach((paramId) -> {
                paramDataService.lambdaUpdate()
                        .eq(BParamData::getSatelliteId, 8L)
                        .eq(BParamData::getParamId, paramId)
                        .eq(BParamData::getTelemetryPlanId, taskId)
                        .remove();
                log.info("第{}个文件,{}清理完成", (finalI + 1), paramId);
            });
        }
    }

    @Test
    public void calcTemperature() {
        BParam bParam = new BParam();
        bParam.setSatelliteId(9L);
        bParam.setParaCode("NH015");
        Double aDouble = new SuSatTypeTelemetryPackage().handleTemperature(bParam, 193.0);
        log.info(aDouble.toString());
    }

    @Test
    public void testQuery() {
        Long[] paramIds = {1447495176330199060L, 1447495176330199061L};
        LocalDateTime start = DateUtil.toLocalDateTime("2021-12-25 00:00:00", "yyyy-MM-dd HH:mm:ss");
        LocalDateTime end = DateUtil.toLocalDateTime("2022-01-26 00:00:00", "yyyy-MM-dd HH:mm:ss");
        // List<BParamData> dataList = tdBParamDataService.query(8L, paramIds, 1, 1, start, end);
        // log.info(dataList.toString());

        paramDataController.queryLatest(1L, new String[]{"YY001"});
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
}
