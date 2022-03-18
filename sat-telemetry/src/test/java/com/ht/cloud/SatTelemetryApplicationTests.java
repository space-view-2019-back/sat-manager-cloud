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
                String frame = "F693B3131ACFFC1D87A2122B3C9D03A42C173EC000060000000000002D30BA0BCC1B443B4CA63CA2CD4E1C1C77B5D1978CAED8D77BF5BF35E101F024A05209D508F609D709D709D709D709D709D709C7DCFA099224D709D684F4FB1F0BAA74970A570BD30C96091F0437097709D635E104DA16C846B866D709D6DEB809D709D709D709D709D7095709D709D709D709D709D709D77B2809D709D709C3C34109560C28F0D70028FED71D28F8D7089F9939F4FE4F28F0D70028FED71D28F8D7084300F3F9E58DC67BD709289CD708F999D7090D71D70977798939F999D7090D8ED709D709D709D709D709D75EBB53B0D394B91749C7CED709D709D608D65C2C0BC409C324D619EB168003DD09A779A709B2845D77D86B17430660C596BAF5EE9A3609D70DDDC0B709E59E8F87E587598E508F50914EB7D618F635C458C525C533C559960BD5732E084F0BD50BB30BD510D5F5D508D54F2081208A8089D31D1E69D788D209DF09D7F62009D309D6F62B75F8E77A209109DF09D7F62009D309D6F62B641AD03122311CD109D7F64F09D725DC09D7FD3309D7BCA47BE7222909D7FD2F09D709D709D709D7C6D70946A84F040E391343A719104DD709D708D60882F2D506D719FB08C635C85EDD037D79A779D76C5C83570291A19DD8C09E488F5C6778E8D709D3390429D718C522ED99D496FB1EC9C9D70CD709D709D709D3190429D74CF75071E94EB8131ACFFC1D87A2122B3CBC03A439173EC000060000000000004C92C357095A0C28F8D712D709D70C28F6D707FB2539F4FE4F1E8ACEF6BEF1C8A51EA4CD00BD0CC8B6D7082891D70A49C4D70ED709D709D709D321A3D6E109A5094CF62F090DC0541028602F167B2BFAEE4318C2E2F40BE9E4A1405657B5C37A2C84C3B5719ECCC7628F4CB071EACC11396977B5DDD30CAAD8D777E84401270A8524F91509D5093D09D709D709D709D709D709D709C7DC9B099245D709D65BF4FB300B6C74970A570BD30C96091F0437097509D635E10DD316C84638E6D709D6DEB809D709D709D709D709D7095709D709D709D709D709D709D77B2809D709D709D3C371095A0C28FED70028FED70128F6D70B92CE39F4FE4F4271F059E2A4DD11428DF06BE2BFDD2BD70B289ED709C810D70ED709D709D709D3BCBBD15809BA094DF62409069CAF2E873C7A03CFB4F72CECF6A6E87B01E720ECC34428B843DCE21243541F71CC891D1E4C8B2E79CC60274477B5D19C6CAED8D777FABF0B280E1A2493F509D5090209D709D709D709D709D709D709DDC37109E5AB8FE1ED87598E508F51914EB75D18C6629D6E92639E609E46570BD5732E087D0BD50BB20BD611D5F5D508D541206820738075D3031D89D73B4851322F5987508E518E4F90694DC6189C3C80399A3B9B3D8748D50BADF0D691D50BD66FD508CF0B2B0BD60B90FF6CFEE05EA745CE8AD5B9131ACFFC1D87A2122B3CC603A435173EC000060000000000005680F8D70DD703D709D70228F5BCE439F4FE4F28F8D70DD703D709D70228F52E7AD2EAA1D6FFD4D708289AD70B020ED70930A9D709E972BC3A0212D7093099D709D6AFD709D709D709D746009E2AD05FCDF979C7CE9309D709D608D65C2C0BC409DE25D602EB1C8003DDA3A779A709B2405D76C8B3F74306104E977EEE58AC3609D709C7DC8109925FD709D65AF4FB260B1874970A570BD30C96091F0457097509D634E207D916C84638E6D709D6DEB809D709D709D709D709D7095709D709D709D709D709D709D77B2809D709D709D3C37C095A0C28FED70028FED72928F228F4922239F4FE4F42CCF04BE14DDD5942D8F05AE144DD53D701289ED709C82AD70ED709D709D709D3BFF9D10409A4094DF625091A9C122E953F930387B46F2CFE08E1E8EA01D82199C3433D8643D919AC435643A0CC8D0C464C8DB8E4CC6FD05C77B5D19C84AED8D777F9050B0C0E282493E809D5090709D70BD709D709D709D709D709DDC37C09E5A88FEEE887598E508FD0914EB75B18C6609B6C91639E609E59A80BD5732E0B4F0BD50BB008D611D5F5D508D54C205620738075D3390F69D718C52368D9D5B9FB1EC9C9D704D709D709D709D3190F69D74DB7099708C52A3EF2D5D3AA09D489D50DD242D7C1DA09D7ABD708EB3C385255F497068C99D709002FAEA628F6939CEB";
                new SuSatTypeTelemetryFrame(1L, frame, LocalDateTime.now(), true, true, true, 1L)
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
    public void test3() throws IOException {
        List<BFrameData> frameDataList = this.frameDataService.lambdaQuery().eq(BFrameData::getSatelliteId, 8L)
                .eq(BFrameData::getIsValid, true)
                .between(BFrameData::getInsertTime, DateUtil.toLocalDateTime("2021-12-01 00:00:00"), DateUtil.toLocalDateTime("2021-12-02 00:00:00"))
                .orderByAsc(BFrameData::getInsertTime)
                .list();

        AtomicInteger count = new AtomicInteger();
        frameDataList.forEach(frameData -> {
            log.info("=======当前解析遥测帧计数：" + (count.incrementAndGet()) + "=========");
            telemetryFrameController.playBackByString(8L, frameData.getFrameData(), 1427990783569518594L, null, 0, null, null, null);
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
        String path = "E:\\Download\\planFrameData_1499013786450284546_20220303211241_6882.dat";
        telemetryFrameController.playBackByDat(13L, path, 55L, null, 50);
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
