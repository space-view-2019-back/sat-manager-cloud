package com.ht.cloud;

import cn.hutool.core.date.TimeInterval;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.frame.SuSatTypeTelemetryFrame;
import com.ht.cloud.bo.pkg.SuSatTypeTelemetryPackage;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.controller.ParamDataController;
import com.ht.cloud.controller.TelemetryFrameController;
import com.ht.cloud.entity.BFrameData;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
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
import java.util.*;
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
    private ITDBParamDataService tdBParamDataService;

    @Autowired
    private ITDBFrameDataService tdFrameDataService;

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
    public void playbackSingleFrame() {
        while (true) {
            Scanner scanner = new Scanner(System.in);
            String next = scanner.nextLine();
            try {
                String frame = "1ACFFC1DB51309D4C1C902B81003F000000A001000F0001D0902A0000805AD09D7F9DEF9D709C7D17709E3A9661E912817C99409D688FEF6D709D7A977A977A9D78957095789578957895789B109D70827B8070004F0D299360B489648964896D71D1B59D751751F8D4C88F69B0B28F4D75228E628FE28AA28F1DEF580DC3341FA90DBB49A7FF4B32EE581DDD709D709D709D709D33EC11FC523D709D709D709D709D709D709D77DA37D2B1628097D4DD709D709D709D709D709D709D709D709E3D52C098BF1D0409000724341D8F14358BF824D80B51ACC707F734C7D63AC0003C81577B4C1DEB165097D460FB5C92A6AF47D590FB4C92828F22886D707C3C4F7739FB2BC46E03AE74BF0C8B7839411C8189DDBF22B494306C4C030DE37F702D305D76D0BCCD738CD11C013F228CCF60909D68BCF0CD809D709CE09D709D709D709D709D709D709D709D709D709D709D70997A9B94A4809D709D7BD1265D74A9FFE333AD709D709E8D0A3E79791C520E35AF04FED2EE945D709D7096C23A8AAD709D7096234119BE84A3CD7D709D709D709D70962C94DBE96AA7E8A5309D7099A149BBAD715190DD703B809D509D50966096609E909CEDFF209C7B7301F319A7E487E13D281D27227FC27FAD7111BBED71949E281E9D753B329D705AD09D7F9DEF9D70DCED8D709C7973F5A319AAE5EA472CA66CB6A27FA27FAD3390489AB3C";
                new SuSatTypeTelemetryFrame(8L, frame, LocalDateTime.now(), true, true, true, 1L)
                        .unpack();

            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    @Test
    public void playbackPlanFrame() {
        telemetryFrameController.playBackByPlanId(1497924392976928769L, 0);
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
            telemetryFrameController.playBackByString(11L, s, 1427990783569518594L, null, 0, null, null, null);

            System.out.println("遥测帧解析入库耗时：" + timer.intervalSecond() + "s");
        }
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
        String path = "E:\\Download\\planFrameData_1499013786450284546_20220303211241_6882.dat";
        telemetryFrameController.playBackByDat(13L, path, 55L, null, 50);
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
}
