package com.ht.cloud;

import cn.hutool.core.date.TimeInterval;
import com.ht.cloud.bo.frame.SuSatTypeTelemetryFrame;
import com.ht.cloud.bo.pkg.SuSatTypeTelemetryPackage;
import com.ht.cloud.controller.TelemetryFrameController;
import com.ht.cloud.entity.BFrameData;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.service.IBFrameDataService;
import com.ht.cloud.service.IBParamDataService;
import com.ht.cloud.service.IBParamService;
import com.ht.cloud.service.IRedisService;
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
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Scanner;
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
    private IBParamService paramService;

    @Autowired
    private IBParamDataService paramDataService;

    @Autowired
    private IBFrameDataService frameDataService;

    @Test
    public void test() {
        while (true) {
            Scanner scanner = new Scanner(System.in);
            String next = scanner.nextLine();
            try {
                String frame = "1ACFFC1DB5130906498B01B630C2F00002040130C0F00003040088001109D709D509D709D709D709D708D709D788D7191681D73D5FB9E0498BC9174AD70757242B09D70977E977A977095789D789578957895789D76FD709D6F9E6D9DE0C8B44D708D796489648964809C3C913098FC6B0291F39355628F6210981F609F622F67AF629D943253DB1A708F906E15B72F1F1F33854B209D709D709D709D71214F1EEF2A609D709D709D709D709D709D709A37DA3F5C8FED7A39309D709D709D609D709D709D709D709D7153163D703BC09D509D5097F09F849EA09CEC89309C79534473709B4E6E529D360CA7927092709D711167FD719CBEAA4E9D76D898F6715E809D7F9D7F9D70DD3F4D709E70CD70B28F5D70B28F528EF28F3AF27D9FC3394BC806824D64BDD7128F6289A28F686A5D70B28F5D70B28F528EF28F3D70AD3A42989D73BF92ABFAE74AD73944995D709CE47D7097912F701D500D7528C5AF26DCB5C791CF706C7038D59FF5EFF26FF1DD773B96AD2E1BE0DCFF3D709C71532773709EC7B51B9C336D70927092709D3102D09D7194BECB4E9D73323DEDE158915FCF9D7F9D70DE7F35709C400D2CB54097906D5F9D709DE09C7092709D70ED40DC7F35709E389743D972717C99409D789D9F5D6C5D5A9B7A977A9D78957095789578957895709B109D70827260700D2559A09D609489648964896D3112D8999C4";
                new SuSatTypeTelemetryFrame(8L, frame, DateUtil.toLocalDateTime("2021-09-01 11:30:16"), false, false, false, 1L)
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
        File file = new File("C:\\Users\\JiachengLai\\Desktop\\回放.txt");
        BufferedReader br = new BufferedReader(new FileReader(file));//构造一个BufferedReader类来读取文件
        String s;
        int count = 0;
        while ((s = br.readLine()) != null) {//使用readLine方法，一次读一行
            log.info("=======当前解析遥测帧计数：" + (++count) + "=========");
            telemetryFrameController.playBackByString(9L, s, 1427990783569518594L, null, 0);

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
}
