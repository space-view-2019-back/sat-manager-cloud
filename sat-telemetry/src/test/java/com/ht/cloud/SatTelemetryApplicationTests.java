package com.ht.cloud;

import cn.hutool.core.date.TimeInterval;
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
                String frame = "1ACFFC1DB5130735B81C000012FAF8000407000F00F0000005001B000009C7CDCC09E312880F976917FFF509D709D7F6D709D729F7A977A9D709D709D709D709D709D709D709D7091F0D8709D70DCE09D5093CE23CE23CE2D7A4160FD73BE521BFA1D709D709D79CD709D7097EA0D709D709D709D708D608D608D608D709D709D709D608D608D608D91CD7EE3FE13FE13F09C4CBDA09FFD95F83CF08D6085D09D60A5E0BD708D609D624C576A375D509D709D76DD609D70BD509570CD705E51DD72A1504D71BFC08D709D70BD709D709D709D709D709D7805009D3CBDA09E709D709D709D709D709D709D709D709D909DE29D709D709D709A90BD709D709D709D315D709D709D709D709D709D709D775D7101310D719D7E840E9D729E729D709C509D7F9D7F9D709CFCDCE09C709039A77ECB728B728D7C5D7C5323932397DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA37DA3FDA61ACFFC1D800F00010052210000290010061000841300000000000000151FD64391180400";
                new SuSatTypeTelemetryFrame(8L, frame, null, true, true, true, 1L)
                        .unpack();
                // frame = "1ACFFC1D87A20F37599803D92C173EC00F2430171EC00E00211579A7C663839C12C5BD9DD81C3B4837F02CC4EED709D7192128D74CF609D708462D3FFAD5134A48A389420DD649D7E1DF25D7A8D708E83CD6089816B866B809D70A28E6D709D709D709D709D7097689DF09D709D709D709D709D709A1F6D709D709D71D2C19D788F209D709D609D709D0F62109D7A22CE778209709D709D609D709D0F62109D7CD4AA94BD34622D509D6F64209D7FEEC1EA3056609D7A0A391E4FEFB1EB5056709D709D709D709D709D709E38740DA0D00132AE709174DD709D709D709D0F22C18D719FB88C735CA5EDD037D79A779A7C663839C11CEFB9DD8648F4835B03AB1ECD709D70B24FCD70F8C235B09D2D0D70DD5FAB709D152F585D70C9309D31B14A9D700D718C218D719D709D709D3392299D718D83E8E0ED4DEFA1EE9C9D82DF81EC9C9D909D3192299D74C4709D708442B3FD8D5FF4A48A589400DD642D7E1DF1BD7AFD708E83CC719981638E63809D70A28E6D709D709D709D709D7097689DF09D709D709D709D709D709A1F6D709D709D32D0889D72AD75CD78128FED7B6DB9497C50D0FB36AD83E8E06D47CD709DEA2DEAAD755FCBED3DBFFB3D30B2479D70F8C225B09D25DD70DE7FC7709C606E050C00A0024C0371706F326C0171707D70DC7FC770992A9D709D69BF5E1260BC194967B579ED3089C093F01C309718CAB";
                // new SuSatTypeTelemetryFrame(1L, frame, DateUtil.toLocalDateTime("2021-06-01 11:30:16"), false, 1L)
                //         .unpack();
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
        String path = "E:\\Download\\realtimeFrameData_1471371059482726400_20211224220657_5806.dat";
        telemetryFrameController.playBackByDat(8L, path, 1111L, null, 0);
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
}
